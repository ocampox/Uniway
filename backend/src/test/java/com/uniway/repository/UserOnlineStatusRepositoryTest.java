package com.uniway.repository;

import com.uniway.entity.User;
import com.uniway.entity.UserOnlineStatus;
import com.uniway.entity.Friendship;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitarios para UserOnlineStatusRepository
 * 
 * Valida las operaciones del repositorio de estado en línea de usuarios:
 * - Búsqueda por ID de usuario
 * - Consulta de usuarios en línea
 * - Consulta de amigos en línea
 * - Actualización de estado y última conexión
 * 
 * Requirements: 12.1, 12.2
 */
@DataJpaTest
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
    private UserOnlineStatus status1;
    private UserOnlineStatus status2;
    private UserOnlineStatus status3;
    
    @BeforeEach
    void setUp() {
        // Crear usuarios de prueba
        user1 = new User();
        user1.setId("user1");
        user1.setEmail("user1@test.com");
        user1.setFullName("User One");
        user1.setProgram("Engineering");
        user1.setPasswordHash("hash1");
        user1 = entityManager.persistAndFlush(user1);
        
        user2 = new User();
        user2.setId("user2");
        user2.setEmail("user2@test.com");
        user2.setFullName("User Two");
        user2.setProgram("Engineering");
        user2.setPasswordHash("hash2");
        user2 = entityManager.persistAndFlush(user2);
        
        user3 = new User();
        user3.setId("user3");
        user3.setEmail("user3@test.com");
        user3.setFullName("User Three");
        user3.setProgram("Medicine");
        user3.setPasswordHash("hash3");
        user3 = entityManager.persistAndFlush(user3);
        
        // Crear estados de usuarios
        status1 = new UserOnlineStatus("user1", true);
        status1.setLastSeen(LocalDateTime.now());
        status1 = entityManager.persistAndFlush(status1);
        
        status2 = new UserOnlineStatus("user2", true);
        status2.setLastSeen(LocalDateTime.now().minusMinutes(5));
        status2 = entityManager.persistAndFlush(status2);
        
        status3 = new UserOnlineStatus("user3", false);
        status3.setLastSeen(LocalDateTime.now().minusHours(1));
        status3 = entityManager.persistAndFlush(status3);
        
        entityManager.clear();
    }
    
    @Test
    void testFindByUserId_ShouldReturnStatus_WhenUserExists() {
        // When
        Optional<UserOnlineStatus> result = userOnlineStatusRepository.findByUserId("user1");
        
        // Then
        assertThat(result).isPresent();
        assertThat(result.get().getUserId()).isEqualTo("user1");
        assertThat(result.get().getIsOnline()).isTrue();
    }
    
    @Test
    void testFindByUserId_ShouldReturnEmpty_WhenUserDoesNotExist() {
        // When
        Optional<UserOnlineStatus> result = userOnlineStatusRepository.findByUserId("nonexistent");
        
        // Then
        assertThat(result).isEmpty();
    }
    
    @Test
    void testFindAllOnlineUsers_ShouldReturnOnlyOnlineUsers() {
        // When
        List<UserOnlineStatus> onlineUsers = userOnlineStatusRepository.findAllOnlineUsers();
        
        // Then
        assertThat(onlineUsers).hasSize(2);
        assertThat(onlineUsers)
            .extracting(UserOnlineStatus::getUserId)
            .containsExactlyInAnyOrder("user1", "user2");
        assertThat(onlineUsers)
            .allMatch(UserOnlineStatus::getIsOnline);
    }
    
    @Test
    void testFindOnlineFriends_ShouldReturnOnlyOnlineFriends() {
        // Given: Create friendship between user1 and user2
        Friendship friendship = new Friendship();
        friendship.setId("friend1");
        friendship.setUserId1("user1");
        friendship.setUserId2("user2");
        friendship.setCreatedAt(LocalDateTime.now());
        entityManager.persistAndFlush(friendship);
        entityManager.clear();
        
        // When
        List<UserOnlineStatus> onlineFriends = userOnlineStatusRepository.findOnlineFriends("user1");
        
        // Then
        assertThat(onlineFriends).hasSize(1);
        assertThat(onlineFriends.get(0).getUserId()).isEqualTo("user2");
        assertThat(onlineFriends.get(0).getIsOnline()).isTrue();
    }
    
    @Test
    void testFindOnlineFriends_ShouldReturnEmpty_WhenNoFriendsAreOnline() {
        // Given: Create friendship between user1 and user3 (user3 is offline)
        Friendship friendship = new Friendship();
        friendship.setId("friend2");
        friendship.setUserId1("user1");
        friendship.setUserId2("user3");
        friendship.setCreatedAt(LocalDateTime.now());
        entityManager.persistAndFlush(friendship);
        entityManager.clear();
        
        // When
        List<UserOnlineStatus> onlineFriends = userOnlineStatusRepository.findOnlineFriends("user1");
        
        // Then
        assertThat(onlineFriends).isEmpty();
    }
    
    @Test
    void testUpdateStatus_ShouldUpdateIsOnlineAndLastSeen() {
        // Given
        LocalDateTime newLastSeen = LocalDateTime.now();
        
        // When
        int updated = userOnlineStatusRepository.updateStatus("user3", true, newLastSeen);
        entityManager.clear();
        
        // Then
        assertThat(updated).isEqualTo(1);
        
        Optional<UserOnlineStatus> result = userOnlineStatusRepository.findByUserId("user3");
        assertThat(result).isPresent();
        assertThat(result.get().getIsOnline()).isTrue();
        assertThat(result.get().getLastSeen()).isAfter(status3.getLastSeen());
    }
    
    @Test
    void testUpdateLastSeen_ShouldUpdateOnlyLastSeen() {
        // Given
        LocalDateTime newLastSeen = LocalDateTime.now().plusMinutes(10);
        boolean originalStatus = status1.getIsOnline();
        
        // When
        int updated = userOnlineStatusRepository.updateLastSeen("user1", newLastSeen);
        entityManager.clear();
        
        // Then
        assertThat(updated).isEqualTo(1);
        
        Optional<UserOnlineStatus> result = userOnlineStatusRepository.findByUserId("user1");
        assertThat(result).isPresent();
        assertThat(result.get().getIsOnline()).isEqualTo(originalStatus);
        assertThat(result.get().getLastSeen()).isAfter(status1.getLastSeen());
    }
    
    @Test
    void testIsUserOnline_ShouldReturnTrue_WhenUserIsOnline() {
        // When
        boolean isOnline = userOnlineStatusRepository.isUserOnline("user1");
        
        // Then
        assertThat(isOnline).isTrue();
    }
    
    @Test
    void testIsUserOnline_ShouldReturnFalse_WhenUserIsOffline() {
        // When
        boolean isOnline = userOnlineStatusRepository.isUserOnline("user3");
        
        // Then
        assertThat(isOnline).isFalse();
    }
    
    @Test
    void testCountOnlineUsers_ShouldReturnCorrectCount() {
        // When
        long count = userOnlineStatusRepository.countOnlineUsers();
        
        // Then
        assertThat(count).isEqualTo(2);
    }
    
    @Test
    void testFindRecentlyActive_ShouldReturnUsersActiveSinceDate() {
        // Given
        LocalDateTime since = LocalDateTime.now().minusMinutes(30);
        
        // When
        List<UserOnlineStatus> recentlyActive = userOnlineStatusRepository.findRecentlyActive(since);
        
        // Then
        assertThat(recentlyActive).hasSize(2);
        assertThat(recentlyActive)
            .extracting(UserOnlineStatus::getUserId)
            .containsExactlyInAnyOrder("user1", "user2");
    }
    
    @Test
    void testMarkAllOffline_ShouldSetAllUsersToOffline() {
        // Given
        LocalDateTime lastSeen = LocalDateTime.now();
        
        // When
        int updated = userOnlineStatusRepository.markAllOffline(lastSeen);
        entityManager.clear();
        
        // Then
        assertThat(updated).isEqualTo(2); // user1 and user2 were online
        
        List<UserOnlineStatus> onlineUsers = userOnlineStatusRepository.findAllOnlineUsers();
        assertThat(onlineUsers).isEmpty();
    }
}
