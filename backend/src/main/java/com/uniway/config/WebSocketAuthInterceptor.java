package com.uniway.config;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.security.Principal;

/**
 * WebSocketAuthInterceptor - Interceptor para autenticación de WebSocket
 * 
 * Este interceptor maneja la autenticación de conexiones WebSocket usando JWT.
 * Se ejecuta antes de que los mensajes sean procesados por los handlers.
 * 
 * Características:
 * - Extrae el token JWT del header "Authorization"
 * - Valida el token (simulado por ahora)
 * - Establece el principal del usuario en la sesión WebSocket
 * - Permite identificar al usuario en mensajes subsecuentes
 * 
 * Headers esperados:
 * - Authorization: Bearer <token>
 * - User-Id: <userId> (alternativa simplificada)
 * 
 * Requirements: 11.1, 13.6, 13.7
 */
@Component
public class WebSocketAuthInterceptor implements ChannelInterceptor {
    
    /**
     * Intercepta mensajes antes de ser enviados al channel
     * 
     * Se ejecuta en cada mensaje STOMP, especialmente en CONNECT
     * para establecer la autenticación inicial.
     */
    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = 
            MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        
        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            // Extraer token de autenticación
            String authToken = accessor.getFirstNativeHeader("Authorization");
            String userId = accessor.getFirstNativeHeader("User-Id");
            
            System.out.println("=== WebSocket CONNECT ===");
            System.out.println("Authorization: " + authToken);
            System.out.println("User-Id: " + userId);
            
            // Validar y establecer usuario
            if (userId != null && !userId.trim().isEmpty()) {
                // Por ahora usamos User-Id directamente
                // En producción, validar el JWT y extraer el userId del token
                Principal principal = new UsernamePasswordAuthenticationToken(
                    userId, null, null
                );
                accessor.setUser(principal);
                
                System.out.println("Usuario autenticado en WebSocket: " + userId);
            } else if (authToken != null && authToken.startsWith("Bearer ")) {
                // Extraer token JWT
                String token = authToken.substring(7);
                
                // TODO: Validar JWT y extraer userId
                // Por ahora, simulamos la extracción
                String extractedUserId = extractUserIdFromToken(token);
                
                if (extractedUserId != null) {
                    Principal principal = new UsernamePasswordAuthenticationToken(
                        extractedUserId, null, null
                    );
                    accessor.setUser(principal);
                    
                    System.out.println("Usuario autenticado en WebSocket (JWT): " + extractedUserId);
                }
            } else {
                System.out.println("ADVERTENCIA: Conexión WebSocket sin autenticación");
                // En producción, podríamos rechazar la conexión aquí
                // throw new IllegalArgumentException("Token de autenticación requerido");
            }
        }
        
        return message;
    }
    
    /**
     * Extrae el userId del token JWT
     * 
     * TODO: Implementar validación real del JWT usando JwtUtil
     * Por ahora retorna un placeholder para desarrollo
     */
    private String extractUserIdFromToken(String token) {
        try {
            // TODO: Integrar con JwtUtil para validar y extraer claims
            // Claims claims = jwtUtil.extractAllClaims(token);
            // return claims.getSubject();
            
            // Placeholder para desarrollo
            return "user-from-token";
        } catch (Exception e) {
            System.err.println("Error extrayendo userId del token: " + e.getMessage());
            return null;
        }
    }
}
