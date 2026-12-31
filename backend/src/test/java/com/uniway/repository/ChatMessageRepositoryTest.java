package com.uniway.repository;

import com.uniway.entity.ChatMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitarios para ChatMessageRepository
 * 
 * Valida las operaciones del repositorio de mensajes de chat:
 * - Paginación de mensajes (Requirement 10.1, 10.2)
 * - Consultas de mensajes no leídos
 * - Actualización de estados (read receipts - Requirement 6.6)
 * - Soft delete de conversaciones
 * - Consultas para lista de conversaciones
 * 
 * NOTA: Estos tests requieren una base de datos H2 o MySQL configurada.
 * Para ejecutarlos, agregue H2 a las dependencias del pom.xml o configure
 * application-test.properties con una base de datos de prueba.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class ChatMessageRepositoryTest {
    
    @Autowired
    private TestEntityManager entityManager;
    
    @Autowired
    private ChatMessageRepository chatMessageRepository;
    
    private String user1Id;
    private String user2Id;
    private String user3Id;
    
    @BeforeEach
    void setUp() {
        user1Id = UUID.randomUUID().toString();
        user2Id = UUID.randomUUID().toString();
        user3Id = UUID.randomUUID().toString();
        
        // Limpiar base de datos antes de cada test
        chatMessageRepository.deleteAll();
    }
    
    // ==================== TESTS DE PAGINACIÓN ====================
    
    @Test
    void testFindConversationMessages_WithPagination() {
        // Given: 100 mensajes en una conversación
        for (int i = 0; i < 100; i++) {
            ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(),
                i % 2 == 0 ? user1Id : user2Id,
                i % 2 == 0 ? user2Id : user1Id,
                "Message " + i
            );
            message.setSentAt(LocalDateTime.now().minusMinutes(100 - i));
            chatMessageRepository.save(message);
        }
        
        // When: Pedir primera página de 50 mensajes
        Pageable pageable = PageRequest.of(0, 50);
        Page<ChatMessage> page = chatMessageRepository.findConversationMessages(user1Id, user2Id, pageable);
        
        // Then: Debe retornar 50 mensajes (los más recientes)
        assertThat(page.getContent()).hasSize(50);
        assertThat(page.getTotalElements()).isEqualTo(100);
        assertThat(page.getTotalPages()).isEqualTo(2);
        assertThat(page.hasNext()).isTrue();
        
        // Verificar que están ordenados por fecha descendente (más recientes primero)
        List<ChatMessage> messages = page.getContent();
        for (int i = 0; i < messages.size() - 1; i++) {
            assertThat(messages.get(i).getSentAt())
                .isAfterOrEqualTo(messages.get(i + 1).getSentAt());
        }
    }
    
    @Test
    void testFindConversationMessages_SecondPage() {
        // Given: 100 mensajes
        for (int i = 0; i < 100; i++) {
            ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(),
                user1Id,
                user2Id,
                "Message " + i
            );
            message.setSentAt(LocalDateTime.now().minusMinutes(100 - i));
            chatMessageRepository.save(message);
        }
        
        // When: Pedir segunda página (mensajes más antiguos)
        Pageable pageable = PageRequest.of(1, 50);
        Page<ChatMessage> page = chatMessageRepository.findConversationMessages(user1Id, user2Id, pageable);
        
        // Then: Debe retornar los 50 mensajes restantes
        assertThat(page.getContent()).hasSize(50);
        assertThat(page.hasNext()).isFalse();
    }
    
    @Test
    void testFindConversationMessages_ExcludesDeletedMessages() {
        // Given: 5 mensajes, 2 eliminados
        for (int i = 0; i < 5; i++) {
            ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(),
                user1Id,
                user2Id,
                "Message " + i
            );
            if (i < 2) {
                message.setIsDeleted(true);
            }
            chatMessageRepository.save(message);
        }
        
        // When: Consultar conversación
        Page<ChatMessage> page = chatMessageRepository.findConversationMessages(
            user1Id, user2Id, PageRequest.of(0, 50)
        );
        
        // Then: Solo debe retornar 3 mensajes (los no eliminados)
        assertThat(page.getContent()).hasSize(3);
        assertThat(page.getContent()).allMatch(m -> !m.getIsDeleted());
    }
    
    // ==================== TESTS DE ÚLTIMO MENSAJE ====================
    
    @Test
    void testFindLatestMessageInConversation_ReturnsNewest() {
        // Given: 3 mensajes con diferentes timestamps
        ChatMessage old = new ChatMessage(UUID.randomUUID().toString(), user1Id, user2Id, "Old message");
        old.setSentAt(LocalDateTime.now().minusHours(2));
        chatMessageRepository.save(old);
        
        ChatMessage middle = new ChatMessage(UUID.randomUUID().toString(), user2Id, user1Id, "Middle message");
        middle.setSentAt(LocalDateTime.now().minusHours(1));
        chatMessageRepository.save(middle);
        
        ChatMessage latest = new ChatMessage(UUID.randomUUID().toString(), user1Id, user2Id, "Latest message");
        latest.setSentAt(LocalDateTime.now());
        chatMessageRepository.save(latest);
        
        // When: Buscar último mensaje
        Optional<ChatMessage> result = chatMessageRepository.findLatestMessageInConversation(user1Id, user2Id);
        
        // Then: Debe retornar el mensaje más reciente
        assertThat(result).isPresent();
        assertThat(result.get().getContent()).isEqualTo("Latest message");
    }
    
    @Test
    void testFindLatestMessageInConversation_EmptyConversation() {
        // When: Buscar en conversación vacía
        Optional<ChatMessage> result = chatMessageRepository.findLatestMessageInConversation(user1Id, user2Id);
        
        // Then: Debe retornar vacío
        assertThat(result).isEmpty();
    }
    
    // ==================== TESTS DE MENSAJES NO LEÍDOS ====================
    
    @Test
    void testFindUnreadMessages_OnlyReturnsUnread() {
        // Given: 5 mensajes, 3 leídos y 2 no leídos
        for (int i = 0; i < 5; i++) {
            ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(),
                user1Id,
                user2Id,
                "Message " + i
            );
            if (i < 3) {
                message.setReadAt(LocalDateTime.now());
            }
            chatMessageRepository.save(message);
        }
        
        // When: Buscar mensajes no leídos
        List<ChatMessage> unread = chatMessageRepository.findUnreadMessages(user2Id, user1Id);
        
        // Then: Debe retornar solo 2 mensajes
        assertThat(unread).hasSize(2);
        assertThat(unread).allMatch(m -> m.getReadAt() == null);
    }
    
    @Test
    void testCountUnreadMessages_ReturnsCorrectCount() {
        // Given: 7 mensajes no leídos de user1 a user2
        for (int i = 0; i < 7; i++) {
            ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(),
                user1Id,
                user2Id,
                "Unread message " + i
            );
            chatMessageRepository.save(message);
        }
        
        // And: 3 mensajes leídos
        for (int i = 0; i < 3; i++) {
            ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(),
                user1Id,
                user2Id,
                "Read message " + i
            );
            message.setReadAt(LocalDateTime.now());
            chatMessageRepository.save(message);
        }
        
        // When: Contar no leídos
        long count = chatMessageRepository.countUnreadMessages(user2Id, user1Id);
        
        // Then: Debe contar solo 7
        assertThat(count).isEqualTo(7);
    }
    
    @Test
    void testCountAllUnreadMessages_FromMultipleSenders() {
        // Given: Mensajes no leídos de múltiples remitentes
        // 3 mensajes de user1
        for (int i = 0; i < 3; i++) {
            ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(),
                user1Id,
                user2Id,
                "From user1"
            );
            chatMessageRepository.save(message);
        }
        
        // 5 mensajes de user3
        for (int i = 0; i < 5; i++) {
            ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(),
                user3Id,
                user2Id,
                "From user3"
            );
            chatMessageRepository.save(message);
        }
        
        // When: Contar todos los no leídos de user2
        long count = chatMessageRepository.countAllUnreadMessages(user2Id);
        
        // Then: Debe contar 8 total
        assertThat(count).isEqualTo(8);
    }
    
    // ==================== TESTS DE ACTUALIZACIÓN ====================
    
    @Test
    void testMarkMessagesAsRead_UpdatesMultipleMessages() {
        // Given: 5 mensajes no leídos
        for (int i = 0; i < 5; i++) {
            ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(),
                user1Id,
                user2Id,
                "Message " + i
            );
            chatMessageRepository.save(message);
        }
        
        // When: Marcar todos como leídos
        LocalDateTime readTime = LocalDateTime.now();
        int updated = chatMessageRepository.markMessagesAsRead(user2Id, user1Id, readTime);
        
        // Then: Debe actualizar 5 mensajes
        assertThat(updated).isEqualTo(5);
        
        // Verificar que todos tienen readAt
        List<ChatMessage> messages = chatMessageRepository.findAll();
        assertThat(messages).allMatch(m -> m.getReadAt() != null);
        assertThat(messages).allMatch(m -> m.getDeliveredAt() != null);
    }
    
    @Test
    void testMarkMessageAsDelivered_SingleMessage() {
        // Given: Un mensaje sin deliveredAt
        ChatMessage message = new ChatMessage(
            UUID.randomUUID().toString(),
            user1Id,
            user2Id,
            "Test message"
        );
        message = chatMessageRepository.save(message);
        
        // When: Marcar como entregado
        LocalDateTime deliveredTime = LocalDateTime.now();
        int updated = chatMessageRepository.markMessageAsDelivered(message.getId(), deliveredTime);
        
        // Then: Debe actualizar 1 mensaje
        assertThat(updated).isEqualTo(1);
        
        ChatMessage updated_message = chatMessageRepository.findById(message.getId()).get();
        assertThat(updated_message.getDeliveredAt()).isNotNull();
        assertThat(updated_message.getReadAt()).isNull();
    }
    
    @Test
    void testMarkMessageAsRead_AlsoSetsDelivered() {
        // Given: Un mensaje sin deliveredAt ni readAt
        ChatMessage message = new ChatMessage(
            UUID.randomUUID().toString(),
            user1Id,
            user2Id,
            "Test message"
        );
        message = chatMessageRepository.save(message);
        
        // When: Marcar como leído
        LocalDateTime readTime = LocalDateTime.now();
        int updated = chatMessageRepository.markMessageAsRead(message.getId(), readTime);
        
        // Then: Debe actualizar 1 mensaje con ambos timestamps
        assertThat(updated).isEqualTo(1);
        
        ChatMessage updatedMessage = chatMessageRepository.findById(message.getId()).get();
        assertThat(updatedMessage.getReadAt()).isNotNull();
        assertThat(updatedMessage.getDeliveredAt()).isNotNull();
    }
    
    // ==================== TESTS DE ELIMINACIÓN ====================
    
    @Test
    void testSoftDeleteConversation_MarksAsDeleted() {
        // Given: 10 mensajes en una conversación
        for (int i = 0; i < 10; i++) {
            ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(),
                i % 2 == 0 ? user1Id : user2Id,
                i % 2 == 0 ? user2Id : user1Id,
                "Message " + i
            );
            chatMessageRepository.save(message);
        }
        
        // And: Algunos mensajes con otro usuario (no deben eliminarse)
        for (int i = 0; i < 3; i++) {
            ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(),
                user1Id,
                user3Id,
                "Other conversation"
            );
            chatMessageRepository.save(message);
        }
        
        // When: Eliminar conversación entre user1 y user2
        int deleted = chatMessageRepository.softDeleteConversation(user1Id, user2Id);
        
        // Then: Debe marcar 10 mensajes como eliminados
        assertThat(deleted).isEqualTo(10);
        
        // Verificar que los de user1-user2 están eliminados
        List<ChatMessage> user1user2 = chatMessageRepository.findAll().stream()
            .filter(m -> (m.getSenderId().equals(user1Id) && m.getReceiverId().equals(user2Id))
                      || (m.getSenderId().equals(user2Id) && m.getReceiverId().equals(user1Id)))
            .toList();
        assertThat(user1user2).allMatch(ChatMessage::getIsDeleted);
        
        // Verificar que los de user1-user3 NO están eliminados
        List<ChatMessage> user1user3 = chatMessageRepository.findAll().stream()
            .filter(m -> m.getSenderId().equals(user1Id) && m.getReceiverId().equals(user3Id))
            .toList();
        assertThat(user1user3).hasSize(3);
        assertThat(user1user3).noneMatch(ChatMessage::getIsDeleted);
    }
    
    // ==================== TESTS DE LISTA DE CONVERSACIONES ====================
    
    @Test
    void testFindConversationPartnerIds_ReturnsUniqueUsers() {
        // Given: Mensajes con múltiples usuarios
        // Conversación con user2 (10 mensajes)
        for (int i = 0; i < 10; i++) {
            ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(),
                i % 2 == 0 ? user1Id : user2Id,
                i % 2 == 0 ? user2Id : user1Id,
                "Message with user2"
            );
            chatMessageRepository.save(message);
        }
        
        // Conversación con user3 (5 mensajes)
        for (int i = 0; i < 5; i++) {
            ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(),
                user1Id,
                user3Id,
                "Message with user3"
            );
            chatMessageRepository.save(message);
        }
        
        // When: Buscar IDs de conversaciones de user1
        List<String> partnerIds = chatMessageRepository.findConversationPartnerIds(user1Id);
        
        // Then: Debe retornar user2 y user3 (sin duplicados)
        assertThat(partnerIds).hasSize(2);
        assertThat(partnerIds).containsExactlyInAnyOrder(user2Id, user3Id);
    }
    
    @Test
    void testFindConversationPartnerIds_ExcludesDeletedConversations() {
        // Given: Mensajes con user2 (todos eliminados)
        for (int i = 0; i < 5; i++) {
            ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(),
                user1Id,
                user2Id,
                "Deleted message"
            );
            message.setIsDeleted(true);
            chatMessageRepository.save(message);
        }
        
        // And: Mensajes con user3 (no eliminados)
        for (int i = 0; i < 3; i++) {
            ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(),
                user1Id,
                user3Id,
                "Active message"
            );
            chatMessageRepository.save(message);
        }
        
        // When: Buscar partners de user1
        List<String> partnerIds = chatMessageRepository.findConversationPartnerIds(user1Id);
        
        // Then: Solo debe retornar user3
        assertThat(partnerIds).hasSize(1);
        assertThat(partnerIds).containsExactly(user3Id);
    }
    
    @Test
    void testSoftDeleteConversationForUser_OnlyHidesForDeletingUser() {
        // Given: Mensajes en ambos sentidos entre user1 y user2
        ChatMessage m1 = new ChatMessage(UUID.randomUUID().toString(), user1Id, user2Id, "Hola de user1");
        ChatMessage m2 = new ChatMessage(UUID.randomUUID().toString(), user2Id, user1Id, "Respuesta de user2");
        chatMessageRepository.save(m1);
        chatMessageRepository.save(m2);
        
        // When: user1 elimina la conversación solo para sí mismo (Req 7.8)
        int updated = chatMessageRepository.softDeleteConversationForUser(user1Id, user2Id);
        entityManager.flush();
        entityManager.clear();
        
        // Then: user1 ya no ve los mensajes ni la conversación, pero user2 sí conserva ambos
        assertThat(updated).isEqualTo(2);
        assertThat(chatMessageRepository.findConversationMessages(user1Id, user2Id, PageRequest.of(0, 50)).getContent()).isEmpty();
        assertThat(chatMessageRepository.findConversationPartnerIds(user1Id)).doesNotContain(user2Id);
        
        assertThat(chatMessageRepository.findConversationMessages(user2Id, user1Id, PageRequest.of(0, 50)).getContent()).hasSize(2);
        assertThat(chatMessageRepository.findConversationPartnerIds(user2Id)).contains(user1Id);
    }
}
