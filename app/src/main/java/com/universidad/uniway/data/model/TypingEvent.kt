package com.universidad.uniway.data.model

import java.time.LocalDateTime

/**
 * Representa un evento de "está escribiendo" en una conversación.
 * 
 * Requirements: 8.1, 8.2
 */
data class TypingEvent(
    /** ID del usuario que está escribiendo */
    val userId: String,
    
    /** ID del usuario que recibirá la notificación */
    val receiverId: String,
    
    /** Indica si el usuario está escribiendo actualmente */
    val isTyping: Boolean,
    
    /** Timestamp del evento */
    val timestamp: LocalDateTime = LocalDateTime.now()
) {
    companion object {
        /** Duración máxima de un evento de typing antes de considerar que dejó de escribir (en segundos) */
        const val TYPING_TIMEOUT_SECONDS = 5L
        
        /**
         * Crea un evento de inicio de escritura.
         */
        fun startTyping(userId: String, receiverId: String): TypingEvent {
            return TypingEvent(
                userId = userId,
                receiverId = receiverId,
                isTyping = true
            )
        }
        
        /**
         * Crea un evento de fin de escritura.
         */
        fun stopTyping(userId: String, receiverId: String): TypingEvent {
            return TypingEvent(
                userId = userId,
                receiverId = receiverId,
                isTyping = false
            )
        }
    }
    
    /**
     * Verifica si el evento de typing ha expirado.
     * Si han pasado más de TYPING_TIMEOUT_SECONDS, se considera que el usuario dejó de escribir.
     */
    fun isExpired(): Boolean {
        if (!isTyping) return true
        
        val now = LocalDateTime.now()
        val secondsElapsed = java.time.Duration.between(timestamp, now).seconds
        
        return secondsElapsed > TYPING_TIMEOUT_SECONDS
    }
    
    /**
     * Verifica si el evento es del usuario especificado.
     */
    fun isFromUser(userId: String): Boolean = this.userId == userId
}
