package com.uniway.controller;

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
 * ChatController - Controlador REST para gestión de mensajes de chat
 * 
 * Este controlador expone endpoints HTTP para todas las operaciones relacionadas
 * con el sistema de chat entre amigos.
 * 
 * Endpoints disponibles:
 * - POST /chats/send - Enviar mensaje (usado por WebSocket también)
 * - GET /chats/conversations - Obtener lista de conversaciones
 * - GET /chats/{friendId}/messages - Obtener mensajes de una conversación con paginación
 * - PUT /chats/mark-read/{friendId} - Marcar mensajes como leídos
 * - DELETE /chats/conversations/{friendId} - Eliminar conversación (soft delete)
 * - GET /chats/unread-count - Obtener conteo de mensajes no leídos
 * 
 * Requirements: 6.1-6.10, 7.1-7.8, 10.1-10.4
 */
@RestController
@RequestMapping("/chats")
@Tag(name = "Chat", description = "Endpoints para gestión de mensajes de chat")
@CrossOrigin(origins = "*")
public class ChatController {
    
    @Autowired
    private ChatService chatService;
    
    // ==================== ENVÍO DE MENSAJES ====================
    
    /**
     * POST /chats/send - Enviar un mensaje de chat
     * 
     * Este endpoint también puede ser usado como fallback si WebSocket falla.
     * El envío real de mensajes se hace principalmente por WebSocket.
     * 
     * @param senderId ID del usuario que envía (desde header o token JWT)
     * @param dto DTO con receiverId y content
     * @return ResponseEntity con el mensaje enviado o error
     * 
     * Requirements: 6.1, 6.2
     */
    @PostMapping("/send")
    @Operation(summary = "Enviar mensaje de chat (REST fallback)")
    public ResponseEntity<?> sendMessage(
            @RequestHeader("User-Id") String senderId,
            @RequestBody SendMessageDto dto) {
        try {
            System.out.println("=== DEBUG: POST /chats/send ===");
            System.out.println("Sender ID: " + senderId);
            System.out.println("Receiver ID: " + dto.getReceiverId());
            
            ChatMessageDto message = chatService.sendMessage(senderId, dto);
            
            Map<String, Object> response = new HashMap<>();
            response.put("message", message);
            response.put("success", true);
            
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
            
        } catch (RuntimeException e) {
            System.err.println("=== ERROR: Enviando mensaje ===");
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    // ==================== CONSULTA DE CONVERSACIONES ====================
    
    /**
     * GET /chats/conversations - Obtener lista de conversaciones del usuario
     * 
     * Retorna todas las conversaciones ordenadas por actividad reciente, incluyendo:
     * - Información del amigo
     * - Último mensaje
     * - Número de mensajes no leídos
     * - Estado en línea
     * 
     * @param userId ID del usuario actual
     * @return ResponseEntity con lista de conversaciones
     * 
     * Requirements: 7.1
     */
    @GetMapping("/conversations")
    @Operation(summary = "Obtener lista de conversaciones")
    public ResponseEntity<?> getConversations(@RequestHeader("User-Id") String userId) {
        try {
            System.out.println("=== DEBUG: GET /chats/conversations ===");
            System.out.println("User ID: " + userId);
            
            List<ConversationDto> conversations = chatService.getConversations(userId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("conversations", conversations);
            response.put("count", conversations.size());
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            System.err.println("=== ERROR: Obteniendo conversaciones ===");
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error al obtener conversaciones: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
    
    // ==================== CONSULTA DE MENSAJES ====================
    
    /**
     * GET /chats/{friendId}/messages - Obtener mensajes de una conversación con paginación
     * 
     * Por defecto carga los 50 mensajes más recientes. Se puede usar paginación
     * para cargar mensajes más antiguos al hacer scroll hacia arriba.
     * 
     * @param friendId ID del amigo con quien tiene la conversación
     * @param userId ID del usuario actual
     * @param page Número de página (default 0)
     * @param size Tamaño de página (default 50)
     * @return ResponseEntity con página de mensajes
     * 
     * Requirements: 10.1, 10.2
     */
    @GetMapping("/{friendId}/messages")
    @Operation(summary = "Obtener mensajes de una conversación con paginación")
    public ResponseEntity<?> getMessages(
            @PathVariable String friendId,
            @RequestHeader("User-Id") String userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        try {
            System.out.println("=== DEBUG: GET /chats/" + friendId + "/messages ===");
            System.out.println("User ID: " + userId + ", Page: " + page + ", Size: " + size);
            
            Page<ChatMessageDto> messagesPage = chatService.getMessages(userId, friendId, page, size);
            
            Map<String, Object> response = new HashMap<>();
            response.put("messages", messagesPage.getContent());
            response.put("currentPage", messagesPage.getNumber());
            response.put("totalPages", messagesPage.getTotalPages());
            response.put("totalMessages", messagesPage.getTotalElements());
            response.put("hasMore", messagesPage.hasNext());
            
            return ResponseEntity.ok(response);
            
        } catch (RuntimeException e) {
            System.err.println("=== ERROR: Obteniendo mensajes ===");
            System.err.println("Error: " + e.getMessage());
            
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        } catch (Exception e) {
            System.err.println("=== ERROR: Obteniendo mensajes ===");
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error al obtener mensajes: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
    
    /**
     * GET /chats/{friendId}/latest - Obtener el último mensaje de una conversación
     * 
     * @param friendId ID del amigo
     * @param userId ID del usuario actual
     * @return ResponseEntity con el último mensaje o 404 si no hay mensajes
     */
    @GetMapping("/{friendId}/latest")
    @Operation(summary = "Obtener último mensaje de una conversación")
    public ResponseEntity<?> getLatestMessage(
            @PathVariable String friendId,
            @RequestHeader("User-Id") String userId) {
        try {
            return chatService.getLatestMessage(userId, friendId)
                .map(message -> {
                    Map<String, Object> response = new HashMap<>();
                    response.put("message", message);
                    return ResponseEntity.ok(response);
                })
                .orElse(ResponseEntity.notFound().build());
                
        } catch (Exception e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error al obtener último mensaje: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
    
    // ==================== MARCADO DE MENSAJES COMO LEÍDOS ====================
    
    /**
     * PUT /chats/mark-read/{friendId} - Marcar mensajes como leídos
     * 
     * Marca todos los mensajes de una conversación como leídos.
     * También se puede marcar mensajes específicos enviando IDs en el body.
     * 
     * @param friendId ID del amigo cuya conversación se marca como leída
     * @param userId ID del usuario actual
     * @param dto DTO con messageIds opcionales
     * @return ResponseEntity con confirmación
     * 
     * Requirements: 6.6, 7.4
     */
    @PutMapping("/mark-read/{friendId}")
    @Operation(summary = "Marcar mensajes como leídos")
    public ResponseEntity<?> markMessagesAsRead(
            @PathVariable String friendId,
            @RequestHeader("User-Id") String userId,
            @RequestBody(required = false) MarkAsReadDto dto) {
        try {
            System.out.println("=== DEBUG: PUT /chats/mark-read/" + friendId + " ===");
            System.out.println("User ID: " + userId);
            
            // Si no se proporciona DTO, marcar toda la conversación como leída
            if (dto == null) {
                dto = new MarkAsReadDto();
                dto.setConversationWithUserId(friendId);
            } else if (dto.getConversationWithUserId() == null && 
                      (dto.getMessageIds() == null || dto.getMessageIds().isEmpty())) {
                dto.setConversationWithUserId(friendId);
            }
            
            chatService.markMessagesAsRead(userId, dto);
            
            Map<String, String> response = new HashMap<>();
            response.put("message", "Mensajes marcados como leídos");
            response.put("success", "true");
            
            return ResponseEntity.ok(response);
            
        } catch (RuntimeException e) {
            System.err.println("=== ERROR: Marcando mensajes como leídos ===");
            System.err.println("Error: " + e.getMessage());
            
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    // ==================== CONTEO DE MENSAJES NO LEÍDOS ====================
    
    /**
     * GET /chats/unread-count - Obtener número total de mensajes no leídos
     * 
     * Útil para mostrar badge en el ícono de chat.
     * 
     * @param userId ID del usuario actual
     * @return ResponseEntity con el conteo
     */
    @GetMapping("/unread-count")
    @Operation(summary = "Obtener conteo total de mensajes no leídos")
    public ResponseEntity<?> getUnreadCount(@RequestHeader("User-Id") String userId) {
        try {
            long count = chatService.getUnreadCount(userId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("count", count);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error al obtener conteo: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
    
    /**
     * GET /chats/{friendId}/unread-count - Obtener mensajes no leídos de un amigo específico
     * 
     * @param friendId ID del amigo
     * @param userId ID del usuario actual
     * @return ResponseEntity con el conteo
     */
    @GetMapping("/{friendId}/unread-count")
    @Operation(summary = "Obtener conteo de mensajes no leídos de un amigo")
    public ResponseEntity<?> getUnreadCountByFriend(
            @PathVariable String friendId,
            @RequestHeader("User-Id") String userId) {
        try {
            long count = chatService.getUnreadCountByFriend(userId, friendId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("count", count);
            response.put("friendId", friendId);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error al obtener conteo: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
    
    // ==================== ELIMINACIÓN DE CONVERSACIONES ====================
    
    /**
     * DELETE /chats/conversations/{friendId} - Eliminar conversación (soft delete)
     * 
     * Solo elimina los mensajes desde la perspectiva del usuario actual.
     * El otro usuario aún puede ver la conversación.
     * 
     * @param friendId ID del amigo cuya conversación se elimina
     * @param userId ID del usuario actual
     * @return ResponseEntity con confirmación
     * 
     * Requirements: 7.7, 7.8
     */
    @DeleteMapping("/conversations/{friendId}")
    @Operation(summary = "Eliminar conversación (soft delete)")
    public ResponseEntity<?> deleteConversation(
            @PathVariable String friendId,
            @RequestHeader("User-Id") String userId) {
        try {
            System.out.println("=== DEBUG: DELETE /chats/conversations/" + friendId + " ===");
            System.out.println("User ID: " + userId);
            
            chatService.deleteConversation(userId, friendId);
            
            Map<String, String> response = new HashMap<>();
            response.put("message", "Conversación eliminada exitosamente");
            response.put("success", "true");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            System.err.println("=== ERROR: Eliminando conversación ===");
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error al eliminar conversación: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
}
