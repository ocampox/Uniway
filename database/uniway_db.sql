-- ============================================================================
-- UniWay - Script Unificado de Base de Datos (MySQL 8.0+ / MariaDB 10.4+)
-- Institución Universitaria Pascual Bravo
-- ============================================================================
-- Incluye el esquema completo y alineado 1 a 1 con las entidades JPA del backend:
--   1. Usuarios y códigos de verificación OTP (users, verification_codes)
--   2. Foro estudiantil, comentarios, reacciones y moderación
--      (posts, comments, reactions, moderation_logs)
--   3. Recomendaciones de profesores con calificación 1-5 estrellas
--      (student_teachers, teacher_recommendation_reactions)
--   4. Red de amigos y solicitudes de amistad (friendships, friend_requests)
--   5. Chat 1 a 1 en tiempo real y presencia en línea
--      (chat_messages, user_online_status)
--   6. Datos semilla iniciales, vistas, triggers, funciones y procedimientos
-- ============================================================================

CREATE DATABASE IF NOT EXISTS `uniway_db`
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_general_ci;

USE `uniway_db`;

SET SQL_MODE = "NO_AUTO_VALUE_ON_ZERO";
SET time_zone = "+00:00";
SET NAMES utf8mb4;

-- ============================================================================
-- 1. USUARIOS Y VERIFICACIÓN POR CORREO
-- ============================================================================

CREATE TABLE IF NOT EXISTS `users` (
  `id` varchar(36) NOT NULL COMMENT 'UUID único del usuario',
  `email` varchar(255) NOT NULL COMMENT 'Correo institucional (@pascualbravo.edu.co)',
  `password_hash` varchar(255) NOT NULL COMMENT 'Contraseña encriptada con BCrypt',
  `role` enum('STUDENT','ADMINISTRATION') NOT NULL COMMENT 'Rol: STUDENT o ADMINISTRATION',
  `full_name` varchar(255) NOT NULL COMMENT 'Nombre completo del usuario',
  `student_id` varchar(50) DEFAULT NULL COMMENT 'Código / carnet estudiantil',
  `program` varchar(255) DEFAULT NULL COMMENT 'Programa académico',
  `profile_image_url` varchar(500) DEFAULT NULL COMMENT 'URL de foto de perfil o carnet',
  `phone` varchar(20) DEFAULT NULL,
  `address` text DEFAULT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT 1,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
  `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_users_email` (`email`),
  UNIQUE KEY `uk_users_student_id` (`student_id`),
  KEY `idx_users_full_name` (`full_name`),
  KEY `idx_users_program` (`program`),
  KEY `idx_users_active` (`is_active`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='Usuarios registrados en la plataforma UniWay';

CREATE TABLE IF NOT EXISTS `verification_codes` (
  `id` varchar(36) NOT NULL COMMENT 'UUID del registro de código OTP',
  `email` varchar(255) NOT NULL COMMENT 'Correo destinatario del código',
  `code` varchar(6) NOT NULL COMMENT 'Código numérico de 6 dígitos',
  `expires_at` datetime(6) NOT NULL COMMENT 'Fecha de expiración (10 minutos)',
  `is_used` tinyint(1) NOT NULL DEFAULT 0 COMMENT 'Indica si el código ya fue consumido',
  `created_at` datetime(6) NOT NULL DEFAULT current_timestamp(6),
  PRIMARY KEY (`id`),
  KEY `idx_verification_email_code` (`email`, `code`),
  KEY `idx_verification_expires` (`expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='Códigos OTP temporales para verificación de registro y recuperación de clave';

-- ============================================================================
-- 2. FORO ESTUDIANTIL, COMENTARIOS, REACCIONES Y MODERACIÓN
-- ============================================================================

CREATE TABLE IF NOT EXISTS `posts` (
  `id` varchar(36) NOT NULL,
  `author_id` varchar(36) NOT NULL,
  `content` text NOT NULL,
  `post_type` enum('GENERAL','NEWS','ALERT','ANNOUNCEMENT') DEFAULT 'GENERAL',
  `priority` enum('LOW','NORMAL','HIGH','URGENT') DEFAULT 'NORMAL',
  `is_pinned` tinyint(1) DEFAULT 0,
  `is_alert` tinyint(1) DEFAULT 0,
  `is_approved` tinyint(1) DEFAULT 1,
  `like_count` int(11) DEFAULT 0,
  `dislike_count` int(11) DEFAULT 0,
  `comment_count` int(11) DEFAULT 0,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
  `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`id`),
  KEY `idx_posts_author_id` (`author_id`),
  KEY `idx_posts_type` (`post_type`),
  KEY `idx_posts_priority` (`priority`),
  KEY `idx_posts_created_at` (`created_at`),
  KEY `idx_posts_is_pinned` (`is_pinned`),
  KEY `idx_posts_approved_created` (`is_approved`, `created_at`),
  KEY `idx_posts_pinned_priority` (`is_pinned`, `priority`),
  CONSTRAINT `fk_posts_author` FOREIGN KEY (`author_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='Publicaciones del foro estudiantil';

CREATE TABLE IF NOT EXISTS `comments` (
  `id` varchar(36) NOT NULL,
  `post_id` varchar(36) NOT NULL,
  `author_id` varchar(36) NOT NULL,
  `content` text NOT NULL,
  `is_approved` tinyint(1) DEFAULT 1,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
  `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`id`),
  KEY `idx_comments_post_id` (`post_id`),
  KEY `idx_comments_author_id` (`author_id`),
  KEY `idx_comments_created_at` (`created_at`),
  CONSTRAINT `fk_comments_post` FOREIGN KEY (`post_id`) REFERENCES `posts` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_comments_author` FOREIGN KEY (`author_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='Comentarios asociados a las publicaciones del foro';

CREATE TABLE IF NOT EXISTS `reactions` (
  `id` varchar(36) NOT NULL,
  `post_id` varchar(36) NOT NULL,
  `user_id` varchar(36) NOT NULL,
  `type` enum('LIKE','DISLIKE') NOT NULL COMMENT 'Columna mapeada por la entidad JPA Reaction',
  `reaction_type` enum('LIKE','DISLIKE') DEFAULT NULL COMMENT 'Columna opcional de compatibilidad histórica',
  `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
  PRIMARY KEY (`id`),
  UNIQUE KEY `unique_user_post_reaction` (`user_id`, `post_id`),
  KEY `idx_reactions_post_id` (`post_id`),
  KEY `idx_reactions_user_id` (`user_id`),
  KEY `idx_reactions_post_type` (`post_id`, `type`),
  CONSTRAINT `fk_reactions_post` FOREIGN KEY (`post_id`) REFERENCES `posts` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_reactions_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='Reacciones toggle (LIKE/DISLIKE) de usuarios sobre publicaciones';

CREATE TABLE IF NOT EXISTS `moderation_logs` (
  `id` varchar(36) NOT NULL,
  `moderator_id` varchar(36) NOT NULL,
  `target_type` enum('POST','COMMENT') NOT NULL,
  `target_id` varchar(36) NOT NULL,
  `action` enum('APPROVE','REJECT','DELETE','PIN','UNPIN') NOT NULL,
  `reason` text DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
  PRIMARY KEY (`id`),
  KEY `idx_moderation_moderator_id` (`moderator_id`),
  KEY `idx_moderation_target` (`target_type`, `target_id`),
  KEY `idx_moderation_created_at` (`created_at`),
  CONSTRAINT `fk_moderation_moderator` FOREIGN KEY (`moderator_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='Registro de auditoría para acciones de moderación';

-- ============================================================================
-- 3. SISTEMA DE RECOMENDACIONES DE PROFESORES (CON RATING 1-5 ESTRELLAS)
-- ============================================================================

CREATE TABLE IF NOT EXISTS `student_teachers` (
  `id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `teacher_name` varchar(255) NOT NULL COMMENT 'Nombre completo del docente',
  `subject` varchar(255) NOT NULL COMMENT 'Asignatura cursada',
  `semester` varchar(50) DEFAULT NULL,
  `year` int(11) DEFAULT NULL,
  `reference` text DEFAULT NULL COMMENT 'Reseña y recomendación del estudiante',
  `rating` int(11) DEFAULT NULL COMMENT 'Calificación de 1 a 5 estrellas',
  `is_active` tinyint(1) DEFAULT 1,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
  `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_student_teacher_subject_semester` (`student_id`, `teacher_name`(50), `subject`(50), `semester`),
  KEY `idx_st_student_id` (`student_id`),
  KEY `idx_st_teacher_name` (`teacher_name`),
  KEY `idx_st_subject` (`subject`),
  KEY `idx_st_rating` (`rating`),
  KEY `idx_st_is_active` (`is_active`),
  KEY `idx_st_active_created` (`is_active`, `created_at`),
  KEY `idx_st_subject_active` (`subject`, `is_active`),
  KEY `idx_st_teacher_subject` (`teacher_name`, `subject`),
  KEY `idx_st_rating_active` (`rating`, `is_active`),
  CONSTRAINT `fk_student_teachers_student` FOREIGN KEY (`student_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_rating_range` CHECK (`rating` IS NULL OR (`rating` >= 1 AND `rating` <= 5))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='Recomendaciones y calificaciones de profesores';

CREATE TABLE IF NOT EXISTS `teacher_recommendation_reactions` (
  `id` varchar(36) NOT NULL,
  `recommendation_id` varchar(36) NOT NULL,
  `user_id` varchar(36) NOT NULL,
  `reaction_type` enum('LIKE','DISLIKE') NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
  `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`id`),
  UNIQUE KEY `unique_user_recommendation` (`user_id`, `recommendation_id`),
  KEY `idx_trr_recommendation_id` (`recommendation_id`),
  KEY `idx_trr_user_id` (`user_id`),
  KEY `idx_trr_reaction_type` (`reaction_type`),
  KEY `idx_trr_created_at` (`created_at`),
  CONSTRAINT `fk_trr_recommendation` FOREIGN KEY (`recommendation_id`) REFERENCES `student_teachers` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_trr_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='Reacciones (likes/dislikes) sobre recomendaciones de profesores';

-- ============================================================================
-- 4. SISTEMA DE AMISTADES Y SOLICITUDES DE AMISTAD
-- ============================================================================

CREATE TABLE IF NOT EXISTS `friendships` (
  `id` varchar(36) NOT NULL COMMENT 'UUID único de la relación de amistad',
  `user_id_1` varchar(36) NOT NULL COMMENT 'ID normalizado menor (user_id_1 < user_id_2)',
  `user_id_2` varchar(36) NOT NULL COMMENT 'ID normalizado mayor (user_id_1 < user_id_2)',
  `created_at` timestamp NOT NULL DEFAULT current_timestamp() COMMENT 'Fecha en que se estableció la amistad',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_friendship_pair` (`user_id_1`, `user_id_2`),
  KEY `idx_friendship_user1` (`user_id_1`),
  KEY `idx_friendship_user2` (`user_id_2`),
  KEY `idx_friendship_created` (`created_at`),
  CONSTRAINT `fk_friendship_user1` FOREIGN KEY (`user_id_1`) REFERENCES `users` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_friendship_user2` FOREIGN KEY (`user_id_2`) REFERENCES `users` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_friendship_order` CHECK (`user_id_1` < `user_id_2`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='Relaciones de amistad bidireccionales normalizadas entre usuarios';

CREATE TABLE IF NOT EXISTS `friend_requests` (
  `id` varchar(36) NOT NULL COMMENT 'UUID único de la solicitud de amistad',
  `sender_id` varchar(36) NOT NULL COMMENT 'ID del usuario remitente',
  `receiver_id` varchar(36) NOT NULL COMMENT 'ID del usuario destinatario',
  `status` enum('PENDING','ACCEPTED','REJECTED','EXPIRED') NOT NULL DEFAULT 'PENDING' COMMENT 'Estado de la solicitud',
  `is_ignored` tinyint(1) NOT NULL DEFAULT 0 COMMENT 'TRUE si el receptor ocultó la solicitud sin rechazarla',
  `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
  `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`id`),
  UNIQUE KEY `unique_request` (`sender_id`, `receiver_id`),
  KEY `idx_receiver_status` (`receiver_id`, `status`),
  KEY `idx_sender` (`sender_id`),
  KEY `idx_friend_request_created` (`created_at`),
  CONSTRAINT `fk_friend_request_sender` FOREIGN KEY (`sender_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_friend_request_receiver` FOREIGN KEY (`receiver_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_friend_request_different_users` CHECK (`sender_id` <> `receiver_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='Solicitudes de amistad con soporte de ocultamiento y expiración a 30 días';

-- ============================================================================
-- 5. SISTEMA DE CHAT 1 A 1 EN TIEMPO REAL Y ESTADO EN LÍNEA
-- ============================================================================

CREATE TABLE IF NOT EXISTS `chat_messages` (
  `id` varchar(36) NOT NULL COMMENT 'UUID único del mensaje',
  `sender_id` varchar(36) NOT NULL COMMENT 'ID del usuario remitente',
  `receiver_id` varchar(36) NOT NULL COMMENT 'ID del usuario destinatario',
  `content` text NOT NULL COMMENT 'Contenido del mensaje (máximo 1000 caracteres)',
  `sent_at` timestamp NOT NULL DEFAULT current_timestamp() COMMENT 'Fecha y hora de envío',
  `delivered_at` timestamp NULL DEFAULT NULL COMMENT 'Fecha y hora de entrega',
  `read_at` timestamp NULL DEFAULT NULL COMMENT 'Fecha y hora de lectura',
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT 'Eliminación lógica global',
  `deleted_by_sender` tinyint(1) NOT NULL DEFAULT 0 COMMENT 'Eliminación unilateral para el remitente',
  `deleted_by_receiver` tinyint(1) NOT NULL DEFAULT 0 COMMENT 'Eliminación unilateral para el destinatario',
  PRIMARY KEY (`id`),
  KEY `idx_conversation` (`sender_id`, `receiver_id`, `sent_at`),
  KEY `idx_unread` (`receiver_id`, `read_at`),
  KEY `idx_chat_receiver_sent` (`receiver_id`, `sent_at`),
  KEY `idx_chat_unread_sender` (`receiver_id`, `read_at`, `sender_id`),
  CONSTRAINT `fk_chat_message_sender` FOREIGN KEY (`sender_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_chat_message_receiver` FOREIGN KEY (`receiver_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='Mensajes privados de chat 1 a 1 entre amigos con recibos de lectura y borrado unilateral';

CREATE TABLE IF NOT EXISTS `user_online_status` (
  `user_id` varchar(36) NOT NULL COMMENT 'ID del usuario (PK y FK a users.id)',
  `is_online` tinyint(1) NOT NULL DEFAULT 0 COMMENT 'TRUE cuando mantiene sesión WebSocket activa',
  `last_seen` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp() COMMENT 'Última actividad registrada',
  `hide_online_status` tinyint(1) NOT NULL DEFAULT 0 COMMENT 'Preferencia de privacidad para ocultar presencia',
  PRIMARY KEY (`user_id`),
  KEY `idx_online_status_is_online` (`is_online`),
  KEY `idx_online_status_last_seen` (`last_seen`),
  CONSTRAINT `fk_online_status_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='Estado de conexión en tiempo real y última conexión por usuario';

-- ============================================================================
-- 6. DATOS INICIALES DE REFERENCIA (SEED DATA IDEMPOTENTE)
-- ============================================================================

INSERT IGNORE INTO `users` (`id`, `email`, `password_hash`, `role`, `full_name`, `student_id`, `program`, `profile_image_url`, `phone`, `address`, `is_active`, `created_at`, `updated_at`) VALUES
('1a29067c-7c87-4872-a628-a13b2b44ae22', 'alejandro.ocampo751@pascualbravo.edu.co', '$2a$10$vxFqW3xE6F6BAyyC9Buoau3XEToRGjHoYQU9.z3ErFQhGnCkUZivi', 'ADMINISTRATION', 'Alejandro Ocampo', 'TL 1758687878987', 'Ingeniería de Software', NULL, NULL, NULL, 1, '2025-09-24 04:24:39', '2025-09-24 04:24:39'),
('e0b3ca24-4b5d-4c17-a940-d67843d7be83', 'juan.perez822@pascualbravo.edu.co', '$2a$10$8c6IWbUalYSlbrN/.HX0uuELpHaYi1QQboLxGTCUF0trkNlwFkWV2', 'STUDENT', 'Juan David Perez', 'TL 1759447943959', 'Ingeniería de Software', NULL, NULL, NULL, 1, '2025-10-02 23:32:27', '2025-10-02 23:32:27');

INSERT IGNORE INTO `posts` (`id`, `author_id`, `content`, `post_type`, `priority`, `is_pinned`, `is_alert`, `is_approved`, `like_count`, `dislike_count`, `comment_count`, `created_at`, `updated_at`) VALUES
('5304da5c-b416-4ab0-b8a4-f0cacd8f78d2', 'e0b3ca24-4b5d-4c17-a940-d67843d7be83', 'Este es un post nuevo', 'GENERAL', 'NORMAL', 0, 0, 1, 1, 0, 0, '2025-10-03 00:24:05', '2025-10-03 01:08:18'),
('a69382b1-812d-41ce-88f9-0d664d32c3e7', '1a29067c-7c87-4872-a628-a13b2b44ae22', 'Este es El primer post de prueba.', 'GENERAL', 'NORMAL', 0, 0, 1, 1, 0, 1, '2025-09-24 05:00:20', '2025-10-03 00:39:13');

INSERT IGNORE INTO `comments` (`id`, `post_id`, `author_id`, `content`, `is_approved`, `created_at`, `updated_at`) VALUES
('5da10c06-ebdf-4ef6-b58f-2a5e7823a7a1', 'a69382b1-812d-41ce-88f9-0d664d32c3e7', 'e0b3ca24-4b5d-4c17-a940-d67843d7be83', 'Interesante modificado 3', 1, '2025-10-03 00:39:13', '2025-10-03 01:38:45');

INSERT IGNORE INTO `student_teachers` (`id`, `student_id`, `teacher_name`, `subject`, `semester`, `year`, `reference`, `rating`, `is_active`, `created_at`, `updated_at`) VALUES
('155b8724-d247-48fc-ad7a-381f7f7023b5', '1a29067c-7c87-4872-a628-a13b2b44ae22', 'Juan Carlos Perez', 'Matematicas', '2024-2', 2024, 'Lo recomiendo porque es mero Bien.', 5, 1, '2025-10-02 22:44:09', '2025-10-03 00:33:50'),
('1800fe4e-0038-4a89-bf90-eb71be89b29f', '1a29067c-7c87-4872-a628-a13b2b44ae22', 'Maria Carmona', 'Filosofia', '2024-2', 2024, 'La recomiendo porque si.', 4, 1, '2025-10-02 23:29:36', '2025-10-03 00:33:47'),
('d87e232f-76bc-49ec-96eb-c04dfe3ea7fc', 'e0b3ca24-4b5d-4c17-a940-d67843d7be83', 'Felipe Mendez', 'Programacion 3', '2025-2', 2025, 'Lo recomiendo porque ensena Bien.', 5, 1, '2025-10-03 00:22:49', '2025-10-03 01:40:45');

INSERT IGNORE INTO `user_online_status` (`user_id`, `is_online`, `hide_online_status`) VALUES
('1a29067c-7c87-4872-a628-a13b2b44ae22', 0, 0),
('e0b3ca24-4b5d-4c17-a940-d67843d7be83', 0, 0);

-- ============================================================================
-- 7. VISTAS DE CONSULTA OPTIMIZADA
-- ============================================================================

CREATE OR REPLACE VIEW `post_with_author` AS
SELECT
    p.id,
    p.author_id,
    p.content,
    p.post_type,
    p.priority,
    p.is_pinned,
    p.is_alert,
    p.is_approved,
    p.created_at,
    p.updated_at,
    u.full_name AS author_name,
    u.role AS author_role,
    u.profile_image_url AS author_image,
    COUNT(DISTINCT CASE WHEN COALESCE(r.type, r.reaction_type) = 'LIKE' THEN r.id END) AS like_count,
    COUNT(DISTINCT CASE WHEN COALESCE(r.type, r.reaction_type) = 'DISLIKE' THEN r.id END) AS dislike_count,
    COUNT(DISTINCT c.id) AS comment_count
FROM posts p
JOIN users u ON p.author_id = u.id
LEFT JOIN reactions r ON p.id = r.post_id
LEFT JOIN comments c ON p.id = c.post_id AND c.is_approved = 1
WHERE p.is_approved = 1
GROUP BY p.id;

CREATE OR REPLACE VIEW `teacher_recommendations_with_reactions` AS
SELECT
    st.id,
    st.student_id,
    st.teacher_name,
    st.subject,
    st.semester,
    st.year,
    st.reference,
    st.rating,
    st.is_active,
    st.created_at,
    st.updated_at,
    u.full_name AS student_name,
    u.email AS student_email,
    u.role AS student_role,
    COUNT(DISTINCT CASE WHEN trr.reaction_type = 'LIKE' THEN trr.id END) AS like_count,
    COUNT(DISTINCT CASE WHEN trr.reaction_type = 'DISLIKE' THEN trr.id END) AS dislike_count,
    COUNT(DISTINCT trr.id) AS total_reactions
FROM student_teachers st
JOIN users u ON st.student_id = u.id
LEFT JOIN teacher_recommendation_reactions trr ON st.id = trr.recommendation_id
WHERE st.is_active = 1
GROUP BY st.id;

CREATE OR REPLACE VIEW `friendships_with_details` AS
SELECT
    f.id AS friendship_id,
    f.user_id_1,
    f.user_id_2,
    f.created_at AS friendship_date,
    u1.full_name AS user1_name,
    u1.email AS user1_email,
    u1.program AS user1_program,
    u1.profile_image_url AS user1_image,
    CASE WHEN COALESCE(os1.hide_online_status, 0) = 1 THEN 0 ELSE COALESCE(os1.is_online, 0) END AS user1_online,
    os1.last_seen AS user1_last_seen,
    u2.full_name AS user2_name,
    u2.email AS user2_email,
    u2.program AS user2_program,
    u2.profile_image_url AS user2_image,
    CASE WHEN COALESCE(os2.hide_online_status, 0) = 1 THEN 0 ELSE COALESCE(os2.is_online, 0) END AS user2_online,
    os2.last_seen AS user2_last_seen
FROM friendships f
JOIN users u1 ON f.user_id_1 = u1.id
JOIN users u2 ON f.user_id_2 = u2.id
LEFT JOIN user_online_status os1 ON f.user_id_1 = os1.user_id
LEFT JOIN user_online_status os2 ON f.user_id_2 = os2.user_id;

CREATE OR REPLACE VIEW `pending_friend_requests_with_details` AS
SELECT
    fr.id AS request_id,
    fr.sender_id,
    fr.receiver_id,
    fr.status,
    fr.is_ignored,
    fr.created_at,
    u_sender.full_name AS sender_name,
    u_sender.email AS sender_email,
    u_sender.program AS sender_program,
    u_sender.profile_image_url AS sender_image,
    u_receiver.full_name AS receiver_name,
    u_receiver.email AS receiver_email
FROM friend_requests fr
JOIN users u_sender ON fr.sender_id = u_sender.id
JOIN users u_receiver ON fr.receiver_id = u_receiver.id
WHERE fr.status = 'PENDING' AND fr.is_ignored = 0;

CREATE OR REPLACE VIEW `conversation_summaries` AS
SELECT
    LEAST(cm.sender_id, cm.receiver_id) AS user1_id,
    GREATEST(cm.sender_id, cm.receiver_id) AS user2_id,
    MAX(cm.sent_at) AS last_message_time,
    COUNT(*) AS total_messages,
    SUM(CASE WHEN cm.read_at IS NULL AND cm.receiver_id = LEAST(cm.sender_id, cm.receiver_id) AND cm.deleted_by_receiver = 0 THEN 1 ELSE 0 END) AS user1_unread_count,
    SUM(CASE WHEN cm.read_at IS NULL AND cm.receiver_id = GREATEST(cm.sender_id, cm.receiver_id) AND cm.deleted_by_receiver = 0 THEN 1 ELSE 0 END) AS user2_unread_count
FROM chat_messages cm
WHERE cm.is_deleted = 0
GROUP BY LEAST(cm.sender_id, cm.receiver_id), GREATEST(cm.sender_id, cm.receiver_id);

-- ============================================================================
-- 8. TRIGGERS DE AUDITORÍA Y SINCRONIZACIÓN
-- ============================================================================

DROP TRIGGER IF EXISTS `update_post_comment_count`;
DROP TRIGGER IF EXISTS `update_post_like_count`;
DROP TRIGGER IF EXISTS `update_recommendation_on_reaction_insert`;
DROP TRIGGER IF EXISTS `update_recommendation_on_reaction_update`;
DROP TRIGGER IF EXISTS `update_recommendation_on_reaction_delete`;
DROP TRIGGER IF EXISTS `after_friend_request_accepted`;

DELIMITER $$

CREATE TRIGGER `update_post_comment_count`
AFTER INSERT ON `comments`
FOR EACH ROW
BEGIN
    UPDATE posts
    SET updated_at = CURRENT_TIMESTAMP
    WHERE id = NEW.post_id;
END$$

CREATE TRIGGER `update_post_like_count`
AFTER INSERT ON `reactions`
FOR EACH ROW
BEGIN
    UPDATE posts
    SET updated_at = CURRENT_TIMESTAMP
    WHERE id = NEW.post_id;
END$$

CREATE TRIGGER `update_recommendation_on_reaction_insert`
AFTER INSERT ON `teacher_recommendation_reactions`
FOR EACH ROW
BEGIN
    UPDATE student_teachers
    SET updated_at = CURRENT_TIMESTAMP
    WHERE id = NEW.recommendation_id;
END$$

CREATE TRIGGER `update_recommendation_on_reaction_update`
AFTER UPDATE ON `teacher_recommendation_reactions`
FOR EACH ROW
BEGIN
    UPDATE student_teachers
    SET updated_at = CURRENT_TIMESTAMP
    WHERE id = NEW.recommendation_id;
END$$

CREATE TRIGGER `update_recommendation_on_reaction_delete`
AFTER DELETE ON `teacher_recommendation_reactions`
FOR EACH ROW
BEGIN
    UPDATE student_teachers
    SET updated_at = CURRENT_TIMESTAMP
    WHERE id = OLD.recommendation_id;
END$$

CREATE TRIGGER `after_friend_request_accepted`
AFTER UPDATE ON `friend_requests`
FOR EACH ROW
BEGIN
    IF NEW.status = 'ACCEPTED' AND OLD.status <> 'ACCEPTED' THEN
        INSERT IGNORE INTO friendships (id, user_id_1, user_id_2, created_at)
        VALUES (
            UUID(),
            LEAST(NEW.sender_id, NEW.receiver_id),
            GREATEST(NEW.sender_id, NEW.receiver_id),
            NOW()
        );
    END IF;
END$$

-- ============================================================================
-- 9. FUNCIONES Y PROCEDIMIENTOS ALMACENADOS
-- ============================================================================

-- -------------------- Foro --------------------

DROP PROCEDURE IF EXISTS `GetPostComments`$$
CREATE PROCEDURE `GetPostComments`(IN `post_id_param` VARCHAR(36))
BEGIN
    SELECT c.*, u.full_name AS author_name, u.role AS author_role
    FROM comments c
    JOIN users u ON c.author_id = u.id
    WHERE c.post_id = post_id_param AND c.is_approved = 1
    ORDER BY c.created_at ASC;
END$$

DROP PROCEDURE IF EXISTS `GetPostsByType`$$
CREATE PROCEDURE `GetPostsByType`(IN `post_type_param` VARCHAR(20))
BEGIN
    SELECT * FROM post_with_author
    WHERE post_type = post_type_param
    ORDER BY is_pinned DESC, created_at DESC;
END$$

DROP PROCEDURE IF EXISTS `GetUserPosts`$$
CREATE PROCEDURE `GetUserPosts`(IN `user_id_param` VARCHAR(36))
BEGIN
    SELECT * FROM post_with_author
    WHERE author_id = user_id_param
    ORDER BY created_at DESC;
END$$

-- -------------------- Recomendaciones de Profesores --------------------

DROP PROCEDURE IF EXISTS `GetRecommendationsWithUserReactions`$$
CREATE PROCEDURE `GetRecommendationsWithUserReactions`(IN `user_id_param` VARCHAR(36))
BEGIN
    SELECT
        tr.*,
        ur.reaction_type AS user_reaction
    FROM teacher_recommendations_with_reactions tr
    LEFT JOIN teacher_recommendation_reactions ur
        ON tr.id = ur.recommendation_id AND ur.user_id = user_id_param
    ORDER BY tr.created_at DESC;
END$$

DROP PROCEDURE IF EXISTS `GetUserRecommendations`$$
CREATE PROCEDURE `GetUserRecommendations`(IN `user_id_param` VARCHAR(36))
BEGIN
    SELECT * FROM teacher_recommendations_with_reactions
    WHERE student_id = user_id_param
    ORDER BY created_at DESC;
END$$

DROP PROCEDURE IF EXISTS `GetRecommendationStats`$$
CREATE PROCEDURE `GetRecommendationStats`(IN `user_id_param` VARCHAR(36))
BEGIN
    SELECT
        COUNT(DISTINCT st.id) AS my_recommendations_count,
        COALESCE(SUM(CASE WHEN trr.reaction_type = 'LIKE' THEN 1 ELSE 0 END), 0) AS my_total_likes_received,
        COALESCE(SUM(CASE WHEN trr.reaction_type = 'DISLIKE' THEN 1 ELSE 0 END), 0) AS my_total_dislikes_received,
        (SELECT COUNT(*) FROM student_teachers WHERE is_active = 1) AS total_recommendations_count,
        (SELECT COUNT(*) FROM teacher_recommendation_reactions) AS total_reactions_count
    FROM student_teachers st
    LEFT JOIN teacher_recommendation_reactions trr ON st.id = trr.recommendation_id
    WHERE st.student_id = user_id_param AND st.is_active = 1;
END$$

-- -------------------- Amistades --------------------

DROP FUNCTION IF EXISTS `check_friendship_exists`$$
CREATE FUNCTION `check_friendship_exists`(
    `p_user_id_1` VARCHAR(36),
    `p_user_id_2` VARCHAR(36)
) RETURNS TINYINT(1)
    READS SQL DATA
    DETERMINISTIC
BEGIN
    DECLARE friendship_count INT DEFAULT 0;
    SELECT COUNT(*) INTO friendship_count
    FROM friendships
    WHERE user_id_1 = LEAST(p_user_id_1, p_user_id_2)
      AND user_id_2 = GREATEST(p_user_id_1, p_user_id_2);
    RETURN friendship_count > 0;
END$$

DROP PROCEDURE IF EXISTS `create_friendship_normalized`$$
CREATE PROCEDURE `create_friendship_normalized`(
    IN `p_friendship_id` VARCHAR(36),
    IN `p_user_id_1` VARCHAR(36),
    IN `p_user_id_2` VARCHAR(36)
)
BEGIN
    INSERT IGNORE INTO friendships (id, user_id_1, user_id_2, created_at)
    VALUES (
        p_friendship_id,
        LEAST(p_user_id_1, p_user_id_2),
        GREATEST(p_user_id_1, p_user_id_2),
        NOW()
    );
END$$

DROP PROCEDURE IF EXISTS `AreFriends`$$
CREATE PROCEDURE `AreFriends`(
    IN `user1_id` VARCHAR(36),
    IN `user2_id` VARCHAR(36)
)
BEGIN
    SELECT COUNT(*) > 0 AS are_friends
    FROM friendships
    WHERE user_id_1 = LEAST(user1_id, user2_id)
      AND user_id_2 = GREATEST(user1_id, user2_id);
END$$

DROP PROCEDURE IF EXISTS `GetUserFriends`$$
CREATE PROCEDURE `GetUserFriends`(
    IN `user_id_param` VARCHAR(36)
)
BEGIN
    SELECT
        u.id,
        u.email,
        u.full_name,
        u.program,
        u.profile_image_url,
        f.created_at AS friends_since,
        CASE WHEN COALESCE(uos.hide_online_status, 0) = 1 THEN 0 ELSE COALESCE(uos.is_online, 0) END AS is_online,
        uos.last_seen
    FROM friendships f
    INNER JOIN users u ON (
        (f.user_id_1 = user_id_param AND u.id = f.user_id_2) OR
        (f.user_id_2 = user_id_param AND u.id = f.user_id_1)
    )
    LEFT JOIN user_online_status uos ON u.id = uos.user_id
    ORDER BY u.full_name ASC;
END$$

DROP PROCEDURE IF EXISTS `GetFriendCount`$$
CREATE PROCEDURE `GetFriendCount`(
    IN `user_id_param` VARCHAR(36)
)
BEGIN
    SELECT COUNT(*) AS friend_count
    FROM friendships
    WHERE user_id_1 = user_id_param OR user_id_2 = user_id_param;
END$$

-- -------------------- Chat y Mensajería --------------------

DROP FUNCTION IF EXISTS `get_unread_message_count`$$
CREATE FUNCTION `get_unread_message_count`(
    `p_user_id` VARCHAR(36)
) RETURNS INT(11)
    READS SQL DATA
    DETERMINISTIC
BEGIN
    DECLARE unread_count INT DEFAULT 0;
    SELECT COUNT(*) INTO unread_count
    FROM chat_messages
    WHERE receiver_id = p_user_id
      AND read_at IS NULL
      AND is_deleted = 0
      AND deleted_by_receiver = 0;
    RETURN unread_count;
END$$

DROP PROCEDURE IF EXISTS `GetConversationMessages`$$
CREATE PROCEDURE `GetConversationMessages`(
    IN `user1_id` VARCHAR(36),
    IN `user2_id` VARCHAR(36),
    IN `page_size` INT,
    IN `page_offset` INT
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
        is_deleted,
        deleted_by_sender,
        deleted_by_receiver
    FROM chat_messages
    WHERE is_deleted = 0
      AND NOT (sender_id = user1_id AND deleted_by_sender = 1)
      AND NOT (receiver_id = user1_id AND deleted_by_receiver = 1)
      AND ((sender_id = user1_id AND receiver_id = user2_id)
        OR (sender_id = user2_id AND receiver_id = user1_id))
    ORDER BY sent_at DESC
    LIMIT page_size OFFSET page_offset;
END$$

DROP PROCEDURE IF EXISTS `GetUnreadMessageCount`$$
CREATE PROCEDURE `GetUnreadMessageCount`(
    IN `user_id_param` VARCHAR(36)
)
BEGIN
    SELECT COUNT(*) AS unread_count
    FROM chat_messages
    WHERE receiver_id = user_id_param
      AND read_at IS NULL
      AND is_deleted = 0
      AND deleted_by_receiver = 0;
END$$

DROP PROCEDURE IF EXISTS `GetUnreadCountByFriend`$$
CREATE PROCEDURE `GetUnreadCountByFriend`(
    IN `receiver_id_param` VARCHAR(36),
    IN `sender_id_param` VARCHAR(36)
)
BEGIN
    SELECT COUNT(*) AS unread_count
    FROM chat_messages
    WHERE receiver_id = receiver_id_param
      AND sender_id = sender_id_param
      AND read_at IS NULL
      AND is_deleted = 0
      AND deleted_by_receiver = 0;
END$$

DROP PROCEDURE IF EXISTS `MarkMessagesAsRead`$$
CREATE PROCEDURE `MarkMessagesAsRead`(
    IN `receiver_id_param` VARCHAR(36),
    IN `sender_id_param` VARCHAR(36)
)
BEGIN
    UPDATE chat_messages
    SET read_at = CURRENT_TIMESTAMP,
        delivered_at = COALESCE(delivered_at, CURRENT_TIMESTAMP)
    WHERE receiver_id = receiver_id_param
      AND sender_id = sender_id_param
      AND read_at IS NULL
      AND is_deleted = 0;
END$$

DROP PROCEDURE IF EXISTS `DeleteConversation`$$
CREATE PROCEDURE `DeleteConversation`(
    IN `user_id_param` VARCHAR(36),
    IN `friend_id_param` VARCHAR(36)
)
BEGIN
    UPDATE chat_messages
    SET deleted_by_sender = 1
    WHERE sender_id = user_id_param
      AND receiver_id = friend_id_param
      AND deleted_by_sender = 0;

    UPDATE chat_messages
    SET deleted_by_receiver = 1
    WHERE receiver_id = user_id_param
      AND sender_id = friend_id_param
      AND deleted_by_receiver = 0;
END$$

-- -------------------- Estado en Línea --------------------

DROP PROCEDURE IF EXISTS `SetUserOnline`$$
CREATE PROCEDURE `SetUserOnline`(
    IN `user_id_param` VARCHAR(36)
)
BEGIN
    INSERT INTO user_online_status (user_id, is_online, last_seen, hide_online_status)
    VALUES (user_id_param, 1, CURRENT_TIMESTAMP, 0)
    ON DUPLICATE KEY UPDATE
        is_online = 1,
        last_seen = CURRENT_TIMESTAMP;
END$$

DROP PROCEDURE IF EXISTS `SetUserOffline`$$
CREATE PROCEDURE `SetUserOffline`(
    IN `user_id_param` VARCHAR(36)
)
BEGIN
    UPDATE user_online_status
    SET is_online = 0,
        last_seen = CURRENT_TIMESTAMP
    WHERE user_id = user_id_param;
END$$

DROP PROCEDURE IF EXISTS `GetUserOnlineStatus`$$
CREATE PROCEDURE `GetUserOnlineStatus`(
    IN `user_id_param` VARCHAR(36)
)
BEGIN
    SELECT
        user_id,
        CASE WHEN hide_online_status = 1 THEN 0 ELSE is_online END AS is_online,
        last_seen
    FROM user_online_status
    WHERE user_id = user_id_param;
END$$

DROP PROCEDURE IF EXISTS `GetOnlineFriends`$$
CREATE PROCEDURE `GetOnlineFriends`(
    IN `user_id_param` VARCHAR(36)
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
        (f.user_id_1 = user_id_param AND u.id = f.user_id_2) OR
        (f.user_id_2 = user_id_param AND u.id = f.user_id_1)
    )
    INNER JOIN user_online_status uos ON u.id = uos.user_id
    WHERE uos.is_online = 1
      AND uos.hide_online_status = 0
    ORDER BY u.full_name ASC;
END$$

DELIMITER ;
