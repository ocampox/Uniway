package com.uniway.repository;

import com.uniway.entity.ChatMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * ChatMessageRepository - Repositorio para operaciones de base de datos con la entidad ChatMessage
 * 
 * Este repositorio maneja todas las operaciones relacionadas con mensajes de chat en el sistema.
 * Proporciona consultas optimizadas para chat en tiempo real con soporte de paginación.
 * 
 * Características importantes:
 * - Paginación de mensajes (carga 50 mensajes por vez según requisito 10.1)
 * - Consultas para conversaciones bidireccionales entre dos usuarios
 * - Soporte para read receipts y conteo de mensajes no leídos
 * - Soft delete: los mensajes eliminados se marcan pero no se borran físicamente
 * - Índices optimizados para consultas frecuentes (conversación, mensajes no leídos)
 * 
 * Validaciones de Requisitos:
 * - Requirement 10.1: Cargar últimos 50 mensajes al abrir conversación
 * - Requirement 10.2: Paginación para cargar mensajes antiguos al hacer scroll
 * - Requirement 6.6: Soporte para estados de lectura (read receipts)
 * - Requirement 7.2: Información del último mensaje por conversación
 */
@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, String> {
    
    // ==================== CONSULTAS DE CONVERSACIÓN ====================
    
    /**
     * Obtiene mensajes de una conversación entre dos usuarios con paginación
     * 
     * Esta consulta es bidireccional: obtiene mensajes donde user1 es remitente y user2 destinatario,
     * O donde user2 es remitente y user1 destinatario.
     * Los mensajes se ordenan por fecha descendente (más recientes primero) para paginación.
     * No incluye mensajes marcados como eliminados.
     * 
     * USO: Requirement 10.1 - Cargar últimos 50 mensajes
     * USO: Requirement 10.2 - Cargar mensajes anteriores al hacer scroll
     * 
     * @param userId1 ID del primer usuario en la conversación
     * @param userId2 ID del segundo usuario en la conversación
     * @param pageable Configuración de paginación (page, size, sort)
     * @return Página de mensajes ordenados por fecha descendente
     */
    @Query("SELECT m FROM ChatMessage m " +
           "WHERE m.isDeleted = false " +
           "AND NOT (m.senderId = :userId1 AND m.deletedBySender = true) " +
           "AND NOT (m.receiverId = :userId1 AND m.deletedByReceiver = true) " +
           "AND ((m.senderId = :userId1 AND m.receiverId = :userId2) " +
           "OR (m.senderId = :userId2 AND m.receiverId = :userId1)) " +
           "ORDER BY m.sentAt DESC")
    Page<ChatMessage> findConversationMessages(
        @Param("userId1") String userId1,
        @Param("userId2") String userId2,
        Pageable pageable
    );
    
    /**
     * Obtiene el último mensaje entre dos usuarios
     * 
     * Útil para mostrar el último mensaje en la lista de conversaciones.
     * 
     * USO: Requirement 7.2 - Mostrar último mensaje en lista de conversaciones
     * 
     * @param userId1 ID del primer usuario
     * @param userId2 ID del segundo usuario
     * @return Optional con el último mensaje o vacío si no hay conversación
     */
    @Query("SELECT m FROM ChatMessage m " +
           "WHERE m.isDeleted = false " +
           "AND NOT (m.senderId = :userId1 AND m.deletedBySender = true) " +
           "AND NOT (m.receiverId = :userId1 AND m.deletedByReceiver = true) " +
           "AND ((m.senderId = :userId1 AND m.receiverId = :userId2) " +
           "OR (m.senderId = :userId2 AND m.receiverId = :userId1)) " +
           "ORDER BY m.sentAt DESC " +
           "LIMIT 1")
    Optional<ChatMessage> findLatestMessageInConversation(
        @Param("userId1") String userId1,
        @Param("userId2") String userId2
    );
    
    // ==================== CONSULTAS DE MENSAJES NO LEÍDOS ====================
    
    /**
     * Obtiene todos los mensajes no leídos que un usuario ha recibido de un remitente específico
     * 
     * Un mensaje se considera no leído cuando readAt es NULL.
     * 
     * USO: Requirement 6.6 - Soporte para read receipts
     * USO: Requirement 7.2 - Contador de mensajes no leídos por conversación
     * 
     * @param receiverId ID del usuario que recibe los mensajes
     * @param senderId ID del usuario que envió los mensajes
     * @return Lista de mensajes no leídos
     */
    @Query("SELECT m FROM ChatMessage m " +
           "WHERE m.receiverId = :receiverId " +
           "AND m.senderId = :senderId " +
           "AND m.readAt IS NULL " +
           "AND m.isDeleted = false " +
           "AND m.deletedByReceiver = false " +
           "ORDER BY m.sentAt ASC")
    List<ChatMessage> findUnreadMessages(
        @Param("receiverId") String receiverId,
        @Param("senderId") String senderId
    );
    
    /**
     * Cuenta mensajes no leídos recibidos de un remitente específico
     * 
     * USO: Requirement 7.2 - Badge con cantidad de mensajes no leídos
     * USO: Requirement 9.6 - Badge total en ícono de la app
     * 
     * @param receiverId ID del usuario que recibe
     * @param senderId ID del usuario que envió
     * @return Número de mensajes no leídos
     */
    @Query("SELECT COUNT(m) FROM ChatMessage m " +
           "WHERE m.receiverId = :receiverId " +
           "AND m.senderId = :senderId " +
           "AND m.readAt IS NULL " +
           "AND m.isDeleted = false " +
           "AND m.deletedByReceiver = false")
    long countUnreadMessages(
        @Param("receiverId") String receiverId,
        @Param("senderId") String senderId
    );
    
    /**
     * Cuenta TODOS los mensajes no leídos que un usuario ha recibido (de todos los remitentes)
     * 
     * USO: Requirement 9.6 - Badge total de mensajes no leídos en ícono de la app
     * 
     * @param receiverId ID del usuario que recibe
     * @return Número total de mensajes no leídos
     */
    @Query("SELECT COUNT(m) FROM ChatMessage m " +
           "WHERE m.receiverId = :receiverId " +
           "AND m.readAt IS NULL " +
           "AND m.isDeleted = false " +
           "AND m.deletedByReceiver = false")
    long countAllUnreadMessages(@Param("receiverId") String receiverId);
    
    @Query("SELECT COUNT(DISTINCT m.senderId) FROM ChatMessage m " +
           "WHERE m.receiverId = :receiverId " +
           "AND m.readAt IS NULL " +
           "AND m.isDeleted = false " +
           "AND m.deletedByReceiver = false")
    long countConversationsWithUnreadMessages(@Param("receiverId") String receiverId);
    
    // ==================== OPERACIONES DE ACTUALIZACIÓN ====================
    
    /**
     * Marca todos los mensajes de un remitente como leídos
     * 
     * Establece readAt con la fecha y hora actual para todos los mensajes no leídos.
     * También marca como entregados los que no lo estaban.
     * 
     * USO: Requirement 6.6 - Actualizar estado a "Leído" cuando el destinatario lee el mensaje
     * 
     * @param receiverId ID del usuario que lee los mensajes
     * @param senderId ID del usuario que envió los mensajes
     * @param readAt Fecha y hora de lectura
     * @return Número de mensajes actualizados
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ChatMessage m " +
           "SET m.readAt = :readAt, " +
           "m.deliveredAt = CASE WHEN m.deliveredAt IS NULL THEN :readAt ELSE m.deliveredAt END " +
           "WHERE m.receiverId = :receiverId " +
           "AND m.senderId = :senderId " +
           "AND m.readAt IS NULL " +
           "AND m.isDeleted = false")
    int markMessagesAsRead(
        @Param("receiverId") String receiverId,
        @Param("senderId") String senderId,
        @Param("readAt") LocalDateTime readAt
    );
    
    /**
     * Marca un mensaje específico como entregado
     * 
     * USO: Requirement 6.4 - Actualizar estado a "Enviado" cuando el servidor confirma
     * 
     * @param messageId ID del mensaje a marcar como entregado
     * @param deliveredAt Fecha y hora de entrega
     * @return Número de mensajes actualizados (0 o 1)
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ChatMessage m " +
           "SET m.deliveredAt = :deliveredAt " +
           "WHERE m.id = :messageId " +
           "AND m.deliveredAt IS NULL")
    int markMessageAsDelivered(
        @Param("messageId") String messageId,
        @Param("deliveredAt") LocalDateTime deliveredAt
    );
    
    /**
     * Marca un mensaje específico como leído
     * 
     * También marca como entregado si aún no lo estaba.
     * 
     * USO: Requirement 6.6 - Actualizar estado a "Leído" (checkmark doble)
     * 
     * @param messageId ID del mensaje a marcar como leído
     * @param readAt Fecha y hora de lectura
     * @return Número de mensajes actualizados (0 o 1)
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ChatMessage m " +
           "SET m.readAt = :readAt, " +
           "m.deliveredAt = CASE WHEN m.deliveredAt IS NULL THEN :readAt ELSE m.deliveredAt END " +
           "WHERE m.id = :messageId " +
           "AND m.readAt IS NULL")
    int markMessageAsRead(
        @Param("messageId") String messageId,
        @Param("readAt") LocalDateTime readAt
    );
    
    // ==================== OPERACIONES DE ELIMINACIÓN ====================
    
    /**
     * Soft delete de una conversación completa para un usuario
     * 
     * Marca todos los mensajes de la conversación como eliminados (isDeleted = true).
     * Los mensajes no se borran físicamente de la base de datos.
     * 
     * USO: Requirement 7.8 - Eliminar conversación solo para ese usuario
     * 
     * @param userId ID del usuario que elimina la conversación
     * @param friendId ID del amigo con quien es la conversación
     * @return Número de mensajes marcados como eliminados
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ChatMessage m " +
           "SET m.isDeleted = true " +
           "WHERE (m.senderId = :userId AND m.receiverId = :friendId) " +
           "OR (m.senderId = :friendId AND m.receiverId = :userId)")
    int softDeleteConversation(
        @Param("userId") String userId,
        @Param("friendId") String friendId
    );
    
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ChatMessage m " +
           "SET m.deletedBySender = true " +
           "WHERE m.senderId = :userId AND m.receiverId = :friendId " +
           "AND m.deletedBySender = false")
    int softDeleteSentMessagesForUser(
        @Param("userId") String userId,
        @Param("friendId") String friendId
    );
    
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ChatMessage m " +
           "SET m.deletedByReceiver = true " +
           "WHERE m.receiverId = :userId AND m.senderId = :friendId " +
           "AND m.deletedByReceiver = false")
    int softDeleteReceivedMessagesForUser(
        @Param("userId") String userId,
        @Param("friendId") String friendId
    );
    
    default int softDeleteConversationForUser(String userId, String friendId) {
        return softDeleteSentMessagesForUser(userId, friendId) +
               softDeleteReceivedMessagesForUser(userId, friendId);
    }
    
    // ==================== CONSULTAS PARA LISTA DE CONVERSACIONES ====================
    
    /**
     * Obtiene los IDs únicos de usuarios con los que el usuario actual tiene conversaciones
     * 
     * Retorna una lista de IDs de usuarios que han enviado o recibido mensajes del usuario actual.
     * Útil para construir la lista de conversaciones activas.
     * 
     * USO: Requirement 7.1 - Lista de conversaciones del usuario
     * 
     * @param userId ID del usuario actual
     * @return Lista de IDs de usuarios con conversaciones activas
     */
    @Query("SELECT DISTINCT CASE " +
           "WHEN m.senderId = :userId THEN m.receiverId " +
           "ELSE m.senderId END " +
           "FROM ChatMessage m " +
           "WHERE ((m.senderId = :userId AND m.deletedBySender = false) " +
           "OR (m.receiverId = :userId AND m.deletedByReceiver = false)) " +
           "AND m.isDeleted = false")
    List<String> findConversationPartnerIds(@Param("userId") String userId);
}
