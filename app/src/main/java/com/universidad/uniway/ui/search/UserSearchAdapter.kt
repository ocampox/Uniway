package com.universidad.uniway.ui.search

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.universidad.uniway.R
import com.universidad.uniway.data.model.FriendshipStatus
import com.universidad.uniway.data.repository.UserSearchResult
import com.universidad.uniway.databinding.ItemUserSearchBinding
import com.universidad.uniway.util.ImageLoader

/**
 * Adapter para la lista de resultados de búsqueda de usuarios.
 * Requirements: 4.4, 15.4
 */
class UserSearchAdapter(
    private val onUserClick: (UserSearchResult) -> Unit,
    private val onActionClick: (UserSearchResult) -> Unit
) : ListAdapter<UserSearchResult, UserSearchAdapter.UserSearchViewHolder>(UserSearchDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UserSearchViewHolder {
        val binding = ItemUserSearchBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return UserSearchViewHolder(binding, onUserClick, onActionClick)
    }

    override fun onBindViewHolder(holder: UserSearchViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    /**
     * ViewHolder para cada usuario en los resultados.
     * Requirement 4.4: Mostrar foto, nombre, programa, estado de relación
     */
    class UserSearchViewHolder(
        private val binding: ItemUserSearchBinding,
        private val onUserClick: (UserSearchResult) -> Unit,
        private val onActionClick: (UserSearchResult) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(user: UserSearchResult) {
            with(binding) {
                // Información básica (Requirement 4.4)
                textViewName.text = user.fullName
                textViewProgram.text = user.program ?: "Programa no especificado"
                
                // Load profile picture with caching (Task 32.1)
                ImageLoader.loadProfilePicture(
                    imageView = imageViewAvatar,
                    imageUrl = user.profileImageUrl
                )
                
                // Estado en línea
                if (user.isOnline) {
                    viewOnlineIndicator.visibility = View.VISIBLE
                } else {
                    viewOnlineIndicator.visibility = View.GONE
                }
                
                // Estado de amistad (Requirement 4.4)
                textViewFriendshipStatus.text = getFriendshipStatusText(user.friendshipStatus)
                textViewFriendshipStatus.setTextColor(
                    root.context.getColor(getFriendshipStatusColor(user.friendshipStatus))
                )
                
                // Botón de acción según estado (Requirement 4.4)
                buttonAction.text = user.getActionButtonText()
                buttonAction.isEnabled = user.isActionButtonEnabled()
                
                // Estilo del botón según estado
                when (user.friendshipStatus) {
                    FriendshipStatus.FRIENDS -> {
                        buttonAction.setTextColor(root.context.getColor(R.color.success))
                        buttonAction.strokeColor = root.context.getColorStateList(R.color.success)
                    }
                    FriendshipStatus.PENDING_SENT -> {
                        buttonAction.setTextColor(root.context.getColor(R.color.text_secondary))
                        buttonAction.strokeColor = root.context.getColorStateList(R.color.text_secondary)
                    }
                    FriendshipStatus.PENDING_RECEIVED -> {
                        buttonAction.setTextColor(root.context.getColor(R.color.primary))
                        buttonAction.strokeColor = root.context.getColorStateList(R.color.primary)
                    }
                    else -> {
                        buttonAction.setTextColor(root.context.getColor(R.color.primary))
                        buttonAction.strokeColor = root.context.getColorStateList(R.color.primary)
                    }
                }
                
                // Click en el card para ver perfil
                root.setOnClickListener {
                    onUserClick(user)
                }
                
                // Click en el botón de acción
                buttonAction.setOnClickListener {
                    if (user.isActionButtonEnabled()) {
                        onActionClick(user)
                    }
                }
            }
        }

        /**
         * Obtiene el texto descriptivo del estado de amistad.
         * Requirement 4.4
         */
        private fun getFriendshipStatusText(status: FriendshipStatus): String {
            return when (status) {
                FriendshipStatus.FRIENDS -> "Amigos"
                FriendshipStatus.PENDING_SENT -> "Solicitud pendiente"
                FriendshipStatus.PENDING_RECEIVED -> "Solicitud recibida"
                FriendshipStatus.NONE -> "Sin conexión"
                FriendshipStatus.REJECTED -> "Solicitud rechazada"
                FriendshipStatus.ERROR -> "Error"
            }
        }

        /**
         * Obtiene el color para el estado de amistad.
         */
        private fun getFriendshipStatusColor(status: FriendshipStatus): Int {
            return when (status) {
                FriendshipStatus.FRIENDS -> R.color.success
                FriendshipStatus.PENDING_SENT -> R.color.warning
                FriendshipStatus.PENDING_RECEIVED -> R.color.info
                else -> R.color.text_tertiary
            }
        }
    }

    /**
     * DiffUtil callback para optimizar actualizaciones de la lista.
     * Requirement 15.4
     */
    class UserSearchDiffCallback : DiffUtil.ItemCallback<UserSearchResult>() {
        override fun areItemsTheSame(oldItem: UserSearchResult, newItem: UserSearchResult): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: UserSearchResult, newItem: UserSearchResult): Boolean {
            return oldItem == newItem
        }
    }
}
