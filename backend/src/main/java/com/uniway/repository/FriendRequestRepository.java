package com.uniway.repository;

import com.uniway.entity.FriendRequest;
import com.uniway.entity.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repositorio FriendRequestRepository - Gestión de solicitudes de amistad
 * 
 * Este repositorio proporciona métodos para consultar y manipular solicitudes
 * de amistad en la base de datos. Extiende JpaRepository para obtener operaciones
 * CRUD básicas y define métodos personalizados para consultas específicas.
 * 
 * Métodos principales:
 * - Buscar solicitudes pendientes por receptor
 * - Buscar solicitudes pendientes por remitente
 * - Buscar solicitud entre dos usuarios
 * - Buscar por ID y receptor (para autorización)
 * - Contar solicitudes pendientes
 * - Eliminar solicitudes
 * 
 * Requisitos implementados: 2.2, 2.3, 2.4
 */
@Repository
public interface FriendRequestRepository extends JpaRepository<FriendRequest, String> {
    
    // ==================== CONSULTAS POR RECEPTOR ====================
    
    /**
     * Busca todas las solicitudes de amistad recibidas por un usuario con un estado específico
     * 
     * Útil para mostrar las solicitudes pendientes que un usuario debe revisar.
     * Se ordena por fecha de creación descendente (más recientes primero).
     * 
     * Requisito 2.2: Mostrar lista de solicitudes pendientes ordenadas por fecha
     * 
     * @param receiverId ID del usuario que recibe las solicitudes
     * @param status Estado de las solicitudes a buscar (PENDING, ACCEPTED, REJECTED)
     * @return Lista de solicitudes que coinciden con los criterios, ordenadas por fecha
     */
    List<FriendRequest> findByReceiverIdAndStatusOrderByCreatedAtDesc(
        String receiverId, 
        RequestStatus status
    );
    
    /**
     * Busca todas las solicitudes de amistad recibidas por un usuario
     * 
     * @param receiverId ID del usuario que recibe las solicitudes
     * @return Lista de todas las solicitudes recibidas por el usuario
     */
    List<FriendRequest> findByReceiverIdOrderByCreatedAtDesc(String receiverId);
    
    /**
     * Cuenta el número de solicitudes pendientes recibidas por un usuario
     * 
     * Requisito 2.1: Mostrar badge con número de solicitudes pendientes
     * 
     * @param receiverId ID del usuario receptor
     * @param status Estado PENDING
     * @return Número de solicitudes pendientes
     */
    long countByReceiverIdAndStatus(String receiverId, RequestStatus status);
    
    @Query("SELECT fr FROM FriendRequest fr WHERE fr.receiverId = :receiverId " +
           "AND fr.status = :status AND fr.isIgnored = false AND fr.createdAt >= :minCreatedAt " +
           "ORDER BY fr.createdAt DESC")
    List<FriendRequest> findVisibleRequestsByReceiverAndStatusSince(
        @Param("receiverId") String receiverId,
        @Param("status") RequestStatus status,
        @Param("minCreatedAt") LocalDateTime minCreatedAt
    );
    
    @Query("SELECT COUNT(fr) FROM FriendRequest fr WHERE fr.receiverId = :receiverId " +
           "AND fr.status = :status AND fr.isIgnored = false AND fr.createdAt >= :minCreatedAt")
    long countVisibleRequestsByReceiverAndStatusSince(
        @Param("receiverId") String receiverId,
        @Param("status") RequestStatus status,
        @Param("minCreatedAt") LocalDateTime minCreatedAt
    );
    
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE FriendRequest fr SET fr.status = :expiredStatus, fr.updatedAt = :now " +
           "WHERE fr.status = :pendingStatus AND fr.createdAt < :cutoff")
    int expireRequestsOlderThan(
        @Param("pendingStatus") RequestStatus pendingStatus,
        @Param("expiredStatus") RequestStatus expiredStatus,
        @Param("cutoff") LocalDateTime cutoff,
        @Param("now") LocalDateTime now
    );
    
    // ==================== CONSULTAS POR REMITENTE ====================
    
    /**
     * Busca todas las solicitudes de amistad enviadas por un usuario con un estado específico
     * 
     * Útil para mostrar las solicitudes que el usuario ha enviado y su estado.
     * 
     * @param senderId ID del usuario que envió las solicitudes
     * @param status Estado de las solicitudes a buscar
     * @return Lista de solicitudes enviadas con el estado especificado
     */
    List<FriendRequest> findBySenderIdAndStatusOrderByCreatedAtDesc(
        String senderId, 
        RequestStatus status
    );
    
    /**
     * Busca todas las solicitudes de amistad enviadas por un usuario
     * 
     * @param senderId ID del usuario que envió las solicitudes
     * @return Lista de todas las solicitudes enviadas por el usuario
     */
    List<FriendRequest> findBySenderIdOrderByCreatedAtDesc(String senderId);
    
    // ==================== CONSULTAS ENTRE DOS USUARIOS ====================
    
    /**
     * Busca una solicitud pendiente entre dos usuarios (en cualquier dirección)
     * 
     * Este método busca si existe una solicitud PENDING entre dos usuarios,
     * sin importar quién es el remitente y quién el receptor. Útil para:
     * - Validar que no se envíe una solicitud duplicada
     * - Mostrar el estado "Solicitud pendiente" en la UI
     * 
     * Requisito 1.5: Detectar solicitudes pendientes existentes
     * 
     * @param userId1 ID del primer usuario
     * @param userId2 ID del segundo usuario
     * @return Optional con la solicitud si existe, vacío si no
     */
    @Query("SELECT fr FROM FriendRequest fr WHERE " +
           "fr.status = :status AND " +
           "((fr.senderId = :userId1 AND fr.receiverId = :userId2) OR " +
           " (fr.senderId = :userId2 AND fr.receiverId = :userId1))")
    Optional<FriendRequest> findPendingRequestBetweenUsers(
        @Param("userId1") String userId1,
        @Param("userId2") String userId2,
        @Param("status") RequestStatus status
    );
    
    /**
     * Busca cualquier solicitud entre dos usuarios, independientemente del estado
     * 
     * @param userId1 ID del primer usuario
     * @param userId2 ID del segundo usuario
     * @return Optional con la solicitud si existe
     */
    @Query("SELECT fr FROM FriendRequest fr WHERE " +
           "((fr.senderId = :userId1 AND fr.receiverId = :userId2) OR " +
           " (fr.senderId = :userId2 AND fr.receiverId = :userId1))")
    Optional<FriendRequest> findRequestBetweenUsers(
        @Param("userId1") String userId1,
        @Param("userId2") String userId2
    );
    
    /**
     * Busca una solicitud específica entre remitente y receptor
     * 
     * @param senderId ID del remitente
     * @param receiverId ID del receptor
     * @return Optional con la solicitud si existe
     */
    Optional<FriendRequest> findBySenderIdAndReceiverId(String senderId, String receiverId);
    
    // ==================== CONSULTAS PARA AUTORIZACIÓN ====================
    
    /**
     * Busca una solicitud por ID verificando que el usuario sea el receptor
     * 
     * Este método es crítico para la autorización: asegura que solo el receptor
     * de una solicitud pueda aceptarla o rechazarla. Previene que un usuario
     * manipule solicitudes que no le pertenecen.
     * 
     * Requisito 2.3, 2.4: Autorización para aceptar/rechazar solicitudes
     * Requisito 13.1: Validación de permisos en el backend
     * 
     * @param id ID de la solicitud
     * @param receiverId ID del receptor esperado
     * @return Optional con la solicitud si existe y el usuario es el receptor
     */
    Optional<FriendRequest> findByIdAndReceiverId(String id, String receiverId);
    
    /**
     * Busca una solicitud por ID verificando que el usuario sea el remitente
     * 
     * Útil para permitir que el remitente cancele solicitudes enviadas.
     * 
     * @param id ID de la solicitud
     * @param senderId ID del remitente esperado
     * @return Optional con la solicitud si existe y el usuario es el remitente
     */
    Optional<FriendRequest> findByIdAndSenderId(String id, String senderId);
    
    // ==================== CONSULTAS PARA VERIFICACIÓN DE EXISTENCIA ====================
    
    /**
     * Verifica si existe una solicitud entre dos usuarios en una dirección específica
     * 
     * @param senderId ID del remitente
     * @param receiverId ID del receptor
     * @return true si existe la solicitud, false en caso contrario
     */
    boolean existsBySenderIdAndReceiverId(String senderId, String receiverId);
    
    /**
     * Verifica si existe una solicitud pendiente entre dos usuarios (cualquier dirección)
     * 
     * Requisito 1.5: Validar que no exista solicitud pendiente antes de enviar nueva
     * 
     * @param userId1 ID del primer usuario
     * @param userId2 ID del segundo usuario
     * @return true si existe una solicitud pendiente entre ambos usuarios
     */
    @Query("SELECT CASE WHEN COUNT(fr) > 0 THEN true ELSE false END " +
           "FROM FriendRequest fr WHERE " +
           "fr.status = 'PENDING' AND " +
           "((fr.senderId = :userId1 AND fr.receiverId = :userId2) OR " +
           " (fr.senderId = :userId2 AND fr.receiverId = :userId1))")
    boolean existsPendingRequestBetweenUsers(
        @Param("userId1") String userId1,
        @Param("userId2") String userId2
    );
    
    // ==================== OPERACIONES DE ELIMINACIÓN ====================
    
    /**
     * Elimina todas las solicitudes entre dos usuarios (en ambas direcciones)
     * 
     * Útil cuando se crea una amistad o cuando se quiere limpiar solicitudes antiguas.
     * 
     * @param userId1 ID del primer usuario
     * @param userId2 ID del segundo usuario
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM FriendRequest fr WHERE " +
           "((fr.senderId = :userId1 AND fr.receiverId = :userId2) OR " +
           " (fr.senderId = :userId2 AND fr.receiverId = :userId1))")
    void deleteRequestsBetweenUsers(
        @Param("userId1") String userId1,
        @Param("userId2") String userId2
    );
    
    /**
     * Elimina una solicitud por su ID
     * 
     * Requisito 2.4: Eliminar solicitudes rechazadas
     * 
     * @param id ID de la solicitud a eliminar
     */
    void deleteById(String id);
    
    /**
     * Elimina todas las solicitudes asociadas a un usuario (como remitente o receptor)
     * 
     * Útil cuando un usuario elimina su cuenta.
     * 
     * @param userId ID del usuario
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM FriendRequest fr WHERE " +
           "fr.senderId = :userId OR fr.receiverId = :userId")
    void deleteAllByUserId(@Param("userId") String userId);
}
