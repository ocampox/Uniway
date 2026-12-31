package com.universidad.uniway.data.model

import java.time.LocalDateTime

/**
 * Representa un amigo del usuario actual.
 * Contiene información del perfil del amigo y estado de la amistad.
 * 
 * Requirements: 3.1, 3.2
 */
data class Friend(
    /** ID único del usuario amigo */
    val id: String,
    
    /** Nombre completo del amigo */
    val fullName: String,
    
    /** Email del amigo */
    val email: String,
    
    /** URL de la foto de perfil (nullable) */
    val profileImageUrl: String? = null,
    
    /** Programa académico del amigo */
    val program: String? = null,
    
    /** Fecha cuando se estableció la amistad */
    val friendsSince: LocalDateTime,
    
    /** Estado en línea actual */
    val isOnline: Boolean = false,
    
    /** Última vez que estuvo en línea (si no está online) */
    val lastSeen: LocalDateTime? = null,
    
    /** Número de mensajes no leídos de este amigo */
    val unreadCount: Int = 0
) {
    /**
     * Obtiene el texto de estado en línea para mostrar en UI.
     */
    fun getOnlineStatusText(): String {
        return when {
            isOnline -> "En línea"
            lastSeen != null -> {
                val now = LocalDateTime.now()
                val minutes = java.time.Duration.between(lastSeen, now).toMinutes()
                when {
                    minutes < 1 -> "Hace un momento"
                    minutes < 60 -> "Hace $minutes min"
                    minutes < 1440 -> "Hace ${minutes / 60} h"
                    else -> "Hace ${minutes / 1440} días"
                }
            }
            else -> "Desconectado"
        }
    }
    
    /**
     * Verifica si tiene mensajes no leídos.
     */
    fun hasUnreadMessages(): Boolean = unreadCount > 0
}
