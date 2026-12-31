package com.uniway.config;

import com.uniway.service.OnlineStatusService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;

/**
 * Listener for WebSocket lifecycle events.
 * Handles user connect, disconnect, and subscription events to manage online status.
 */
@Component
public class WebSocketEventListener {
    
    private static final Logger logger = LoggerFactory.getLogger(WebSocketEventListener.class);
    
    private final OnlineStatusService onlineStatusService;
    
    public WebSocketEventListener(OnlineStatusService onlineStatusService) {
        this.onlineStatusService = onlineStatusService;
    }
    
    /**
     * Handle WebSocket connection established event.
     * Triggered after successful STOMP CONNECT frame processing.
     */
    @EventListener
    public void handleWebSocketConnectListener(SessionConnectedEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();
        
        // Extract user ID from session attributes (set by WebSocketAuthInterceptor)
        String userId = (String) headerAccessor.getSessionAttributes().get("userId");
        
        if (userId != null) {
            logger.info("WebSocket connection established for user {} with session {}", userId, sessionId);
            onlineStatusService.userConnected(userId, sessionId);
        } else {
            logger.warn("WebSocket connection established without user ID in session {}", sessionId);
        }
    }
    
    /**
     * Handle WebSocket disconnection event.
     * Triggered when connection is closed or lost.
     */
    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();
        
        // Extract user ID from session attributes
        String userId = (String) headerAccessor.getSessionAttributes().get("userId");
        
        if (userId != null) {
            logger.info("WebSocket connection closed for user {} with session {}", userId, sessionId);
            onlineStatusService.userDisconnected(userId);
        } else {
            logger.warn("WebSocket disconnection for session {} without user ID", sessionId);
        }
    }
    
    /**
     * Handle channel subscription events.
     * Can be used for tracking what topics/queues users subscribe to.
     */
    @EventListener
    public void handleSubscribeEvent(SessionSubscribeEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();
        String destination = headerAccessor.getDestination();
        String userId = (String) headerAccessor.getSessionAttributes().get("userId");
        
        logger.debug("User {} subscribed to {} in session {}", userId, destination, sessionId);
    }
}
