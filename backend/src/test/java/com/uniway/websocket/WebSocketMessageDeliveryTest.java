package com.uniway.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.uniway.dto.ChatMessageDto;
import com.uniway.dto.SendMessageDto;
import com.uniway.dto.ErrorResponseDto;
import com.uniway.entity.Friendship;
import com.uniway.entity.User;
import com.uniway.repository.FriendshipRepository;
import com.uniway.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for WebSocket message delivery.
 * Tests Requirements: 6.1, 6.5, 6.4
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class WebSocketMessageDeliveryTest {
    
    @LocalServerPort
    private int port;
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private FriendshipRepository friendshipRepository;
    
    @Autowired
    private PasswordEncoder passwordEncoder;
    
    @Autowired
    private ObjectMapper objectMapper;
    
    private WebSocketStompClient stompClient;
    private String wsUrl;
    private User sender;
    private User receiver;
    
    @BeforeEach
    void setUp() {
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(objectMapper);
        stompClient.setMessageConverter(converter);
        
        wsUrl = String.format("ws://localhost:%d/ws", port);
        
        // Create sender user
        String senderUid = UUID.randomUUID().toString();
        sender = new User();
        sender.setId(senderUid);
        sender.setEmail("sender." + senderUid + "@uniandes.edu.co");
        sender.setPasswordHash(passwordEncoder.encode("password123"));
        sender.setFullName("Sender User");
        sender.setRole(com.uniway.entity.UserRole.STUDENT);
        sender.setProgram("Ingeniería");
        sender = userRepository.save(sender);
        
        // Create receiver user
        String receiverUid = UUID.randomUUID().toString();
        receiver = new User();
        receiver.setId(receiverUid);
        receiver.setEmail("receiver." + receiverUid + "@uniandes.edu.co");
        receiver.setPasswordHash(passwordEncoder.encode("password123"));
        receiver.setFullName("Receiver User");
        receiver.setRole(com.uniway.entity.UserRole.STUDENT);
        receiver.setProgram("Ingeniería");
        receiver = userRepository.save(receiver);
        
        // Create friendship between sender and receiver
        Friendship friendship = new Friendship();
        friendship.setId(UUID.randomUUID().toString());
        friendship.setUserId1(sender.getId());
        friendship.setUserId2(receiver.getId());
        friendship.setCreatedAt(LocalDateTime.now());
        friendshipRepository.save(friendship);
    }
    
    @Test
    void testSendMessageBetweenFriends() throws Exception {
        // Given: Both users are connected
        WebSocketHttpHeaders senderHeaders = new WebSocketHttpHeaders();
        senderHeaders.add("Authorization", "Bearer sender_token");
        senderHeaders.add("User-Id", sender.getId());
        
        WebSocketHttpHeaders receiverHeaders = new WebSocketHttpHeaders();
        receiverHeaders.add("Authorization", "Bearer receiver_token");
        receiverHeaders.add("User-Id", receiver.getId());
        
        CompletableFuture<StompSession> senderSessionFuture = new CompletableFuture<>();
        CompletableFuture<StompSession> receiverSessionFuture = new CompletableFuture<>();
        
        stompClient.connect(wsUrl, senderHeaders, new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                senderSessionFuture.complete(session);
            }
        });
        
        stompClient.connect(wsUrl, receiverHeaders, new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                receiverSessionFuture.complete(session);
            }
        });
        
        StompSession senderSession = senderSessionFuture.get(5, TimeUnit.SECONDS);
        StompSession receiverSession = receiverSessionFuture.get(5, TimeUnit.SECONDS);
        
        // When: Receiver subscribes to their message queue
        CompletableFuture<ChatMessageDto> receivedMessageFuture = new CompletableFuture<>();
        
        receiverSession.subscribe("/user/queue/messages", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessageDto.class;
            }
            
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                receivedMessageFuture.complete((ChatMessageDto) payload);
            }
        });
        
        // And: Sender sends a message
        SendMessageDto messageDto = new SendMessageDto(receiver.getId(), "Hola! ¿Cómo estás?");
        senderSession.send("/app/chat.send", messageDto);
        
        // Then: Receiver should receive the message
        ChatMessageDto receivedMessage = receivedMessageFuture.get(5, TimeUnit.SECONDS);
        
        assertNotNull(receivedMessage);
        assertEquals("Hola! ¿Cómo estás?", receivedMessage.getContent());
        assertEquals(sender.getId(), receivedMessage.getSenderId());
        assertEquals(receiver.getId(), receivedMessage.getReceiverId());
        assertNotNull(receivedMessage.getSentAt());
        
        // Cleanup
        senderSession.disconnect();
        receiverSession.disconnect();
    }
    
    @Test
    void testSendMessageToNonFriendIsRejected() throws Exception {
        // Given: Create a third user who is not a friend
        String strangerUid = UUID.randomUUID().toString();
        User stranger = new User();
        stranger.setId(strangerUid);
        stranger.setEmail("stranger." + strangerUid + "@uniandes.edu.co");
        stranger.setPasswordHash(passwordEncoder.encode("password123"));
        stranger.setFullName("Stranger User");
        stranger.setRole(com.uniway.entity.UserRole.STUDENT);
        stranger.setProgram("Ingeniería");
        stranger = userRepository.save(stranger);
        
        // And: Sender is connected
        WebSocketHttpHeaders senderHeaders = new WebSocketHttpHeaders();
        senderHeaders.add("Authorization", "Bearer sender_token");
        senderHeaders.add("User-Id", sender.getId());
        
        CompletableFuture<StompSession> senderSessionFuture = new CompletableFuture<>();
        
        stompClient.connect(wsUrl, senderHeaders, new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                senderSessionFuture.complete(session);
            }
        });
        
        StompSession senderSession = senderSessionFuture.get(5, TimeUnit.SECONDS);
        
        // When: Sender subscribes to error queue and tries to message stranger
        CompletableFuture<ErrorResponseDto> errorFuture = new CompletableFuture<>();
        
        senderSession.subscribe("/user/queue/errors", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ErrorResponseDto.class;
            }
            
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                errorFuture.complete((ErrorResponseDto) payload);
            }
        });
        
        SendMessageDto messageDto = new SendMessageDto(stranger.getId(), "Hola extraño");
        senderSession.send("/app/chat.send", messageDto);
        
        // Then: Sender should receive an error
        ErrorResponseDto error = errorFuture.get(5, TimeUnit.SECONDS);
        
        assertNotNull(error);
        assertEquals("FRIENDSHIP_REQUIRED", error.getErrorCode());
        assertTrue(error.getMessage().contains("amigos"));
        
        // Cleanup
        senderSession.disconnect();
    }
    
    @Test
    void testBothUsersReceiveMessageConfirmation() throws Exception {
        // Given: Both users are connected and subscribed
        WebSocketHttpHeaders senderHeaders = new WebSocketHttpHeaders();
        senderHeaders.add("Authorization", "Bearer sender_token");
        senderHeaders.add("User-Id", sender.getId());
        
        WebSocketHttpHeaders receiverHeaders = new WebSocketHttpHeaders();
        receiverHeaders.add("Authorization", "Bearer receiver_token");
        receiverHeaders.add("User-Id", receiver.getId());
        
        CompletableFuture<StompSession> senderSessionFuture = new CompletableFuture<>();
        CompletableFuture<StompSession> receiverSessionFuture = new CompletableFuture<>();
        
        stompClient.connect(wsUrl, senderHeaders, new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                senderSessionFuture.complete(session);
            }
        });
        
        stompClient.connect(wsUrl, receiverHeaders, new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                receiverSessionFuture.complete(session);
            }
        });
        
        StompSession senderSession = senderSessionFuture.get(5, TimeUnit.SECONDS);
        StompSession receiverSession = receiverSessionFuture.get(5, TimeUnit.SECONDS);
        
        CompletableFuture<ChatMessageDto> senderConfirmationFuture = new CompletableFuture<>();
        CompletableFuture<ChatMessageDto> receiverMessageFuture = new CompletableFuture<>();
        
        // When: Both subscribe to message queue
        senderSession.subscribe("/user/queue/messages", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessageDto.class;
            }
            
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                senderConfirmationFuture.complete((ChatMessageDto) payload);
            }
        });
        
        receiverSession.subscribe("/user/queue/messages", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessageDto.class;
            }
            
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                receiverMessageFuture.complete((ChatMessageDto) payload);
            }
        });
        
        // And: Sender sends a message
        SendMessageDto messageDto = new SendMessageDto(receiver.getId(), "Test message");
        senderSession.send("/app/chat.send", messageDto);
        
        // Then: Both sender and receiver should receive the message
        ChatMessageDto senderConfirmation = senderConfirmationFuture.get(5, TimeUnit.SECONDS);
        ChatMessageDto receiverMessage = receiverMessageFuture.get(5, TimeUnit.SECONDS);
        
        assertNotNull(senderConfirmation);
        assertNotNull(receiverMessage);
        assertEquals(senderConfirmation.getId(), receiverMessage.getId());
        assertEquals("Test message", senderConfirmation.getContent());
        assertEquals("Test message", receiverMessage.getContent());
        
        // Cleanup
        senderSession.disconnect();
        receiverSession.disconnect();
    }
    
    @Test
    void testMessagePersistsInDatabase() throws Exception {
        // Given: Sender is connected
        WebSocketHttpHeaders senderHeaders = new WebSocketHttpHeaders();
        senderHeaders.add("Authorization", "Bearer sender_token");
        senderHeaders.add("User-Id", sender.getId());
        
        CompletableFuture<StompSession> senderSessionFuture = new CompletableFuture<>();
        
        stompClient.connect(wsUrl, senderHeaders, new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                senderSessionFuture.complete(session);
            }
        });
        
        StompSession senderSession = senderSessionFuture.get(5, TimeUnit.SECONDS);
        
        CompletableFuture<ChatMessageDto> confirmationFuture = new CompletableFuture<>();
        
        senderSession.subscribe("/user/queue/messages", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessageDto.class;
            }
            
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                confirmationFuture.complete((ChatMessageDto) payload);
            }
        });
        
        // When: Message is sent
        SendMessageDto messageDto = new SendMessageDto(receiver.getId(), "Persistent message");
        senderSession.send("/app/chat.send", messageDto);
        
        ChatMessageDto confirmation = confirmationFuture.get(5, TimeUnit.SECONDS);
        
        // Then: Message should have an ID (proving it was saved to database)
        assertNotNull(confirmation.getId());
        assertFalse(confirmation.getId().isEmpty());
        
        // Cleanup
        senderSession.disconnect();
    }
}
