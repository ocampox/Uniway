package com.uniway.service;

import com.uniway.dto.ChatMessageDto;
import com.uniway.dto.ConversationDto;
import com.uniway.dto.MarkAsReadDto;
import com.uniway.dto.SendMessageDto;
import com.uniway.entity.ChatMessage;
import com.uniway.entity.User;
import com.uniway.repository.ChatMessageRepository;
import com.uniway.repository.FriendshipRepository;
import com.uniway.repository.UserOnlineStatusRepository;
import com.uniway.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Tests unitarios para ChatService
 * 
 * Valida la lógica de negocio del sistema de chat:
 * - Envío de mensajes con validaciones
 * - Consulta de mensajes con paginación
 * - Gestión de conversaciones
 * - Marcado de mensajes como leídos
 * - Rate limiting
 * 
 * Requirements tested: 6.1-6.10, 7.1-7.8
 */
@ExtendWith(MockitoExtension.class)
public class ChatServiceTest {
    
    @Mock
    private ChatMessageRepository chatMessageRepository;
    
    @Mock
    private FriendshipRepository friendshipRepository;
    
    @Mock
    private UserRepository userRepository;
    
    @Mock
    private UserOnlineStatusRepository userOnlineStatusRepository;
    
    @InjectMocks
    private ChatService chatService;
    
    private User user1;
    private User user2;
    private ChatMessage message;
    
    @BeforeEach
    void setUp() {
        user1 = new User();
        user1.setId("user1");
        user1.setFullName("Usuario 1");
        user1.setEmail("user1@test.com");
        
        user2 = new User();
        user2.setId("user2");
        user2.setFullName("Usuario 2");
        user2.setEmail("user2@test.com");
        
        message = new ChatMessage();
        message.setId("msg1");
        message.setSenderId("user1");
        message.setReceiverId("user2");
        message.setContent("Hola");
        message.setSentAt(LocalDateTime.now());
    }
    
    // ==================== TESTS DE ENVÍO DE MENSAJES ====================
    
    @Test
    void testSendMessage_Success() {
        // Given
        SendMessageDto dto = new SendMessageDto();
        dto.setReceiverId("user2");
        dto.setContent("Hola, ¿cómo estás?");
        
        when(userRepository.findById("user2")).thenReturn(Optional.of(user2));
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(true);
        when(chatMessageRepository.save(any(ChatMessage.class))).thenReturn(message);
        when(userRepository.findById("user1")).thenReturn(Optional.of(user1));
        
        // When
        ChatMessageDto result = chatService.sendMessage("user1", dto);
        
        // Then
        assertNotNull(result);
        verify(chatMessageRepository, times(1)).save(any(ChatMessage.class));
    }
    
    @Test
    void testSendMessage_NotFriends_ThrowsException() {
        // Given
        SendMessageDto dto = new SendMessageDto();
        dto.setReceiverId("user2");
        dto.setContent("Hola");
        
        when(userRepository.findById("user2")).thenReturn(Optional.of(user2));
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(false);
        
        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            chatService.sendMessage("user1", dto);
        });
        
        assertTrue(exception.getMessage().contains("Solo puedes enviar mensajes a tus amigos"));
        verify(chatMessageRepository, never()).save(any());
    }
    
    @Test
    void testSendMessage_EmptyContent_ThrowsException() {
        // Given
        SendMessageDto dto = new SendMessageDto();
        dto.setReceiverId("user2");
        dto.setContent("");
        
        when(userRepository.findById("user2")).thenReturn(Optional.of(user2));
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(true);
        
        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            chatService.sendMessage("user1", dto);
        });
        
        assertTrue(exception.getMessage().contains("no puede estar vacío"));
        verify(chatMessageRepository, never()).save(any());
    }
    
    @Test
    void testSendMessage_ContentTooLong_ThrowsException() {
        // Given
        SendMessageDto dto = new SendMessageDto();
        dto.setReceiverId("user2");
        dto.setContent("a".repeat(1001)); // Más de 1000 caracteres
        
        when(userRepository.findById("user2")).thenReturn(Optional.of(user2));
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(true);
        
        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            chatService.sendMessage("user1", dto);
        });
        
        assertTrue(exception.getMessage().contains("demasiado largo"));
        verify(chatMessageRepository, never()).save(any());
    }
    
    // ==================== TESTS DE CONSULTA DE MENSAJES ====================
    
    @Test
    void testGetMessages_Success() {
        // Given
        List<ChatMessage> messages = List.of(message);
        Page<ChatMessage> page = new PageImpl<>(messages);
        
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(true);
        when(chatMessageRepository.findConversationMessages(
            eq("user1"), eq("user2"), any(PageRequest.class))).thenReturn(page);
        when(userRepository.findById("user1")).thenReturn(Optional.of(user1));
        when(userRepository.findById("user2")).thenReturn(Optional.of(user2));
        
        // When
        Page<ChatMessageDto> result = chatService.getMessages("user1", "user2", 0, 50);
        
        // Then
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
    }
    
    @Test
    void testGetMessages_NotFriends_ThrowsException() {
        // Given
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(false);
        
        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            chatService.getMessages("user1", "user2", 0, 50);
        });
        
        assertTrue(exception.getMessage().contains("Solo puedes ver mensajes de tus amigos"));
    }
    
    // ==================== TESTS DE CONVERSACIONES ====================
    
    @Test
    void testGetConversations_ReturnsCorrectList() {
        // Given
        List<String> partnerIds = List.of("user2");
        
        when(chatMessageRepository.findConversationPartnerIds("user1")).thenReturn(partnerIds);
        when(userRepository.findById("user2")).thenReturn(Optional.of(user2));
        when(chatMessageRepository.findLatestMessageInConversation("user1", "user2"))
            .thenReturn(Optional.of(message));
        when(chatMessageRepository.countUnreadMessages("user1", "user2")).thenReturn(5L);
        when(userOnlineStatusRepository.findByUserId("user2")).thenReturn(Optional.empty());
        
        // When
        List<ConversationDto> result = chatService.getConversations("user1");
        
        // Then
        assertEquals(1, result.size());
        assertEquals("user2", result.get(0).getFriendId());
        assertEquals(5, result.get(0).getUnreadCount());
    }
    
    // ==================== TESTS DE MARCADO COMO LEÍDO ====================
    
    @Test
    void testMarkMessagesAsRead_ByConversation() {
        // Given
        MarkAsReadDto dto = new MarkAsReadDto();
        dto.setConversationWithUserId("user2");
        
        when(chatMessageRepository.markMessagesAsRead(
            eq("user1"), eq("user2"), any(LocalDateTime.class))).thenReturn(1);
        
        // When & Then
        assertDoesNotThrow(() -> chatService.markMessagesAsRead("user1", dto));
        verify(chatMessageRepository, times(1)).markMessagesAsRead(
            eq("user1"), eq("user2"), any(LocalDateTime.class));
    }
    
    @Test
    void testMarkMessagesAsRead_ByMessageIds() {
        // Given
        MarkAsReadDto dto = new MarkAsReadDto();
        dto.setMessageIds(List.of("msg1", "msg2"));
        
        when(chatMessageRepository.markMessageAsRead(
            anyString(), any(LocalDateTime.class))).thenReturn(1);
        
        // When & Then
        assertDoesNotThrow(() -> chatService.markMessagesAsRead("user1", dto));
        verify(chatMessageRepository, times(2)).markMessageAsRead(
            anyString(), any(LocalDateTime.class));
    }
    
    // ==================== TESTS DE CONTEO NO LEÍDOS ====================
    
    @Test
    void testGetUnreadCount_ReturnsCorrectCount() {
        // Given
        when(chatMessageRepository.countAllUnreadMessages("user1")).thenReturn(10L);
        
        // When
        long result = chatService.getUnreadCount("user1");
        
        // Then
        assertEquals(10, result);
    }
    
    @Test
    void testGetUnreadCountByFriend_ReturnsCorrectCount() {
        // Given
        when(chatMessageRepository.countUnreadMessages("user1", "user2")).thenReturn(5L);
        
        // When
        long result = chatService.getUnreadCountByFriend("user1", "user2");
        
        // Then
        assertEquals(5, result);
    }
    
    // ==================== TESTS DE ELIMINACIÓN ====================
    
    @Test
    void testDeleteConversation_Success() {
        // Given
        when(chatMessageRepository.softDeleteConversationForUser("user1", "user2")).thenReturn(2);
        
        // When & Then
        assertDoesNotThrow(() -> chatService.deleteConversation("user1", "user2"));
        verify(chatMessageRepository, times(1)).softDeleteConversationForUser("user1", "user2");
    }
    
    @Test
    void testSendMessage_SanitizesScriptTags() {
        // Given
        SendMessageDto dto = new SendMessageDto("user2", "<script>alert('xss')</script>Hola seguro");
        
        when(userRepository.findById("user2")).thenReturn(Optional.of(user2));
        when(friendshipRepository.areFriends("user1", "user2")).thenReturn(true);
        when(chatMessageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findById("user1")).thenReturn(Optional.of(user1));
        
        // When
        ChatMessageDto result = chatService.sendMessage("user1", dto);
        
        // Then
        assertEquals("Hola seguro", result.getContent());
    }
}
