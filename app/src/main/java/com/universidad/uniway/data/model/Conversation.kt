package com.universidad.uniway.data.model

import java.time.LocalDateTime

/**
 * Representa una conversación de chat con un amigo.
 * Incluye el último mensaje y conteo de no leídos.
 * 
 * Requirements: 7.1, 7.2, 7.3
 */
data class Conversation(
    /** ID del amigo con quien es la conversación */
    val friendId: String,
    
    /** Nombre del amigo */
    val friendName: String,
    
    /** Email del amigo */
    val friendEmail: String,
    
    /** URL de foto de perfil del amigo */
    val friendProfileUrl: String? = null,
    
    /** Estado en línea del amigo */
    val isOnline: Boolean = false,
    
    /** Última vez que estuvo en línea */
    val lastSeen: LocalDateTime? = null,
    
    /** Contenido del último mensaje */
    val lastMessageContent: String,
    
    /** Fecha y hora del último mensaje */
    val lastMessageTime: LocalDateTime,
    
    /** ID del remitente del último mensaje */
    val lastMessageSenderId: String,
    
    /** Número de mensajes no leídos en esta conversación */
    val unreadCount: Int = 0,
    
    /** Indica si el usuario actual está escribiendo */
    val isTyping: Boolean = false
) {
    /**
     * Verifica si hay mensajes no leídos.
     */
    fun hasUnreadMessages(): Boolean = unreadCount > 0
    
    /**
     * Verifica si el último mensaje fue enviado por el usuario actual.
     */
    fun isLastMessageFromCurrentUser(currentUserId: String): Boolean = 
        lastMessageSenderId == currentUserId
    
    /**
     * Obtiene el preview del último mensaje para mostrar en la lista.
     * Incluye prefijo "Tú: " si fue enviado por el usuario actual.
     */
    fun getLastMessagePreview(currentUserId: String, maxLength: Int = 50): String {
        val prefix = if (isLastMessageFromCurrentUser(currentUserId)) "Tú: " else ""
        val content = lastMessageContent.take(maxLength)
        val suffix = if (lastMessageContent.length > maxLength) "..." else ""
        
        return "$prefix$content$suffix"
    }
    
    /**
     * Obtiene el texto del tiempo del último mensaje.
     */
    fun getLastMessageTimeText(): String {
        val now = LocalDateTime.now()
        val minutes = java.time.Duration.between(lastMessageTime, now).toMinutes()
        
        return when {
            minutes < 1 -> "Ahora"
            minutes < 60 -> "${minutes}m"
            minutes < 1440 -> "${minutes / 60}h"
            minutes < 10080 -> "${minutes / 1440}d" // 7 días
            else -> {
                // Mostrar fecha: "DD/MM/YY"
                "${lastMessageTime.dayOfMonth.toString().padStart(2, '0')}/" +
                "${lastMessageTime.monthValue.toString().padStart(2, '0')}/" +
                "${lastMessageTime.year.toString().takeLast(2)}"
            }
        }
    }
    
    /**
     * Obtiene el badge de contador de no leídos para la UI.
     */
    fun getUnreadBadgeText(): String? {
        return when {
            unreadCount == 0 -> null
            unreadCount < 100 -> unreadCount.toString()
            else -> "99+"
        }
    }
    
    /**
     * Obtiene el texto de estado en línea.
     */
    fun getOnlineStatusText(): String {
        return when {
            isTyping -> "Escribiendo..."
            isOnline -> "En línea"
            lastSeen != null -> {
                val now = LocalDateTime.now()
                val minutes = java.time.Duration.between(lastSeen, now).toMinutes()
                when {
                    minutes < 1 -> "Visto hace un momento"
                    minutes < 60 -> "Visto hace ${minutes}m"
                    minutes < 1440 -> "Visto hace ${minutes / 60}h"
                    else -> "Visto hace ${minutes / 1440}d"
                }
            }
            else -> ""
        }
    }
}
