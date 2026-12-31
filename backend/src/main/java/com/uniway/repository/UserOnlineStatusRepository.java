package com.uniway.repository;

import com.uniway.entity.UserOnlineStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * UserOnlineStatusRepository - Repositorio para operaciones de base de datos con UserOnlineStatus
 * 
 * Este repositorio maneja todas las operaciones relacionadas con el estado en línea de los usuarios.
 * Se utiliza principalmente por el sistema de WebSocket para actualizar y consultar la presencia
 * de usuarios en tiempo real.
 * 
 * Características importantes:
 * - Consultas de usuarios en línea para mostrar indicadores de presencia
 * - Actualizaciones de estado al conectar/desconectar WebSocket
 * - Integración con el sistema de amistades para mostrar amigos en línea
 * - Gestión de timestamps de última conexión
 * 
 * Consultas disponibles:
 * - Buscar estado por user ID
 * - Obtener todos los usuarios en línea
 * - Obtener amigos en línea de un usuario
 * - Actualizar estado de conexión
 * 
 * Requirements: 12.1, 12.2
 */
@Repository
public interface UserOnlineStatusRepository extends JpaRepository<UserOnlineStatus, String> {
    
    // ==================== CONSULTAS DE BÚSQUEDA ====================
    
    /**
     * Busca el estado en línea de un usuario específico
     * 
     * @param userId ID del usuario
     * @return Optional con el estado si existe, vacío si no
     */
    Optional<UserOnlineStatus> findByUserId(String userId);
    
    /**
     * Obtiene todos los usuarios que están actualmente en línea
     * Útil para estadísticas y monitoreo del sistema
     * 
     * @return Lista de estados de usuarios en línea
     */
    @Query("SELECT u FROM UserOnlineStatus u WHERE u.isOnline = true ORDER BY u.lastSeen DESC")
    List<UserOnlineStatus> findAllOnlineUsers();
    
    /**
     * Obtiene los amigos en línea de un usuario específico
     * Combina la tabla de amistades con el estado en línea
     * 
     * @param userId ID del usuario del cual obtener amigos en línea
     * @return Lista de estados de amigos que están en línea
     */
    @Query("SELECT u FROM UserOnlineStatus u WHERE u.isOnline = true AND u.userId IN " +
           "(SELECT CASE WHEN f.userId1 = :userId THEN f.userId2 ELSE f.userId1 END " +
           "FROM Friendship f WHERE f.userId1 = :userId OR f.userId2 = :userId)")
    List<UserOnlineStatus> findOnlineFriends(@Param("userId") String userId);
    
    /**
     * Obtiene los IDs de amigos en línea de un usuario
     * Versión optimizada que solo retorna IDs sin cargar entidades completas
     * 
     * @param userId ID del usuario del cual obtener IDs de amigos en línea
     * @return Lista de IDs de amigos en línea
     */
    @Query("SELECT u.userId FROM UserOnlineStatus u WHERE u.isOnline = true AND u.userId IN " +
           "(SELECT CASE WHEN f.userId1 = :userId THEN f.userId2 ELSE f.userId1 END " +
           "FROM Friendship f WHERE f.userId1 = :userId OR f.userId2 = :userId)")
    List<String> findOnlineFriendIds(@Param("userId") String userId);
    
    // ==================== VALIDACIONES DE EXISTENCIA ====================
    
    /**
     * Verifica si un usuario está actualmente en línea
     * 
     * @param userId ID del usuario a verificar
     * @return true si el usuario está en línea, false si no
     */
    @Query("SELECT CASE WHEN COUNT(u) > 0 THEN true ELSE false END " +
           "FROM UserOnlineStatus u WHERE u.userId = :userId AND u.isOnline = true")
    boolean isUserOnline(@Param("userId") String userId);
    
    /**
     * Cuenta cuántos usuarios están actualmente en línea
     * 
     * @return Número de usuarios en línea
     */
    long countByIsOnlineTrue();
    
    // ==================== OPERACIONES DE MODIFICACIÓN ====================
    
    /**
     * Marca a un usuario como en línea y actualiza el timestamp
     * Se llama cuando el usuario establece una conexión WebSocket
     * 
     * @param userId ID del usuario a marcar como en línea
     * @param timestamp Momento actual de la conexión
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE UserOnlineStatus u SET u.isOnline = true, u.lastSeen = :timestamp " +
           "WHERE u.userId = :userId")
    void markUserOnline(@Param("userId") String userId, 
                       @Param("timestamp") LocalDateTime timestamp);
    
    /**
     * Marca a un usuario como desconectado y actualiza el timestamp
     * Se llama cuando el usuario cierra su conexión WebSocket
     * 
     * @param userId ID del usuario a marcar como desconectado
     * @param timestamp Momento de la desconexión
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE UserOnlineStatus u SET u.isOnline = false, u.lastSeen = :timestamp " +
           "WHERE u.userId = :userId")
    void markUserOffline(@Param("userId") String userId, 
                        @Param("timestamp") LocalDateTime timestamp);
    
    /**
     * Actualiza solo el timestamp de última conexión sin cambiar el estado
     * Se puede usar para mantener activa la sesión durante heartbeats
     * 
     * @param userId ID del usuario
     * @param timestamp Nuevo timestamp de actividad
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE UserOnlineStatus u SET u.lastSeen = :timestamp WHERE u.userId = :userId")
    void updateLastSeen(@Param("userId") String userId, 
                       @Param("timestamp") LocalDateTime timestamp);
    
    /**
     * Marca todos los usuarios como desconectados
     * Útil para limpieza al reiniciar el servidor
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE UserOnlineStatus u SET u.isOnline = false, u.lastSeen = :timestamp")
    void markAllUsersOffline(@Param("timestamp") LocalDateTime timestamp);
    
    // ==================== CONSULTAS DE LIMPIEZA ====================
    
    /**
     * Encuentra usuarios que han estado inactivos por más de un período específico
     * Útil para limpiar conexiones colgadas o sesiones zombies
     * 
     * @param threshold Timestamp límite (usuarios con lastSeen anterior a esto se consideran inactivos)
     * @return Lista de IDs de usuarios inactivos que aún están marcados como en línea
     */
    @Query("SELECT u.userId FROM UserOnlineStatus u " +
           "WHERE u.isOnline = true AND u.lastSeen < :threshold")
    List<String> findStaleOnlineUsers(@Param("threshold") LocalDateTime threshold);
    
    /**
     * Marca como desconectados a todos los usuarios inactivos por más de un período
     * Limpieza automática de sesiones zombies
     * 
     * @param threshold Timestamp límite
     * @param currentTime Timestamp actual para actualizar lastSeen
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE UserOnlineStatus u SET u.isOnline = false, u.lastSeen = :currentTime " +
           "WHERE u.isOnline = true AND u.lastSeen < :threshold")
    void markStaleUsersOffline(@Param("threshold") LocalDateTime threshold, 
                               @Param("currentTime") LocalDateTime currentTime);
}
