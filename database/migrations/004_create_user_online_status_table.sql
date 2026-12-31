-- ========================================================================
-- MIGRATION: Create User Online Status Table
-- Description: Creates the user_online_status table to track online/offline
--              status and last seen timestamps for the Chat and Friends system
-- Requirements: 12.1, 12.2, 12.3
-- Author: UniWay Development Team
-- Date: 2025-01-30
-- ========================================================================

USE uniway_db;

-- --------------------------------------------------------
-- Estructura de tabla para la tabla `user_online_status`
-- --------------------------------------------------------
--
-- Esta tabla almacena el estado de conexión en tiempo real de los usuarios.
-- Características clave:
-- - Estado en línea: Campo booleano que indica si el usuario está actualmente conectado
-- - Última vez visto: Timestamp que se actualiza automáticamente cuando el usuario se desconecta
-- - Llave primaria: user_id (relación 1:1 con users)
-- - Integridad referencial: CASCADE DELETE elimina el estado si un usuario es eliminado
--
-- Uso:
-- - WebSocket establece is_online=TRUE cuando el usuario se conecta
-- - WebSocket establece is_online=FALSE cuando el usuario se desconecta
-- - last_seen se actualiza automáticamente con ON UPDATE CURRENT_TIMESTAMP
-- - Frontend muestra indicador verde si is_online=TRUE
-- - Frontend muestra "última vez: X" usando last_seen si is_online=FALSE
--

CREATE TABLE IF NOT EXISTS `user_online_status` (
  `user_id` varchar(36) NOT NULL COMMENT 'ID del usuario (FK hacia users.id)',
  `is_online` tinyint(1) NOT NULL DEFAULT 0 COMMENT 'TRUE si el usuario está conectado, FALSE si no',
  `last_seen` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Timestamp de última vez que el usuario estuvo en línea',
  
  -- Llave primaria
  PRIMARY KEY (`user_id`),
  
  -- Índice para consultas de usuarios en línea
  INDEX `idx_is_online` (`is_online`),
  
  -- Índice para ordenar por última vez visto
  INDEX `idx_last_seen` (`last_seen`),
  
  -- Llave foránea con CASCADE DELETE
  CONSTRAINT `fk_user_online_status_user` 
    FOREIGN KEY (`user_id`) 
    REFERENCES `users`(`id`) 
    ON DELETE CASCADE
  
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='Almacena el estado de conexión y última vez visto de los usuarios para el sistema de chat';

-- --------------------------------------------------------
-- Procedimientos almacenados para gestión de estado en línea
-- --------------------------------------------------------

DELIMITER $$

-- Procedimiento para marcar usuario como conectado
-- Parámetros:
--   user_id_param: ID del usuario que se conectó
-- Acción: Inserta o actualiza el registro marcando al usuario como en línea
DROP PROCEDURE IF EXISTS `SetUserOnline`$$
CREATE PROCEDURE `SetUserOnline`(
    IN user_id_param VARCHAR(36)
)
BEGIN
    INSERT INTO user_online_status (user_id, is_online, last_seen)
    VALUES (user_id_param, TRUE, CURRENT_TIMESTAMP)
    ON DUPLICATE KEY UPDATE 
        is_online = TRUE,
        last_seen = CURRENT_TIMESTAMP;
END$$

-- Procedimiento para marcar usuario como desconectado
-- Parámetros:
--   user_id_param: ID del usuario que se desconectó
-- Acción: Actualiza el registro marcando al usuario como offline y actualiza last_seen
DROP PROCEDURE IF EXISTS `SetUserOffline`$$
CREATE PROCEDURE `SetUserOffline`(
    IN user_id_param VARCHAR(36)
)
BEGIN
    UPDATE user_online_status
    SET is_online = FALSE,
        last_seen = CURRENT_TIMESTAMP
    WHERE user_id = user_id_param;
END$$

-- Procedimiento para obtener estado en línea de un usuario
-- Parámetros:
--   user_id_param: ID del usuario
-- Retorna: Estado de conexión (is_online, last_seen)
DROP PROCEDURE IF EXISTS `GetUserOnlineStatus`$$
CREATE PROCEDURE `GetUserOnlineStatus`(
    IN user_id_param VARCHAR(36)
)
BEGIN
    SELECT 
        user_id,
        is_online,
        last_seen,
        CASE 
            WHEN is_online = TRUE THEN 'En línea'
            WHEN TIMESTAMPDIFF(MINUTE, last_seen, CURRENT_TIMESTAMP) < 5 THEN 'Hace un momento'
            WHEN TIMESTAMPDIFF(MINUTE, last_seen, CURRENT_TIMESTAMP) < 60 THEN CONCAT('Hace ', TIMESTAMPDIFF(MINUTE, last_seen, CURRENT_TIMESTAMP), ' minutos')
            WHEN TIMESTAMPDIFF(HOUR, last_seen, CURRENT_TIMESTAMP) < 24 THEN CONCAT('Hace ', TIMESTAMPDIFF(HOUR, last_seen, CURRENT_TIMESTAMP), ' horas')
            WHEN TIMESTAMPDIFF(DAY, last_seen, CURRENT_TIMESTAMP) = 1 THEN 'Ayer'
            ELSE CONCAT('Hace ', TIMESTAMPDIFF(DAY, last_seen, CURRENT_TIMESTAMP), ' días')
        END AS status_text
    FROM user_online_status
    WHERE user_id = user_id_param;
END$$

-- Procedimiento para obtener amigos en línea de un usuario
-- Parámetros:
--   user_id_param: ID del usuario
-- Retorna: Lista de amigos que están en línea actualmente
DROP PROCEDURE IF EXISTS `GetOnlineFriends`$$
CREATE PROCEDURE `GetOnlineFriends`(
    IN user_id_param VARCHAR(36)
)
BEGIN
    SELECT 
        u.id,
        u.email,
        u.full_name,
        u.program,
        u.profile_image_url,
        uos.is_online,
        uos.last_seen
    FROM friendships f
    INNER JOIN users u ON (
        CASE 
            WHEN f.user_id_1 = user_id_param THEN u.id = f.user_id_2
            WHEN f.user_id_2 = user_id_param THEN u.id = f.user_id_1
        END
    )
    LEFT JOIN user_online_status uos ON u.id = uos.user_id
    WHERE (f.user_id_1 = user_id_param OR f.user_id_2 = user_id_param)
      AND uos.is_online = TRUE
    ORDER BY u.full_name ASC;
END$$

DELIMITER ;

-- --------------------------------------------------------
-- Vista para facilitar consultas de estado en línea de amigos
-- --------------------------------------------------------

CREATE OR REPLACE VIEW `friends_with_online_status` AS
SELECT 
    f.id AS friendship_id,
    f.user_id_1,
    f.user_id_2,
    f.created_at AS friends_since,
    u1.full_name AS user1_name,
    u1.email AS user1_email,
    u1.profile_image_url AS user1_image,
    COALESCE(uos1.is_online, FALSE) AS user1_online,
    uos1.last_seen AS user1_last_seen,
    u2.full_name AS user2_name,
    u2.email AS user2_email,
    u2.profile_image_url AS user2_image,
    COALESCE(uos2.is_online, FALSE) AS user2_online,
    uos2.last_seen AS user2_last_seen
FROM friendships f
INNER JOIN users u1 ON f.user_id_1 = u1.id
INNER JOIN users u2 ON f.user_id_2 = u2.id
LEFT JOIN user_online_status uos1 ON u1.id = uos1.user_id
LEFT JOIN user_online_status uos2 ON u2.id = uos2.user_id;

-- --------------------------------------------------------
-- Comentarios de implementación
-- --------------------------------------------------------
--
-- IMPORTANTE: Gestión del estado en línea
--
-- 1. Conexión WebSocket:
--    - Cuando un usuario establece conexión WebSocket, llamar SetUserOnline(user_id)
--    - Esto marca al usuario como en línea y actualiza last_seen
--
-- 2. Desconexión WebSocket:
--    - Cuando un usuario cierra conexión, llamar SetUserOffline(user_id)
--    - Esto marca al usuario como offline y actualiza last_seen al momento de desconexión
--
-- 3. Heartbeat:
--    - Enviar heartbeat cada 30 segundos para mantener conexión activa
--    - Si no se recibe heartbeat por 60 segundos, considerar desconectado
--
-- 4. Privacidad:
--    - Respetar configuración de privacidad del usuario (implementar en backend)
--    - Si el usuario ocultó su estado, retornar siempre is_online=FALSE
--
-- 5. Consultas eficientes:
--    - Usar la vista friends_with_online_status para obtener amigos con estado
--    - Usar procedimiento GetOnlineFriends para filtrar solo los que están en línea
--
-- Ejemplo de uso en OnlineStatusService.java:
--   public void userConnected(String userId, String sessionId) {
--       jdbcTemplate.call(new SimpleCallableStatement("CALL SetUserOnline(?)", userId));
--       broadcastStatusChange(userId, true);
--   }
--
-- Ejemplo de uso en WebSocket disconnect listener:
--   public void handleDisconnect(String userId) {
--       jdbcTemplate.call(new SimpleCallableStatement("CALL SetUserOffline(?)", userId));
--       broadcastStatusChange(userId, false);
--   }
--
-- ========================================================================
-- FIN DE MIGRACIÓN: Create User Online Status Table
-- ========================================================================
