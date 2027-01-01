package com.universidad.uniway.network.websocket

/**
 * DTO para notificaciones WebSocket cuando se acepta una solicitud de amistad
 * 
 * Se recibe cuando alguien acepta una solicitud que este usuario envió.
 */
data class FriendRequestAcceptedNotification(
    /** ID de la solicitud que fue aceptada */
    val requestId: String,
    
    /** ID del usuario que envió la solicitud (este usuario) */
    val senderId: String,
    
    /** ID del usuario que aceptó la solicitud */
    val receiverId: String,
    
    /** ID del usuario que aceptó (mismo que receiverId) */
    val acceptedBy: String,
    
    /** Timestamp de cuando se aceptó */
    val timestamp: Long = System.currentTimeMillis()
)
