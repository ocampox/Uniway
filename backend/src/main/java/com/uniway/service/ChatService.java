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
import java.util.stream.Collectors;

/**
 * ChatService - Servicio que maneja la lógica de negocio del sistema de chat
 * 
 * Este servicio coordina las operaciones relacionadas con mensajes de chat,
 * conversaciones y gestión de estado de lectura.
 * 
 * Funcionalidades principales:
 * - Envío de mensajes con validación de amistad
 * - Consulta de mensajes con paginación
 * - Gestión de conversaciones
 * - Marcado de mensajes como leídos
 * - Eliminación suave de conversaciones
 * - Conteo de mensajes no leídos
 * - Rate limiting de mensajes
 * 
 * Requirements: 6.1-6.10, 7.1-7.8, 10.1-10.4, 13.1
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
    
    // Rate limiting: mantener registro de mensajes enviados por usuario
    private final Map<String, Queue<LocalDateTime>> userMessageTimestamps = new HashMap<>();
    private static final int MAX_MESSAGES_PER_MINUTE = 10;
    
    // ==================== ENVÍO DE MENSAJES ====================
    
    /**
     * Envía un mensaje de chat entre dos usuarios
     * 
     * Validaciones aplicadas:
     * - El receptor debe existir
     * - Los usuarios deben ser amigos (Requirement 13.1)
     * - Validación de contenido (máximo 1000 caracteres)
     * - Rate limiting (10 mensajes por minuto)
     * 
     * @param senderId ID del usuario que envía el mensaje
     * @param dto DTO con receiverId y content
     * @return DTO con los detalles del mensaje enviado
     * @throws RuntimeException si las validaciones fallan
     * 
     * Requirements: 6.1, 6.2, 13.1
     */
    public ChatMessageDto sendMessage(String senderId, SendMessageDto dto) {
        String receiverId = dto.getReceiverId();
        String content = dto.getContent();
        
        System.out.println("=== DEBUG: sendMessage ===");
        System.out.println("Sender ID: " + senderId + ", Receiver ID: " + receiverId);
        System.out.println("Content length: " + content.length());
        
        // Validación 1: Verificar que el receptor existe
        Optional<User> receiverOpt = userRepository.findById(receiverId);
        if (!receiverOpt.isPresent()) {
            throw new RuntimeException("Usuario receptor no encontrado con ID: " + receiverId);
        }
        
        // Validación 2: Verificar que son amigos (Requirement 13.1)
        boolean areFriends = friendshipRepository.areFriends(senderId, receiverId);
        if (!areFriends) {
            throw new RuntimeException("Solo puedes enviar mensajes a tus amigos");
        }
        
        // Validación 3: Verificar longitud del contenido
        if (content == null || content.trim().isEmpty()) {
            throw new RuntimeException("El mensaje no puede estar vacío");
        }
        if (content.length() > 1000) {
            throw new RuntimeException("El mensaje es demasiado largo (máximo 1000 caracteres)");
        }
        
        // Validación 4: Rate limiting (10 mensajes por minuto)
        if (!checkRateLimit(senderId)) {
            throw new RuntimeException("Has excedido el límite de mensajes. Espera un momento antes de enviar más.");
        }
        
        // Crear el mensaje
        ChatMessage message = new ChatMessage();
        message.setId(UUID.randomUUID().toString());
        message.setSenderId(senderId);
        message.setReceiverId(receiverId);
        message.setContent(content.trim());
        message.setSentAt(LocalDateTime.now());
        
        ChatMessage savedMessage = chatMessageRepository.save(message);
        System.out.println("Mensaje guardado con ID: " + savedMessage.getId());
        
        // Registrar timestamp para rate limiting
        recordMessageSent(senderId);
        
        // Convertir a DTO y retornar
        return convertToDto(savedMessage);
    }
    
    /**
     * Verifica si el usuario puede enviar más mensajes (rate limiting)
     * 
     * @param userId ID del usuario
     * @return true si puede enviar, false si excedió el límite
     * 
     * Requirements: 6.10
     */
    private boolean checkRateLimit(String userId) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime oneMinuteAgo = now.minusMinutes(1);
        
        // Obtener o crear la cola de timestamps para este usuario
        Queue<LocalDateTime> timestamps = userMessageTimestamps.computeIfAbsent(
            userId, k -> new LinkedList<>()
        );
        
        // Eliminar timestamps más antiguos de 1 minuto
        while (!timestamps.isEmpty() && timestamps.peek().isBefore(oneMinuteAgo)) {
            timestamps.poll();
        }
        
        // Verificar si está bajo el límite
        return timestamps.size() < MAX_MESSAGES_PER_MINUTE;
    }
    
    /**
     * Registra que el usuario envió un mensaje (para rate limiting)
     * 
     * @param userId ID del usuario
     */
    private void recordMessageSent(String userId) {
        Queue<LocalDateTime> timestamps = userMessageTimestamps.computeIfAbsent(
            userId, k -> new LinkedList<>()
        );
        timestamps.offer(LocalDateTime.now());
    }
    
    // ==================== CONSULTA DE MENSAJES ====================
    
    /**
     * Obtiene los mensajes de una conversación con paginación
     * 
     * Por defecto carga los 50 mensajes más recientes. Se puede usar paginación
     * para cargar mensajes más antiguos al hacer scroll.
     * 
     * @param userId ID del usuario actual
     * @param friendId ID del amigo con quien tiene la conversación
     * @param page Número de página (default 0)
     * @param size Tamaño de página (default 50)
     * @return Página con mensajes de la conversación
     * 
     * Requirements: 10.1, 10.2, 10.4
     */
    public Page<ChatMessageDto> getMessages(String userId, String friendId, int page, int size) {
        System.out.println("=== DEBUG: getMessages ===");
        System.out.println("User ID: " + userId + ", Friend ID: " + friendId);
        System.out.println("Page: " + page + ", Size: " + size);
        
        // Validar que son amigos
        boolean areFriends = friendshipRepository.areFriends(userId, friendId);
        if (!areFriends) {
            throw new RuntimeException("Solo puedes ver mensajes de tus amigos");
        }
        
        // Crear Pageable (ordenado por fecha descendente: más recientes primero)
        Pageable pageable = PageRequest.of(page, size);
        
        // Obtener mensajes de la conversación
        Page<ChatMessage> messagesPage = chatMessageRepository.findConversationMessages(
            userId, friendId, pageable
        );
        
        System.out.println("Mensajes encontrados: " + messagesPage.getTotalElements());
        
        // Convertir a DTOs
        return messagesPage.map(this::convertToDto);
    }
    
    /**
     * Obtiene el último mensaje de una conversación
     * 
     * @param userId ID del usuario actual
     * @param friendId ID del amigo
     * @return Optional con el último mensaje si existe
     */
    public Optional<ChatMessageDto> getLatestMessage(String userId, String friendId) {
        Optional<ChatMessage> messageOpt = chatMessageRepository
            .findLatestMessageInConversation(userId, friendId);
        
        return messageOpt.map(this::convertToDto);
    }
    
    // ==================== GESTIÓN DE CONVERSACIONES ====================
    
    /**
     * Obtiene la lista de conversaciones del usuario
     * 
     * Para cada amigo con quien ha intercambiado mensajes, retorna:
     * - Información del amigo
     * - Último mensaje
     * - Número de mensajes no leídos
     * - Estado en línea del amigo
     * 
     * @param userId ID del usuario
     * @return Lista de conversaciones ordenadas por actividad reciente
     * 
     * Requirements: 7.1, 7.2, 7.3
     */
    public List<ConversationDto> getConversations(String userId) {
        System.out.println("=== DEBUG: getConversations ===");
        System.out.println("User ID: " + userId);
        
        // Obtener IDs de usuarios con quien tiene conversaciones
        List<String> conversationPartnerIds = chatMessageRepository
            .findConversationPartnerIds(userId);
        
        System.out.println("Conversaciones encontradas: " + conversationPartnerIds.size());
        
        List<ConversationDto> conversations = new ArrayList<>();
        
        for (String partnerId : conversationPartnerIds) {
            // Obtener información del amigo
            Optional<User> partnerOpt = userRepository.findById(partnerId);
            if (!partnerOpt.isPresent()) {
                continue; // Saltar si el usuario no existe
            }
            
            User partner = partnerOpt.get();
            
            // Obtener último mensaje
            Optional<ChatMessage> lastMessageOpt = chatMessageRepository
                .findLatestMessageInConversation(userId, partnerId);
            
            String lastMessage = "";
            LocalDateTime lastMessageTime = null;
            
            if (lastMessageOpt.isPresent()) {
                ChatMessage msg = lastMessageOpt.get();
                lastMessage = msg.getContent();
                lastMessageTime = msg.getSentAt();
            }
            
            // Contar mensajes no leídos de este amigo
            long unreadCount = chatMessageRepository.countUnreadMessages(userId, partnerId);
            
            // Verificar estado en línea del amigo
            boolean isOnline = false;
            LocalDateTime lastSeen = null;
            
            Optional<UserOnlineStatus> statusOpt = userOnlineStatusRepository
                .findByUserId(partnerId);
            if (statusOpt.isPresent()) {
                UserOnlineStatus status = statusOpt.get();
                isOnline = status.getIsOnline();
                lastSeen = status.getLastSeen();
            }
            
            // Crear DTO de conversación
            ConversationDto conversation = new ConversationDto(
                partner.getId(),
                partner.getFullName(),
                partner.getProfileImageUrl(),
                partner.getProgram(),
                lastMessage,
                lastMessageTime,
                (int) unreadCount, // Convertir long a int
                isOnline,
                lastSeen
            );
            
            conversations.add(conversation);
        }
        
        // Ordenar por última actividad (más recientes primero)
        conversations.sort((c1, c2) -> {
            if (c1.getLastMessageTime() == null) return 1;
            if (c2.getLastMessageTime() == null) return -1;
            return c2.getLastMessageTime().compareTo(c1.getLastMessageTime());
        });
        
        return conversations;
    }
    
    // ==================== MARCADO DE MENSAJES COMO LEÍDOS ====================
    
    /**
     * Marca mensajes como leídos
     * 
     * Se puede marcar:
     * - Mensajes específicos por IDs
     * - Todos los mensajes de una conversación
     * 
     * @param userId ID del usuario que marca como leído
     * @param dto DTO con IDs de mensajes o conversationWithUserId
     * 
     * Requirements: 6.6, 7.4
     */
    public void markMessagesAsRead(String userId, MarkAsReadDto dto) {
        System.out.println("=== DEBUG: markMessagesAsRead ===");
        System.out.println("User ID: " + userId);
        
        if (dto.getMessageIds() != null && !dto.getMessageIds().isEmpty()) {
            // Marcar mensajes específicos como leídos
            System.out.println("Marcando " + dto.getMessageIds().size() + " mensajes como leídos");
            
            for (String messageId : dto.getMessageIds()) {
                chatMessageRepository.markMessageAsRead(messageId, LocalDateTime.now());
            }
        } else if (dto.getConversationWithUserId() != null) {
            // Marcar todos los mensajes de una conversación como leídos
            System.out.println("Marcando conversación completa como leída con: " + 
                             dto.getConversationWithUserId());
            
            chatMessageRepository.markMessagesAsRead(
                userId, 
                dto.getConversationWithUserId(), 
                LocalDateTime.now()
            );
        } else {
            throw new RuntimeException("Debes proporcionar messageIds o conversationWithUserId");
        }
    }
    
    /**
     * Marca un mensaje como entregado
     * 
     * @param messageId ID del mensaje
     */
    public void markMessageAsDelivered(String messageId) {
        chatMessageRepository.markMessageAsDelivered(messageId, LocalDateTime.now());
    }
    
    // ==================== CONTEO DE MENSAJES NO LEÍDOS ====================
    
    /**
     * Obtiene el número total de mensajes no leídos del usuario
     * 
     * @param userId ID del usuario
     * @return Número de mensajes no leídos
     * 
     * Requirements: 7.2, 7.3
     */
    public long getUnreadCount(String userId) {
        return chatMessageRepository.countAllUnreadMessages(userId);
    }
    
    /**
     * Obtiene el número de mensajes no leídos por conversación
     * 
     * @param userId ID del usuario
     * @param friendId ID del amigo
     * @return Número de mensajes no leídos de ese amigo
     */
    public long getUnreadCountByFriend(String userId, String friendId) {
        return chatMessageRepository.countUnreadMessages(userId, friendId);
    }
    
    // ==================== ELIMINACIÓN DE CONVERSACIONES ====================
    
    /**
     * Elimina una conversación (soft delete)
     * 
     * Solo elimina los mensajes desde la perspectiva del usuario actual.
     * El otro usuario aún puede ver la conversación.
     * 
     * @param userId ID del usuario que elimina
     * @param friendId ID del amigo cuya conversación se elimina
     * 
     * Requirements: 7.7, 7.8
     */
    public void deleteConversation(String userId, String friendId) {
        System.out.println("=== DEBUG: deleteConversation ===");
        System.out.println("User ID: " + userId + ", Friend ID: " + friendId);
        
        // Soft delete: marcar mensajes como eliminados para este usuario
        chatMessageRepository.softDeleteConversation(userId, friendId);
        
        System.out.println("Conversación eliminada (soft delete)");
    }
    
    // ==================== MÉTODOS DE CONVERSIÓN ====================
    
    /**
     * Convierte un ChatMessage a ChatMessageDto con información de usuarios
     */
    private ChatMessageDto convertToDto(ChatMessage message) {
        // Buscar información del sender y receiver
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
