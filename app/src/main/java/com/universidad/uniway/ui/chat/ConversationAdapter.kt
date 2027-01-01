package com.universidad.uniway.ui.chat

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.universidad.uniway.data.model.Conversation
import com.universidad.uniway.databinding.ItemConversationBinding
import com.universidad.uniway.util.ImageLoader

/**
 * Adapter para la lista de conversaciones con DiffUtil para actualizaciones eficientes.
 * Requirements: 7.2, 7.5, 15.4
 */
class ConversationAdapter(
    private val currentUserId: String,
    private val onConversationClick: (Conversation) -> Unit
) : ListAdapter<Conversation, ConversationAdapter.ConversationViewHolder>(ConversationDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ConversationViewHolder {
        val binding = ItemConversationBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ConversationViewHolder(binding, currentUserId, onConversationClick)
    }

    override fun onBindViewHolder(holder: ConversationViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    /**
     * ViewHolder para un item de conversación.
     */
    class ConversationViewHolder(
        private val binding: ItemConversationBinding,
        private val currentUserId: String,
        private val onConversationClick: (Conversation) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(conversation: Conversation) {
            with(binding) {
                // Nombre del amigo
                textViewFriendName.text = conversation.friendName
                
                // Estado en línea
                viewOnlineIndicator.visibility = if (conversation.isOnline) {
                    View.VISIBLE
                } else {
                    View.GONE
                }
                
                // Typing indicator o último mensaje
                if (conversation.isTyping) {
                    textViewTypingIndicator.visibility = View.VISIBLE
                    textViewLastMessage.visibility = View.GONE
                } else {
                    textViewTypingIndicator.visibility = View.GONE
                    textViewLastMessage.visibility = View.VISIBLE
                    
                    // Preview del último mensaje
                    val preview = conversation.getLastMessagePreview(currentUserId, maxLength = 50)
                    textViewLastMessage.text = preview
                    
                    // Negrita si hay mensajes no leídos (Requirement 7.4)
                    if (conversation.hasUnreadMessages()) {
                        textViewLastMessage.setTypeface(null, android.graphics.Typeface.BOLD)
                    } else {
                        textViewLastMessage.setTypeface(null, android.graphics.Typeface.NORMAL)
                    }
                }
                
                // Timestamp del último mensaje
                textViewTimestamp.text = conversation.getLastMessageTimeText()
                
                // Badge de mensajes no leídos
                val unreadBadgeText = conversation.getUnreadBadgeText()
                if (unreadBadgeText != null) {
                    badgeUnread.visibility = View.VISIBLE
                    textViewUnreadCount.text = unreadBadgeText
                } else {
                    badgeUnread.visibility = View.GONE
                }
                
                // Click listener
                root.setOnClickListener {
                    onConversationClick(conversation)
                }
                
                // Cargar foto de perfil del amigo usando ProfileImageHelper
                com.universidad.uniway.util.ProfileImageHelper.loadUserProfileImage(
                    context = root.context,
                    imageView = imageViewAvatar,
                    userId = conversation.friendId,
                    defaultResId = com.universidad.uniway.R.drawable.ic_launcher_foreground
                )
            }
        }
    }

    /**
     * DiffUtil callback para comparar conversaciones eficientemente.
     * Requirements: 15.4 (optimización de performance)
     */
    class ConversationDiffCallback : DiffUtil.ItemCallback<Conversation>() {
        override fun areItemsTheSame(oldItem: Conversation, newItem: Conversation): Boolean {
            return oldItem.friendId == newItem.friendId
        }

        override fun areContentsTheSame(oldItem: Conversation, newItem: Conversation): Boolean {
            return oldItem.friendId == newItem.friendId &&
                    oldItem.friendName == newItem.friendName &&
                    oldItem.lastMessageContent == newItem.lastMessageContent &&
                    oldItem.lastMessageTime == newItem.lastMessageTime &&
                    oldItem.unreadCount == newItem.unreadCount &&
                    oldItem.isOnline == newItem.isOnline &&
                    oldItem.isTyping == newItem.isTyping
        }
    }
}
