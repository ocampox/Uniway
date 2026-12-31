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
 * Este repositorio extiende JpaRepository para obtener operaciones CRUD básicas
 * y define consultas personalizadas para el manejo del estado en línea de usuarios.
 * 
 * Características importantes:
 * - Seguimiento de usuarios en línea para el sistema de chat
 * - Consultas para amigos en línea de un usuario específico
 * - Actualización de estado y última conexión
 * - Operaciones optimizadas para indicadores de presencia
 * 
 * Consultas disponibles:
 * - Obtener estado por ID de usuario
 * - Obtener todos los usuarios en línea
 * - Obtener amigos en línea de un usuario
 * - Actualizar estado en línea y última conexión
 */
@Repository
public interface UserOnlineStatusRepository extends JpaRepository<UserOnlineStatus, String> {
    
    /**
     * Obtiene el estado en línea de un usuario específico por su ID
     * @param userId ID del usuario
     * @return Optional con el estado si existe, vacío si no existe
     */
    Optional<UserOnlineStatus> findByUserId(String userId);
    
    /**
     * Obtiene todos los usuarios que están actualmente en línea (isOnline = true)
     * Útil para mostrar lista general de usuarios conectados
     * @return Lista de estados de usuarios en línea
     */
    @Query("SELECT uos FROM UserOnlineStatus uos WHERE uos.isOnline = true")
    List<UserOnlineStatus> findAllOnlineUsers();
    
    /**
     * Obtiene los amigos del usuario que están actualmente en línea
     * Esta consulta une con la tabla de friendships para obtener solo amigos
     * @param userId ID del usuario para buscar sus amigos en línea
     * @return Lista de estados de amigos en línea
     */
    @Query("SELECT uos FROM UserOnlineStatus uos " +
           "WHERE uos.isOnline = true " +
           "AND (uos.userId IN " +
           "(SELECT f.userId2 FROM Friendship f WHERE f.userId1 = :userId) " +
           "OR uos.userId IN " +
           "(SELECT f.userId1 FROM Friendship f WHERE f.userId2 = :userId))")
    List<UserOnlineStatus> findOnlineFriends(@Param("userId") String userId);
    
    /**
     * Actualiza el estado en línea de un usuario específico
     * @param userId ID del usuario
     * @param isOnline Nuevo estado en línea (true/false)
     * @param lastSeen Timestamp de la última conexión
     * @return Número de registros actualizados
     */
    @Modifying
    @Query("UPDATE UserOnlineStatus uos SET uos.isOnline = :isOnline, uos.lastSeen = :lastSeen WHERE uos.userId = :userId")
    int updateStatus(@Param("userId") String userId, 
                     @Param("isOnline") Boolean isOnline, 
                     @Param("lastSeen") LocalDateTime lastSeen);
    
    /**
     * Actualiza solo el timestamp de última conexión sin cambiar el estado
     * Útil para mantener actualizado el lastSeen de usuarios activos
     * @param userId ID del usuario
     * @param lastSeen Timestamp de la última actividad
     * @return Número de registros actualizados
     */
    @Modifying
    @Query("UPDATE UserOnlineStatus uos SET uos.lastSeen = :lastSeen WHERE uos.userId = :userId")
    int updateLastSeen(@Param("userId") String userId, 
                       @Param("lastSeen") LocalDateTime lastSeen);
    
    /**
     * Verifica si un usuario específico está en línea
     * @param userId ID del usuario
     * @return true si el usuario está en línea, false en caso contrario
     */
    @Query("SELECT CASE WHEN COUNT(uos) > 0 THEN true ELSE false END FROM UserOnlineStatus uos WHERE uos.userId = :userId AND uos.isOnline = true")
    boolean isUserOnline(@Param("userId") String userId);
    
    /**
     * Cuenta cuántos usuarios están actualmente en línea
     * @return Número de usuarios conectados
     */
    @Query("SELECT COUNT(uos) FROM UserOnlineStatus uos WHERE uos.isOnline = true")
    long countOnlineUsers();
    
    /**
     * Obtiene usuarios que estuvieron en línea desde una fecha específica
     * @param since Fecha desde la cual buscar usuarios activos
     * @return Lista de estados de usuarios activos desde la fecha
     */
    @Query("SELECT uos FROM UserOnlineStatus uos WHERE uos.lastSeen >= :since ORDER BY uos.lastSeen DESC")
    List<UserOnlineStatus> findRecentlyActive(@Param("since") LocalDateTime since);
    
    /**
     * Marca todos los usuarios como desconectados
     * Útil en caso de reinicio del servidor o mantenimiento
     * @param lastSeen Timestamp a asignar como última conexión
     * @return Número de registros actualizados
     */
    @Modifying
    @Query("UPDATE UserOnlineStatus uos SET uos.isOnline = false, uos.lastSeen = :lastSeen WHERE uos.isOnline = true")
    int markAllOffline(@Param("lastSeen") LocalDateTime lastSeen);
}
