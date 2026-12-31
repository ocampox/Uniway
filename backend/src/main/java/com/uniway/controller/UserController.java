package com.uniway.controller;

import com.uniway.config.AuthHeaderResolver;
import com.uniway.dto.UserDto;
import com.uniway.dto.UserSearchDto;
import com.uniway.entity.User;
import com.uniway.entity.UserOnlineStatus;
import com.uniway.repository.UserOnlineStatusRepository;
import com.uniway.service.FriendService;
import com.uniway.service.OnlineStatusService;
import com.uniway.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/users")
@Tag(name = "Usuarios", description = "Endpoints para gestión de usuarios")
@CrossOrigin(origins = "*")
public class UserController {

    @Autowired
    private UserService userService;

    @Autowired
    private FriendService friendService;

    @Autowired
    private AuthHeaderResolver authHeaderResolver;

    @Autowired(required = false)
    private UserOnlineStatusRepository userOnlineStatusRepository;

    @Autowired(required = false)
    private OnlineStatusService onlineStatusService;

    @GetMapping("/{id}")
    @Operation(summary = "Obtener usuario por ID")
    public ResponseEntity<UserDto> getUserById(@PathVariable String id) {
        return userService.findById(id)
                .map(user -> ResponseEntity.ok(userService.convertToDto(user)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/profile")
    @Operation(summary = "Obtener perfil del usuario actual")
    public ResponseEntity<UserDto> getCurrentUserProfile(
            @RequestHeader(value = "Authorization", required = false) String token,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            Optional<User> userOpt = resolveAuthenticatedOrFallbackUser(token, userIdHeader);
            return userOpt.map(user -> ResponseEntity.ok(userService.convertToDto(user)))
                    .orElse(ResponseEntity.notFound().build());
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PutMapping("/profile")
    @Operation(summary = "Actualizar perfil del usuario")
    public ResponseEntity<?> updateUserProfile(
            @RequestHeader(value = "Authorization", required = false) String token,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader,
            @RequestBody UpdateProfileRequest request) {
        try {
            Optional<User> userOpt = resolveAuthenticatedOrFallbackUser(token, userIdHeader);
            if (userOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }

            User user = userOpt.get();
            if (request.getFullName() != null) {
                user.setFullName(request.getFullName());
            }
            if (request.getPhone() != null) {
                user.setPhone(request.getPhone());
            }
            if (request.getAddress() != null) {
                user.setAddress(request.getAddress());
            }
            if (request.getProgram() != null) {
                user.setProgram(request.getProgram());
            }

            User updatedUser = userService.updateUser(user);
            UserDto userDto = userService.convertToDto(updatedUser);

            Map<String, Object> response = new HashMap<>();
            response.put("user", userDto);
            response.put("message", "Perfil actualizado exitosamente");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    private Optional<User> resolveAuthenticatedOrFallbackUser(String token, String userIdHeader) {
        try {
            String resolvedUserId = authHeaderResolver.resolveUserId(token, userIdHeader);
            Optional<User> found = userService.findById(resolvedUserId);
            if (found.isPresent()) {
                return found;
            }
        } catch (Exception ignored) {
            // Fallback en modo desarrollo si no se envió un JWT real
        }
        List<User> users = userService.findAllUsers();
        return users.isEmpty() ? Optional.empty() : Optional.of(users.get(0));
    }

    @GetMapping
    @Operation(summary = "Obtener todos los usuarios (solo admin)")
    public ResponseEntity<List<UserDto>> getAllUsers() {
        List<UserDto> userDtos = userService.findAllUsers().stream()
                .map(userService::convertToDto)
                .collect(Collectors.toList());
        return ResponseEntity.ok(userDtos);
    }

    // ==================== BÚSQUEDA DE USUARIOS ====================

    @GetMapping("/search")
    @Operation(summary = "Buscar usuarios por nombre o email con filtros")
    public ResponseEntity<?> searchUsers(
            @RequestParam(name = "query", required = false) String queryParam,
            @RequestParam(name = "q", required = false) String qParam,
            @RequestParam(required = false) String program,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String currentUserId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            String query = queryParam != null ? queryParam : qParam;

            if (query == null || query.trim().length() < 3) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "La búsqueda debe tener al menos 3 caracteres"));
            }

            List<User> users = userService.searchUsers(query, program, currentUserId);

            List<UserSearchDto> searchResults = users.stream()
                    .map(user -> new UserSearchDto(
                            user.getId(),
                            user.getFullName(),
                            user.getEmail(),
                            user.getProgram(),
                            user.getProfileImageUrl(),
                            getFriendshipStatus(currentUserId, user.getId()),
                            isUserVisibleOnline(user.getId())
                    ))
                    .collect(Collectors.toList());

            Map<String, Object> response = new HashMap<>();
            response.put("users", searchResults);
            response.put("count", searchResults.size());
            response.put("totalCount", searchResults.size());
            response.put("query", query.trim());

            return ResponseEntity.ok(response);
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al buscar usuarios: " + e.getMessage()));
        }
    }

    @GetMapping("/{userId}/profile")
    @Operation(summary = "Obtener perfil de usuario con estado de amistad")
    public ResponseEntity<?> getUserProfile(
            @PathVariable String userId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "User-Id", required = false) String userIdHeader) {
        try {
            String currentUserId = authHeaderResolver.resolveUserId(authHeader, userIdHeader);
            Optional<User> userOpt = userService.findById(userId);
            if (userOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }

            User user = userOpt.get();
            UserDto userDto = userService.convertToDto(user);
            String friendshipStatus = getFriendshipStatus(currentUserId, userId);

            boolean isOnline = isUserVisibleOnline(userId);
            LocalDateTime lastSeen = getVisibleLastSeen(userId);
            int mutualFriendsCount = countMutualFriends(currentUserId, userId);

            // Incluir campos planos (para UserProfileResponseDto de Android) y objeto "user" anidado
            Map<String, Object> response = new HashMap<>();
            response.put("id", user.getId());
            response.put("fullName", user.getFullName());
            response.put("email", user.getEmail());
            response.put("profileImageUrl", user.getProfileImageUrl());
            response.put("program", user.getProgram());
            response.put("studentId", user.getStudentId());
            response.put("phone", user.getPhone());
            response.put("friendshipStatus", friendshipStatus);
            response.put("isOnline", isOnline);
            response.put("lastSeen", lastSeen);
            response.put("mutualFriendsCount", mutualFriendsCount);
            response.put("user", userDto);

            return ResponseEntity.ok(response);
        } catch (AuthHeaderResolver.UnauthorizedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al obtener perfil: " + e.getMessage()));
        }
    }

    private boolean isUserVisibleOnline(String userId) {
        if (userOnlineStatusRepository != null) {
            Optional<UserOnlineStatus> statusOpt = userOnlineStatusRepository.findByUserId(userId);
            if (statusOpt.isPresent() && Boolean.TRUE.equals(statusOpt.get().getHideOnlineStatus())) {
                return false;
            }
            if (statusOpt.isPresent() && Boolean.TRUE.equals(statusOpt.get().getIsOnline())) {
                return true;
            }
        }
        return onlineStatusService != null && onlineStatusService.isUserOnline(userId);
    }

    private LocalDateTime getVisibleLastSeen(String userId) {
        if (userOnlineStatusRepository != null) {
            Optional<UserOnlineStatus> statusOpt = userOnlineStatusRepository.findByUserId(userId);
            if (statusOpt.isPresent() && Boolean.TRUE.equals(statusOpt.get().getHideOnlineStatus())) {
                return null;
            }
            if (statusOpt.isPresent()) {
                return statusOpt.get().getLastSeen();
            }
        }
        return onlineStatusService != null ? onlineStatusService.getLastSeen(userId) : null;
    }

    private int countMutualFriends(String currentUserId, String targetUserId) {
        if (currentUserId.equals(targetUserId)) return 0;
        Set<String> myFriends = new HashSet<>(friendService.getFriends(currentUserId));
        myFriends.retainAll(friendService.getFriends(targetUserId));
        return myFriends.size();
    }

    private String getFriendshipStatus(String currentUserId, String targetUserId) {
        try {
            if (currentUserId.equals(targetUserId)) {
                return "SELF";
            }
            return friendService.getFriendshipStatus(currentUserId, targetUserId).getStatus();
        } catch (Exception e) {
            return "NONE";
        }
    }

    public static class UpdateProfileRequest {
        private String fullName;
        private String phone;
        private String address;
        private String program;

        public String getFullName() { return fullName; }
        public void setFullName(String fullName) { this.fullName = fullName; }

        public String getPhone() { return phone; }
        public void setPhone(String phone) { this.phone = phone; }

        public String getAddress() { return address; }
        public void setAddress(String address) { this.address = address; }

        public String getProgram() { return program; }
        public void setProgram(String program) { this.program = program; }
    }
}
