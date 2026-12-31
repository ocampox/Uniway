-- ========================================================================
-- MIGRATION: Create Chat Messages Table
-- Description: Creates the chat_messages table to store 1-to-1 chat messages
--              between friends with support for read status and soft deletes
-- Requirements: 6.1, 6.6, 10.1
-- Author: UniWay Development Team
-- Date: 2025-01-30
-- ========================================================================

USE uniway_db;

-- --------------------------------------------------------
-- Estructura de tabla para la tabla `chat_messages`
-- --------------------------------------------------------
--
-- Esta tabla almacena mensajes de chat entre usuarios que son amigos.
-- Características clave:
-- - Mensajes con contenido de texto (máximo 1000 caracteres)
-- - Tracking de ciclo de vida: sent_at, delivered_at, read_at
-- - Soft delete: is_deleted permite eliminar conversaciones sin perder datos
-- - Índices optimizados para paginación (últimos 50, luego cargar anteriores)
-- - Integridad referencial: CASCADE DELETE elimina mensajes si usuario es eliminado
--
-- Uso:
-- - WebSocket envía mensajes en tiempo real con estado "enviando"
-- - Backend confirma con delivered_at cuando llega al servidor
-- - Frontend actualiza read_at cuando el receptor visualiza el mensaje
-- - Soft delete permite que un usuario elimine su copia de la conversación
--

CREATE TABLE IF NOT EXISTS `chat_messages` (
  `id` varchar(36) NOT NULL COMMENT 'UUID único del mensaje',
  `sender_id` varchar(36) NOT NULL COMMENT 'ID del usuario que envía el mensaje',
  `receiver_id` varchar(36) NOT NULL COMMENT 'ID del usuario que recibe el mensaje',
  `content` TEXT NOT NULL COMMENT 'Contenido del mensaje (máximo 1000 caracteres)',
  `sent_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Timestamp de cuando se envió el mensaje',
  `delivered_at` timestamp NULL DEFAULT NULL COMMENT 'Timestamp de cuando el mensaje fue entregado al servidor',
  `read_at` timestamp NULL DEFAULT NULL COMMENT 'Timestamp de cuando el mensaje fue leído por el receptor',
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT 'Soft delete: TRUE si el mensaje fue eliminado de la conversación',
  
  -- Llave primaria
  PRIMARY KEY (`id`),
  
  -- Índice para obtener mensajes recibidos ordenados por fecha (bandeja de entrada)
  INDEX `idx_receiver_sent` (`receiver_id`, `sent_at` DESC),
  
  -- Índice para obtener historial de conversación entre dos usuarios con paginación
  INDEX `idx_conversation` (`sender_id`, `receiver_id`, `sent_at` DESC),
  
  -- Índice para consultas de mensajes no leídos por receptor
  INDEX `idx_unread` (`receiver_id`, `read_at`),
  
  -- Índice compuesto para contadores de mensajes no leídos por conversación
  INDEX `idx_unread_conversation` (`receiver_id`, `sender_id`, `read_at`),
  
  -- Llaves foráneas con CASCADE DELETE
  CONSTRAINT `fk_chat_messages_sender` 
    FOREIGN KEY (`sender_id`) 
    REFERENCES `users`(`id`) 
    ON DELETE CASCADE,
  CONSTRAINT `fk_chat_messages_receiver` 
    FOREIGN KEY (`receiver_id`) 
    REFERENCES `users`(`id`) 
    ON DELETE CASCADE
  
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='Almacena mensajes de chat entre amigos con tracking de estado de lectura';

-- --------------------------------------------------------
-- Procedimientos almacenados para gestión de mensajes
-- --------------------------------------------------------

DELIMITER $$

-- Procedimiento para obtener mensajes de una conversación con paginación
-- Parámetros:
--   user1_id: ID del primer usuario de la conversación
--   user2_id: ID del segundo usuario de la conversación
--   page_size: Número de mensajes por página (default: 50)
--   page_offset: Offset para paginación (default: 0)
-- Retorna: Lista de mensajes ordenados por fecha descendente (más recientes primero)
DROP PROCEDURE IF EXISTS `GetConversationMessages`$$
CREATE PROCEDURE `GetConversationMessages`(
    IN user1_id VARCHAR(36),
    IN user2_id VARCHAR(36),
    IN page_size INT,
    IN page_offset INT
)
BEGIN
    SELECT 
        id,
        sender_id,
        receiver_id,
        content,
        sent_at,
        delivered_at,
        read_at,
        is_deleted
    FROM chat_messages
    WHERE ((sender_id = user1_id AND receiver_id = user2_id) 
        OR (sender_id = user2_id AND receiver_id = user1_id))
      AND is_deleted = FALSE
    ORDER BY sent_at DESC
    LIMIT page_size OFFSET page_offset;
END$$

-- Procedimiento para contar mensajes no leídos de un usuario
-- Parámetros:
--   user_id_param: ID del usuario receptor
-- Retorna: Número total de mensajes no leídos
DROP PROCEDURE IF EXISTS `GetUnreadMessageCount`$$
CREATE PROCEDURE `GetUnreadMessageCount`(
    IN user_id_param VARCHAR(36)
)
BEGIN
    SELECT COUNT(*) AS unread_count
    FROM chat_messages
    WHERE receiver_id = user_id_param 
      AND read_at IS NULL
      AND is_deleted = FALSE;
END$$

-- Procedimiento para contar mensajes no leídos por conversación
-- Parámetros:
--   receiver_id_param: ID del usuario receptor
--   sender_id_param: ID del usuario remitente (amigo)
-- Retorna: Número de mensajes no leídos de ese amigo específico
DROP PROCEDURE IF EXISTS `GetUnreadCountByFriend`$$
CREATE PROCEDURE `GetUnreadCountByFriend`(
    IN receiver_id_param VARCHAR(36),
    IN sender_id_param VARCHAR(36)
)
BEGIN
    SELECT COUNT(*) AS unread_count
    FROM chat_messages
    WHERE receiver_id = receiver_id_param 
      AND sender_id = sender_id_param
      AND read_at IS NULL
      AND is_deleted = FALSE;
END$$

-- Procedimiento para marcar mensajes como leídos
-- Parámetros:
--   receiver_id_param: ID del usuario que leyó los mensajes
--   sender_id_param: ID del usuario que envió los mensajes
-- Acción: Actualiza read_at de todos los mensajes no leídos de esa conversación
DROP PROCEDURE IF EXISTS `MarkMessagesAsRead`$$
CREATE PROCEDURE `MarkMessagesAsRead`(
    IN receiver_id_param VARCHAR(36),
    IN sender_id_param VARCHAR(36)
)
BEGIN
    UPDATE chat_messages
    SET read_at = CURRENT_TIMESTAMP
    WHERE receiver_id = receiver_id_param 
      AND sender_id = sender_id_param
      AND read_at IS NULL
      AND is_deleted = FALSE;
END$$

-- Procedimiento para soft delete de una conversación
-- Parámetros:
--   user_id_param: ID del usuario que elimina la conversación
--   friend_id_param: ID del amigo (el otro participante)
-- Acción: Marca como eliminados todos los mensajes de esa conversación
DROP PROCEDURE IF EXISTS `DeleteConversation`$$
CREATE PROCEDURE `DeleteConversation`(
    IN user_id_param VARCHAR(36),
    IN friend_id_param VARCHAR(36)
)
BEGIN
    UPDATE chat_messages
    SET is_deleted = TRUE
    WHERE ((sender_id = user_id_param AND receiver_id = friend_id_param)
        OR (sender_id = friend_id_param AND receiver_id = user_id_param))
      AND is_deleted = FALSE;
END$$

-- Procedimiento para obtener el último mensaje de cada conversación
-- Parámetros:
--   user_id_param: ID del usuario
-- Retorna: Último mensaje de cada conversación con metadata
DROP PROCEDURE IF EXISTS `GetConversationsList`$$
CREATE PROCEDURE `GetConversationsList`(
    IN user_id_param VARCHAR(36)
)
BEGIN
    SELECT 
        CASE 
            WHEN sender_id = user_id_param THEN receiver_id
            ELSE sender_id
        END AS friend_id,
        content AS last_message,
        sent_at AS last_message_time,
        (SELECT COUNT(*) 
         FROM chat_messages cm2 
         WHERE cm2.receiver_id = user_id_param 
           AND cm2.sender_id = CASE 
               WHEN cm.sender_id = user_id_param THEN cm.receiver_id
               ELSE cm.sender_id
           END
           AND cm2.read_at IS NULL
           AND cm2.is_deleted = FALSE
        ) AS unread_count
    FROM chat_messages cm
    WHERE (sender_id = user_id_param OR receiver_id = user_id_param)
      AND is_deleted = FALSE
      AND id IN (
          SELECT MAX(id) 
          FROM chat_messages 
          WHERE (sender_id = user_id_param OR receiver_id = user_id_param)
            AND is_deleted = FALSE
          GROUP BY LEAST(sender_id, receiver_id), GREATEST(sender_id, receiver_id)
      )
    ORDER BY sent_at DESC;
END$$

DELIMITER ;

-- --------------------------------------------------------
-- Vista para facilitar consultas de conversaciones
-- --------------------------------------------------------

CREATE OR REPLACE VIEW `conversations_summary` AS
SELECT 
    LEAST(cm.sender_id, cm.receiver_id) AS user1_id,
    GREATEST(cm.sender_id, cm.receiver_id) AS user2_id,
    MAX(cm.sent_at) AS last_message_time,
    (SELECT content FROM chat_messages 
     WHERE ((sender_id = LEAST(cm.sender_id, cm.receiver_id) AND receiver_id = GREATEST(cm.sender_id, cm.receiver_id))
         OR (sender_id = GREATEST(cm.sender_id, cm.receiver_id) AND receiver_id = LEAST(cm.sender_id, cm.receiver_id)))
       AND is_deleted = FALSE
     ORDER BY sent_at DESC 
     LIMIT 1) AS last_message,
    COUNT(CASE WHEN cm.read_at IS NULL AND cm.receiver_id = LEAST(cm.sender_id, cm.receiver_id) THEN 1 END) AS user1_unread,
    COUNT(CASE WHEN cm.read_at IS NULL AND cm.receiver_id = GREATEST(cm.sender_id, cm.receiver_id) THEN 1 END) AS user2_unread
FROM chat_messages cm
WHERE is_deleted = FALSE
GROUP BY LEAST(cm.sender_id, cm.receiver_id), GREATEST(cm.sender_id, cm.receiver_id);

-- --------------------------------------------------------
-- Comentarios de implementación
-- --------------------------------------------------------
--
-- IMPORTANTE: Validación de amistad
--
-- 1. Envío de mensajes:
--    - SIEMPRE validar en backend que sender y receiver son amigos antes de guardar
--    - Usar AreFriends() de la tabla friendships para verificar
--    - Rechazar con HTTP 403 si no son amigos
--
-- 2. Ciclo de vida del mensaje:
--    - sent_at: Se establece al crear el mensaje (CURRENT_TIMESTAMP)
--    - delivered_at: Se actualiza cuando el servidor confirma recepción
--    - read_at: Se actualiza cuando el receptor abre la conversación
--
-- 3. Soft delete:
--    - Nunca hacer DELETE físico de mensajes
--    - Usar is_deleted = TRUE para ocultar mensajes del usuario
--    - Mantener mensajes en BD para auditoría y moderación
--
-- 4. Paginación:
--    - Cargar últimos 50 mensajes al abrir conversación (page_size=50, page_offset=0)
--    - Al hacer scroll arriba, cargar siguientes 50 (page_offset=50, luego 100, etc.)
--    - Usar índice idx_conversation para eficiencia
--
-- 5. Contadores de no leídos:
--    - Usar GetUnreadMessageCount() para badge total de la app
--    - Usar GetUnreadCountByFriend() para badge por conversación
--    - Actualizar en tiempo real cuando llegan mensajes nuevos
--
-- Ejemplo de uso en ChatService.java:
--   public List<ChatMessage> getMessages(String userId, String friendId, int page) {
--       return jdbcTemplate.query(
--           "CALL GetConversationMessages(?, ?, 50, ?)", 
--           userId, friendId, page * 50
--       );
--   }
--
-- Ejemplo de marcar como leído:
--   public void markAsRead(String receiverId, String senderId) {
--       jdbcTemplate.call("CALL MarkMessagesAsRead(?, ?)", receiverId, senderId);
--   }
--
-- ========================================================================
-- FIN DE MIGRACIÓN: Create Chat Messages Table
-- ========================================================================
