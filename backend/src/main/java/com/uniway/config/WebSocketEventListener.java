package com.uniway.config;

import com.uniway.service.OnlineStatusService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.AbstractSubProtocolEvent;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;

import java.util.Map;

/**
 * Listener for WebSocket lifecycle events.
 * Extrae de forma confiable el userId desde event.getUser() o desde los atributos de sesión
 * (incluyendo el mensaje CONNECT anidado en SessionConnectedEvent).
 */
@Component
public class WebSocketEventListener {

    private static final Logger logger = LoggerFactory.getLogger(WebSocketEventListener.class);

    private final OnlineStatusService onlineStatusService;

    public WebSocketEventListener(OnlineStatusService onlineStatusService) {
        this.onlineStatusService = onlineStatusService;
    }

    @EventListener
    public void handleWebSocketConnectListener(SessionConnectedEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();
        String userId = extractUserId(event, headerAccessor);

        if (userId != null) {
            logger.info("WebSocket connection established for user {} with session {}", userId, sessionId);
            onlineStatusService.userConnected(userId, sessionId);
        } else {
            logger.warn("WebSocket connection established without user ID in session {}", sessionId);
        }
    }

    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();
        String userId = extractUserId(event, headerAccessor);

        if (userId != null) {
            logger.info("WebSocket connection closed for user {} with session {}", userId, sessionId);
            onlineStatusService.userDisconnected(userId);
        } else {
            logger.warn("WebSocket disconnection for session {} without user ID", sessionId);
        }
    }

    @EventListener
    public void handleSubscribeEvent(SessionSubscribeEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();
        String destination = headerAccessor.getDestination();
        String userId = extractUserId(event, headerAccessor);

        logger.debug("User {} subscribed to {} in session {}", userId, destination, sessionId);
    }

    private String extractUserId(AbstractSubProtocolEvent event, StompHeaderAccessor accessor) {
        if (event.getUser() != null && event.getUser().getName() != null && !event.getUser().getName().isBlank()) {
            return event.getUser().getName();
        }
        Map<String, Object> attrs = accessor.getSessionAttributes();
        if (attrs != null && attrs.get("userId") instanceof String s && !s.isBlank()) {
            return s;
        }
        Object connectMessage = accessor.getHeader(SimpMessageHeaderAccessor.CONNECT_MESSAGE_HEADER);
        if (connectMessage instanceof Message<?> msg) {
            StompHeaderAccessor connectAccessor = StompHeaderAccessor.wrap(msg);
            if (connectAccessor.getUser() != null && connectAccessor.getUser().getName() != null) {
                return connectAccessor.getUser().getName();
            }
            Map<String, Object> connectAttrs = connectAccessor.getSessionAttributes();
            if (connectAttrs != null && connectAttrs.get("userId") instanceof String s && !s.isBlank()) {
                return s;
            }
        }
        return null;
    }
}
