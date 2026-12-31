package com.uniway.repository;

import com.uniway.entity.Friendship;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * FriendshipRepository - Repositorio para operaciones de base de datos con la entidad Friendship
 * 
 * Este repositorio maneja todas las operaciones relacionadas con amistades entre usuarios.
 * Las amistades son bidireccionales y normalizadas (userId1 < userId2) para prevenir duplicados.
 * 
 * Características importantes:
 * - Consultas bidireccionales para encontrar amistades en cualquier dirección
 * - Validaciones de existencia de amistad antes de permitir chat
 * - Contadores de amigos para estadísticas de perfil
 * - Operaciones de eliminación para remover amistades
 * 
 * Consultas disponibles:
 * - Obtener lista de amigos de un usuario
 * - Verificar si dos usuarios son amigos
 * - Contar amigos de un usuario
 * - Buscar amistad por par de usuarios
 * - Eliminar amistad entre usuarios
 * 
 * Requirements: 1.3, 1.4, 3.1
 */
@Repository
public interface FriendshipRepository extends JpaRepository<Friendship, String> {
    
    // ==================== CONSULTAS DE BÚSQUEDA ====================
    
    /**
     * Encuentra todas las amistades donde el usuario participa (como userId1 o userId2)
     * Retorna las amistades ordenadas por fecha de creación (más recientes primero)
     * 
     * @param userId ID del usuario del cual obtener amistades
     * @return Lista de amistades donde el usuario participa
     */
    @Query("SELECT f FROM Friendship f WHERE f.userId1 = :userId OR f.userId2 = :userId ORDER BY f.createdAt DESC")
    List<Friendship> findByUserId(@Param("userId") String userId);
    
    /**
     * Encuentra todas las amistades de un usuario con la información de los amigos cargada
     * Versión optimizada que hace JOIN FETCH con las entidades User
     * 
     * @param userId ID del usuario del cual obtener amistades con usuarios cargados
     * @return Lista de amistades con entidades User precargadas
     */
    @Query("SELECT f FROM Friendship f " +
           "LEFT JOIN FETCH f.user1 " +
           "LEFT JOIN FETCH f.user2 " +
           "WHERE f.userId1 = :userId OR f.userId2 = :userId " +
           "ORDER BY f.createdAt DESC")
    List<Friendship> findByUserIdWithUsers(@Param("userId") String userId);
    
    /**
     * Busca una amistad entre dos usuarios específicos (bidireccional)
     * Busca tanto (userA, userB) como (userB, userA) debido a normalización
     * 
     * @param userId1 ID del primer usuario
     * @param userId2 ID del segundo usuario
     * @return Optional con la amistad si existe, vacío si no
     */
    @Query("SELECT f FROM Friendship f WHERE " +
           "(f.userId1 = :userId1 AND f.userId2 = :userId2) OR " +
           "(f.userId1 = :userId2 AND f.userId2 = :userId1)")
    Optional<Friendship> findByUserPair(@Param("userId1") String userId1, 
                                        @Param("userId2") String userId2);
    
    // ==================== VALIDACIONES DE EXISTENCIA ====================
    
    /**
     * Verifica si dos usuarios son amigos (amistad bidireccional)
     * Usado para validar si un usuario puede enviar mensajes a otro
     * 
     * @param userId1 ID del primer usuario
     * @param userId2 ID del segundo usuario
     * @return true si existe una amistad entre ambos usuarios, false si no
     */
    @Query("SELECT CASE WHEN COUNT(f) > 0 THEN true ELSE false END FROM Friendship f WHERE " +
           "(f.userId1 = :userId1 AND f.userId2 = :userId2) OR " +
           "(f.userId1 = :userId2 AND f.userId2 = :userId1)")
    boolean areFriends(@Param("userId1") String userId1, 
                      @Param("userId2") String userId2);
    
    /**
     * Verifica si existe una amistad específica usando solo userId1 y userId2
     * Útil para prevenir duplicados antes de crear una nueva amistad
     * 
     * @param userId1 ID del primer usuario (normalizado, menor)
     * @param userId2 ID del segundo usuario (normalizado, mayor)
     * @return true si existe la amistad con esos IDs en ese orden, false si no
     */
    boolean existsByUserId1AndUserId2(String userId1, String userId2);
    
    // ==================== CONTADORES Y ESTADÍSTICAS ====================
    
    /**
     * Cuenta el número total de amigos de un usuario
     * Usado para mostrar estadísticas en el perfil del usuario
     * 
     * @param userId ID del usuario del cual contar amigos
     * @return Número de amigos del usuario
     */
    @Query("SELECT COUNT(f) FROM Friendship f WHERE f.userId1 = :userId OR f.userId2 = :userId")
    long countByUserId(@Param("userId") String userId);
    
    // ==================== OPERACIONES DE MODIFICACIÓN ====================
    
    /**
     * Elimina la amistad entre dos usuarios (bidireccional)
     * Busca y elimina la amistad sin importar el orden de los IDs
     * 
     * @param userId1 ID del primer usuario
     * @param userId2 ID del segundo usuario
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Friendship f WHERE " +
           "(f.userId1 = :userId1 AND f.userId2 = :userId2) OR " +
           "(f.userId1 = :userId2 AND f.userId2 = :userId1)")
    void deleteByUserPair(@Param("userId1") String userId1, 
                         @Param("userId2") String userId2);
    
    /**
     * Elimina todas las amistades de un usuario específico
     * Usado cuando se elimina una cuenta de usuario
     * 
     * @param userId ID del usuario cuyas amistades eliminar
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Friendship f WHERE f.userId1 = :userId OR f.userId2 = :userId")
    void deleteAllByUserId(@Param("userId") String userId);
    
    // ==================== CONSULTAS AVANZADAS ====================
    
    /**
     * Obtiene los IDs de todos los amigos de un usuario
     * Útil para obtener rápidamente la lista de IDs sin cargar entidades completas
     * 
     * @param userId ID del usuario del cual obtener IDs de amigos
     * @return Lista de IDs de los amigos del usuario
     */
    @Query("SELECT CASE WHEN f.userId1 = :userId THEN f.userId2 ELSE f.userId1 END " +
           "FROM Friendship f WHERE f.userId1 = :userId OR f.userId2 = :userId")
    List<String> findFriendIds(@Param("userId") String userId);
    
    /**
     * Obtiene amistades creadas después de una fecha específica
     * Útil para notificaciones o feeds de actividad
     * 
     * @param userId ID del usuario
     * @param sinceDate Fecha desde la cual buscar (formato: yyyy-MM-dd HH:mm:ss)
     * @return Lista de amistades nuevas
     */
    @Query("SELECT f FROM Friendship f WHERE " +
           "(f.userId1 = :userId OR f.userId2 = :userId) AND " +
           "f.createdAt > CAST(:sinceDate AS timestamp) " +
           "ORDER BY f.createdAt DESC")
    List<Friendship> findRecentFriendships(@Param("userId") String userId, 
                                          @Param("sinceDate") String sinceDate);
}
