package com.universidad.uniway.ui.friends

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.universidad.uniway.R
import com.universidad.uniway.data.model.FriendRequest
import com.universidad.uniway.databinding.ItemSentFriendRequestBinding
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Adapter para las solicitudes de amistad ENVIADAS (para poder cancelarlas)
 */
class SentFriendRequestAdapter(
    private val onCancelClick: (FriendRequest) -> Unit
) : ListAdapter<FriendRequest, SentFriendRequestAdapter.SentRequestViewHolder>(FriendRequestDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SentRequestViewHolder {
        val binding = ItemSentFriendRequestBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return SentRequestViewHolder(binding, onCancelClick)
    }

    override fun onBindViewHolder(holder: SentRequestViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class SentRequestViewHolder(
        private val binding: ItemSentFriendRequestBinding,
        private val onCancelClick: (FriendRequest) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(request: FriendRequest) {
            with(binding) {
                // Información del receptor (a quien se envió la solicitud)
                textViewName.text = request.receiverName ?: "Usuario"
                textViewProgram.text = request.receiverProgram ?: "Programa no especificado"
                
                // Fecha de envío
                textViewDate.text = formatRequestDate(request.createdAt)
                
                // Cargar foto de perfil del receptor
                com.universidad.uniway.util.ProfileImageHelper.loadUserProfileImage(
                    context = root.context,
                    imageView = imageViewAvatar,
                    userId = request.receiverId,
                    defaultResId = R.drawable.ic_launcher_foreground
                )
                
                // Botón Cancelar
                buttonCancel.setOnClickListener {
                    com.universidad.uniway.util.HapticFeedbackHelper.performReject(it)
                    onCancelClick(request)
                }
                
                // Click en el card para ver perfil
                cardRequest.setOnClickListener {
                    com.universidad.uniway.util.HapticFeedbackHelper.performLightClick(it)
                    // TODO: Navegar al perfil del usuario
                }
            }
        }

        private fun formatRequestDate(createdAt: LocalDateTime): String {
            val now = LocalDateTime.now()
            val duration = Duration.between(createdAt, now)
            
            return when {
                duration.toMinutes() < 1 -> "Enviada hace un momento"
                duration.toMinutes() < 60 -> "Enviada hace ${duration.toMinutes()} min"
                duration.toHours() < 24 -> "Enviada hace ${duration.toHours()} h"
                duration.toDays() == 1L -> "Enviada ayer"
                duration.toDays() < 7 -> "Enviada hace ${duration.toDays()} días"
                duration.toDays() < 30 -> "Enviada hace ${duration.toDays() / 7} semanas"
                else -> {
                    val formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
                    "Enviada el ${createdAt.format(formatter)}"
                }
            }
        }
    }

    class FriendRequestDiffCallback : DiffUtil.ItemCallback<FriendRequest>() {
        override fun areItemsTheSame(oldItem: FriendRequest, newItem: FriendRequest): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: FriendRequest, newItem: FriendRequest): Boolean {
            return oldItem == newItem
        }
    }
}
