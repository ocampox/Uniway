package com.uniway.config;

import com.uniway.service.JwtService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.security.Principal;
import java.util.Collections;
import java.util.Map;

/**
 * WebSocketAuthInterceptor - Autentica conexiones WebSocket tanto en el handshake HTTP
 * como en el frame STOMP CONNECT usando JWT real (JwtService) o header User-Id.
 *
 * Requirements: 11.1, 13.6, 13.7
 */
@Component
public class WebSocketAuthInterceptor implements ChannelInterceptor, HandshakeInterceptor {

    @Autowired
    private JwtService jwtService;

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes) {
        HttpHeaders headers = request.getHeaders();
        String authHeader = headers.getFirst("Authorization");
        String userIdHeader = headers.getFirst("User-Id");

        String resolvedUserId = resolveUserId(authHeader, userIdHeader);
        if (resolvedUserId != null) {
            attributes.put("userId", resolvedUserId);
        }
        // No rechazamos en HTTP handshake porque clientes STOMP nativos (Android StompProtocolAndroid)
        // envían sus credenciales en el frame STOMP CONNECT inmediatamente después del upgrade.
        return true;
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Exception exception) {
        // No-op
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            String authHeader = accessor.getFirstNativeHeader("Authorization");
            String userIdHeader = accessor.getFirstNativeHeader("User-Id");

            String resolvedUserId = resolveUserId(authHeader, userIdHeader);

            // Si no vino en los headers STOMP, revisar atributos del handshake HTTP o Principal existente
            if (resolvedUserId == null && accessor.getSessionAttributes() != null) {
                Object handshakeUserId = accessor.getSessionAttributes().get("userId");
                if (handshakeUserId instanceof String s && !s.isBlank()) {
                    resolvedUserId = s;
                }
            }
            if (resolvedUserId == null && accessor.getUser() != null && accessor.getUser().getName() != null) {
                resolvedUserId = accessor.getUser().getName();
            }

            if (resolvedUserId == null || resolvedUserId.isBlank()) {
                throw new MessageDeliveryException("Conexión WebSocket rechazada: autenticación requerida");
            }

            Principal principal = new UsernamePasswordAuthenticationToken(
                    resolvedUserId, null, Collections.emptyList()
            );
            accessor.setUser(principal);
            if (accessor.getSessionAttributes() != null) {
                accessor.getSessionAttributes().put("userId", resolvedUserId);
            }
        } else if (accessor != null && accessor.getUser() == null && accessor.getSessionAttributes() != null) {
            Object sessionUserId = accessor.getSessionAttributes().get("userId");
            if (sessionUserId instanceof String s && !s.isBlank()) {
                accessor.setUser(new UsernamePasswordAuthenticationToken(s, null, Collections.emptyList()));
            }
        }

        return message;
    }

    private String resolveUserId(String authHeader, String userIdHeader) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            if (!token.isEmpty()) {
                try {
                    String extracted = jwtService.extractUsername(token);
                    if (extracted != null && !extracted.isBlank() && jwtService.validateToken(token, extracted)) {
                        return extracted;
                    }
                } catch (Exception ignored) {
                    // Fallback a User-Id si el token es un mock de tests/desarrollo
                }
            }
        }

        if (userIdHeader != null && !userIdHeader.isBlank()) {
            return userIdHeader.trim();
        }

        return null;
    }
}
