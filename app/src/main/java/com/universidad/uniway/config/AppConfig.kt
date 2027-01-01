package com.universidad.uniway.config

/**
 * Configuración centralizada de la aplicación UniWay.
 * 
 * Este archivo contiene todas las URLs y constantes de configuración de la app.
 * 
 * IMPORTANTE: Cambiar según tu entorno de desarrollo/producción:
 * - Para emulador Android: usar 10.0.2.2 (mapea a localhost del host)
 * - Para dispositivo físico: usar la IP local de tu máquina (ej: 192.168.1.100)
 * - Para producción: usar la URL del servidor real
 * 
 * Bug #9 - Corregido: URLs centralizadas en lugar de hardcodeadas
 */
object AppConfig {
    
    /**
     * Modo de la aplicación
     * - DEVELOPMENT: Para desarrollo con emulador/dispositivo
     * - PRODUCTION: Para el servidor de producción
     */
    enum class Environment {
        DEVELOPMENT,
        PRODUCTION
    }
    
    // Cambiar esto para seleccionar el entorno
    private const val CURRENT_ENVIRONMENT = "DEVELOPMENT"
    
    /**
     * Configuración de URLs según el entorno
     */
    private object Development {
        // Para emulador Android: 10.0.2.2 mapea a localhost del host
        // Para dispositivo físico: cambiar a tu IP local (ej: 192.168.1.105)
        const val HOST = "192.168.1.11"  // 👈 CAMBIAR AQUÍ por tu IP local
        const val PORT = 8080
        const val PROTOCOL_HTTP = "http"
        const val PROTOCOL_WS = "ws"
    }
    
    private object Production {
        // Cambiar a tu dominio real cuando despliegues
        const val HOST = "tu-servidor.com"
        const val PORT = 443
        const val PROTOCOL_HTTP = "https"
        const val PROTOCOL_WS = "wss"
    }
    
    // ==================== URLs PÚBLICAS ====================
    
    /**
     * URL base para las llamadas REST API
     * Ejemplo: "http://10.0.2.2:8080/" o "https://tu-servidor.com/"
     */
    val BASE_URL: String
        get() = if (CURRENT_ENVIRONMENT == "DEVELOPMENT") {
            "${Development.PROTOCOL_HTTP}://${Development.HOST}:${Development.PORT}/"
        } else {
            "${Production.PROTOCOL_HTTP}://${Production.HOST}/"
        }
    
    /**
     * URL base para las conexiones WebSocket (chat en tiempo real)
     * Ejemplo: "ws://10.0.2.2:8080/ws" o "wss://tu-servidor.com/ws"
     */
    val WEBSOCKET_URL: String
        get() = if (CURRENT_ENVIRONMENT == "DEVELOPMENT") {
            "${Development.PROTOCOL_WS}://${Development.HOST}:${Development.PORT}/ws"
        } else {
            "${Production.PROTOCOL_WS}://${Production.HOST}/ws"
        }
    
    /**
     * Host sin protocolo (útil para configuraciones específicas)
     */
    val HOST: String
        get() = if (CURRENT_ENVIRONMENT == "DEVELOPMENT") {
            Development.HOST
        } else {
            Production.HOST
        }
    
    // ==================== OTRAS CONFIGURACIONES ====================
    
    /**
     * Configuraciones de timeouts (en segundos)
     */
    object Network {
        const val CONNECT_TIMEOUT = 30L
        const val READ_TIMEOUT = 30L
        const val WRITE_TIMEOUT = 30L
    }
    
    /**
     * Configuraciones del chat
     */
    object Chat {
        const val MAX_MESSAGE_LENGTH = 1000
        const val TYPING_TIMEOUT_MS = 3000L
        const val DEFAULT_PAGE_SIZE = 50
    }
    
    /**
     * Configuraciones de caché
     */
    object Cache {
        const val MAX_CACHED_MESSAGES_PER_CONVERSATION = 200
        const val CACHE_EXPIRY_DAYS = 30L
    }
}
