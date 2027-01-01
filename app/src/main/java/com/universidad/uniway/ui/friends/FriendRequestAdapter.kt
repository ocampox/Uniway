package com.universidad.uniway.ui.friends

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.universidad.uniway.data.model.FriendRequest
import com.universidad.uniway.databinding.ItemFriendRequestBinding
import com.universidad.uniway.util.HapticFeedbackHelper
import com.universidad.uniway.util.ImageLoader
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Adapter para la lista de solicitudes de amistad.
 * Requirements: 2.3, 2.4, 2.5, 15.4
 */
class FriendRequestAdapter(
    private val onAcceptClick: (FriendRequest) -> Unit,
    private val onRejectClick: (FriendRequest) -> Unit
) : ListAdapter<FriendRequest, FriendRequestAdapter.FriendRequestViewHolder>(FriendRequestDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FriendRequestViewHolder {
        val binding = ItemFriendRequestBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return FriendRequestViewHolder(binding, onAcceptClick, onRejectClick)
    }

    override fun onBindViewHolder(holder: FriendRequestViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    /**
     * ViewHolder para cada solicitud de amistad.
     * Requirement 2.6: Mostrar nombre, foto, programa y fecha
     */
    class FriendRequestViewHolder(
        private val binding: ItemFriendRequestBinding,
        private val onAcceptClick: (FriendRequest) -> Unit,
        private val onRejectClick: (FriendRequest) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(request: FriendRequest) {
            with(binding) {
                // Información del usuario (Requirement 2.6)
                textViewName.text = request.senderName
                textViewProgram.text = request.senderProgram ?: "Programa no especificado"
                
                // Fecha de envío (Requirement 2.6)
                textViewDate.text = formatRequestDate(request.createdAt)
                
                // Cargar foto de perfil del remitente usando ProfileImageHelper
                com.universidad.uniway.util.ProfileImageHelper.loadUserProfileImage(
                    context = root.context,
                    imageView = imageViewAvatar,
                    userId = request.senderId,
                    defaultResId = com.universidad.uniway.R.drawable.ic_launcher_foreground
                )
                
                // Botón Aceptar (Requirement 2.3, Task 33.3)
                buttonAccept.setOnClickListener {
                    HapticFeedbackHelper.performHeavyClick(it) // Task 33.5
                    onAcceptClick(request)
                }
                
                // Botón Rechazar (Requirement 2.4, Task 33.3)
                buttonReject.setOnClickListener {
                    HapticFeedbackHelper.performReject(it) // Task 33.5
                    onRejectClick(request)
                }
                
                // Click en el card puede mostrar el perfil del usuario
                cardRequest.setOnClickListener {
                    HapticFeedbackHelper.performLightClick(it) // Task 33.4
                    // TODO: Navegar al perfil del usuario
                }
            }
        }

        /**
         * Formatea la fecha de la solicitud de forma relativa.
         * Requirement 2.6
         */
        private fun formatRequestDate(createdAt: LocalDateTime): String {
            val now = LocalDateTime.now()
            val duration = Duration.between(createdAt, now)
            
            return when {
                duration.toMinutes() < 1 -> "Hace un momento"
                duration.toMinutes() < 60 -> "Hace ${duration.toMinutes()} min"
                duration.toHours() < 24 -> "Hace ${duration.toHours()} h"
                duration.toDays() == 1L -> "Ayer"
                duration.toDays() < 7 -> "Hace ${duration.toDays()} días"
                duration.toDays() < 30 -> "Hace ${duration.toDays() / 7} semanas"
                else -> {
                    // Si es más de 30 días, mostrar la fecha
                    val formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
                    createdAt.format(formatter)
                }
            }
        }
    }

    /**
     * DiffUtil callback para optimizar actualizaciones de la lista.
     * Requirement 15.4
     */
    class FriendRequestDiffCallback : DiffUtil.ItemCallback<FriendRequest>() {
        override fun areItemsTheSame(oldItem: FriendRequest, newItem: FriendRequest): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: FriendRequest, newItem: FriendRequest): Boolean {
            return oldItem == newItem
        }
    }
}
