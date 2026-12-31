package com.uniway.repository;

import com.uniway.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, String> {
    
    Optional<User> findByEmail(String email);
    
    Optional<User> findByStudentId(String studentId);
    
    boolean existsByEmail(String email);
    
    boolean existsByStudentId(String studentId);
    
    @Query("SELECT u FROM User u WHERE u.email = :email AND u.isActive = true")
    Optional<User> findActiveUserByEmail(@Param("email") String email);
    
    @Query("SELECT u FROM User u WHERE u.role = :role AND u.isActive = true")
    List<User> findActiveUsersByRole(@Param("role") com.uniway.entity.UserRole role);
    
    // ==================== BÚSQUEDA DE USUARIOS ====================
    
    /**
     * Busca usuarios activos por nombre o email (case-insensitive)
     * 
     * @param searchTerm Término de búsqueda en lowercase
     * @return Lista de usuarios que coinciden
     */
    @Query("SELECT u FROM User u WHERE u.isActive = true AND " +
           "(LOWER(u.fullName) LIKE CONCAT('%', :searchTerm, '%') OR " +
           "LOWER(u.email) LIKE CONCAT('%', :searchTerm, '%'))")
    List<User> searchUsersByNameOrEmail(@Param("searchTerm") String searchTerm);
    
    /**
     * Busca usuarios activos por nombre o email con filtro de programa
     * 
     * @param searchTerm Término de búsqueda en lowercase
     * @param program Programa académico
     * @return Lista de usuarios que coinciden
     */
    @Query("SELECT u FROM User u WHERE u.isActive = true AND u.program = :program AND " +
           "(LOWER(u.fullName) LIKE CONCAT('%', :searchTerm, '%') OR " +
           "LOWER(u.email) LIKE CONCAT('%', :searchTerm, '%'))")
    List<User> searchUsersByNameOrEmailAndProgram(
        @Param("searchTerm") String searchTerm,
        @Param("program") String program
    );
}







