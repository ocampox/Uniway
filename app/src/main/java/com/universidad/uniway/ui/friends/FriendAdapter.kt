package com.universidad.uniway.ui.friends

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.universidad.uniway.R
import com.universidad.uniway.data.model.Friend
import com.universidad.uniway.databinding.ItemFriendBinding
import com.universidad.uniway.util.ImageLoader
import java.time.Duration
import java.time.LocalDateTime

/**
 * Adapter para la lista de amigos con menú de opciones.
 * Requirements: 3.2, 3.3, 15.4
 */
class FriendAdapter(
    private val onFriendClick: (Friend) -> Unit,
    private val onSendMessageClick: (Friend) -> Unit,
    private val onViewProfileClick: (Friend) -> Unit,
    private val onDeleteFriendClick: (Friend) -> Unit
) : ListAdapter<Friend, FriendAdapter.FriendViewHolder>(FriendDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FriendViewHolder {
        val binding = ItemFriendBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return FriendViewHolder(
            binding,
            onFriendClick,
            onSendMessageClick,
            onViewProfileClick,
            onDeleteFriendClick
        )
    }

    override fun onBindViewHolder(holder: FriendViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    /**
     * ViewHolder para cada amigo en la lista.
     * Requirement 3.2: Mostrar nombre, foto, programa y estado en línea
     */
    class FriendViewHolder(
        private val binding: ItemFriendBinding,
        private val onFriendClick: (Friend) -> Unit,
        private val onSendMessageClick: (Friend) -> Unit,
        private val onViewProfileClick: (Friend) -> Unit,
        private val onDeleteFriendClick: (Friend) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(friend: Friend) {
            with(binding) {
                // Información básica (Requirement 3.2)
                textViewName.text = friend.fullName
                textViewProgram.text = friend.program ?: "Programa no especificado"
                
                // Cargar foto de perfil del amigo usando ProfileImageHelper
                com.universidad.uniway.util.ProfileImageHelper.loadUserProfileImage(
                    context = root.context,
                    imageView = imageViewAvatar,
                    userId = friend.id,
                    defaultResId = com.universidad.uniway.R.drawable.ic_launcher_foreground
                )
                
                // Estado en línea (Requirement 3.2)
                if (friend.isOnline) {
                    viewOnlineIndicator.visibility = View.VISIBLE
                    textViewStatus.text = "En línea"
                    textViewStatus.setTextColor(root.context.getColor(R.color.success))
                } else {
                    viewOnlineIndicator.visibility = View.GONE
                    friend.lastSeen?.let { lastSeen ->
                        textViewStatus.text = formatLastSeen(lastSeen)
                        textViewStatus.setTextColor(root.context.getColor(R.color.text_tertiary))
                    } ?: run {
                        textViewStatus.text = "Desconectado"
                        textViewStatus.setTextColor(root.context.getColor(R.color.text_tertiary))
                    }
                }
                
                // Click en el item abre opciones (Requirement 3.3)
                root.setOnClickListener {
                    onFriendClick(friend)
                }
                
                // Botón de opciones (Requirement 3.3)
                buttonOptions.setOnClickListener {
                    showOptionsMenu(friend)
                }
            }
        }

        /**
         * Muestra el menú de opciones para el amigo.
         * Requirement 3.3: Enviar mensaje, Ver perfil, Eliminar amigo
         */
        private fun showOptionsMenu(friend: Friend) {
            val popup = androidx.appcompat.widget.PopupMenu(binding.root.context, binding.buttonOptions)
            popup.inflate(R.menu.menu_friend_options)
            
            popup.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.action_send_message -> {
                        onSendMessageClick(friend)
                        true
                    }
                    R.id.action_view_profile -> {
                        onViewProfileClick(friend)
                        true
                    }
                    R.id.action_delete_friend -> {
                        onDeleteFriendClick(friend)
                        true
                    }
                    else -> false
                }
            }
            
            popup.show()
        }

        /**
         * Formatea el tiempo transcurrido desde la última vez visto.
         * Requirement 3.2
         */
        private fun formatLastSeen(lastSeen: LocalDateTime): String {
            val now = LocalDateTime.now()
            val duration = Duration.between(lastSeen, now)
            
            return when {
                duration.toMinutes() < 1 -> "Visto hace un momento"
                duration.toMinutes() < 60 -> "Visto hace ${duration.toMinutes()} min"
                duration.toHours() < 24 -> "Visto hace ${duration.toHours()} h"
                duration.toDays() < 7 -> "Visto hace ${duration.toDays()} d"
                else -> "Visto hace más de 7 días"
            }
        }
    }

    /**
     * DiffUtil callback para optimizar actualizaciones de la lista.
     * Requirement 15.4
     */
    class FriendDiffCallback : DiffUtil.ItemCallback<Friend>() {
        override fun areItemsTheSame(oldItem: Friend, newItem: Friend): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Friend, newItem: Friend): Boolean {
            return oldItem == newItem
        }
    }
}
