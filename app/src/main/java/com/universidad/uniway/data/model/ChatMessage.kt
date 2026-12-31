package com.universidad.uniway.data.model

import java.time.LocalDateTime

/**
 * Estado de entrega/lectura de un mensaje de chat.
 * 
 * Requirements: 6.3, 6.4, 6.6
 */
enum class MessageStatus {
    /** Mensaje enviado pero no entregado */
    SENT,
    
    /** Mensaje entregado al destinatario */
    DELIVERED,
    
    /** Mensaje leído por el destinatario */
    READ,
    
    /** Error al enviar el mensaje */
    ERROR,
    
    /** Mensaje en proceso de envío */
    SENDING;
    
    /**
     * Verifica si el mensaje fue exitosamente enviado.
     */
    fun isSuccessfullySent(): Boolean = this in listOf(SENT, DELIVERED, READ)
    
    /**
     * Verifica si el mensaje fue leído.
     */
    fun wasRead(): Boolean = this == READ
}

/**
 * Representa un mensaje de chat entre dos usuarios.
 * 
 * Requirements: 6.1, 6.3, 6.4, 6.6
 */
data class ChatMessage(
    /** ID único del mensaje */
    val id: String,
    
    /** ID del usuario que envió el mensaje */
    val senderId: String,
    
    /** Nombre del remitente */
    val senderName: String,
    
    /** URL de foto de perfil del remitente */
    val senderProfileUrl: String? = null,
    
    /** ID del usuario que recibe el mensaje */
    val receiverId: String,
    
    /** Nombre del receptor */
    val receiverName: String,
    
    /** URL de foto de perfil del receptor */
    val receiverProfileUrl: String? = null,
    
    /** Contenido del mensaje (máximo 1000 caracteres) */
    val content: String,
    
    /** Fecha y hora cuando se envió el mensaje */
    val sentAt: LocalDateTime,
    
    /** Fecha y hora cuando fue entregado (nullable si aún no se entrega) */
    val deliveredAt: LocalDateTime? = null,
    
    /** Fecha y hora cuando fue leído (nullable si aún no se lee) */
    val readAt: LocalDateTime? = null,
    
    /** Estado actual del mensaje */
    val status: MessageStatus = MessageStatus.SENT,
    
    /** Indica si es un mensaje enviado por el usuario actual */
    val isSentByMe: Boolean = false,
    
    /** ID temporal para mensajes pendientes (antes de guardarse en BD) */
    val tempId: String? = null
) {
    /**
     * Verifica si el mensaje es del usuario actual.
     */
    fun isFromCurrentUser(currentUserId: String): Boolean = senderId == currentUserId
    
    /**
     * Obtiene el status visual para mostrar en UI.
     * Solo aplica para mensajes enviados por el usuario actual.
     */
    fun getStatusIcon(): String? {
        if (!isSentByMe) return null
        
        return when (status) {
            MessageStatus.SENDING -> "⏳"
            MessageStatus.SENT -> "✓"
            MessageStatus.DELIVERED -> "✓✓"
            MessageStatus.READ -> "✓✓" // Con color azul en UI
            MessageStatus.ERROR -> "⚠️"
        }
    }
    
    /**
     * Obtiene el tiempo del mensaje formateado.
     */
    fun getFormattedTime(): String {
        val hour = sentAt.hour
        val minute = sentAt.minute.toString().padStart(2, '0')
        val amPm = if (hour < 12) "AM" else "PM"
        val hour12 = if (hour == 0) 12 else if (hour > 12) hour - 12 else hour
        
        return "$hour12:$minute $amPm"
    }
    
    /**
     * Verifica si el contenido es válido (no vacío y no excede límite).
     */
    fun isContentValid(): Boolean = content.isNotBlank() && content.length <= 1000
}
