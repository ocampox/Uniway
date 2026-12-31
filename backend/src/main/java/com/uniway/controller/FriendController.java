package com.uniway.controller;

import com.uniway.dto.*;
import com.uniway.service.FriendService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * FriendController - Controlador REST para gestión de amistades
 * 
 * Este controlador expone endpoints HTTP para todas las operaciones relacionadas
 * con solicitudes de amistad y gestión de amigos.
 * 
 * Endpoints disponibles:
 * - POST /friends/request - Enviar solicitud de amistad
 * - GET /friends/requests - Obtener solicitudes pendientes
 * - POST /friends/accept/{requestId} - Aceptar solicitud
 * - POST /friends/reject/{requestId} - Rechazar solicitud
 * - GET /friends - Obtener lista de amigos
 * - DELETE /friends/{friendId} - Eliminar amistad
 * - GET /friends/status/{userId} - Obtener estado de amistad
 * 
 * Requirements: 1.1-1.6, 2.1-2.6, 3.1-3.7
 */
@RestController
@RequestMapping("/friends")
@Tag(name = "Friends", description = "Endpoints para gestión de amistades y solicitudes")
@CrossOrigin(origins = "*")
public class FriendController {
    
    @Autowired
    private FriendService friendService;
    
    // ==================== ENVÍO DE SOLICITUDES ====================
    
    /**
     * POST /friends/request - Enviar solicitud de amistad
     * 
     * @param senderId ID del usuario que envía (desde header o token JWT)
     * @param dto DTO con el ID del receptor
     * @return ResponseEntity con la solicitud creada o error
     * 
     * Requirements: 1.1, 1.3
     */
    @PostMapping("/request")
    @Operation(summary = "Enviar solicitud de amistad")
    public ResponseEntity<?> sendFriendRequest(
            @RequestHeader("User-Id") String senderId,
            @RequestBody SendFriendRequestDto dto) {
        try {
            System.out.println("=== DEBUG: POST /friends/request ===");
            System.out.println("Sender ID: " + senderId);
            System.out.println("Receiver ID: " + dto.getReceiverId());
            
            FriendRequestResponseDto response = friendService.sendFriendRequest(senderId, dto);
            
            Map<String, Object> result = new HashMap<>();
            result.put("request", response);
            result.put("message", "Solicitud de amistad enviada exitosamente");
            
            return ResponseEntity.status(HttpStatus.CREATED).body(result);
            
        } catch (RuntimeException e) {
            System.err.println("=== ERROR: Enviando solicitud de amistad ===");
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    // ==================== CONSULTA DE SOLICITUDES ====================
    
    /**
     * GET /friends/requests - Obtener solicitudes pendientes recibidas
     * 
     * @param userId ID del usuario (desde header o token JWT)
     * @return ResponseEntity con lista de solicitudes pendientes
     * 
     * Requirements: 2.1, 2.2
     */
    @GetMapping("/requests")
    @Operation(summary = "Obtener solicitudes de amistad pendientes")
    public ResponseEntity<?> getPendingRequests(@RequestHeader("User-Id") String userId) {
        try {
            System.out.println("=== DEBUG: GET /friends/requests ===");
            System.out.println("User ID: " + userId);
            
            List<FriendRequestResponseDto> requests = friendService.getPendingRequests(userId);
            long count = friendService.countPendingRequests(userId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("requests", requests);
            response.put("count", count);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            System.err.println("=== ERROR: Obteniendo solicitudes pendientes ===");
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error al obtener solicitudes: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
    
    /**
     * GET /friends/requests/count - Obtener número de solicitudes pendientes
     * 
     * @param userId ID del usuario
     * @return ResponseEntity con el conteo
     */
    @GetMapping("/requests/count")
    @Operation(summary = "Obtener conteo de solicitudes pendientes (para badge)")
    public ResponseEntity<?> getPendingRequestsCount(@RequestHeader("User-Id") String userId) {
        try {
            long count = friendService.countPendingRequests(userId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("count", count);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error al obtener conteo: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
    
    // ==================== ACEPTAR/RECHAZAR SOLICITUDES ====================
    
    /**
     * POST /friends/accept/{requestId} - Aceptar solicitud de amistad
     * 
     * @param requestId ID de la solicitud a aceptar
     * @param userId ID del usuario que acepta (debe ser el receptor)
     * @return ResponseEntity con la solicitud aceptada
     * 
     * Requirements: 2.3
     */
    @PostMapping("/accept/{requestId}")
    @Operation(summary = "Aceptar solicitud de amistad")
    public ResponseEntity<?> acceptFriendRequest(
            @PathVariable String requestId,
            @RequestHeader("User-Id") String userId) {
        try {
            System.out.println("=== DEBUG: POST /friends/accept/" + requestId + " ===");
            System.out.println("User ID: " + userId);
            
            FriendRequestResponseDto response = friendService.acceptFriendRequest(requestId, userId);
            
            Map<String, Object> result = new HashMap<>();
            result.put("request", response);
            result.put("message", "Solicitud aceptada. Ahora son amigos");
            
            return ResponseEntity.ok(result);
            
        } catch (RuntimeException e) {
            System.err.println("=== ERROR: Aceptando solicitud ===");
            System.err.println("Error: " + e.getMessage());
            
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    /**
     * POST /friends/reject/{requestId} - Rechazar solicitud de amistad
     * 
     * @param requestId ID de la solicitud a rechazar
     * @param userId ID del usuario que rechaza (debe ser el receptor)
     * @return ResponseEntity con la solicitud rechazada
     * 
     * Requirements: 2.4
     */
    @PostMapping("/reject/{requestId}")
    @Operation(summary = "Rechazar solicitud de amistad")
    public ResponseEntity<?> rejectFriendRequest(
            @PathVariable String requestId,
            @RequestHeader("User-Id") String userId) {
        try {
            System.out.println("=== DEBUG: POST /friends/reject/" + requestId + " ===");
            System.out.println("User ID: " + userId);
            
            FriendRequestResponseDto response = friendService.rejectFriendRequest(requestId, userId);
            
            Map<String, Object> result = new HashMap<>();
            result.put("request", response);
            result.put("message", "Solicitud rechazada");
            
            return ResponseEntity.ok(result);
            
        } catch (RuntimeException e) {
            System.err.println("=== ERROR: Rechazando solicitud ===");
            System.err.println("Error: " + e.getMessage());
            
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    // ==================== CONSULTA DE AMIGOS ====================
    
    /**
     * GET /friends - Obtener lista de amigos del usuario
     * 
     * @param userId ID del usuario
     * @param detailed Si es true, retorna información completa de cada amigo
     * @return ResponseEntity con lista de amigos
     * 
     * Requirements: 3.1, 3.5
     */
    @GetMapping
    @Operation(summary = "Obtener lista de amigos")
    public ResponseEntity<?> getFriends(
            @RequestHeader("User-Id") String userId,
            @RequestParam(required = false, defaultValue = "false") boolean detailed) {
        try {
            System.out.println("=== DEBUG: GET /friends ===");
            System.out.println("User ID: " + userId + ", Detailed: " + detailed);
            
            if (detailed) {
                // Retornar con información completa de usuarios
                List<UserDto> friends = friendService.getFriendsWithDetails(userId);
                long count = friendService.countFriends(userId);
                
                Map<String, Object> response = new HashMap<>();
                response.put("friends", friends);
                response.put("count", count);
                
                return ResponseEntity.ok(response);
            } else {
                // Retornar solo IDs
                List<String> friendIds = friendService.getFriends(userId);
                long count = friendService.countFriends(userId);
                
                Map<String, Object> response = new HashMap<>();
                response.put("friendIds", friendIds);
                response.put("count", count);
                
                return ResponseEntity.ok(response);
            }
            
        } catch (Exception e) {
            System.err.println("=== ERROR: Obteniendo amigos ===");
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error al obtener amigos: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
    
    /**
     * GET /friends/count - Obtener número de amigos
     * 
     * @param userId ID del usuario
     * @return ResponseEntity con el conteo
     */
    @GetMapping("/count")
    @Operation(summary = "Obtener número de amigos")
    public ResponseEntity<?> getFriendsCount(@RequestHeader("User-Id") String userId) {
        try {
            long count = friendService.countFriends(userId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("count", count);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error al obtener conteo: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
    
    // ==================== ELIMINACIÓN DE AMISTADES ====================
    
    /**
     * DELETE /friends/{friendId} - Eliminar amistad
     * 
     * @param friendId ID del amigo a eliminar
     * @param userId ID del usuario que solicita eliminar
     * @return ResponseEntity con mensaje de confirmación
     * 
     * Requirements: 3.4
     */
    @DeleteMapping("/{friendId}")
    @Operation(summary = "Eliminar amistad")
    public ResponseEntity<?> removeFriend(
            @PathVariable String friendId,
            @RequestHeader("User-Id") String userId) {
        try {
            System.out.println("=== DEBUG: DELETE /friends/" + friendId + " ===");
            System.out.println("User ID: " + userId);
            
            friendService.removeFriend(userId, friendId);
            
            Map<String, String> response = new HashMap<>();
            response.put("message", "Amistad eliminada exitosamente");
            
            return ResponseEntity.ok(response);
            
        } catch (RuntimeException e) {
            System.err.println("=== ERROR: Eliminando amistad ===");
            System.err.println("Error: " + e.getMessage());
            
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    // ==================== VALIDACIONES Y ESTADO ====================
    
    /**
     * GET /friends/status/{userId} - Obtener estado de amistad con un usuario
     * 
     * @param targetUserId ID del usuario objetivo
     * @param currentUserId ID del usuario actual
     * @return ResponseEntity con el estado de la relación
     * 
     * Requirements: 1.4, 1.5
     */
    @GetMapping("/status/{userId}")
    @Operation(summary = "Obtener estado de amistad con un usuario")
    public ResponseEntity<?> getFriendshipStatus(
            @PathVariable("userId") String targetUserId,
            @RequestHeader("User-Id") String currentUserId) {
        try {
            System.out.println("=== DEBUG: GET /friends/status/" + targetUserId + " ===");
            System.out.println("Current User ID: " + currentUserId);
            
            FriendshipStatusDto status = friendService.getFriendshipStatus(currentUserId, targetUserId);
            
            return ResponseEntity.ok(status);
            
        } catch (Exception e) {
            System.err.println("=== ERROR: Obteniendo estado de amistad ===");
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error al obtener estado: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
    
    /**
     * GET /friends/check/{userId} - Verificar si son amigos (booleano simple)
     * 
     * @param targetUserId ID del usuario objetivo
     * @param currentUserId ID del usuario actual
     * @return ResponseEntity con booleano
     */
    @GetMapping("/check/{userId}")
    @Operation(summary = "Verificar si dos usuarios son amigos")
    public ResponseEntity<?> areFriends(
            @PathVariable("userId") String targetUserId,
            @RequestHeader("User-Id") String currentUserId) {
        try {
            boolean areFriends = friendService.areFriends(currentUserId, targetUserId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("areFriends", areFriends);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error al verificar amistad: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
}
