package com.uniway.controller;

import com.uniway.config.AuthHeaderResolver;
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
 * Soporta autenticación vía Authorization: Bearer <jwt> y header User-Id.
 */
@RestController
@RequestMapping("/friends")
@Tag(name = "Friends", description = "Endpoints para gestión de amistades y solicitudes")
@CrossOrigin(origins = "*")
public class FriendController {

    @Autowired
    private FriendService friendService;

    @Autowired
    private AuthHeaderResolver authHeaderResolver;

    @PostMapping("/request")
    @Operation(summary = "Enviar solicitud de amistad")
    public ResponseEntity<?> sendFriendRequest(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader,
            @RequestBody SendFriendRequestDto dto) {
        try {
            String senderId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            FriendRequestResponseDto response = friendService.sendFriendRequest(senderId, dto);

            // Incluir tanto campos en raíz (para FriendRequestResponseDto directo) como objeto "request"
            Map<String, Object> result = new HashMap<>();
            result.put("id", response.getId());
            result.put("senderId", response.getSenderId());
            result.put("senderName", response.getSenderName());
            result.put("senderEmail", response.getSenderEmail());
            result.put("senderProfileUrl", response.getSenderProfileUrl());
            result.put("senderProfileImageUrl", response.getSenderProfileImageUrl());
            result.put("senderProgram", response.getSenderProgram());
            result.put("receiverId", response.getReceiverId());
            result.put("status", response.getStatus());
            result.put("createdAt", response.getCreatedAt());
            result.put("updatedAt", response.getUpdatedAt());
            result.put("request", response);
            result.put("message", "Solicitud de amistad enviada exitosamente");

            return ResponseEntity.status(HttpStatus.CREATED).body(result);
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/requests")
    @Operation(summary = "Obtener solicitudes de amistad pendientes")
    public ResponseEntity<?> getPendingRequests(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            List<FriendRequestResponseDto> requests = friendService.getPendingRequests(userId);
            long count = requests.size();

            Map<String, Object> response = new HashMap<>();
            response.put("requests", requests);
            response.put("count", count);
            response.put("totalCount", count);

            return ResponseEntity.ok(response);
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al obtener solicitudes: " + e.getMessage()));
        }
    }

    @GetMapping("/requests/sent")
    @Operation(summary = "Obtener solicitudes de amistad enviadas")
    public ResponseEntity<?> getSentRequests(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            List<FriendRequestResponseDto> requests = friendService.getSentRequests(userId);
            long count = requests.size();

            Map<String, Object> response = new HashMap<>();
            response.put("requests", requests);
            response.put("count", count);
            response.put("totalCount", count);

            return ResponseEntity.ok(response);
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al obtener solicitudes enviadas: " + e.getMessage()));
        }
    }

    @GetMapping("/requests/count")
    @Operation(summary = "Obtener conteo de solicitudes pendientes (para badge)")
    public ResponseEntity<?> getPendingRequestsCount(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            long count = friendService.countPendingRequests(userId);
            return ResponseEntity.ok(Map.of("count", count, "totalCount", count));
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al obtener conteo: " + e.getMessage()));
        }
    }

    @PostMapping("/accept/{requestId}")
    @Operation(summary = "Aceptar solicitud de amistad")
    public ResponseEntity<?> acceptFriendRequest(
            @PathVariable String requestId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            FriendRequestResponseDto response = friendService.acceptFriendRequest(requestId, userId);
            FriendDto friendDto = friendService.getFriendDto(userId, response.getSenderId());

            // Incluir campos de FriendDto en raíz (para FriendResponseDto) y "request"/"friend" anidados
            Map<String, Object> result = new HashMap<>();
            result.put("id", friendDto.getId());
            result.put("fullName", friendDto.getFullName());
            result.put("email", friendDto.getEmail());
            result.put("profileImageUrl", friendDto.getProfileImageUrl());
            result.put("program", friendDto.getProgram());
            result.put("friendsSince", friendDto.getFriendsSince());
            result.put("isOnline", friendDto.getIsOnline());
            result.put("lastSeen", friendDto.getLastSeen());
            result.put("unreadCount", friendDto.getUnreadCount());
            result.put("friend", friendDto);
            result.put("request", response);
            result.put("message", "Solicitud aceptada. Ahora son amigos");

            return ResponseEntity.ok(result);
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/reject/{requestId}")
    @Operation(summary = "Rechazar solicitud de amistad")
    public ResponseEntity<?> rejectFriendRequest(
            @PathVariable String requestId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            friendService.rejectFriendRequest(requestId, userId);
            return ResponseEntity.ok(Map.of("message", "Solicitud rechazada"));
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/ignore/{requestId}")
    @Operation(summary = "Ignorar solicitud de amistad manteniéndola PENDING (Req 2.5)")
    public ResponseEntity<?> ignoreFriendRequest(
            @PathVariable String requestId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            friendService.ignoreFriendRequest(requestId, userId);
            return ResponseEntity.ok(Map.of("message", "Solicitud ocultada"));
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/request/{requestId}")
    @Operation(summary = "Cancelar solicitud de amistad enviada")
    public ResponseEntity<?> cancelFriendRequest(
            @PathVariable String requestId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            friendService.cancelFriendRequest(requestId, userId);
            return ResponseEntity.ok(Map.of("message", "Solicitud cancelada exitosamente"));
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping
    @Operation(summary = "Obtener lista de amigos")
    public ResponseEntity<?> getFriends(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader,
            @RequestParam(required = false, defaultValue = "true") boolean detailed) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            List<FriendDto> friends = friendService.getFriendDtos(userId);
            List<String> friendIds = friendService.getFriends(userId);
            long count = friends.size();

            Map<String, Object> response = new HashMap<>();
            if (detailed) {
                response.put("friends", friends);
            }
            response.put("friendIds", friendIds);
            response.put("count", count);
            response.put("totalCount", count);

            return ResponseEntity.ok(response);
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al obtener amigos: " + e.getMessage()));
        }
    }

    @GetMapping("/count")
    @Operation(summary = "Obtener número de amigos")
    public ResponseEntity<?> getFriendsCount(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            long count = friendService.countFriends(userId);
            return ResponseEntity.ok(Map.of("count", count, "totalCount", count));
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al obtener conteo: " + e.getMessage()));
        }
    }

    @DeleteMapping("/{friendId}")
    @Operation(summary = "Eliminar amistad")
    public ResponseEntity<?> removeFriend(
            @PathVariable String friendId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String userId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            friendService.removeFriend(userId, friendId);
            return ResponseEntity.ok(Map.of("message", "Amistad eliminada exitosamente"));
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/status/{userId}")
    @Operation(summary = "Obtener estado de amistad con un usuario")
    public ResponseEntity<?> getFriendshipStatus(
            @PathVariable("userId") String targetUserId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String currentUserId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            FriendshipStatusDto status = friendService.getFriendshipStatus(currentUserId, targetUserId);
            return ResponseEntity.ok(status);
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al obtener estado: " + e.getMessage()));
        }
    }

    @GetMapping("/check/{userId}")
    @Operation(summary = "Verificar si dos usuarios son amigos")
    public ResponseEntity<?> areFriends(
            @PathVariable("userId") String targetUserId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String currentUserId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            boolean areFriends = friendService.areFriends(currentUserId, targetUserId);
            return ResponseEntity.ok(Map.of("areFriends", areFriends));
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al verificar amistad: " + e.getMessage()));
        }
    }
}
