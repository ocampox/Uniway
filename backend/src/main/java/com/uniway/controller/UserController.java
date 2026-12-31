package com.uniway.controller;

import com.uniway.dto.UserDto;
import com.uniway.entity.User;
import com.uniway.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/users")
@Tag(name = "Usuarios", description = "Endpoints para gestión de usuarios")
@CrossOrigin(origins = "*")
public class UserController {
    
    @Autowired
    private UserService userService;
    
    @Autowired
    private com.uniway.service.FriendService friendService;
    
    @GetMapping("/{id}")
    @Operation(summary = "Obtener usuario por ID")
    public ResponseEntity<UserDto> getUserById(@PathVariable String id) {
        Optional<User> userOpt = userService.findById(id);
        if (userOpt.isPresent()) {
            UserDto userDto = userService.convertToDto(userOpt.get());
            return ResponseEntity.ok(userDto);
        }
        return ResponseEntity.notFound().build();
    }
    
    @GetMapping("/profile")
    @Operation(summary = "Obtener perfil del usuario actual")
    public ResponseEntity<UserDto> getCurrentUserProfile(@RequestHeader("Authorization") String token) {
        try {
            // Obtener el primer usuario disponible (modo desarrollo)
            List<User> users = userService.findAllUsers();
            if (!users.isEmpty()) {
                User user = users.get(0); // Usar el primer usuario
                UserDto userDto = userService.convertToDto(user);
                return ResponseEntity.ok(userDto);
            }
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            System.err.println("Error obteniendo perfil: " + e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }
    
    @PutMapping("/profile")
    @Operation(summary = "Actualizar perfil del usuario")
    public ResponseEntity<?> updateUserProfile(
            @RequestHeader("Authorization") String token,
            @RequestBody UpdateProfileRequest request) {
        try {
            System.out.println("=== DEBUG: Actualizando perfil ===");
            System.out.println("FullName: " + request.getFullName());
            System.out.println("Phone: " + request.getPhone());
            System.out.println("Address: " + request.getAddress());
            System.out.println("Program: " + request.getProgram());
            
            // Obtener el primer usuario disponible (modo desarrollo)
            List<User> users = userService.findAllUsers();
            if (users.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            
            User user = users.get(0); // Usar el primer usuario
            System.out.println("Usuario encontrado: " + user.getFullName() + " (" + user.getId() + ")");
            
            // Actualizar campos si se proporcionan
            if (request.getFullName() != null) {
                user.setFullName(request.getFullName());
                System.out.println("Actualizando nombre: " + request.getFullName());
            }
            if (request.getPhone() != null) {
                user.setPhone(request.getPhone());
                System.out.println("Actualizando teléfono: " + request.getPhone());
            }
            if (request.getAddress() != null) {
                user.setAddress(request.getAddress());
                System.out.println("Actualizando dirección: " + request.getAddress());
            }
            if (request.getProgram() != null) {
                user.setProgram(request.getProgram());
                System.out.println("Actualizando programa: " + request.getProgram());
            }
            
            User updatedUser = userService.updateUser(user);
            UserDto userDto = userService.convertToDto(updatedUser);
            
            Map<String, Object> response = new HashMap<>();
            response.put("user", userDto);
            response.put("message", "Perfil actualizado exitosamente");
            
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    @GetMapping
    @Operation(summary = "Obtener todos los usuarios (solo admin)")
    public ResponseEntity<List<UserDto>> getAllUsers() {
        List<User> users = userService.findAllUsers();
        List<UserDto> userDtos = users.stream()
            .map(userService::convertToDto)
            .collect(Collectors.toList());
        return ResponseEntity.ok(userDtos);
    }
    
    // ==================== BÚSQUEDA DE USUARIOS ====================
    
    /**
     * GET /users/search - Buscar usuarios por nombre o email
     * 
     * Búsqueda con debouncing en el frontend (mínimo 3 caracteres).
     * Incluye el estado de amistad en cada resultado.
     * 
     * @param query Texto de búsqueda (mínimo 3 caracteres)
     * @param program Filtro opcional por programa académico
     * @param currentUserId ID del usuario actual (para excluirlo y obtener estado de amistad)
     * @return ResponseEntity con lista de usuarios y su estado de amistad
     * 
     * Requirements: 4.2, 4.4, 4.5, 4.8
     */
    @GetMapping("/search")
    @Operation(summary = "Buscar usuarios por nombre o email con filtros")
    public ResponseEntity<?> searchUsers(
            @RequestParam String query,
            @RequestParam(required = false) String program,
            @RequestHeader("User-Id") String currentUserId) {
        try {
            System.out.println("=== DEBUG: GET /users/search ===");
            System.out.println("Query: " + query + ", Program: " + program);
            System.out.println("Current User ID: " + currentUserId);
            
            // Validar longitud mínima (Requirement 4.2)
            if (query.length() < 3) {
                Map<String, String> error = new HashMap<>();
                error.put("error", "La búsqueda debe tener al menos 3 caracteres");
                return ResponseEntity.badRequest().body(error);
            }
            
            // Buscar usuarios
            List<User> users = userService.searchUsers(query, program, currentUserId);
            
            // Convertir a DTOs con estado de amistad
            List<com.uniway.dto.UserSearchDto> searchResults = users.stream()
                .map(user -> {
                    // Obtener estado de amistad (Requirement 4.4)
                    String friendshipStatus = getFriendshipStatus(currentUserId, user.getId());
                    
                    return new com.uniway.dto.UserSearchDto(
                        user.getId(),
                        user.getFullName(),
                        user.getEmail(),
                        user.getProgram(),
                        user.getProfileImageUrl(),
                        friendshipStatus
                    );
                })
                .collect(Collectors.toList());
            
            Map<String, Object> response = new HashMap<>();
            response.put("users", searchResults);
            response.put("count", searchResults.size());
            
            System.out.println("Resultados de búsqueda: " + searchResults.size());
            
            return ResponseEntity.ok(response);
            
        } catch (RuntimeException e) {
            System.err.println("=== ERROR: Buscando usuarios ===");
            System.err.println("Error: " + e.getMessage());
            
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        } catch (Exception e) {
            System.err.println("=== ERROR: Buscando usuarios ===");
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error al buscar usuarios: " + e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }
    
    /**
     * GET /users/{userId}/profile - Obtener perfil de usuario con estado de amistad
     * 
     * @param userId ID del usuario cuyo perfil se consulta
     * @param currentUserId ID del usuario actual
     * @return ResponseEntity con perfil del usuario y estado de amistad
     * 
     * Requirements: 4.4
     */
    @GetMapping("/{userId}/profile")
    @Operation(summary = "Obtener perfil de usuario con estado de amistad")
    public ResponseEntity<?> getUserProfile(
            @PathVariable String userId,
            @RequestHeader("User-Id") String currentUserId) {
        try {
            System.out.println("=== DEBUG: GET /users/" + userId + "/profile ===");
            System.out.println("Current User ID: " + currentUserId);
            
            Optional<User> userOpt = userService.findById(userId);
            if (!userOpt.isPresent()) {
                return ResponseEntity.notFound().build();
            }
            
            User user = userOpt.get();
            UserDto userDto = userService.convertToDto(user);
            
            // Obtener estado de amistad (Requirement 4.4)
            String friendshipStatus = getFriendshipStatus(currentUserId, userId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("user", userDto);
            response.put("friendshipStatus", friendshipStatus);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            System.err.println("=== ERROR: Obteniendo perfil ===");
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error al obtener perfil: " + e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }
    
    /**
     * Obtiene el estado de amistad entre dos usuarios
     * Helper method para incluir en resultados de búsqueda
     */
    private String getFriendshipStatus(String currentUserId, String targetUserId) {
        try {
            // Si es el mismo usuario
            if (currentUserId.equals(targetUserId)) {
                return "SELF";
            }
            
            // Usar FriendService para obtener el estado real
            com.uniway.dto.FriendshipStatusDto status = 
                friendService.getFriendshipStatus(currentUserId, targetUserId);
            
            return status.getStatus();
        } catch (Exception e) {
            System.err.println("Error obteniendo estado de amistad: " + e.getMessage());
            return "NONE";
        }
    }
    
    // Clases internas para requests
    public static class UpdateProfileRequest {
        private String fullName;
        private String phone;
        private String address;
        private String program;
        
        // Getters y Setters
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