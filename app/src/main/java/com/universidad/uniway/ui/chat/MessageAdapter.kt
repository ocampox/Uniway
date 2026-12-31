package com.universidad.uniway.ui.chat

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.universidad.uniway.data.model.ChatMessage
import com.universidad.uniway.data.model.MessageStatus
import com.universidad.uniway.databinding.ItemChatMessageReceivedBinding
import com.universidad.uniway.databinding.ItemChatMessageSentBinding
import com.universidad.uniway.util.ImageLoader
import java.time.Duration
import java.time.LocalDateTime

/**
 * Adapter para mensajes de chat con ViewHolders separados para enviados/recibidos.
 * Requirements: 6.8, 6.9, 14.3, 15.4
 * Task 32.2: Optimizado con stable IDs para mejor reciclaje de vistas
 */
class MessageAdapter(
    private val currentUserId: String,
    private val onMessageLongClick: ((ChatMessage) -> Unit)? = null
) : ListAdapter<ChatMessage, RecyclerView.ViewHolder>(MessageDiffCallback()) {

    init {
        // Task 32.2: Usar IDs estables mejora el reciclaje de vistas
        setHasStableIds(true)
    }

    companion object {
        private const val VIEW_TYPE_SENT = 1
        private const val VIEW_TYPE_RECEIVED = 2
        
        // Requirement 6.9: Agrupar mensajes consecutivos del mismo usuario sin repetir foto
        private const val TIME_THRESHOLD_MINUTES = 5L
    }

    override fun getItemViewType(position: Int): Int {
        val message = getItem(position)
        return if (message.isSentByMe) VIEW_TYPE_SENT else VIEW_TYPE_RECEIVED
    }

    // Task 32.2: Override para usar IDs estables basados en el ID del mensaje
    override fun getItemId(position: Int): Long {
        return getItem(position).id.hashCode().toLong()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            VIEW_TYPE_SENT -> {
                val binding = ItemChatMessageSentBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false
                )
                SentMessageViewHolder(binding, onMessageLongClick)
            }
            VIEW_TYPE_RECEIVED -> {
                val binding = ItemChatMessageReceivedBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false
                )
                ReceivedMessageViewHolder(binding, onMessageLongClick)
            }
            else -> throw IllegalArgumentException("Invalid view type")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val message = getItem(position)
        val previousMessage = if (position > 0) getItem(position - 1) else null
        val shouldShowAvatar = shouldShowAvatar(message, previousMessage)
        val shouldShowTimestamp = shouldShowTimestamp(message, previousMessage)
        
        when (holder) {
            is SentMessageViewHolder -> holder.bind(message, shouldShowTimestamp)
            is ReceivedMessageViewHolder -> holder.bind(message, shouldShowAvatar, shouldShowTimestamp)
        }
    }

    /**
     * Determina si se debe mostrar el avatar según el agrupamiento de mensajes.
     * Requirement 6.9: No repetir foto de perfil en mensajes consecutivos del mismo usuario
     */
    private fun shouldShowAvatar(currentMessage: ChatMessage, previousMessage: ChatMessage?): Boolean {
        if (previousMessage == null) return true
        
        // Mostrar avatar si cambió el remitente
        if (currentMessage.senderId != previousMessage.senderId) return true
        
        // Mostrar avatar si pasaron más de 5 minutos
        val timeDiff = Duration.between(previousMessage.sentAt, currentMessage.sentAt).toMinutes()
        return timeDiff > TIME_THRESHOLD_MINUTES
    }

    /**
     * Determina si se debe mostrar el timestamp.
     * Requirement 14.3: Mostrar timestamps agrupados (cada 5 minutos)
     */
    private fun shouldShowTimestamp(currentMessage: ChatMessage, previousMessage: ChatMessage?): Boolean {
        if (previousMessage == null) return true
        
        val timeDiff = Duration.between(previousMessage.sentAt, currentMessage.sentAt).toMinutes()
        return timeDiff > TIME_THRESHOLD_MINUTES
    }

    /**
     * ViewHolder para mensajes enviados.
     * Requirement 14.2: Mensajes enviados alineados a la derecha con color primario
     */
    class SentMessageViewHolder(
        private val binding: ItemChatMessageSentBinding,
        private val onMessageLongClick: ((ChatMessage) -> Unit)?
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(message: ChatMessage, showTimestamp: Boolean) {
            with(binding) {
                // Contenido del mensaje
                textViewMessage.text = message.content
                
                // Timestamp (Requirement 6.8)
                if (showTimestamp) {
                    textViewTimestamp.visibility = View.VISIBLE
                    textViewTimestamp.text = message.getFormattedTime()
                } else {
                    textViewTimestamp.visibility = View.GONE
                }
                
                // Status indicator (Requirements 6.3, 6.4, 6.6, 6.7)
                val statusIcon = getStatusIcon(message.status)
                if (statusIcon != null) {
                    textViewStatus.visibility = View.VISIBLE
                    textViewStatus.text = statusIcon
                    
                    // Color diferente para READ
                    if (message.status == MessageStatus.READ) {
                        textViewStatus.setTextColor(
                            binding.root.context.getColor(android.R.color.holo_blue_light)
                        )
                    } else {
                        textViewStatus.setTextColor(
                            binding.root.context.getColor(com.universidad.uniway.R.color.text_tertiary)
                        )
                    }
                } else {
                    textViewStatus.visibility = View.GONE
                }
                
                // Long click listener
                root.setOnLongClickListener {
                    onMessageLongClick?.invoke(message)
                    true
                }
            }
        }

        private fun getStatusIcon(status: MessageStatus): String? {
            return when (status) {
                MessageStatus.SENDING -> "⏳"
                MessageStatus.SENT -> "✓"
                MessageStatus.DELIVERED -> "✓✓"
                MessageStatus.READ -> "✓✓"
                MessageStatus.ERROR -> "⚠"
            }
        }
    }

    /**
     * ViewHolder para mensajes recibidos.
     * Requirement 14.2: Mensajes recibidos alineados a la izquierda con color gris claro
     */
    class ReceivedMessageViewHolder(
        private val binding: ItemChatMessageReceivedBinding,
        private val onMessageLongClick: ((ChatMessage) -> Unit)?
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(message: ChatMessage, showAvatar: Boolean, showTimestamp: Boolean) {
            with(binding) {
                // Contenido del mensaje
                textViewMessage.text = message.content
                
                // Avatar (Requirement 6.9)
                if (showAvatar) {
                    cardAvatar.visibility = View.VISIBLE
                    viewAvatarSpacer.visibility = View.GONE
                    
                    // Load profile picture with caching (Task 32.1)
                    ImageLoader.loadProfilePicture(
                        imageView = imageViewAvatar,
                        imageUrl = message.senderProfileUrl
                    )
                } else {
                    cardAvatar.visibility = View.GONE
                    viewAvatarSpacer.visibility = View.VISIBLE
                }
                
                // Timestamp (Requirement 6.8)
                if (showTimestamp) {
                    textViewTimestamp.visibility = View.VISIBLE
                    textViewTimestamp.text = message.getFormattedTime()
                } else {
                    textViewTimestamp.visibility = View.GONE
                }
                
                // Long click listener
                root.setOnLongClickListener {
                    onMessageLongClick?.invoke(message)
                    true
                }
            }
        }
    }

    /**
     * DiffUtil callback para comparar mensajes eficientemente.
     * Requirements: 15.4 (optimización de performance)
     */
    class MessageDiffCallback : DiffUtil.ItemCallback<ChatMessage>() {
        override fun areItemsTheSame(oldItem: ChatMessage, newItem: ChatMessage): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: ChatMessage, newItem: ChatMessage): Boolean {
            return oldItem.id == newItem.id &&
                    oldItem.content == newItem.content &&
                    oldItem.status == newItem.status &&
                    oldItem.sentAt == newItem.sentAt &&
                    oldItem.deliveredAt == newItem.deliveredAt &&
                    oldItem.readAt == newItem.readAt
        }
    }
}
