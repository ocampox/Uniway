package com.uniway.controller;

import com.uniway.config.AuthHeaderResolver;
import com.uniway.dto.*;
import com.uniway.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ChatController - Controlador REST para gestión de mensajes de chat.
 * Soporta autenticación vía Authorization: Bearer <jwt> y header User-Id,
 * y retorna códigos HTTP 401/403/429 según la especificación.
 */
@RestController
@RequestMapping("/chats")
@Tag(name = "Chat", description = "Endpoints para gestión de mensajes de chat")
@CrossOrigin(origins = "*")
public class ChatController {

    @Autowired
    private ChatService chatService;

    @Autowired
    private AuthHeaderResolver authHeaderResolver;

    @PostMapping("/send")
    @Operation(summary = "Enviar mensaje de chat (REST fallback)")
    public ResponseEntity<?> sendMessage(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader,
            @RequestBody SendMessageDto dto) {
        try {
            String senderId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            ChatMessageDto message = chatService.sendMessage(senderId, dto);

            // Incluir campos en raíz (para ChatMessageResponseDto directo) y "message" anidado
            Map<String, Object> response = new HashMap<>();
            response.put("id", message.getId());
            response.put("tempId", message.getTempId());
            response.put("senderId", message.getSenderId());
            response.put("senderName", message.getSenderName());
            response.put("senderProfileUrl", message.getSenderProfileUrl());
            response.put("receiverId", message.getReceiverId());
            response.put("receiverName", message.getReceiverName());
            response.put("receiverProfileUrl", message.getReceiverProfileUrl());
            response.put("content", message.getContent());
            response.put("sentAt", message.getSentAt());
            response.put("deliveredAt", message.getDeliveredAt());
            response.put("readAt", message.getReadAt());
            response.put("isRead", message.getIsRead());
            response.put("message", message);
            response.put("success", true);

            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (ChatService.ForbiddenChatAccessException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (ChatService.RateLimitExceededException e) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("error", e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/conversations")
    @Operation(summary = "Obtener lista de conversaciones")
    public ResponseEntity<?> getConversations(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            List<ConversationDto> conversations = chatService.getConversations(userId);

            Map<String, Object> response = new HashMap<>();
            response.put("conversations", conversations);
            response.put("count", conversations.size());
            response.put("totalCount", conversations.size());

            return ResponseEntity.ok(response);
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al obtener conversaciones: " + e.getMessage()));
        }
    }

    @GetMapping("/{friendId}/messages")
    @Operation(summary = "Obtener mensajes de una conversación con paginación")
    public ResponseEntity<?> getMessages(
            @PathVariable String friendId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            Page<ChatMessageDto> messagesPage = chatService.getMessages(userId, friendId, page, size);

            Map<String, Object> response = new HashMap<>();
            response.put("messages", messagesPage.getContent());
            response.put("page", messagesPage.getNumber());
            response.put("currentPage", messagesPage.getNumber());
            response.put("pageSize", messagesPage.getSize());
            response.put("totalPages", messagesPage.getTotalPages());
            response.put("totalMessages", messagesPage.getTotalElements());
            response.put("totalCount", messagesPage.getTotalElements());
            response.put("hasMore", messagesPage.hasNext());

            return ResponseEntity.ok(response);
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (ChatService.ForbiddenChatAccessException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al obtener mensajes: " + e.getMessage()));
        }
    }

    @GetMapping("/{friendId}/latest")
    @Operation(summary = "Obtener último mensaje de una conversación")
    public ResponseEntity<?> getLatestMessage(
            @PathVariable String friendId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            return chatService.getLatestMessage(userId, friendId)
                    .map(message -> ResponseEntity.ok((Object) Map.of("message", message)))
                    .orElse(ResponseEntity.notFound().build());
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (ChatService.ForbiddenChatAccessException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al obtener último mensaje: " + e.getMessage()));
        }
    }

    @PutMapping("/mark-read/{friendId}")
    @Operation(summary = "Marcar mensajes como leídos")
    public ResponseEntity<?> markMessagesAsRead(
            @PathVariable String friendId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader,
            @RequestBody(required = false) MarkAsReadDto dto) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);

            if (dto == null) {
                dto = new MarkAsReadDto();
                dto.setConversationWithUserId(friendId);
            } else if (dto.getConversationWithUserId() == null
                    && (dto.getMessageIds() == null || dto.getMessageIds().isEmpty())) {
                dto.setConversationWithUserId(friendId);
            }

            chatService.markMessagesAsRead(userId, dto);
            return ResponseEntity.ok(Map.of(
                    "message", "Mensajes marcados como leídos",
                    "success", "true"
            ));
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Obtener conteo total de mensajes no leídos")
    public ResponseEntity<?> getUnreadCount(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            long totalUnread = chatService.getUnreadCount(userId);
            long conversationsWithUnread = chatService.getConversationsWithUnreadCount(userId);

            Map<String, Object> response = new HashMap<>();
            response.put("count", totalUnread);
            response.put("totalUnread", totalUnread);
            response.put("conversationsWithUnread", conversationsWithUnread);

            return ResponseEntity.ok(response);
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al obtener conteo: " + e.getMessage()));
        }
    }

    @GetMapping("/{friendId}/unread-count")
    @Operation(summary = "Obtener conteo de mensajes no leídos de un amigo")
    public ResponseEntity<?> getUnreadCountByFriend(
            @PathVariable String friendId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            long count = chatService.getUnreadCountByFriend(userId, friendId);
            return ResponseEntity.ok(Map.of(
                    "count", count,
                    "totalUnread", count,
                    "friendId", friendId
            ));
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al obtener conteo: " + e.getMessage()));
        }
    }

    @DeleteMapping("/conversations/{friendId}")
    @Operation(summary = "Eliminar conversación para el usuario actual (soft delete unilateral)")
    public ResponseEntity<?> deleteConversation(
            @PathVariable String friendId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            chatService.deleteConversation(userId, friendId);
            return ResponseEntity.ok(Map.of(
                    "message", "Conversación eliminada exitosamente",
                    "success", "true"
            ));
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al eliminar conversación: " + e.getMessage()));
        }
    }
}
