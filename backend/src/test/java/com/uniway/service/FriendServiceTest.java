package com.uniway.service;

import com.uniway.dto.FriendRequestResponseDto;
import com.uniway.dto.FriendshipStatusDto;
import com.uniway.dto.SendFriendRequestDto;
import com.uniway.entity.FriendRequest;
import com.uniway.entity.Friendship;
import com.uniway.entity.RequestStatus;
import com.uniway.entity.User;
import com.uniway.repository.FriendRequestRepository;
import com.uniway.repository.FriendshipRepository;
import com.uniway.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Tests unitarios para FriendService
 * 
 * Valida la lógica de negocio del sistema de amistades:
 * - Envío de solicitudes con validaciones
 * - Aceptar/rechazar solicitudes
 * - Consulta de amigos y solicitudes
 * - Validaciones de amistad
 * 
 * Requirements tested: 1.1-1.7, 2.1-2.7, 3.1-3.7
 */
@ExtendWith(MockitoExtension.class)
public class FriendServiceTest {
    
    @Mock
    private FriendRequestRepository friendRequestRepository;
    
    @Mock
    private FriendshipRepository friendshipRepository;
    
    @Mock
    private UserRepository userRepository;
    
    @InjectMocks
    private FriendService friendService;
    
    private User user1;
    private User user2;
    private FriendRequest friendRequest;
    private Friendship friendship;
    
    @BeforeEach
    void setUp() {
        user1 = new User();
        user1.setId("user1");
        user1.setFullName("Usuario 1");
        user1.setEmail("user1@test.com");
        user1.setProgram("Ingeniería");
        
        user2 = new User();
        user2.setId("user2");
        user2.setFullName("Usuario 2");
        user2.setEmail("user2@test.com");
        user2.setProgram("Medicina");
        
        friendRequest = new FriendRequest();
        friendRequest.setId("request1");
        friendRequest.setSenderId("user1");
        friendRequest.setReceiverId("user2");
        friendRequest.setStatus(RequestStatus.PENDING);
        
        friendship = new Friendship();
        friendship.setId("friendship1");
        friendship.setUserId1("user1");
        friendship.setUserId2("user2");
    }
    
    // ==================== TESTS DE ENVÍO DE SOLICITUDES ====================
    
    @Test
    void testSendFriendRequest_Success() {
        // Given
        SendFriendRequestDto dto = new SendFriendRequestDto();
        dto.setReceiverId("user2");
        
        when(userRepository.findById("user2")).thenReturn(Optional.of(user2));
        when(friendRequestRepository.findPendingRequestBetweenUsers(
            "user1", "user2", RequestStatus.PENDING)).thenReturn(Optional.empty());
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(false);
        when(friendRequestRepository.save(any(FriendRequest.class))).thenReturn(friendRequest);
        when(userRepository.findById("user1")).thenReturn(Optional.of(user1));
        
        // When
        FriendRequestResponseDto result = friendService.sendFriendRequest("user1", dto);
        
        // Then
        assertNotNull(result);
        verify(friendRequestRepository, times(1)).save(any(FriendRequest.class));
    }
    
    @Test
    void testSendFriendRequest_SelfRequest_ThrowsException() {
        // Given
        SendFriendRequestDto dto = new SendFriendRequestDto();
        dto.setReceiverId("user1");
        
        when(userRepository.findById("user1")).thenReturn(Optional.of(user1));
        
        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            friendService.sendFriendRequest("user1", dto);
        });
        
        assertTrue(exception.getMessage().contains("ti mismo"));
        verify(friendRequestRepository, never()).save(any());
    }
    
    @Test
    void testSendFriendRequest_AlreadyFriends_ThrowsException() {
        // Given
        SendFriendRequestDto dto = new SendFriendRequestDto();
        dto.setReceiverId("user2");
        
        when(userRepository.findById("user2")).thenReturn(Optional.of(user2));
        when(friendRequestRepository.findPendingRequestBetweenUsers(
            "user1", "user2", RequestStatus.PENDING)).thenReturn(Optional.empty());
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(true);
        
        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            friendService.sendFriendRequest("user1", dto);
        });
        
        assertTrue(exception.getMessage().contains("Ya eres amigo"));
        verify(friendRequestRepository, never()).save(any());
    }
    
    @Test
    void testSendFriendRequest_DuplicateRequest_ThrowsException() {
        // Given
        SendFriendRequestDto dto = new SendFriendRequestDto();
        dto.setReceiverId("user2");
        
        when(userRepository.findById("user2")).thenReturn(Optional.of(user2));
        when(friendRequestRepository.findPendingRequestBetweenUsers(
            "user1", "user2", RequestStatus.PENDING)).thenReturn(Optional.of(friendRequest));
        
        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            friendService.sendFriendRequest("user1", dto);
        });
        
        assertTrue(exception.getMessage().contains("Ya existe una solicitud"));
        verify(friendRequestRepository, never()).save(any());
    }
    
    // ==================== TESTS DE ACEPTAR/RECHAZAR ====================
    
    @Test
    void testAcceptFriendRequest_Success() {
        // Given
        when(friendRequestRepository.findByIdAndReceiverId("request1", "user2"))
            .thenReturn(Optional.of(friendRequest));
        when(friendRequestRepository.save(any())).thenReturn(friendRequest);
        when(friendshipRepository.save(any(Friendship.class))).thenReturn(friendship);
        when(userRepository.findById("user1")).thenReturn(Optional.of(user1));
        when(userRepository.findById("user2")).thenReturn(Optional.of(user2));
        
        // When
        FriendRequestResponseDto result = friendService.acceptFriendRequest("request1", "user2");
        
        // Then
        assertNotNull(result);
        verify(friendRequestRepository, times(1)).save(any());
        verify(friendshipRepository, times(1)).save(any(Friendship.class));
    }
    
    @Test
    void testRejectFriendRequest_Success() {
        // Given
        when(friendRequestRepository.findByIdAndReceiverId("request1", "user2"))
            .thenReturn(Optional.of(friendRequest));
        when(friendRequestRepository.save(any())).thenReturn(friendRequest);
        when(userRepository.findById("user1")).thenReturn(Optional.of(user1));
        when(userRepository.findById("user2")).thenReturn(Optional.of(user2));
        
        // When
        FriendRequestResponseDto result = friendService.rejectFriendRequest("request1", "user2");
        
        // Then
        assertNotNull(result);
        verify(friendRequestRepository, times(1)).save(any());
        verify(friendshipRepository, never()).save(any());
    }
    
    // ==================== TESTS DE CONSULTAS ====================
    
    @Test
    void testGetPendingRequests_ReturnsCorrectList() {
        // Given
        List<FriendRequest> requests = new ArrayList<>();
        requests.add(friendRequest);
        
        when(friendRequestRepository.findByReceiverIdAndStatusOrderByCreatedAtDesc(
            "user2", RequestStatus.PENDING)).thenReturn(requests);
        when(userRepository.findById("user1")).thenReturn(Optional.of(user1));
        when(userRepository.findById("user2")).thenReturn(Optional.of(user2));
        
        // When
        List<FriendRequestResponseDto> result = friendService.getPendingRequests("user2");
        
        // Then
        assertEquals(1, result.size());
    }
    
    @Test
    void testGetFriends_ReturnsCorrectList() {
        // Given
        List<String> friendIds = List.of("user2", "user3");
        when(friendshipRepository.findFriendIds("user1")).thenReturn(friendIds);
        
        // When
        List<String> result = friendService.getFriends("user1");
        
        // Then
        assertEquals(2, result.size());
        assertTrue(result.contains("user2"));
        assertTrue(result.contains("user3"));
    }
    
    @Test
    void testAreFriends_ReturnsTrue_WhenFriends() {
        // Given
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(true);
        
        // When
        boolean result = friendService.areFriends("user1", "user2");
        
        // Then
        assertTrue(result);
    }
    
    @Test
    void testAreFriends_ReturnsFalse_WhenNotFriends() {
        // Given
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(false);
        
        // When
        boolean result = friendService.areFriends("user1", "user2");
        
        // Then
        assertFalse(result);
    }
    
    // ==================== TESTS DE ESTADO DE AMISTAD ====================
    
    @Test
    void testGetFriendshipStatus_Friend() {
        // Given
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(true);
        
        // When
        FriendshipStatusDto result = friendService.getFriendshipStatus("user1", "user2");
        
        // Then
        assertEquals("FRIEND", result.getStatus());
    }
    
    @Test
    void testGetFriendshipStatus_PendingSent() {
        // Given
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(false);
        when(friendRequestRepository.findPendingRequestBetweenUsers(
            "user1", "user2", RequestStatus.PENDING)).thenReturn(Optional.of(friendRequest));
        
        // When
        FriendshipStatusDto result = friendService.getFriendshipStatus("user1", "user2");
        
        // Then
        assertEquals("PENDING_SENT", result.getStatus());
    }
    
    @Test
    void testGetFriendshipStatus_None() {
        // Given
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(false);
        when(friendRequestRepository.findPendingRequestBetweenUsers(
            "user1", "user2", RequestStatus.PENDING)).thenReturn(Optional.empty());
        
        // When
        FriendshipStatusDto result = friendService.getFriendshipStatus("user1", "user2");
        
        // Then
        assertEquals("NONE", result.getStatus());
    }
    
    // ==================== TESTS DE ELIMINACIÓN ====================
    
    @Test
    void testRemoveFriend_Success() {
        // Given
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(true);
        doNothing().when(friendshipRepository).deleteByUserPair("user1", "user2");
        doNothing().when(friendRequestRepository).deleteRequestsBetweenUsers("user1", "user2");
        
        // When & Then
        assertDoesNotThrow(() -> friendService.removeFriend("user1", "user2"));
        verify(friendshipRepository, times(1)).deleteByUserPair("user1", "user2");
        verify(friendRequestRepository, times(1)).deleteRequestsBetweenUsers("user1", "user2");
    }
    
    @Test
    void testRemoveFriend_NotFriends_ThrowsException() {
        // Given
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(false);
        
        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            friendService.removeFriend("user1", "user2");
        });
        
        assertTrue(exception.getMessage().contains("No eres amigo"));
        verify(friendshipRepository, never()).deleteByUserPair(any(), any());
    }
}
