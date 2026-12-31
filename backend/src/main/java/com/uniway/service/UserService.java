package com.uniway.service;

import com.uniway.entity.User;
import com.uniway.entity.UserRole;
import com.uniway.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class UserService {
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private PasswordEncoder passwordEncoder;
    
    public User createUser(User user) {
        // Generar ID único si no existe
        if (user.getId() == null || user.getId().isEmpty()) {
            user.setId(UUID.randomUUID().toString());
        }
        
        // Encriptar contraseña
        if (user.getPasswordHash() != null && !user.getPasswordHash().isEmpty()) {
            user.setPasswordHash(passwordEncoder.encode(user.getPasswordHash()));
        }
        
        // Establecer valores por defecto
        if (user.getRole() == null) {
            user.setRole(UserRole.STUDENT);
        }
        
        if (user.getIsActive() == null) {
            user.setIsActive(true);
        }
        
        return userRepository.save(user);
    }
    
    public Optional<User> findById(String id) {
        return userRepository.findById(id);
    }
    
    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }
    
    public Optional<User> findByStudentId(String studentId) {
        return userRepository.findByStudentId(studentId);
    }
    
    public Optional<User> findActiveUserByEmail(String email) {
        return userRepository.findActiveUserByEmail(email);
    }
    
    public List<User> findActiveUsersByRole(UserRole role) {
        return userRepository.findActiveUsersByRole(role);
    }
    
    public User updateUser(User user) {
        return userRepository.save(user);
    }
    
    public void deleteUser(String id) {
        userRepository.deleteById(id);
    }
    
    public boolean existsByEmail(String email) {
        return userRepository.existsByEmail(email);
    }
    
    public boolean existsByStudentId(String studentId) {
        return userRepository.existsByStudentId(studentId);
    }
    
    public List<User> findAllUsers() {
        return userRepository.findAll();
    }
    
    public User deactivateUser(String id) {
        Optional<User> userOpt = userRepository.findById(id);
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            user.setIsActive(false);
            return userRepository.save(user);
        }
        throw new RuntimeException("Usuario no encontrado con ID: " + id);
    }
    
    public User activateUser(String id) {
        Optional<User> userOpt = userRepository.findById(id);
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            user.setIsActive(true);
            return userRepository.save(user);
        }
        throw new RuntimeException("Usuario no encontrado con ID: " + id);
    }
    
    // ==================== BÚSQUEDA DE USUARIOS ====================
    
    /**
     * Busca usuarios por nombre o email con filtros opcionales
     * 
     * @param query Texto de búsqueda (nombre o email)
     * @param program Filtro opcional por programa académico
     * @param currentUserId ID del usuario actual (para excluirlo de resultados)
     * @return Lista de usuarios que coinciden con la búsqueda
     * 
     * Requirements: 4.2, 4.3, 4.4, 4.5
     */
    public List<User> searchUsers(String query, String program, String currentUserId) {
        System.out.println("=== DEBUG: searchUsers ===");
        System.out.println("Query: " + query + ", Program: " + program);
        
        // Validar que el query tenga al menos 3 caracteres (Requirement 4.2)
        if (query == null || query.trim().length() < 3) {
            throw new RuntimeException("La búsqueda debe tener al menos 3 caracteres");
        }
        
        List<User> results;
        
        if (program != null && !program.trim().isEmpty()) {
            // Buscar con filtro de programa
            results = userRepository.searchUsersByNameOrEmailAndProgram(
                query.trim().toLowerCase(), 
                program.trim()
            );
        } else {
            // Buscar solo por nombre o email
            results = userRepository.searchUsersByNameOrEmail(
                query.trim().toLowerCase()
            );
        }
        
        // Excluir al usuario actual de los resultados (Requirement 4.7)
        if (currentUserId != null) {
            results.removeIf(user -> user.getId().equals(currentUserId));
        }
        
        // Limitar a máximo 50 resultados (Requirement 4.8)
        if (results.size() > 50) {
            results = results.subList(0, 50);
        }
        
        System.out.println("Usuarios encontrados: " + results.size());
        
        return results;
    }
    
    public com.uniway.dto.UserDto convertToDto(User user) {
        return new com.uniway.dto.UserDto(
            user.getId(),
            user.getEmail(),
            user.getRole(),
            user.getFullName(),
            user.getStudentId(),
            user.getProgram(),
            user.getProfileImageUrl(),
            user.getPhone(),
            user.getAddress(),
            user.getIsActive(),
            user.getCreatedAt(),
            user.getUpdatedAt()
        );
    }
}
