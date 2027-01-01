package com.universidad.uniway.data.model

import java.time.LocalDateTime

/**
 * Estado de una solicitud de amistad.
 * 
 * Requirements: 2.2, 2.6
 */
enum class FriendRequestStatus {
    /** Solicitud pendiente de respuesta */
    PENDING,
    
    /** Solicitud aceptada */
    ACCEPTED,
    
    /** Solicitud rechazada */
    REJECTED
}

/**
 * Representa una solicitud de amistad entre dos usuarios.
 * 
 * Requirements: 2.2, 2.6
 */
data class FriendRequest(
    /** ID único de la solicitud */
    val id: String,
    
    /** ID del usuario que envió la solicitud */
    val senderId: String,
    /** Nombre del usuario que envió la solicitud */
    val senderName: String,
    /** Email del usuario que envió la solicitud */
    val senderEmail: String,
    /** URL de la foto de perfil del remitente (nullable) */
    val senderProfileImageUrl: String? = null,
    /** Programa académico del remitente */
    val senderProgram: String? = null,
    
    /** ID del usuario que recibió la solicitud */
    val receiverId: String,
    /** Nombre del usuario que recibió la solicitud */
    val receiverName: String? = null,
    /** Email del usuario que recibió la solicitud */
    val receiverEmail: String? = null,
    /** URL de la foto de perfil del receptor (nullable) */
    val receiverProfileImageUrl: String? = null,
    /** Programa académico del receptor */
    val receiverProgram: String? = null,
    
    /** Estado actual de la solicitud */
    val status: FriendRequestStatus,
    
    /** Fecha cuando se creó la solicitud */
    val createdAt: LocalDateTime,
    /** Fecha de la última actualización (aceptación/rechazo) */
    val updatedAt: LocalDateTime? = null
) {
    /**
     * Verifica si la solicitud está pendiente.
     */
    fun isPending(): Boolean = status == FriendRequestStatus.PENDING
    
    /**
     * Verifica si la solicitud fue aceptada.
     */
    fun isAccepted(): Boolean = status == FriendRequestStatus.ACCEPTED
    
    /**
     * Verifica si la solicitud fue rechazada.
     */
    fun isRejected(): Boolean = status == FriendRequestStatus.REJECTED
    
    /**
     * Obtiene el texto de tiempo transcurrido para mostrar en UI.
     */
    fun getTimeAgoText(): String {
        val now = LocalDateTime.now()
        val minutes = java.time.Duration.between(createdAt, now).toMinutes()
        
        return when {
            minutes < 1 -> "Hace un momento"
            minutes < 60 -> "Hace $minutes min"
            minutes < 1440 -> "Hace ${minutes / 60} h"
            else -> "Hace ${minutes / 1440} días"
        }
    }
}
