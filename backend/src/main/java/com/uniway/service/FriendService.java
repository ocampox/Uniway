package com.uniway.service;

import com.uniway.dto.*;
import com.uniway.entity.FriendRequest;
import com.uniway.entity.Friendship;
import com.uniway.entity.RequestStatus;
import com.uniway.entity.User;
import com.uniway.repository.FriendRequestRepository;
import com.uniway.repository.FriendshipRepository;
import com.uniway.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * FriendService - Servicio que maneja la lógica de negocio del sistema de amistades
 * 
 * Este servicio coordina las operaciones relacionadas con solicitudes de amistad,
 * gestión de amigos y validaciones de relaciones entre usuarios.
 * 
 * Funcionalidades principales:
 * - Envío de solicitudes de amistad con validaciones
 * - Aceptación y rechazo de solicitudes
 * - Consulta de amigos y solicitudes pendientes
 * - Eliminación de amistades
 * - Validación de estado de amistad entre usuarios
 * 
 * Requirements: 1.1-1.6, 2.1-2.6, 3.1-3.7
 */
@Service
@Transactional
public class FriendService {
    
    @Autowired
    private FriendRequestRepository friendRequestRepository;
    
    @Autowired
    private FriendshipRepository friendshipRepository;
    
    @Autowired
    private UserRepository userRepository;
    
    // ==================== ENVÍO DE SOLICITUDES ====================
    
    /**
     * Envía una solicitud de amistad de un usuario a otro
     * 
     * Validaciones aplicadas:
     * - El receptor debe existir
     * - No puede enviar solicitud a sí mismo (Requirement 1.6)
     * - No puede haber solicitud pendiente previa (Requirement 1.5)
     * - No puede haber amistad existente (Requirement 1.4)
     * 
     * @param senderId ID del usuario que envía la solicitud
     * @param dto DTO con el ID del receptor
     * @return DTO con los detalles de la solicitud creada
     * @throws RuntimeException si las validaciones fallan
     * 
     * Requirements: 1.1, 1.3, 1.5, 1.6
     */
    public FriendRequestResponseDto sendFriendRequest(String senderId, SendFriendRequestDto dto) {
        String receiverId = dto.getReceiverId();
        
        System.out.println("=== DEBUG: sendFriendRequest ===");
        System.out.println("Sender ID: " + senderId + ", Receiver ID: " + receiverId);
        
        // Validación 1: Verificar que el receptor existe
        Optional<User> receiverOpt = userRepository.findById(receiverId);
        if (!receiverOpt.isPresent()) {
            throw new RuntimeException("Usuario receptor no encontrado con ID: " + receiverId);
        }
        
        // Validación 2: No puede enviar solicitud a sí mismo (Requirement 1.6)
        if (senderId.equals(receiverId)) {
            throw new RuntimeException("No puedes enviarte una solicitud de amistad a ti mismo");
        }
        
        // Validación 3: Verificar que no existe solicitud pendiente (Requirement 1.5)
        Optional<FriendRequest> existingRequest = 
            friendRequestRepository.findPendingRequestBetweenUsers(senderId, receiverId, RequestStatus.PENDING);
        if (existingRequest.isPresent()) {
            throw new RuntimeException("Ya existe una solicitud de amistad pendiente entre estos usuarios");
        }
        
        // Validación 4: Verificar que no son amigos ya (Requirement 1.4)
        boolean areFriends = friendshipRepository.areFriends(senderId, receiverId);
        if (areFriends) {
            throw new RuntimeException("Ya eres amigo de este usuario");
        }
        
        // Crear la solicitud de amistad
        FriendRequest friendRequest = new FriendRequest();
        friendRequest.setId(UUID.randomUUID().toString());
        friendRequest.setSenderId(senderId);
        friendRequest.setReceiverId(receiverId);
        friendRequest.setStatus(RequestStatus.PENDING);
        
        FriendRequest savedRequest = friendRequestRepository.save(friendRequest);
        System.out.println("Solicitud de amistad creada con ID: " + savedRequest.getId());
        
        // Convertir a DTO y retornar
        return convertToResponseDto(savedRequest);
    }
    
    // ==================== ACEPTAR/RECHAZAR SOLICITUDES ====================
    
    /**
     * Acepta una solicitud de amistad y crea la relación de amistad
     * 
     * @param requestId ID de la solicitud a aceptar
     * @param userId ID del usuario que acepta (debe ser el receptor)
     * @return DTO con los detalles de la solicitud aceptada
     * @throws RuntimeException si la solicitud no existe o el usuario no es el receptor
     * 
     * Requirements: 2.3, 2.4
     */
    public FriendRequestResponseDto acceptFriendRequest(String requestId, String userId) {
        System.out.println("=== DEBUG: acceptFriendRequest ===");
        System.out.println("Request ID: " + requestId + ", User ID: " + userId);
        
        // Buscar la solicitud y verificar que el usuario es el receptor
        Optional<FriendRequest> requestOpt = 
            friendRequestRepository.findByIdAndReceiverId(requestId, userId);
        if (!requestOpt.isPresent()) {
            throw new RuntimeException("Solicitud de amistad no encontrada o no tienes permiso para aceptarla");
        }
        
        FriendRequest friendRequest = requestOpt.get();
        
        // Verificar que la solicitud está pendiente
        if (!friendRequest.isPending()) {
            throw new RuntimeException("Esta solicitud ya fue procesada anteriormente");
        }
        
        // Aceptar la solicitud
        friendRequest.accept();
        friendRequestRepository.save(friendRequest);
        
        // Crear la relación de amistad normalizada
        Friendship friendship = Friendship.createNormalized(
            UUID.randomUUID().toString(),
            friendRequest.getSenderId(),
            friendRequest.getReceiverId()
        );
        friendshipRepository.save(friendship);
        
        System.out.println("Amistad creada con ID: " + friendship.getId());
        
        return convertToResponseDto(friendRequest);
    }
    
    /**
     * Rechaza una solicitud de amistad
     * 
     * @param requestId ID de la solicitud a rechazar
     * @param userId ID del usuario que rechaza (debe ser el receptor)
     * @return DTO con los detalles de la solicitud rechazada
     * @throws RuntimeException si la solicitud no existe o el usuario no es el receptor
     * 
     * Requirements: 2.4
     */
    public FriendRequestResponseDto rejectFriendRequest(String requestId, String userId) {
        System.out.println("=== DEBUG: rejectFriendRequest ===");
        System.out.println("Request ID: " + requestId + ", User ID: " + userId);
        
        // Buscar la solicitud y verificar que el usuario es el receptor
        Optional<FriendRequest> requestOpt = 
            friendRequestRepository.findByIdAndReceiverId(requestId, userId);
        if (!requestOpt.isPresent()) {
            throw new RuntimeException("Solicitud de amistad no encontrada o no tienes permiso para rechazarla");
        }
        
        FriendRequest friendRequest = requestOpt.get();
        
        // Verificar que la solicitud está pendiente
        if (!friendRequest.isPending()) {
            throw new RuntimeException("Esta solicitud ya fue procesada anteriormente");
        }
        
        // Rechazar la solicitud
        friendRequest.reject();
        friendRequestRepository.save(friendRequest);
        
        System.out.println("Solicitud rechazada: " + requestId);
        
        return convertToResponseDto(friendRequest);
    }
    
    // ==================== CONSULTAS DE SOLICITUDES ====================
    
    /**
     * Obtiene las solicitudes de amistad pendientes recibidas por el usuario
     * 
     * @param userId ID del usuario del cual obtener solicitudes pendientes
     * @return Lista de DTOs con las solicitudes pendientes
     * 
     * Requirements: 2.2, 2.6
     */
    public List<FriendRequestResponseDto> getPendingRequests(String userId) {
        System.out.println("=== DEBUG: getPendingRequests ===");
        System.out.println("User ID: " + userId);
        
        List<FriendRequest> requests = friendRequestRepository
            .findByReceiverIdAndStatusOrderByCreatedAtDesc(userId, RequestStatus.PENDING);
        
        System.out.println("Solicitudes pendientes encontradas: " + requests.size());
        
        return requests.stream()
            .map(this::convertToResponseDto)
            .collect(Collectors.toList());
    }
    
    /**
     * Cuenta el número de solicitudes pendientes recibidas por el usuario
     * 
     * @param userId ID del usuario
     * @return Número de solicitudes pendientes
     */
    public long countPendingRequests(String userId) {
        return friendRequestRepository.countByReceiverIdAndStatus(userId, RequestStatus.PENDING);
    }
    
    // ==================== CONSULTAS DE AMIGOS ====================
    
    /**
     * Obtiene la lista de amigos de un usuario
     * 
     * @param userId ID del usuario del cual obtener amigos
     * @return Lista de IDs de amigos ordenados por fecha de amistad
     * 
     * Requirements: 3.1, 3.2, 3.7
     */
    public List<String> getFriends(String userId) {
        System.out.println("=== DEBUG: getFriends ===");
        System.out.println("User ID: " + userId);
        
        List<String> friendIds = friendshipRepository.findFriendIds(userId);
        System.out.println("Amigos encontrados: " + friendIds.size());
        
        return friendIds;
    }
    
    /**
     * Obtiene la lista de amigos con información detallada del usuario
     * 
     * @param userId ID del usuario del cual obtener amigos
     * @return Lista de UserDtos con información de cada amigo
     */
    public List<UserDto> getFriendsWithDetails(String userId) {
        List<Friendship> friendships = friendshipRepository.findByUserIdWithUsers(userId);
        List<UserDto> friendDtos = new ArrayList<>();
        
        for (Friendship friendship : friendships) {
            // Obtener el ID del amigo (el que no es el usuario actual)
            String friendId = friendship.getOtherUserId(userId);
            
            // Buscar el usuario amigo
            Optional<User> friendOpt = userRepository.findById(friendId);
            if (friendOpt.isPresent()) {
                User friend = friendOpt.get();
                friendDtos.add(convertUserToDto(friend));
            }
        }
        
        return friendDtos;
    }
    
    /**
     * Cuenta el número de amigos de un usuario
     * 
     * @param userId ID del usuario
     * @return Número de amigos
     */
    public long countFriends(String userId) {
        return friendshipRepository.countByUserId(userId);
    }
    
    // ==================== ELIMINACIÓN DE AMISTADES ====================
    
    /**
     * Elimina la amistad entre dos usuarios
     * 
     * @param userId ID del usuario que solicita eliminar
     * @param friendId ID del amigo a eliminar
     * @throws RuntimeException si no son amigos
     * 
     * Requirements: 3.4
     */
    public void removeFriend(String userId, String friendId) {
        System.out.println("=== DEBUG: removeFriend ===");
        System.out.println("User ID: " + userId + ", Friend ID: " + friendId);
        
        // Verificar que son amigos
        boolean areFriends = friendshipRepository.areFriends(userId, friendId);
        if (!areFriends) {
            throw new RuntimeException("No eres amigo de este usuario");
        }
        
        // Eliminar la amistad
        friendshipRepository.deleteByUserPair(userId, friendId);
        
        // Eliminar también cualquier solicitud de amistad entre ellos
        friendRequestRepository.deleteRequestsBetweenUsers(userId, friendId);
        
        System.out.println("Amistad eliminada entre: " + userId + " y " + friendId);
    }
    
    // ==================== VALIDACIONES ====================
    
    /**
     * Verifica si dos usuarios son amigos
     * 
     * @param userId1 ID del primer usuario
     * @param userId2 ID del segundo usuario
     * @return true si son amigos, false si no
     * 
     * Requirements: 1.4, 5.7, 13.1
     */
    public boolean areFriends(String userId1, String userId2) {
        return friendshipRepository.areFriends(userId1, userId2);
    }
    
    /**
     * Obtiene el estado de amistad entre dos usuarios
     * 
     * @param currentUserId ID del usuario actual
     * @param targetUserId ID del usuario objetivo
     * @return DTO con el estado de la relación
     * 
     * Requirements: 1.4, 1.5, 4.4
     */
    public FriendshipStatusDto getFriendshipStatus(String currentUserId, String targetUserId) {
        System.out.println("=== DEBUG: getFriendshipStatus ===");
        System.out.println("Current User: " + currentUserId + ", Target User: " + targetUserId);
        
        // Verificar si son amigos
        boolean areFriends = friendshipRepository.areFriends(currentUserId, targetUserId);
        if (areFriends) {
            return new FriendshipStatusDto("FRIEND", null, targetUserId);
        }
        
        // Verificar si hay solicitud pendiente
        Optional<FriendRequest> requestOpt = 
            friendRequestRepository.findPendingRequestBetweenUsers(currentUserId, targetUserId, RequestStatus.PENDING);
        
        if (requestOpt.isPresent()) {
            FriendRequest request = requestOpt.get();
            
            // Verificar quién envió la solicitud
            if (request.getSenderId().equals(currentUserId)) {
                // El usuario actual envió la solicitud
                return new FriendshipStatusDto("PENDING_SENT", request.getId(), targetUserId);
            } else {
                // El usuario actual recibió la solicitud
                return new FriendshipStatusDto("PENDING_RECEIVED", request.getId(), targetUserId);
            }
        }
        
        // No hay relación
        return new FriendshipStatusDto("NONE", null, targetUserId);
    }
    
    // ==================== MÉTODOS DE CONVERSIÓN ====================
    
    /**
     * Convierte una FriendRequest a FriendRequestResponseDto con información de usuarios
     */
    private FriendRequestResponseDto convertToResponseDto(FriendRequest request) {
        // Buscar información del sender
        Optional<User> senderOpt = userRepository.findById(request.getSenderId());
        Optional<User> receiverOpt = userRepository.findById(request.getReceiverId());
        
        if (!senderOpt.isPresent() || !receiverOpt.isPresent()) {
            throw new RuntimeException("Error al cargar información de usuarios");
        }
        
        User sender = senderOpt.get();
        User receiver = receiverOpt.get();
        
        FriendRequestResponseDto dto = new FriendRequestResponseDto();
        dto.setId(request.getId());
        dto.setStatus(request.getStatus().name());
        dto.setCreatedAt(request.getCreatedAt());
        dto.setUpdatedAt(request.getUpdatedAt());
        
        // Información del sender
        dto.setSenderId(sender.getId());
        dto.setSenderName(sender.getFullName());
        dto.setSenderEmail(sender.getEmail());
        dto.setSenderProfileUrl(sender.getProfileImageUrl());
        dto.setSenderProgram(sender.getProgram());
        
        // Información del receiver
        dto.setReceiverId(receiver.getId());
        dto.setReceiverName(receiver.getFullName());
        dto.setReceiverEmail(receiver.getEmail());
        dto.setReceiverProfileUrl(receiver.getProfileImageUrl());
        dto.setReceiverProgram(receiver.getProgram());
        
        return dto;
    }
    
    /**
     * Convierte un User a UserDto
     */
    private UserDto convertUserToDto(User user) {
        return new UserDto(
            user.getId(),
            user.getEmail(),
            user.getRole(),
            user.getFullName()
        );
    }
}
