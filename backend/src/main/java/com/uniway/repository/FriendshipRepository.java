package com.uniway.repository;

import com.uniway.entity.Friendship;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository para gestionar operaciones de base de datos relacionadas con amistades.
 * 
 * Esta interfaz proporciona métodos CRUD estándar de JpaRepository más consultas
 * personalizadas para operaciones específicas del sistema de amigos.
 * 
 * IMPORTANTE - Normalización de IDs:
 * Todas las consultas deben tener en cuenta que las amistades están normalizadas
 * (userId1 < userId2). Por lo tanto, para verificar si dos usuarios son amigos,
 * debemos buscar en ambas columnas.
 * 
 * Métodos principales:
 * - findAllFriendshipsForUser: Obtiene todas las amistades de un usuario
 * - areFriends: Verifica si dos usuarios son amigos
 * - countFriendsByUserId: Cuenta el total de amigos de un usuario
 * - findByUserPair: Encuentra una amistad específica entre dos usuarios
 * - findAllByUserId: Obtiene amistades filtradas solo por un usuario
 * 
 * Requirements: 1.3, 1.4, 3.1
 * 
 * @see Friendship
 */
@Repository
public interface FriendshipRepository extends JpaRepository<Friendship, String> {
    
    /**
     * Encuentra todas las amistades en las que participa un usuario específico.
     * 
     * Como las amistades están normalizadas, el userId puede aparecer en cualquiera
     * de las dos columnas (user_id_1 o user_id_2). Esta consulta busca en ambas.
     * 
     * Ejemplo de uso:
     *   List<Friendship> friendships = repository.findAllFriendshipsForUser("user-123");
     *   // Retorna todas las relaciones donde user-123 es userId1 O userId2
     * 
     * @param userId ID del usuario cuyas amistades se desean obtener
     * @return Lista de amistades en las que el usuario participa (puede estar vacía)
     * 
     * Requirements: 3.1 (Mostrar todos los amigos)
     */
    @Query("SELECT f FROM Friendship f WHERE f.userId1 = :userId OR f.userId2 = :userId")
    List<Friendship> findAllFriendshipsForUser(@Param("userId") String userId);
    
    /**
     * Verifica si dos usuarios son amigos.
     * 
     * Esta consulta busca una relación de amistad entre dos usuarios sin importar
     * el orden (puede ser userIdA-userIdB o userIdB-userIdA debido a la normalización).
     * 
     * NOTA: Esta consulta es case-sensitive con los IDs de usuario.
     * 
     * Ejemplo de uso:
     *   boolean areFriends = repository.areFriends("user-123", "user-456");
     *   // Retorna true si existe una Friendship con (123,456) o (456,123)
     * 
     * @param userId1 ID del primer usuario
     * @param userId2 ID del segundo usuario
     * @return true si existe una relación de amistad, false en caso contrario
     * 
     * Requirements: 1.4 (Verificar si ya son amigos para mostrar "Enviar mensaje")
     */
    @Query("SELECT CASE WHEN COUNT(f) > 0 THEN true ELSE false END FROM Friendship f " +
           "WHERE (f.userId1 = :userId1 AND f.userId2 = :userId2) " +
           "OR (f.userId1 = :userId2 AND f.userId2 = :userId1)")
    boolean areFriends(@Param("userId1") String userId1, @Param("userId2") String userId2);
    
    /**
     * Cuenta el número total de amigos que tiene un usuario.
     * 
     * Como el usuario puede aparecer en cualquiera de las dos columnas,
     * la consulta verifica ambas posiciones.
     * 
     * Este método es útil para mostrar estadísticas y el encabezado de la lista de amigos.
     * 
     * Ejemplo de uso:
     *   long friendCount = repository.countFriendsByUserId("user-123");
     *   // Retorna 15 si el usuario tiene 15 amigos
     * 
     * @param userId ID del usuario cuyo número de amigos se quiere contar
     * @return Número total de amigos (0 si no tiene amigos)
     * 
     * Requirements: 3.7 (Mostrar número total de amigos en el encabezado)
     */
    @Query("SELECT COUNT(f) FROM Friendship f WHERE f.userId1 = :userId OR f.userId2 = :userId")
    long countFriendsByUserId(@Param("userId") String userId);
    
    /**
     * Encuentra una relación de amistad específica entre dos usuarios.
     * 
     * Esta consulta busca una Friendship existente entre dos usuarios sin importar
     * el orden en que se proporcionen los IDs (considera la normalización).
     * 
     * Retorna Optional.empty() si no existe amistad entre los usuarios.
     * 
     * Ejemplo de uso:
     *   Optional<Friendship> friendship = repository.findByUserPair("user-123", "user-456");
     *   if (friendship.isPresent()) {
     *       // Existe amistad, realizar operación
     *   }
     * 
     * @param userId1 ID del primer usuario
     * @param userId2 ID del segundo usuario
     * @return Optional conteniendo la Friendship si existe, Optional.empty() en caso contrario
     * 
     * Requirements: 1.4 (Obtener amistad para operaciones), 3.4 (Eliminar amistad)
     */
    @Query("SELECT f FROM Friendship f " +
           "WHERE (f.userId1 = :userId1 AND f.userId2 = :userId2) " +
           "OR (f.userId1 = :userId2 AND f.userId2 = :userId1)")
    Optional<Friendship> findByUserPair(@Param("userId1") String userId1, @Param("userId2") String userId2);
    
    /**
     * Encuentra todas las amistades donde el usuario especificado aparece como userId1.
     * 
     * NOTA: Este método NO considera la normalización y solo busca en la columna userId1.
     * Para obtener TODAS las amistades de un usuario, use findAllFriendshipsForUser.
     * 
     * Este método es útil para consultas específicas donde se necesita filtrar
     * por la posición normalizada del usuario.
     * 
     * @param userId1 ID del usuario a buscar en la columna userId1
     * @return Lista de amistades donde el usuario es userId1 (puede estar vacía)
     */
    List<Friendship> findAllByUserId1(String userId1);
    
    /**
     * Encuentra todas las amistades donde el usuario especificado aparece como userId2.
     * 
     * NOTA: Este método NO considera la normalización y solo busca en la columna userId2.
     * Para obtener TODAS las amistades de un usuario, use findAllFriendshipsForUser.
     * 
     * Este método es útil para consultas específicas donde se necesita filtrar
     * por la posición normalizada del usuario.
     * 
     * @param userId2 ID del usuario a buscar en la columna userId2
     * @return Lista de amistades donde el usuario es userId2 (puede estar vacía)
     */
    List<Friendship> findAllByUserId2(String userId2);
    
    /**
     * Elimina todas las amistades en las que participa un usuario específico.
     * 
     * Este método es útil cuando se elimina un usuario del sistema y se necesita
     * limpiar todas sus relaciones de amistad.
     * 
     * ADVERTENCIA: Esta operación es irreversible y eliminará todas las amistades
     * del usuario proporcionado.
     * 
     * @param userId ID del usuario cuyas amistades se desean eliminar
     * @return Número de amistades eliminadas
     * 
     * Requirements: 3.4 (Eliminar amigo - limpieza en cascada)
     */
    @Query("DELETE FROM Friendship f WHERE f.userId1 = :userId OR f.userId2 = :userId")
    int deleteAllByUserId(@Param("userId") String userId);
    
    /**
     * Verifica si existe una relación de amistad específica entre dos usuarios.
     * 
     * Similar a areFriends(), pero usa el mecanismo existsBy de Spring Data JPA.
     * Esta consulta puede ser más eficiente que areFriends() para verificaciones simples.
     * 
     * @param userId1 ID del primer usuario
     * @param userId2 ID del segundo usuario
     * @return true si existe la amistad, false en caso contrario
     * 
     * Requirements: 1.4 (Verificar estado de amistad)
     */
    @Query("SELECT CASE WHEN COUNT(f) > 0 THEN true ELSE false END FROM Friendship f " +
           "WHERE (f.userId1 = :userId1 AND f.userId2 = :userId2) " +
           "OR (f.userId1 = :userId2 AND f.userId2 = :userId1)")
    boolean existsByUserPair(@Param("userId1") String userId1, @Param("userId2") String userId2);
    
    /**
     * Obtiene todas las amistades ordenadas por fecha de creación (más recientes primero).
     * 
     * Este método puede ser útil para estadísticas o paneles de administración
     * que necesiten ver las últimas amistades formadas en el sistema.
     * 
     * @return Lista de todas las amistades ordenadas por createdAt descendente
     */
    List<Friendship> findAllByOrderByCreatedAtDesc();
    
    /**
     * Obtiene las amistades de un usuario ordenadas por fecha de creación (más recientes primero).
     * 
     * Útil para mostrar los amigos de un usuario ordenados por cuándo se hicieron amigos.
     * 
     * @param userId ID del usuario cuyas amistades se desean obtener
     * @return Lista de amistades del usuario ordenadas por createdAt descendente
     * 
     * Requirements: 3.1 (Mostrar amigos con ordenación)
     */
    @Query("SELECT f FROM Friendship f " +
           "WHERE f.userId1 = :userId OR f.userId2 = :userId " +
           "ORDER BY f.createdAt DESC")
    List<Friendship> findAllFriendshipsForUserOrderByCreatedAt(@Param("userId") String userId);
}
