package com.uniway.repository;

import com.uniway.entity.Friendship;
import com.uniway.entity.User;
import com.uniway.entity.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitarios para FriendshipRepository
 * 
 * Valida las operaciones del repositorio de amistades:
 * - Consultas de amistades por usuario (Requirement 3.1)
 * - Verificación de relaciones de amistad (Requirement 1.4)
 * - Conteo de amigos (Requirement 3.7)
 * - Búsqueda de amistades por par de usuarios
 * - Eliminación de amistades (Requirement 3.4)
 * - Normalización de IDs (userId1 < userId2)
 * 
 * Requirements: 1.3, 1.4, 3.1
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class FriendshipRepositoryTest {
    
    @Autowired
    private TestEntityManager entityManager;
    
    @Autowired
    private FriendshipRepository friendshipRepository;
    
    private String user1Id;
    private String user2Id;
    private String user3Id;
    private String user4Id;
    
    @BeforeEach
    void setUp() {
        // Limpiar base de datos antes de cada test
        friendshipRepository.deleteAll();
        
        // Usar IDs en orden alfabético para facilitar pruebas de normalización
        user1Id = "aaaa-" + UUID.randomUUID().toString().substring(5);
        user2Id = "bbbb-" + UUID.randomUUID().toString().substring(5);
        user3Id = "cccc-" + UUID.randomUUID().toString().substring(5);
        user4Id = "dddd-" + UUID.randomUUID().toString().substring(5);
        
        // Crear usuarios de prueba en la base de datos para satisfacer foreign keys
        User user1 = new User();
        user1.setId(user1Id);
        user1.setEmail("user1@example.com");
        user1.setPasswordHash("$2a$10$dummyhash1");
        user1.setFullName("User One");
        user1.setRole(UserRole.STUDENT);
        user1.setIsActive(true);
        entityManager.persist(user1);
        
        User user2 = new User();
        user2.setId(user2Id);
        user2.setEmail("user2@example.com");
        user2.setPasswordHash("$2a$10$dummyhash2");
        user2.setFullName("User Two");
        user2.setRole(UserRole.STUDENT);
        user2.setIsActive(true);
        entityManager.persist(user2);
        
        User user3 = new User();
        user3.setId(user3Id);
        user3.setEmail("user3@example.com");
        user3.setPasswordHash("$2a$10$dummyhash3");
        user3.setFullName("User Three");
        user3.setRole(UserRole.STUDENT);
        user3.setIsActive(true);
        entityManager.persist(user3);
        
        User user4 = new User();
        user4.setId(user4Id);
        user4.setEmail("user4@example.com");
        user4.setPasswordHash("$2a$10$dummyhash4");
        user4.setFullName("User Four");
        user4.setRole(UserRole.STUDENT);
        user4.setIsActive(true);
        entityManager.persist(user4);
        
        entityManager.flush();
    }
    
    // ==================== TESTS DE findAllFriendshipsForUser ====================
    
    @Test
    void testFindAllFriendshipsForUser_ReturnsAllFriendships() {
        // Given: user1 tiene 3 amigos (user2, user3, user4)
        Friendship f1 = new Friendship(UUID.randomUUID().toString(), user1Id, user2Id);
        f1.setCreatedAt(LocalDateTime.now().minusDays(3));
        friendshipRepository.save(f1);
        
        Friendship f2 = new Friendship(UUID.randomUUID().toString(), user1Id, user3Id);
        f2.setCreatedAt(LocalDateTime.now().minusDays(2));
        friendshipRepository.save(f2);
        
        Friendship f3 = new Friendship(UUID.randomUUID().toString(), user1Id, user4Id);
        f3.setCreatedAt(LocalDateTime.now().minusDays(1));
        friendshipRepository.save(f3);
        
        // And: Otra amistad que no involucra a user1
        Friendship f4 = new Friendship(UUID.randomUUID().toString(), user2Id, user3Id);
        f4.setCreatedAt(LocalDateTime.now());
        friendshipRepository.save(f4);
        
        // When: Buscar amistades de user1
        List<Friendship> friendships = friendshipRepository.findAllFriendshipsForUser(user1Id);
        
        // Then: Debe retornar exactamente 3 amistades
        assertThat(friendships).hasSize(3);
        assertThat(friendships).extracting(Friendship::getId)
            .containsExactlyInAnyOrder(f1.getId(), f2.getId(), f3.getId());
    }
    
    @Test
    void testFindAllFriendshipsForUser_ConsidersUserId1AndUserId2() {
        // Given: user2 aparece como userId1 en una amistad y como userId2 en otra
        // user1-user2 (user2 es userId2 porque user1 < user2)
        Friendship f1 = new Friendship(UUID.randomUUID().toString(), user1Id, user2Id);
        friendshipRepository.save(f1);
        
        // user2-user3 (user2 es userId1 porque user2 < user3)
        Friendship f2 = new Friendship(UUID.randomUUID().toString(), user2Id, user3Id);
        friendshipRepository.save(f2);
        
        // When: Buscar amistades de user2
        List<Friendship> friendships = friendshipRepository.findAllFriendshipsForUser(user2Id);
        
        // Then: Debe encontrar ambas amistades
        assertThat(friendships).hasSize(2);
        assertThat(friendships).extracting(Friendship::getId)
            .containsExactlyInAnyOrder(f1.getId(), f2.getId());
    }
    
    @Test
    void testFindAllFriendshipsForUser_EmptyWhenNoFriends() {
        // Given: user1 no tiene amigos
        // user2 y user3 son amigos entre sí
        Friendship f1 = new Friendship(UUID.randomUUID().toString(), user2Id, user3Id);
        friendshipRepository.save(f1);
        
        // When: Buscar amistades de user1
        List<Friendship> friendships = friendshipRepository.findAllFriendshipsForUser(user1Id);
        
        // Then: Debe retornar lista vacía
        assertThat(friendships).isEmpty();
    }
    
    // ==================== TESTS DE areFriends ====================
    
    @Test
    void testAreFriends_ReturnsTrueWhenFriendshipExists() {
        // Given: user1 y user2 son amigos
        Friendship friendship = new Friendship(UUID.randomUUID().toString(), user1Id, user2Id);
        friendshipRepository.save(friendship);
        
        // When: Verificar si son amigos
        boolean areFriends = friendshipRepository.areFriends(user1Id, user2Id);
        
        // Then: Debe retornar true
        assertThat(areFriends).isTrue();
    }
    
    @Test
    void testAreFriends_ReturnsTrueRegardlessOfOrder() {
        // Given: user1 y user2 son amigos (almacenado como user1-user2)
        Friendship friendship = new Friendship(UUID.randomUUID().toString(), user1Id, user2Id);
        friendshipRepository.save(friendship);
        
        // When: Verificar en orden inverso (user2-user1)
        boolean areFriends = friendshipRepository.areFriends(user2Id, user1Id);
        
        // Then: Debe retornar true (la consulta no depende del orden)
        assertThat(areFriends).isTrue();
    }
    
    @Test
    void testAreFriends_ReturnsFalseWhenNotFriends() {
        // Given: user1 y user2 NO son amigos
        // user1 es amigo de user3
        Friendship friendship = new Friendship(UUID.randomUUID().toString(), user1Id, user3Id);
        friendshipRepository.save(friendship);
        
        // When: Verificar si user1 y user2 son amigos
        boolean areFriends = friendshipRepository.areFriends(user1Id, user2Id);
        
        // Then: Debe retornar false
        assertThat(areFriends).isFalse();
    }
    
    @Test
    void testAreFriends_ReturnsFalseForEmptyDatabase() {
        // Given: Base de datos vacía
        
        // When: Verificar si dos usuarios son amigos
        boolean areFriends = friendshipRepository.areFriends(user1Id, user2Id);
        
        // Then: Debe retornar false
        assertThat(areFriends).isFalse();
    }
    
    // ==================== TESTS DE countFriendsByUserId ====================
    
    @Test
    void testCountFriendsByUserId_ReturnsCorrectCount() {
        // Given: user1 tiene 4 amigos
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user1Id, user2Id));
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user1Id, user3Id));
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user1Id, user4Id));
        
        // And: user2 tiene 2 amigos (user1 y user3)
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user2Id, user3Id));
        
        // When: Contar amigos de user1
        long count = friendshipRepository.countFriendsByUserId(user1Id);
        
        // Then: Debe retornar 3
        assertThat(count).isEqualTo(3);
    }
    
    @Test
    void testCountFriendsByUserId_ConsidersBothColumns() {
        // Given: user2 aparece en ambas columnas
        // user1-user2 (user2 en userId2)
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user1Id, user2Id));
        
        // user2-user3 (user2 en userId1)
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user2Id, user3Id));
        
        // user2-user4 (user2 en userId1)
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user2Id, user4Id));
        
        // When: Contar amigos de user2
        long count = friendshipRepository.countFriendsByUserId(user2Id);
        
        // Then: Debe contar todas las amistades (3)
        assertThat(count).isEqualTo(3);
    }
    
    @Test
    void testCountFriendsByUserId_ReturnsZeroWhenNoFriends() {
        // Given: user1 no tiene amigos
        // Otros usuarios sí tienen amistades
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user2Id, user3Id));
        
        // When: Contar amigos de user1
        long count = friendshipRepository.countFriendsByUserId(user1Id);
        
        // Then: Debe retornar 0
        assertThat(count).isEqualTo(0);
    }
    
    // ==================== TESTS DE findByUserPair ====================
    
    @Test
    void testFindByUserPair_FindsFriendshipInCorrectOrder() {
        // Given: Amistad entre user1 y user2 (almacenada como user1-user2)
        Friendship friendship = new Friendship(UUID.randomUUID().toString(), user1Id, user2Id);
        friendship.setCreatedAt(LocalDateTime.now());
        friendshipRepository.save(friendship);
        
        // When: Buscar con el mismo orden
        Optional<Friendship> found = friendshipRepository.findByUserPair(user1Id, user2Id);
        
        // Then: Debe encontrar la amistad
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(friendship.getId());
        assertThat(found.get().getUserId1()).isEqualTo(user1Id);
        assertThat(found.get().getUserId2()).isEqualTo(user2Id);
    }
    
    @Test
    void testFindByUserPair_FindsFriendshipInReverseOrder() {
        // Given: Amistad entre user1 y user2 (almacenada como user1-user2)
        Friendship friendship = new Friendship(UUID.randomUUID().toString(), user1Id, user2Id);
        friendshipRepository.save(friendship);
        
        // When: Buscar en orden inverso (user2-user1)
        Optional<Friendship> found = friendshipRepository.findByUserPair(user2Id, user1Id);
        
        // Then: Debe encontrar la misma amistad
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(friendship.getId());
    }
    
    @Test
    void testFindByUserPair_ReturnsEmptyWhenNotExists() {
        // Given: user1 y user3 son amigos, pero no user1 y user2
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user1Id, user3Id));
        
        // When: Buscar amistad inexistente entre user1 y user2
        Optional<Friendship> found = friendshipRepository.findByUserPair(user1Id, user2Id);
        
        // Then: Debe retornar vacío
        assertThat(found).isEmpty();
    }
    
    // ==================== TESTS DE findAllByUserId1 y findAllByUserId2 ====================
    
    @Test
    void testFindAllByUserId1_OnlyReturnsMatchingUserId1() {
        // Given: Amistades donde user1 está en diferentes posiciones
        // user1 como userId1
        Friendship f1 = new Friendship(UUID.randomUUID().toString(), user1Id, user2Id);
        friendshipRepository.save(f1);
        
        Friendship f2 = new Friendship(UUID.randomUUID().toString(), user1Id, user3Id);
        friendshipRepository.save(f2);
        
        // When: Buscar por userId1
        List<Friendship> friendships = friendshipRepository.findAllByUserId1(user1Id);
        
        // Then: Debe retornar solo las amistades donde user1 está en userId1
        assertThat(friendships).hasSize(2);
        assertThat(friendships).allMatch(f -> f.getUserId1().equals(user1Id));
    }
    
    @Test
    void testFindAllByUserId2_OnlyReturnsMatchingUserId2() {
        // Given: Amistades donde user3 está en diferentes posiciones
        // user3 como userId2
        Friendship f1 = new Friendship(UUID.randomUUID().toString(), user1Id, user3Id);
        friendshipRepository.save(f1);
        
        Friendship f2 = new Friendship(UUID.randomUUID().toString(), user2Id, user3Id);
        friendshipRepository.save(f2);
        
        // user3 como userId1 (no debe incluirse)
        Friendship f3 = new Friendship(UUID.randomUUID().toString(), user3Id, user4Id);
        friendshipRepository.save(f3);
        
        // When: Buscar por userId2
        List<Friendship> friendships = friendshipRepository.findAllByUserId2(user3Id);
        
        // Then: Debe retornar solo las 2 amistades donde user3 está en userId2
        assertThat(friendships).hasSize(2);
        assertThat(friendships).allMatch(f -> f.getUserId2().equals(user3Id));
    }
    
    // ==================== TESTS DE deleteAllByUserId ====================
    
    @Test
    void testDeleteAllByUserId_RemovesAllUserFriendships() {
        // Given: user1 tiene 3 amigos
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user1Id, user2Id));
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user1Id, user3Id));
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user1Id, user4Id));
        
        // And: Otra amistad que no involucra a user1
        Friendship otherFriendship = new Friendship(UUID.randomUUID().toString(), user2Id, user3Id);
        friendshipRepository.save(otherFriendship);
        
        // When: Eliminar todas las amistades de user1
        int deletedCount = friendshipRepository.deleteAllByUserId(user1Id);
        
        // Then: Debe eliminar 3 amistades
        assertThat(deletedCount).isEqualTo(3);
        
        // And: La amistad user2-user3 debe seguir existiendo
        List<Friendship> remaining = friendshipRepository.findAll();
        assertThat(remaining).hasSize(1);
        assertThat(remaining.get(0).getId()).isEqualTo(otherFriendship.getId());
    }
    
    @Test
    void testDeleteAllByUserId_ConsidersBothColumns() {
        // Given: user2 aparece en ambas columnas
        // user1-user2 (user2 en userId2)
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user1Id, user2Id));
        
        // user2-user3 (user2 en userId1)
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user2Id, user3Id));
        
        // user2-user4 (user2 en userId1)
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user2Id, user4Id));
        
        // When: Eliminar amistades de user2
        int deletedCount = friendshipRepository.deleteAllByUserId(user2Id);
        
        // Then: Debe eliminar todas las 3 amistades
        assertThat(deletedCount).isEqualTo(3);
        assertThat(friendshipRepository.findAll()).isEmpty();
    }
    
    @Test
    void testDeleteAllByUserId_ReturnsZeroWhenNoFriendships() {
        // Given: user1 no tiene amistades
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user2Id, user3Id));
        
        // When: Intentar eliminar amistades de user1
        int deletedCount = friendshipRepository.deleteAllByUserId(user1Id);
        
        // Then: Debe retornar 0
        assertThat(deletedCount).isEqualTo(0);
        
        // And: La amistad existente no debe verse afectada
        assertThat(friendshipRepository.findAll()).hasSize(1);
    }
    
    // ==================== TESTS DE existsByUserPair ====================
    
    @Test
    void testExistsByUserPair_ReturnsTrueWhenExists() {
        // Given: Amistad entre user1 y user2
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user1Id, user2Id));
        
        // When: Verificar existencia
        boolean exists = friendshipRepository.existsByUserPair(user1Id, user2Id);
        
        // Then: Debe retornar true
        assertThat(exists).isTrue();
    }
    
    @Test
    void testExistsByUserPair_WorksInBothDirections() {
        // Given: Amistad entre user1 y user2
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user1Id, user2Id));
        
        // When: Verificar en ambas direcciones
        boolean exists1 = friendshipRepository.existsByUserPair(user1Id, user2Id);
        boolean exists2 = friendshipRepository.existsByUserPair(user2Id, user1Id);
        
        // Then: Ambas deben retornar true
        assertThat(exists1).isTrue();
        assertThat(exists2).isTrue();
    }
    
    @Test
    void testExistsByUserPair_ReturnsFalseWhenNotExists() {
        // Given: No hay amistad entre user1 y user2
        friendshipRepository.save(new Friendship(UUID.randomUUID().toString(), user1Id, user3Id));
        
        // When: Verificar existencia
        boolean exists = friendshipRepository.existsByUserPair(user1Id, user2Id);
        
        // Then: Debe retornar false
        assertThat(exists).isFalse();
    }
    
    // ==================== TESTS DE findAllByOrderByCreatedAtDesc ====================
    
    @Test
    void testFindAllByOrderByCreatedAtDesc_ReturnsInDescendingOrder() {
        // Given: 3 amistades creadas en diferentes momentos
        Friendship old = new Friendship(UUID.randomUUID().toString(), user1Id, user2Id);
        old.setCreatedAt(LocalDateTime.now().minusDays(3));
        friendshipRepository.save(old);
        friendshipRepository.flush();
        
        Friendship middle = new Friendship(UUID.randomUUID().toString(), user1Id, user3Id);
        middle.setCreatedAt(LocalDateTime.now().minusDays(2));
        friendshipRepository.save(middle);
        friendshipRepository.flush();
        
        Friendship recent = new Friendship(UUID.randomUUID().toString(), user2Id, user3Id);
        recent.setCreatedAt(LocalDateTime.now().minusDays(1));
        friendshipRepository.save(recent);
        friendshipRepository.flush();
        
        // When: Obtener todas las amistades ordenadas
        List<Friendship> friendships = friendshipRepository.findAllByOrderByCreatedAtDesc();
        
        // Then: Deben estar ordenadas de más reciente a más antigua
        assertThat(friendships).hasSize(3);
        // Verificar que están en orden descendente por fecha
        for (int i = 0; i < friendships.size() - 1; i++) {
            assertThat(friendships.get(i).getCreatedAt())
                .isAfterOrEqualTo(friendships.get(i + 1).getCreatedAt());
        }
    }
    
    // ==================== TESTS DE findAllFriendshipsForUserOrderByCreatedAt ====================
    
    @Test
    void testFindAllFriendshipsForUserOrderByCreatedAt_ReturnsInDescendingOrder() {
        // Given: user1 tiene 3 amigos creados en diferentes momentos
        Friendship old = new Friendship(UUID.randomUUID().toString(), user1Id, user2Id);
        old.setCreatedAt(LocalDateTime.now().minusDays(3));
        friendshipRepository.save(old);
        
        Friendship middle = new Friendship(UUID.randomUUID().toString(), user1Id, user3Id);
        middle.setCreatedAt(LocalDateTime.now().minusDays(2));
        friendshipRepository.save(middle);
        
        Friendship recent = new Friendship(UUID.randomUUID().toString(), user1Id, user4Id);
        recent.setCreatedAt(LocalDateTime.now().minusDays(1));
        friendshipRepository.save(recent);
        
        // And: Otra amistad que no involucra a user1
        Friendship other = new Friendship(UUID.randomUUID().toString(), user2Id, user3Id);
        other.setCreatedAt(LocalDateTime.now());
        friendshipRepository.save(other);
        
        // When: Obtener amistades de user1 ordenadas
        List<Friendship> friendships = friendshipRepository.findAllFriendshipsForUserOrderByCreatedAt(user1Id);
        
        // Then: Debe retornar solo las de user1, ordenadas
        assertThat(friendships).hasSize(3);
        assertThat(friendships.get(0).getId()).isEqualTo(recent.getId());
        assertThat(friendships.get(1).getId()).isEqualTo(middle.getId());
        assertThat(friendships.get(2).getId()).isEqualTo(old.getId());
    }
    
    @Test
    void testFindAllFriendshipsForUserOrderByCreatedAt_EmptyWhenNoFriends() {
        // Given: user1 no tiene amigos
        Friendship f1 = new Friendship(UUID.randomUUID().toString(), user2Id, user3Id);
        friendshipRepository.save(f1);
        
        // When: Obtener amistades de user1
        List<Friendship> friendships = friendshipRepository.findAllFriendshipsForUserOrderByCreatedAt(user1Id);
        
        // Then: Debe retornar lista vacía
        assertThat(friendships).isEmpty();
    }
    
    // ==================== TESTS DE NORMALIZACIÓN ====================
    
    @Test
    void testNormalization_FriendshipUsesStaticFactory() {
        // Given: Dos IDs en orden inverso (user3 > user1)
        String id = UUID.randomUUID().toString();
        
        // When: Crear amistad usando el factory con normalización
        Friendship friendship = Friendship.createNormalized(id, user3Id, user1Id);
        
        // Then: Los IDs deben estar normalizados (user1 < user3)
        assertThat(friendship.getUserId1()).isEqualTo(user1Id);
        assertThat(friendship.getUserId2()).isEqualTo(user3Id);
        assertThat(friendship.isNormalized()).isTrue();
    }
    
    @Test
    void testNormalization_QueryFindsRegardlessOfInputOrder() {
        // Given: Amistad normalizada user1-user3
        Friendship friendship = Friendship.createNormalized(UUID.randomUUID().toString(), user3Id, user1Id);
        friendshipRepository.save(friendship);
        
        // When: Buscar con diferentes órdenes de IDs
        boolean exists1 = friendshipRepository.areFriends(user1Id, user3Id);
        boolean exists2 = friendshipRepository.areFriends(user3Id, user1Id);
        
        Optional<Friendship> found1 = friendshipRepository.findByUserPair(user1Id, user3Id);
        Optional<Friendship> found2 = friendshipRepository.findByUserPair(user3Id, user1Id);
        
        // Then: Todas las consultas deben funcionar correctamente
        assertThat(exists1).isTrue();
        assertThat(exists2).isTrue();
        assertThat(found1).isPresent();
        assertThat(found2).isPresent();
        assertThat(found1.get().getId()).isEqualTo(found2.get().getId());
    }
}
