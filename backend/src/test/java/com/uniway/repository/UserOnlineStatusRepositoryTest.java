package com.uniway.repository;

import com.uniway.entity.Friendship;
import com.uniway.entity.User;
import com.uniway.entity.UserOnlineStatus;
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
 * Tests unitarios para UserOnlineStatusRepository
 * 
 * Valida las operaciones del repositorio de estado en línea:
 * - Búsqueda de usuarios en línea (Requirement 12.1, 12.2)
 * - Búsqueda de amigos en línea (Requirement 12.4)
 * - Actualización de estado y última conexión (Requirement 12.3)
 * - Verificación de estado en línea
 * - Operaciones de mantenimiento (marcar todos como offline)
 * 
 * NOTA: Estos tests requieren una base de datos H2 o MySQL configurada.
 * Para ejecutarlos, agregue H2 a las dependencias del pom.xml o configure
 * application-test.properties con una base de datos de prueba.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class UserOnlineStatusRepositoryTest {
    
    @Autowired
    private TestEntityManager entityManager;
    
    @Autowired
    private UserOnlineStatusRepository userOnlineStatusRepository;
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private FriendshipRepository friendshipRepository;
    
    private User user1;
    private User user2;
    private User user3;
    private User user4;
    
    @BeforeEach
    void setUp() {
        // Limpiar base de datos
        friendshipRepository.deleteAll();
        userOnlineStatusRepository.deleteAll();
        userRepository.deleteAll();
        
        // Crear usuarios de prueba
        user1 = createTestUser("user1@test.com", "User One", "Engineering");
        user2 = createTestUser("user2@test.com", "User Two", "Engineering");
        user3 = createTestUser("user3@test.com", "User Three", "Medicine");
        user4 = createTestUser("user4@test.com", "User Four", "Law");
        
        // Crear amistades: user1 es amigo de user2 y user3, pero no de user4
        createFriendship(user1.getId(), user2.getId());
        createFriendship(user1.getId(), user3.getId());
    }
    
    // ==================== MÉTODOS DE AYUDA ====================
    
    private User createTestUser(String email, String fullName, String program) {
        User user = new User();
        user.setId(UUID.randomUUID().toString());
        user.setEmail(email);
        user.setFullName(fullName);
        user.setProgram(program);
        user.setPasswordHash("hashedpassword");
        return userRepository.save(user);
    }
    
    private void createFriendship(String userId1, String userId2) {
        Friendship friendship = new Friendship();
        friendship.setId(UUID.randomUUID().toString());
        friendship.setUserId1(userId1);
        friendship.setUserId2(userId2);
        friendship.setCreatedAt(LocalDateTime.now());
        friendshipRepository.save(friendship);
    }
    
    private UserOnlineStatus createOnlineStatus(String userId, boolean isOnline, LocalDateTime lastSeen) {
        // Need to fetch the User entity for @MapsId to work
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("User not found: " + userId));
        
        // Use constructor with User entity (required for @MapsId)
        UserOnlineStatus status = new UserOnlineStatus(user, isOnline);
        status.setLastSeen(lastSeen);
        return userOnlineStatusRepository.save(status);
    }
    
    // ==================== TESTS DE BÚSQUEDA POR USER ID ====================
    
    @Test
    void testFindByUserId_WhenExists_ReturnsStatus() {
        // Given: Un estado en línea para user1
        UserOnlineStatus status = createOnlineStatus(user1.getId(), true, LocalDateTime.now());
        
        // When: Buscar por userId
        Optional<UserOnlineStatus> result = userOnlineStatusRepository.findByUserId(user1.getId());
        
        // Then: Debe encontrar el estado
        assertThat(result).isPresent();
        assertThat(result.get().getUserId()).isEqualTo(user1.getId());
        assertThat(result.get().getIsOnline()).isTrue();
    }
    
    @Test
    void testFindByUserId_WhenNotExists_ReturnsEmpty() {
        // When: Buscar usuario sin estado
        Optional<UserOnlineStatus> result = userOnlineStatusRepository.findByUserId(user1.getId());
        
        // Then: Debe retornar vacío
        assertThat(result).isEmpty();
    }
    
    // ==================== TESTS DE USUARIOS EN LÍNEA ====================
    
    @Test
    void testFindAllOnlineUsers_ReturnsOnlyOnlineUsers() {
        // Given: 2 usuarios en línea y 2 desconectados
        createOnlineStatus(user1.getId(), true, LocalDateTime.now());
        createOnlineStatus(user2.getId(), true, LocalDateTime.now());
        createOnlineStatus(user3.getId(), false, LocalDateTime.now().minusMinutes(10));
        createOnlineStatus(user4.getId(), false, LocalDateTime.now().minusHours(1));
        
        // When: Buscar usuarios en línea
        List<UserOnlineStatus> onlineUsers = userOnlineStatusRepository.findAllOnlineUsers();
        
        // Then: Debe retornar solo 2 usuarios
        assertThat(onlineUsers).hasSize(2);
        assertThat(onlineUsers).allMatch(UserOnlineStatus::getIsOnline);
        assertThat(onlineUsers)
            .extracting(UserOnlineStatus::getUserId)
            .containsExactlyInAnyOrder(user1.getId(), user2.getId());
    }
    
    @Test
    void testFindAllOnlineUsers_WhenNoneOnline_ReturnsEmpty() {
        // Given: Todos los usuarios desconectados
        createOnlineStatus(user1.getId(), false, LocalDateTime.now());
        createOnlineStatus(user2.getId(), false, LocalDateTime.now());
        
        // When: Buscar usuarios en línea
        List<UserOnlineStatus> onlineUsers = userOnlineStatusRepository.findAllOnlineUsers();
        
        // Then: Debe retornar lista vacía
        assertThat(onlineUsers).isEmpty();
    }
    
    // ==================== TESTS DE AMIGOS EN LÍNEA ====================
    
    @Test
    void testFindOnlineFriends_ReturnsOnlyOnlineFriends() {
        // Given: user1 tiene 2 amigos (user2 y user3)
        // user2 está en línea, user3 está offline
        // user4 está en línea pero NO es amigo
        createOnlineStatus(user1.getId(), true, LocalDateTime.now());
        createOnlineStatus(user2.getId(), true, LocalDateTime.now());
        createOnlineStatus(user3.getId(), false, LocalDateTime.now().minusMinutes(5));
        createOnlineStatus(user4.getId(), true, LocalDateTime.now());
        
        // When: Buscar amigos en línea de user1
        List<UserOnlineStatus> onlineFriends = userOnlineStatusRepository.findOnlineFriends(user1.getId());
        
        // Then: Debe retornar solo user2 (amigo y en línea)
        assertThat(onlineFriends).hasSize(1);
        assertThat(onlineFriends.get(0).getUserId()).isEqualTo(user2.getId());
        assertThat(onlineFriends.get(0).getIsOnline()).isTrue();
    }
    
    @Test
    void testFindOnlineFriends_WhenNoFriendsOnline_ReturnsEmpty() {
        // Given: Todos los amigos desconectados
        createOnlineStatus(user1.getId(), true, LocalDateTime.now());
        createOnlineStatus(user2.getId(), false, LocalDateTime.now());
        createOnlineStatus(user3.getId(), false, LocalDateTime.now());
        
        // When: Buscar amigos en línea
        List<UserOnlineStatus> onlineFriends = userOnlineStatusRepository.findOnlineFriends(user1.getId());
        
        // Then: Debe retornar lista vacía
        assertThat(onlineFriends).isEmpty();
    }
    
    @Test
    void testFindOnlineFriends_WorksBothDirections() {
        // Given: user1 y user2 son amigos (amistad guardada como user1->user2)
        // Ambos están en línea
        createOnlineStatus(user1.getId(), true, LocalDateTime.now());
        createOnlineStatus(user2.getId(), true, LocalDateTime.now());
        
        // When: Buscar desde ambas direcciones
        List<UserOnlineStatus> friendsOfUser1 = userOnlineStatusRepository.findOnlineFriends(user1.getId());
        List<UserOnlineStatus> friendsOfUser2 = userOnlineStatusRepository.findOnlineFriends(user2.getId());
        
        // Then: Ambas consultas deben funcionar
        assertThat(friendsOfUser1).hasSize(1);
        assertThat(friendsOfUser1.get(0).getUserId()).isEqualTo(user2.getId());
        
        assertThat(friendsOfUser2).hasSize(1);
        assertThat(friendsOfUser2.get(0).getUserId()).isEqualTo(user1.getId());
    }
    
    // ==================== TESTS DE ACTUALIZACIÓN DE ESTADO ====================
    
    @Test
    void testUpdateStatus_UpdatesIsOnlineAndLastSeen() {
        // Given: Un usuario con estado offline
        createOnlineStatus(user1.getId(), false, LocalDateTime.now().minusHours(1));
        
        // When: Actualizar a online
        LocalDateTime newLastSeen = LocalDateTime.now();
        int updated = userOnlineStatusRepository.updateStatus(user1.getId(), true, newLastSeen);
        
        // Then: Debe actualizar 1 registro
        assertThat(updated).isEqualTo(1);
        
        // Verificar cambios
        UserOnlineStatus status = userOnlineStatusRepository.findByUserId(user1.getId()).get();
        assertThat(status.getIsOnline()).isTrue();
        assertThat(status.getLastSeen()).isEqualToIgnoringNanos(newLastSeen);
    }
    
    @Test
    void testUpdateStatus_WhenUserNotExists_UpdatesZeroRecords() {
        // When: Intentar actualizar usuario que no existe
        int updated = userOnlineStatusRepository.updateStatus(
            UUID.randomUUID().toString(), 
            true, 
            LocalDateTime.now()
        );
        
        // Then: No debe actualizar ningún registro
        assertThat(updated).isEqualTo(0);
    }
    
    @Test
    void testUpdateLastSeen_OnlyUpdatesLastSeen() {
        // Given: Usuario en línea
        LocalDateTime initialLastSeen = LocalDateTime.now().minusMinutes(10);
        createOnlineStatus(user1.getId(), true, initialLastSeen);
        
        // When: Actualizar solo lastSeen
        LocalDateTime newLastSeen = LocalDateTime.now();
        int updated = userOnlineStatusRepository.updateLastSeen(user1.getId(), newLastSeen);
        
        // Then: Debe actualizar solo lastSeen, no isOnline
        assertThat(updated).isEqualTo(1);
        
        UserOnlineStatus status = userOnlineStatusRepository.findByUserId(user1.getId()).get();
        assertThat(status.getIsOnline()).isTrue(); // Sin cambios
        assertThat(status.getLastSeen()).isEqualToIgnoringNanos(newLastSeen);
    }
    
    // ==================== TESTS DE VERIFICACIÓN ====================
    
    @Test
    void testIsUserOnline_WhenOnline_ReturnsTrue() {
        // Given: Usuario en línea
        createOnlineStatus(user1.getId(), true, LocalDateTime.now());
        
        // When: Verificar si está en línea
        boolean isOnline = userOnlineStatusRepository.isUserOnline(user1.getId());
        
        // Then: Debe retornar true
        assertThat(isOnline).isTrue();
    }
    
    @Test
    void testIsUserOnline_WhenOffline_ReturnsFalse() {
        // Given: Usuario desconectado
        createOnlineStatus(user1.getId(), false, LocalDateTime.now());
        
        // When: Verificar si está en línea
        boolean isOnline = userOnlineStatusRepository.isUserOnline(user1.getId());
        
        // Then: Debe retornar false
        assertThat(isOnline).isFalse();
    }
    
    @Test
    void testIsUserOnline_WhenNotExists_ReturnsFalse() {
        // When: Verificar usuario sin registro de estado
        boolean isOnline = userOnlineStatusRepository.isUserOnline(user1.getId());
        
        // Then: Debe retornar false
        assertThat(isOnline).isFalse();
    }
    
    // ==================== TESTS DE CONTEO ====================
    
    @Test
    void testCountOnlineUsers_ReturnsCorrectCount() {
        // Given: 3 usuarios en línea, 1 desconectado
        createOnlineStatus(user1.getId(), true, LocalDateTime.now());
        createOnlineStatus(user2.getId(), true, LocalDateTime.now());
        createOnlineStatus(user3.getId(), true, LocalDateTime.now());
        createOnlineStatus(user4.getId(), false, LocalDateTime.now());
        
        // When: Contar usuarios en línea
        long count = userOnlineStatusRepository.countOnlineUsers();
        
        // Then: Debe contar 3
        assertThat(count).isEqualTo(3);
    }
    
    @Test
    void testCountOnlineUsers_WhenNoneOnline_ReturnsZero() {
        // Given: Todos desconectados
        createOnlineStatus(user1.getId(), false, LocalDateTime.now());
        createOnlineStatus(user2.getId(), false, LocalDateTime.now());
        
        // When: Contar usuarios en línea
        long count = userOnlineStatusRepository.countOnlineUsers();
        
        // Then: Debe contar 0
        assertThat(count).isEqualTo(0);
    }
    
    // ==================== TESTS DE ACTIVIDAD RECIENTE ====================
    
    @Test
    void testFindRecentlyActive_ReturnsSinceDate() {
        // Given: Usuarios con diferentes lastSeen
        LocalDateTime now = LocalDateTime.now();
        createOnlineStatus(user1.getId(), false, now.minusMinutes(5));  // Reciente
        createOnlineStatus(user2.getId(), false, now.minusMinutes(15)); // Reciente
        createOnlineStatus(user3.getId(), false, now.minusHours(2));    // Antiguo
        createOnlineStatus(user4.getId(), true, now);                   // Muy reciente
        
        // When: Buscar activos en los últimos 30 minutos
        LocalDateTime since = now.minusMinutes(30);
        List<UserOnlineStatus> recentlyActive = userOnlineStatusRepository.findRecentlyActive(since);
        
        // Then: Debe retornar 3 usuarios (user1, user2, user4)
        assertThat(recentlyActive).hasSize(3);
        assertThat(recentlyActive)
            .extracting(UserOnlineStatus::getUserId)
            .containsExactlyInAnyOrder(user1.getId(), user2.getId(), user4.getId());
    }
    
    @Test
    void testFindRecentlyActive_OrderedByLastSeenDesc() {
        // Given: Usuarios con diferentes lastSeen
        LocalDateTime now = LocalDateTime.now();
        createOnlineStatus(user1.getId(), false, now.minusMinutes(30));
        createOnlineStatus(user2.getId(), false, now.minusMinutes(10));
        createOnlineStatus(user3.getId(), true, now);
        
        // When: Buscar activos
        List<UserOnlineStatus> recentlyActive = userOnlineStatusRepository.findRecentlyActive(
            now.minusHours(1)
        );
        
        // Then: Debe estar ordenado por lastSeen descendente (más reciente primero)
        assertThat(recentlyActive).hasSize(3);
        assertThat(recentlyActive.get(0).getUserId()).isEqualTo(user3.getId()); // now
        assertThat(recentlyActive.get(1).getUserId()).isEqualTo(user2.getId()); // -10 min
        assertThat(recentlyActive.get(2).getUserId()).isEqualTo(user1.getId()); // -30 min
    }
    
    // ==================== TESTS DE OPERACIONES MASIVAS ====================
    
    @Test
    void testMarkAllOffline_UpdatesAllOnlineUsers() {
        // Given: 3 usuarios en línea, 1 ya desconectado
        createOnlineStatus(user1.getId(), true, LocalDateTime.now());
        createOnlineStatus(user2.getId(), true, LocalDateTime.now());
        createOnlineStatus(user3.getId(), true, LocalDateTime.now());
        createOnlineStatus(user4.getId(), false, LocalDateTime.now().minusMinutes(10));
        
        // When: Marcar todos como offline
        LocalDateTime offlineTime = LocalDateTime.now();
        int updated = userOnlineStatusRepository.markAllOffline(offlineTime);
        
        // Then: Debe actualizar 3 usuarios (los que estaban online)
        assertThat(updated).isEqualTo(3);
        
        // Verificar que todos están offline ahora
        List<UserOnlineStatus> allStatuses = userOnlineStatusRepository.findAll();
        assertThat(allStatuses).hasSize(4);
        assertThat(allStatuses).allMatch(status -> !status.getIsOnline());
        
        // Verificar que los actualizados tienen el nuevo lastSeen
        List<UserOnlineStatus> updatedStatuses = allStatuses.stream()
            .filter(s -> s.getUserId().equals(user1.getId()) 
                      || s.getUserId().equals(user2.getId())
                      || s.getUserId().equals(user3.getId()))
            .toList();
        assertThat(updatedStatuses).allMatch(
            s -> s.getLastSeen().isAfter(offlineTime.minusSeconds(1))
        );
    }
    
    @Test
    void testMarkAllOffline_WhenNoneOnline_UpdatesZero() {
        // Given: Todos ya desconectados
        createOnlineStatus(user1.getId(), false, LocalDateTime.now());
        createOnlineStatus(user2.getId(), false, LocalDateTime.now());
        
        // When: Marcar todos como offline
        int updated = userOnlineStatusRepository.markAllOffline(LocalDateTime.now());
        
        // Then: No debe actualizar ninguno
        assertThat(updated).isEqualTo(0);
    }
}
