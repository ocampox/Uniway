package com.uniway.service;

import com.uniway.dto.*;
import com.uniway.entity.ChatMessage;
import com.uniway.entity.User;
import com.uniway.entity.UserOnlineStatus;
import com.uniway.repository.ChatMessageRepository;
import com.uniway.repository.FriendshipRepository;
import com.uniway.repository.UserOnlineStatusRepository;
import com.uniway.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * ChatService - Servicio que maneja la lógica de negocio del sistema de chat.
 * Requirements: 6.1-6.10, 7.1-7.8, 10.1-10.4, 13.1-13.5
 */
@Service
@Transactional
public class ChatService {

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private FriendshipRepository friendshipRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserOnlineStatusRepository userOnlineStatusRepository;

    @Autowired(required = false)
    private OnlineStatusService onlineStatusService;

    // Rate limiting thread-safe por usuario (10 mensajes por minuto - Req 6.10)
    private final Map<String, Deque<LocalDateTime>> userMessageTimestamps = new ConcurrentHashMap<>();
    private static final int MAX_MESSAGES_PER_MINUTE = 10;

    // Patrones de sanitización XSS (Req 13.3)
    private static final Pattern SCRIPT_BLOCK_PATTERN =
            Pattern.compile("(?is)<script[^>]*>.*?</script>");
    private static final Pattern HTML_TAG_PATTERN =
            Pattern.compile("<[^>]+>");

    public static class ForbiddenChatAccessException extends RuntimeException {
        public ForbiddenChatAccessException(String message) {
            super(message);
        }
    }

    public static class RateLimitExceededException extends RuntimeException {
        public RateLimitExceededException(String message) {
            super(message);
        }
    }

    // ==================== ENVÍO DE MENSAJES ====================

    public ChatMessageDto sendMessage(String senderId, SendMessageDto dto) {
        String receiverId = dto.getReceiverId();
        String rawContent = dto.getContent();

        // Validación 1: Verificar que el receptor existe
        Optional<User> receiverOpt = userRepository.findById(receiverId);
        if (receiverOpt.isEmpty()) {
            throw new RuntimeException("Usuario receptor no encontrado con ID: " + receiverId);
        }

        // Validación 2: Verificar que son amigos (Requirement 13.1, 13.2 -> HTTP 403)
        boolean areFriends = friendshipRepository.areFriends(senderId, receiverId);
        if (!areFriends) {
            throw new ForbiddenChatAccessException("Solo puedes enviar mensajes a tus amigos");
        }

        // Validación 3: Sanitización XSS y longitud (Requirement 6.2, 13.3)
        if (rawContent == null || rawContent.trim().isEmpty()) {
            throw new RuntimeException("El mensaje no puede estar vacío");
        }
        if (rawContent.length() > 1000) {
            throw new RuntimeException("El mensaje es demasiado largo (máximo 1000 caracteres)");
        }
        String sanitizedContent = sanitizeContent(rawContent);
        if (sanitizedContent.isEmpty()) {
            throw new RuntimeException("El mensaje no puede estar vacío o contener código no permitido");
        }

        // Validación 4: Rate limiting thread-safe (10 mensajes por minuto -> HTTP 429)
        if (!tryAcquireRateLimitSlot(senderId)) {
            throw new RateLimitExceededException(
                    "Has excedido el límite de mensajes. Espera un momento antes de enviar más.");
        }

        // Si el cliente envía un tempId UUID válido (<=36 chars) y libre, usarlo como ID definitivo
        // para que Room actualice el registro optimista en lugar de duplicarlo
        String messageId = resolveMessageId(dto.getTempId());

        ChatMessage message = new ChatMessage();
        message.setId(messageId);
        message.setSenderId(senderId);
        message.setReceiverId(receiverId);
        message.setContent(sanitizedContent);
        message.setSentAt(LocalDateTime.now());
        message.setDeliveredAt(LocalDateTime.now());

        ChatMessage savedMessage = chatMessageRepository.save(message);
        ChatMessageDto responseDto = convertToDto(savedMessage);
        responseDto.setTempId(dto.getTempId() != null ? dto.getTempId() : savedMessage.getId());
        return responseDto;
    }

    static String sanitizeContent(String content) {
        String withoutScripts = SCRIPT_BLOCK_PATTERN.matcher(content).replaceAll("");
        String withoutTags = HTML_TAG_PATTERN.matcher(withoutScripts).replaceAll("");
        return withoutTags.trim();
    }

    private String resolveMessageId(String tempId) {
        if (tempId != null) {
            String trimmed = tempId.trim();
            if (!trimmed.isEmpty() && trimmed.length() <= 36 && !chatMessageRepository.existsById(trimmed)) {
                return trimmed;
            }
        }
        return UUID.randomUUID().toString();
    }

    private boolean tryAcquireRateLimitSlot(String userId) {
        Deque<LocalDateTime> timestamps = userMessageTimestamps.computeIfAbsent(
                userId, k -> new ArrayDeque<>()
        );
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime oneMinuteAgo = now.minusMinutes(1);

        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(oneMinuteAgo)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= MAX_MESSAGES_PER_MINUTE) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }

    // ==================== CONSULTA DE MENSAJES ====================

    public Page<ChatMessageDto> getMessages(String userId, String friendId, int page, int size) {
        boolean areFriends = friendshipRepository.areFriends(userId, friendId);
        if (!areFriends) {
            throw new ForbiddenChatAccessException("Solo puedes ver mensajes de tus amigos");
        }

        Pageable pageable = PageRequest.of(page, size);
        Page<ChatMessage> messagesPage = chatMessageRepository.findConversationMessages(
                userId, friendId, pageable
        );
        return messagesPage.map(this::convertToDto);
    }

    public Optional<ChatMessageDto> getLatestMessage(String userId, String friendId) {
        if (!friendshipRepository.areFriends(userId, friendId)) {
            throw new ForbiddenChatAccessException("Solo puedes ver mensajes de tus amigos");
        }
        return chatMessageRepository
                .findLatestMessageInConversation(userId, friendId)
                .map(this::convertToDto);
    }

    // ==================== GESTIÓN DE CONVERSACIONES ====================

    public List<ConversationDto> getConversations(String userId) {
        List<String> conversationPartnerIds = chatMessageRepository
                .findConversationPartnerIds(userId);

        List<ConversationDto> conversations = new ArrayList<>();

        for (String partnerId : conversationPartnerIds) {
            Optional<User> partnerOpt = userRepository.findById(partnerId);
            if (partnerOpt.isEmpty()) {
                continue;
            }

            User partner = partnerOpt.get();
            Optional<ChatMessage> lastMessageOpt = chatMessageRepository
                    .findLatestMessageInConversation(userId, partnerId);

            String lastMessage = "";
            LocalDateTime lastMessageTime = null;
            String lastMessageSenderId = null;

            if (lastMessageOpt.isPresent()) {
                ChatMessage msg = lastMessageOpt.get();
                lastMessage = msg.getContent();
                lastMessageTime = msg.getSentAt();
                lastMessageSenderId = msg.getSenderId();
            }

            long unreadCount = chatMessageRepository.countUnreadMessages(userId, partnerId);

            boolean isOnline = false;
            LocalDateTime lastSeen = null;
            boolean hidden = false;

            Optional<UserOnlineStatus> statusOpt = userOnlineStatusRepository.findByUserId(partnerId);
            if (statusOpt.isPresent()) {
                UserOnlineStatus status = statusOpt.get();
                hidden = Boolean.TRUE.equals(status.getHideOnlineStatus());
                if (!hidden) {
                    isOnline = Boolean.TRUE.equals(status.getIsOnline());
                    lastSeen = status.getLastSeen();
                }
            }
            if (!hidden && onlineStatusService != null && onlineStatusService.isUserOnline(partnerId)) {
                isOnline = true;
                lastSeen = onlineStatusService.getLastSeen(partnerId);
            }

            ConversationDto conversation = new ConversationDto(
                    partner.getId(),
                    partner.getFullName(),
                    partner.getProfileImageUrl(),
                    partner.getProgram(),
                    lastMessage,
                    lastMessageTime,
                    (int) unreadCount,
                    isOnline,
                    lastSeen
            );
            conversation.setFriendEmail(partner.getEmail());
            conversation.setLastMessageSenderId(lastMessageSenderId);

            conversations.add(conversation);
        }

        conversations.sort((c1, c2) -> {
            if (c1.getLastMessageTime() == null) return 1;
            if (c2.getLastMessageTime() == null) return -1;
            return c2.getLastMessageTime().compareTo(c1.getLastMessageTime());
        });

        return conversations;
    }

    // ==================== MARCADO DE MENSAJES COMO LEÍDOS ====================

    public void markMessagesAsRead(String userId, MarkAsReadDto dto) {
        if (dto.getMessageIds() != null && !dto.getMessageIds().isEmpty()) {
            LocalDateTime now = LocalDateTime.now();
            for (String messageId : dto.getMessageIds()) {
                chatMessageRepository.markMessageAsRead(messageId, now);
            }
        } else if (dto.getConversationWithUserId() != null) {
            chatMessageRepository.markMessagesAsRead(
                    userId,
                    dto.getConversationWithUserId(),
                    LocalDateTime.now()
            );
        } else {
            throw new RuntimeException("Debes proporcionar messageIds o conversationWithUserId");
        }
    }

    public void markMessageAsDelivered(String messageId) {
        chatMessageRepository.markMessageAsDelivered(messageId, LocalDateTime.now());
    }

    // ==================== CONTEO DE MENSAJES NO LEÍDOS ====================

    public long getUnreadCount(String userId) {
        return chatMessageRepository.countAllUnreadMessages(userId);
    }

    public long getConversationsWithUnreadCount(String userId) {
        return chatMessageRepository.countConversationsWithUnreadMessages(userId);
    }

    public long getUnreadCountByFriend(String userId, String friendId) {
        return chatMessageRepository.countUnreadMessages(userId, friendId);
    }

    // ==================== ELIMINACIÓN DE CONVERSACIONES ====================

    /**
     * Elimina una conversación únicamente para el usuario actual (Requirement 7.8)
     */
    public void deleteConversation(String userId, String friendId) {
        chatMessageRepository.softDeleteConversationForUser(userId, friendId);
    }

    // ==================== MÉTODOS DE CONVERSIÓN ====================

    private ChatMessageDto convertToDto(ChatMessage message) {
        Optional<User> senderOpt = userRepository.findById(message.getSenderId());
        Optional<User> receiverOpt = userRepository.findById(message.getReceiverId());

        String senderName = "Usuario desconocido";
        String senderProfileUrl = null;
        String receiverName = "Usuario desconocido";
        String receiverProfileUrl = null;

        if (senderOpt.isPresent()) {
            User sender = senderOpt.get();
            senderName = sender.getFullName();
            senderProfileUrl = sender.getProfileImageUrl();
        }

        if (receiverOpt.isPresent()) {
            User receiver = receiverOpt.get();
            receiverName = receiver.getFullName();
            receiverProfileUrl = receiver.getProfileImageUrl();
        }

        ChatMessageDto dto = new ChatMessageDto();
        dto.setId(message.getId());
        dto.setSenderId(message.getSenderId());
        dto.setSenderName(senderName);
        dto.setSenderProfileUrl(senderProfileUrl);
        dto.setReceiverId(message.getReceiverId());
        dto.setReceiverName(receiverName);
        dto.setReceiverProfileUrl(receiverProfileUrl);
        dto.setContent(message.getContent());
        dto.setSentAt(message.getSentAt());
        dto.setDeliveredAt(message.getDeliveredAt());
        dto.setReadAt(message.getReadAt());
        dto.setIsRead(message.isRead());

        return dto;
    }
}
