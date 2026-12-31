package com.universidad.uniway.data.model

/**
 * Estado de la relación de amistad entre dos usuarios.
 * 
 * Requirements: 1.4, 1.5
 */
enum class FriendshipStatus {
    /** No hay relación - usuarios no son amigos ni tienen solicitud pendiente */
    NONE,
    
    /** El usuario actual envió una solicitud que está pendiente */
    PENDING_SENT,
    
    /** El usuario actual recibió una solicitud que está pendiente */
    PENDING_RECEIVED,
    
    /** Son amigos - la solicitud fue aceptada */
    FRIENDS,
    
    /** La solicitud fue rechazada */
    REJECTED,
    
    /** Error al verificar el estado */
    ERROR;
    
    /**
     * Verifica si puede enviar una solicitud de amistad.
     */
    fun canSendRequest(): Boolean = this == NONE || this == REJECTED
    
    /**
     * Verifica si puede aceptar/rechazar una solicitud.
     */
    fun canRespondToRequest(): Boolean = this == PENDING_RECEIVED
    
    /**
     * Verifica si puede enviar mensajes (son amigos).
     */
    fun canChat(): Boolean = this == FRIENDS
    
    /**
     * Verifica si puede eliminar la amistad.
     */
    fun canRemoveFriend(): Boolean = this == FRIENDS
}
