package com.uniway.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocketConfig - Configuración de WebSocket con STOMP
 * 
 * Esta clase configura el broker de mensajes WebSocket usando el protocolo STOMP
 * para el sistema de chat en tiempo real.
 * 
 * Características:
 * - STOMP sobre WebSocket para mensajería bidireccional
 * - SockJS como fallback para navegadores sin soporte WebSocket
 * - Message broker simple en memoria
 * - Prefijos de destino para pub/sub
 * - Autenticación mediante interceptor
 * 
 * Destinos configurados:
 * - /app/* - Mensajes de cliente a servidor (@MessageMapping)
 * - /topic/* - Broadcast a múltiples clientes (público)
 * - /queue/* - Mensajes punto a punto (privado)
 * - /user/* - Mensajes a usuario específico
 * 
 * Requirements: 11.1, 11.2
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    
    @Autowired
    private WebSocketAuthInterceptor authInterceptor;
    
    /**
     * Configura el message broker
     * 
     * - Simple broker para destinos /topic y /queue
     * - Prefijo /app para mensajes dirigidos a @MessageMapping
     * - Prefijo /user para mensajes de usuario específico
     */
    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Habilitar simple broker en memoria para destinos /topic y /queue
        // /topic - Para mensajes broadcast (ej: notificaciones globales)
        // /queue - Para mensajes privados punto a punto (ej: chat directo)
        config.enableSimpleBroker("/topic", "/queue", "/user");
        
        // Prefijo para mensajes del cliente destinados a @MessageMapping
        config.setApplicationDestinationPrefixes("/app");
        
        // Prefijo para mensajes de usuario específico
        config.setUserDestinationPrefix("/user");
    }
    
    /**
     * Registra endpoints STOMP
     * 
     * Endpoint: /ws
     * - Punto de conexión WebSocket
     * - SockJS habilitado como fallback
     * - CORS permitido desde cualquier origen (configurar en producción)
     */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")  // Permitir todos los orígenes (configurar para producción)
                .withSockJS();  // Habilitar SockJS como fallback
        
        // Endpoint adicional sin SockJS para clientes que soporten WebSocket nativo
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*");
    }
    
    /**
     * Configura interceptores para el channel de entrada
     * 
     * Registra el interceptor de autenticación para validar
     * las conexiones WebSocket
     */
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }
}
