package com.uniway.controller;

import com.uniway.dto.*;
import com.uniway.entity.User;
import com.uniway.service.ChatService;
import com.uniway.service.FriendService;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;

/**
 * WebSocket controller for handling real-time chat messages.
 * Handles message sending, typing indicators, and delivery confirmations.
 */
@Controller
public class ChatWebSocketController {
    
    private static final Logger logger = LoggerFactory.getLogger(ChatWebSocketController.class);
    
    private final ChatService chatService;
    private final FriendService friendService;
    private final SimpMessagingTemplate messagingTemplate;
    
    public ChatWebSocketController(ChatService chatService, 
                                   FriendService friendService,
                                   SimpMessagingTemplate messagingTemplate) {
        this.chatService = chatService;
        this.friendService = friendService;
        this.messagingTemplate = messagingTemplate;
    }
    
    /**
     * Handle incoming chat messages via WebSocket.
     * Messages are saved to database and broadcast to the recipient.
     * 
     * @MessageMapping("/chat.send") maps to /app/chat.send
     */
    @MessageMapping("/chat.send")
    public void sendMessage(@Payload SendMessageDto request, 
                           @AuthenticationPrincipal User sender) {
        try {
            logger.info("Processing WebSocket message from user {} to user {}", 
                       sender.getId(), request.getReceiverId());
            
            // Verify friendship exists
            if (!friendService.areFriends(sender.getId(), request.getReceiverId())) {
                logger.warn("User {} attempted to message non-friend {}", 
                           sender.getId(), request.getReceiverId());
                
                // Send error back to sender
                ErrorResponseDto error = new ErrorResponseDto(
                    "FRIENDSHIP_REQUIRED",
                    "Solo puedes enviar mensajes a tus amigos"
                );
                messagingTemplate.convertAndSendToUser(
                    sender.getId().toString(),
                    "/queue/errors",
                    error
                );
                return;
            }
            
            // Save message to database
            ChatMessageDto savedMessage = chatService.sendMessage(sender.getId(), request);
            
            // Send confirmation to sender
            messagingTemplate.convertAndSendToUser(
                sender.getId().toString(),
                "/queue/messages",
                savedMessage
            );
            
            // Broadcast to recipient
            messagingTemplate.convertAndSendToUser(
                request.getReceiverId().toString(),
                "/queue/messages",
                savedMessage
            );
            
            logger.info("Message {} delivered successfully", savedMessage.getId());
            
        } catch (Exception e) {
            logger.error("Error processing message from user {}: {}", 
                        sender.getId(), e.getMessage(), e);
            
            ErrorResponseDto error = new ErrorResponseDto(
                "MESSAGE_SEND_FAILED",
                "No se pudo enviar el mensaje. Intenta nuevamente."
            );
            messagingTemplate.convertAndSendToUser(
                sender.getId().toString(),
                "/queue/errors",
                error
            );
        }
    }
    
    /**
     * Handle typing indicator messages.
     * Broadcasts typing status to the recipient without saving to database.
     * 
     * @MessageMapping("/chat.typing") maps to /app/chat.typing
     */
    @MessageMapping("/chat.typing")
    public void handleTypingIndicator(@Payload TypingIndicatorDto indicator,
                                       @AuthenticationPrincipal User sender) {
        try {
            logger.debug("User {} typing status: {} for user {}", 
                        sender.getId(), indicator.isTyping(), indicator.getReceiverId());
            
            // Verify friendship exists
            if (!friendService.areFriends(sender.getId(), indicator.getReceiverId())) {
                logger.warn("User {} attempted to send typing indicator to non-friend {}", 
                           sender.getId(), indicator.getReceiverId());
                return;
            }
            
            // Create typing status DTO with sender info
            TypingStatusDto typingStatus = new TypingStatusDto(
                sender.getId(),
                indicator.getReceiverId(),
                indicator.isTyping(),
                LocalDateTime.now()
            );
            
            // Broadcast typing indicator to recipient
            messagingTemplate.convertAndSendToUser(
                indicator.getReceiverId().toString(),
                "/queue/typing",
                typingStatus
            );
            
        } catch (Exception e) {
            logger.error("Error processing typing indicator from user {}: {}", 
                        sender.getId(), e.getMessage(), e);
        }
    }
    
    /**
     * Handle message delivery confirmation.
     * Updates message status and notifies sender.
     */
    @MessageMapping("/chat.delivered")
    public void handleDeliveryConfirmation(@Payload MessageDeliveryDto delivery,
                                           @AuthenticationPrincipal User user) {
        try {
            logger.debug("Message {} delivered to user {}", 
                        delivery.getMessageId(), user.getId());
            
            // Notify original sender about delivery
            DeliveryStatusDto status = new DeliveryStatusDto(
                delivery.getMessageId(),
                user.getId(),
                "DELIVERED",
                LocalDateTime.now()
            );
            
            // We would need to fetch the original sender ID from the message
            // For now, we can emit to a topic that the sender is subscribed to
            messagingTemplate.convertAndSend(
                "/topic/delivery/" + delivery.getMessageId(),
                status
            );
            
        } catch (Exception e) {
            logger.error("Error processing delivery confirmation: {}", e.getMessage(), e);
        }
    }
    
    /**
     * Handle heartbeat messages from clients.
     * Keeps user marked as online in the system.
     * 
     * @MessageMapping("/heartbeat") maps to /app/heartbeat
     */
    @MessageMapping("/heartbeat")
    public void handleHeartbeat(@AuthenticationPrincipal User user) {
        try {
            if (user != null && user.getId() != null) {
                logger.trace("Heartbeat received from user {}", user.getId());
                // Update is handled by OnlineStatusService
                // The heartbeat itself keeps the connection alive
            }
        } catch (Exception e) {
            logger.error("Error processing heartbeat from user {}: {}", 
                        user != null ? user.getId() : "unknown", e.getMessage());
        }
    }
}
