package com.uniway.controller;

import com.uniway.dto.*;
import com.uniway.service.ChatService;
import com.uniway.service.FriendService;
import com.uniway.service.OnlineStatusService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * WebSocket controller for handling real-time chat messages, typing indicators,
 * delivery confirmations and heartbeats.
 */
@Controller
public class ChatWebSocketController {

    private static final Logger logger = LoggerFactory.getLogger(ChatWebSocketController.class);

    private final ChatService chatService;
    private final FriendService friendService;
    private final OnlineStatusService onlineStatusService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatWebSocketController(
            ChatService chatService,
            FriendService friendService,
            OnlineStatusService onlineStatusService,
            SimpMessagingTemplate messagingTemplate) {
        this.chatService = chatService;
        this.friendService = friendService;
        this.onlineStatusService = onlineStatusService;
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/chat.send")
    public void sendMessage(
            @Payload SendMessageDto request,
            Principal principal,
            SimpMessageHeaderAccessor headerAccessor) {
        String senderId = resolveSenderId(principal, headerAccessor);
        if (senderId == null) {
            logger.warn("Rejected WebSocket /chat.send without authenticated user");
            return;
        }

        try {
            logger.info("Processing WebSocket message from user {} to user {}",
                    senderId, request.getReceiverId());

            onlineStatusService.updateHeartbeat(senderId);

            if (!friendService.areFriends(senderId, request.getReceiverId())) {
                logger.warn("User {} attempted to message non-friend {}",
                        senderId, request.getReceiverId());

                ErrorResponseDto error = new ErrorResponseDto(
                        "FRIENDSHIP_REQUIRED",
                        "Solo puedes enviar mensajes a tus amigos"
                );
                messagingTemplate.convertAndSendToUser(
                        senderId,
                        "/queue/errors",
                        error
                );
                return;
            }

            ChatMessageDto savedMessage = chatService.sendMessage(senderId, request);

            // Confirmación al remitente (con tempId para reconciliar caché local en Room)
            messagingTemplate.convertAndSendToUser(
                    senderId,
                    "/queue/messages",
                    savedMessage
            );

            // Entrega en tiempo real al destinatario
            messagingTemplate.convertAndSendToUser(
                    request.getReceiverId(),
                    "/queue/messages",
                    savedMessage
            );

            logger.info("Message {} delivered successfully", savedMessage.getId());
        } catch (ChatService.RateLimitExceededException e) {
            logger.warn("Rate limit exceeded for user {}: {}", senderId, e.getMessage());
            messagingTemplate.convertAndSendToUser(
                    senderId,
                    "/queue/errors",
                    new ErrorResponseDto("RATE_LIMITED", e.getMessage())
            );
        } catch (Exception e) {
            logger.error("Error processing message from user {}: {}",
                    senderId, e.getMessage(), e);
            messagingTemplate.convertAndSendToUser(
                    senderId,
                    "/queue/errors",
                    new ErrorResponseDto(
                            "MESSAGE_SEND_FAILED",
                            "No se pudo enviar el mensaje: " + e.getMessage()
                    )
            );
        }
    }

    @MessageMapping("/chat.typing")
    public void handleTypingIndicator(
            @Payload TypingIndicatorDto indicator,
            Principal principal,
            SimpMessageHeaderAccessor headerAccessor) {
        String senderId = resolveSenderId(principal, headerAccessor);
        if (senderId == null) {
            return;
        }

        try {
            onlineStatusService.updateHeartbeat(senderId);

            if (!friendService.areFriends(senderId, indicator.getReceiverId())) {
                logger.warn("User {} attempted to send typing indicator to non-friend {}",
                        senderId, indicator.getReceiverId());
                return;
            }

            TypingStatusDto typingStatus = new TypingStatusDto(
                    senderId,
                    indicator.getReceiverId(),
                    indicator.isTyping(),
                    LocalDateTime.now()
            );

            messagingTemplate.convertAndSendToUser(
                    indicator.getReceiverId(),
                    "/queue/typing",
                    typingStatus
            );
        } catch (Exception e) {
            logger.error("Error processing typing indicator from user {}: {}",
                    senderId, e.getMessage(), e);
        }
    }

    @MessageMapping("/chat.delivered")
    public void handleDeliveryConfirmation(
            @Payload MessageDeliveryDto delivery,
            Principal principal,
            SimpMessageHeaderAccessor headerAccessor) {
        String userId = resolveSenderId(principal, headerAccessor);
        if (userId == null) {
            return;
        }

        try {
            chatService.markMessageAsDelivered(delivery.getMessageId());

            DeliveryStatusDto status = new DeliveryStatusDto(
                    delivery.getMessageId(),
                    userId,
                    "DELIVERED",
                    LocalDateTime.now()
            );

            messagingTemplate.convertAndSend(
                    "/topic/delivery/" + delivery.getMessageId(),
                    status
            );
        } catch (Exception e) {
            logger.error("Error processing delivery confirmation: {}", e.getMessage(), e);
        }
    }

    @MessageMapping("/heartbeat")
    public void handleHeartbeat(
            Principal principal,
            SimpMessageHeaderAccessor headerAccessor) {
        String userId = resolveSenderId(principal, headerAccessor);
        if (userId != null) {
            onlineStatusService.updateHeartbeat(userId);
        }
    }

    private String resolveSenderId(Principal principal, SimpMessageHeaderAccessor headerAccessor) {
        if (principal != null && principal.getName() != null && !principal.getName().isBlank()) {
            return principal.getName();
        }
        if (headerAccessor != null) {
            Map<String, Object> attrs = headerAccessor.getSessionAttributes();
            if (attrs != null && attrs.get("userId") instanceof String s && !s.isBlank()) {
                return s;
            }
        }
        return null;
    }
}
