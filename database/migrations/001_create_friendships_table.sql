-- ========================================================================
-- MIGRATION: Create Friendships Table
-- Description: Creates the friendships table to store bidirectional friendship
--              relationships between users in UniWay
-- Requirements: 1.1, 1.3, 3.1
-- Author: UniWay Development Team
-- Date: 2025-01-XX
-- ========================================================================

USE uniway_db;

-- --------------------------------------------------------
-- Estructura de tabla para la tabla `friendships`
-- --------------------------------------------------------
--
-- Esta tabla almacena relaciones de amistad bidireccionales entre usuarios.
-- Características clave:
-- - Bidireccionalidad: Si user_id_1 es amigo de user_id_2, entonces user_id_2 es amigo de user_id_1
-- - Prevención de duplicados: La constraint UNIQUE garantiza que solo exista una fila por par de usuarios
-- - Orden normalizado: user_id_1 siempre contiene el ID menor para evitar duplicados (A-B vs B-A)
-- - Integridad referencial: CASCADE DELETE elimina amistades si un usuario es eliminado
--

CREATE TABLE IF NOT EXISTS `friendships` (
  `id` varchar(36) NOT NULL COMMENT 'UUID único de la relación de amistad',
  `user_id_1` varchar(36) NOT NULL COMMENT 'ID del primer usuario (debe ser menor que user_id_2)',
  `user_id_2` varchar(36) NOT NULL COMMENT 'ID del segundo usuario (debe ser mayor que user_id_1)',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Fecha cuando se aceptó la solicitud de amistad',
  
  -- Llave primaria
  PRIMARY KEY (`id`),
  
  -- Constraint única para prevenir duplicados
  -- Usa LEAST y GREATEST para garantizar orden consistente
  UNIQUE KEY `unique_friendship` (
    LEAST(`user_id_1`, `user_id_2`), 
    GREATEST(`user_id_1`, `user_id_2`)
  ),
  
  -- Índices para consultas eficientes
  INDEX `idx_user1` (`user_id_1`),
  INDEX `idx_user2` (`user_id_2`),
  INDEX `idx_created_at` (`created_at`),
  
  -- Índice compuesto para consultas de verificación de amistad
  INDEX `idx_friendship_pair` (`user_id_1`, `user_id_2`),
  
  -- Llaves foráneas con CASCADE DELETE
  FOREIGN KEY (`user_id_1`) REFERENCES `users`(`id`) ON DELETE CASCADE,
  FOREIGN KEY (`user_id_2`) REFERENCES `users`(`id`) ON DELETE CASCADE,
  
  -- Constraint CHECK para garantizar que user_id_1 sea diferente de user_id_2
  -- (previene que un usuario se agregue a sí mismo como amigo)
  CHECK (`user_id_1` <> `user_id_2`)
  
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='Almacena relaciones de amistad bidireccionales entre usuarios';

-- --------------------------------------------------------
-- Procedimientos almacenados para gestión de amistades
-- --------------------------------------------------------

DELIMITER $$

-- Procedimiento para verificar si dos usuarios son amigos
-- Parámetros:
--   user1_id: ID del primer usuario
--   user2_id: ID del segundo usuario
-- Retorna: 1 si son amigos, 0 si no lo son
DROP PROCEDURE IF EXISTS `AreFriends`$$
CREATE PROCEDURE `AreFriends`(
    IN user1_id VARCHAR(36),
    IN user2_id VARCHAR(36)
)
BEGIN
    SELECT COUNT(*) > 0 AS are_friends
    FROM friendships
    WHERE (user_id_1 = LEAST(user1_id, user2_id) AND user_id_2 = GREATEST(user1_id, user2_id))
       OR (user_id_1 = LEAST(user1_id, user2_id) AND user_id_2 = GREATEST(user1_id, user2_id));
END$$

-- Procedimiento para obtener todos los amigos de un usuario
-- Parámetros:
--   user_id_param: ID del usuario
-- Retorna: Lista de usuarios que son amigos con información completa
DROP PROCEDURE IF EXISTS `GetUserFriends`$$
CREATE PROCEDURE `GetUserFriends`(
    IN user_id_param VARCHAR(36)
)
BEGIN
    SELECT 
        u.id,
        u.email,
        u.full_name,
        u.program,
        u.profile_image_url,
        f.created_at AS friends_since
    FROM friendships f
    INNER JOIN users u ON (
        CASE 
            WHEN f.user_id_1 = user_id_param THEN u.id = f.user_id_2
            WHEN f.user_id_2 = user_id_param THEN u.id = f.user_id_1
        END
    )
    WHERE f.user_id_1 = user_id_param OR f.user_id_2 = user_id_param
    ORDER BY u.full_name ASC;
END$$

-- Procedimiento para contar amigos de un usuario
-- Parámetros:
--   user_id_param: ID del usuario
-- Retorna: Número total de amigos
DROP PROCEDURE IF EXISTS `GetFriendCount`$$
CREATE PROCEDURE `GetFriendCount`(
    IN user_id_param VARCHAR(36)
)
BEGIN
    SELECT COUNT(*) AS friend_count
    FROM friendships
    WHERE user_id_1 = user_id_param OR user_id_2 = user_id_param;
END$$

DELIMITER ;

-- --------------------------------------------------------
-- Vista para facilitar consultas de amistades
-- --------------------------------------------------------

CREATE OR REPLACE VIEW `friendships_normalized` AS
SELECT 
    f.id,
    f.user_id_1,
    f.user_id_2,
    f.created_at,
    u1.full_name AS user1_name,
    u1.email AS user1_email,
    u1.profile_image_url AS user1_image,
    u2.full_name AS user2_name,
    u2.email AS user2_email,
    u2.profile_image_url AS user2_image
FROM friendships f
INNER JOIN users u1 ON f.user_id_1 = u1.id
INNER JOIN users u2 ON f.user_id_2 = u2.id;

-- --------------------------------------------------------
-- Comentarios de implementación
-- --------------------------------------------------------
--
-- IMPORTANTE: Garantizar orden consistente en la aplicación
-- Al crear una amistad desde el backend, SIEMPRE usar:
--   user_id_1 = LEAST(userId1, userId2)
--   user_id_2 = GREATEST(userId1, userId2)
--
-- Esto garantiza que solo exista una fila por par de usuarios y
-- simplifica las consultas de verificación de amistad.
--
-- Ejemplo de inserción correcta:
--   INSERT INTO friendships (id, user_id_1, user_id_2)
--   VALUES (
--     UUID(),
--     LEAST('user-a-id', 'user-b-id'),
--     GREATEST('user-a-id', 'user-b-id')
--   );
--
-- Ejemplo de consulta correcta:
--   SELECT * FROM friendships
--   WHERE (user_id_1 = LEAST(?, ?) AND user_id_2 = GREATEST(?, ?));
--
-- ========================================================================
-- FIN DE MIGRACIÓN: Create Friendships Table
-- ========================================================================
