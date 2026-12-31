package com.uniway.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.uniway.entity.User;
import com.uniway.repository.UserRepository;
import com.uniway.service.OnlineStatusService;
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
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for WebSocket connection and authentication.
 * Tests Requirements: 11.1, 11.2, 11.7
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class WebSocketConnectionTest {
    
    @LocalServerPort
    private int port;
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private PasswordEncoder passwordEncoder;
    
    @Autowired
    private OnlineStatusService onlineStatusService;
    
    @Autowired
    private ObjectMapper objectMapper;
    
    private WebSocketStompClient stompClient;
    private String wsUrl;
    private User testUser;
    private String testToken;
    
    @BeforeEach
    void setUp() {
        // Create WebSocket STOMP client
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(objectMapper);
        stompClient.setMessageConverter(converter);
        
        wsUrl = String.format("ws://localhost:%d/ws", port);
        
        // Create test user
        String uid = UUID.randomUUID().toString();
        testUser = new User();
        testUser.setId(uid);
        testUser.setEmail("websocket.test." + uid + "@uniandes.edu.co");
        testUser.setPasswordHash(passwordEncoder.encode("password123"));
        testUser.setFullName("WebSocket Test User");
        testUser.setRole(com.uniway.entity.UserRole.STUDENT);
        testUser.setProgram("Ingeniería de Sistemas");
        testUser = userRepository.save(testUser);
        
        // Generate mock JWT token (in real app, use JWT service)
        testToken = "Bearer mock_jwt_token_for_" + testUser.getId();
    }
    
    @Test
    void testWebSocketConnectionWithValidToken() throws Exception {
        // Given: Valid authentication token
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.add("Authorization", testToken);
        headers.add("User-Id", testUser.getId());
        
        CompletableFuture<StompSession> sessionFuture = new CompletableFuture<>();
        
        // When: Connecting to WebSocket endpoint
        stompClient.connect(wsUrl, headers, new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                sessionFuture.complete(session);
            }
            
            @Override
            public void handleException(StompSession session, StompCommand command, 
                                       StompHeaders headers, byte[] payload, Throwable exception) {
                sessionFuture.completeExceptionally(exception);
            }
            
            @Override
            public void handleTransportError(StompSession session, Throwable exception) {
                sessionFuture.completeExceptionally(exception);
            }
        });
        
        // Then: Connection should be established successfully
        StompSession session = sessionFuture.get(5, TimeUnit.SECONDS);
        assertNotNull(session);
        assertTrue(session.isConnected());
        
        // And: User should be marked as online
        assertTrue(onlineStatusService.isUserOnline(testUser.getId()));
        
        // Cleanup
        session.disconnect();
        
        // Wait a bit for disconnect event to process
        Thread.sleep(500);
        
        // And: User should be marked as offline after disconnect
        assertFalse(onlineStatusService.isUserOnline(testUser.getId()));
    }
    
    @Test
    void testWebSocketConnectionWithoutToken() throws Exception {
        // Given: No authentication token
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        
        CompletableFuture<Throwable> errorFuture = new CompletableFuture<>();
        
        // When: Attempting to connect without authentication
        stompClient.connect(wsUrl, headers, new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                errorFuture.completeExceptionally(
                    new AssertionError("Connection should have been rejected")
                );
            }
            
            @Override
            public void handleException(StompSession session, StompCommand command,
                                        StompHeaders headers, byte[] payload, Throwable exception) {
                errorFuture.complete(exception);
            }
            
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                errorFuture.complete(new RuntimeException("STOMP ERROR frame received: " + headers));
            }
            
            @Override
            public void handleTransportError(StompSession session, Throwable exception) {
                errorFuture.complete(exception);
            }
        });
        
        // Then: Connection should be rejected
        Throwable error = errorFuture.get(5, TimeUnit.SECONDS);
        assertNotNull(error);
    }
    
    @Test
    void testMultipleUsersCanConnectSimultaneously() throws Exception {
        // Given: Two different users
        String uid2 = UUID.randomUUID().toString();
        User user2 = new User();
        user2.setId(uid2);
        user2.setEmail("websocket.test2." + uid2 + "@uniandes.edu.co");
        user2.setPasswordHash(passwordEncoder.encode("password123"));
        user2.setFullName("WebSocket Test User 2");
        user2.setRole(com.uniway.entity.UserRole.STUDENT);
        user2.setProgram("Ingeniería Industrial");
        user2 = userRepository.save(user2);
        
        // When: Both users connect simultaneously
        WebSocketHttpHeaders headers1 = new WebSocketHttpHeaders();
        headers1.add("Authorization", "Bearer token1");
        headers1.add("User-Id", testUser.getId());
        
        WebSocketHttpHeaders headers2 = new WebSocketHttpHeaders();
        headers2.add("Authorization", "Bearer token2");
        headers2.add("User-Id", user2.getId());
        
        CompletableFuture<StompSession> session1Future = new CompletableFuture<>();
        CompletableFuture<StompSession> session2Future = new CompletableFuture<>();
        
        stompClient.connect(wsUrl, headers1, new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                session1Future.complete(session);
            }
        });
        
        stompClient.connect(wsUrl, headers2, new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                session2Future.complete(session);
            }
        });
        
        // Then: Both connections should succeed
        StompSession session1 = session1Future.get(5, TimeUnit.SECONDS);
        StompSession session2 = session2Future.get(5, TimeUnit.SECONDS);
        
        assertTrue(session1.isConnected());
        assertTrue(session2.isConnected());
        assertTrue(onlineStatusService.isUserOnline(testUser.getId()));
        assertTrue(onlineStatusService.isUserOnline(user2.getId()));
        
        // Cleanup
        session1.disconnect();
        session2.disconnect();
        
        Thread.sleep(500);
        
        assertFalse(onlineStatusService.isUserOnline(testUser.getId()));
        assertFalse(onlineStatusService.isUserOnline(user2.getId()));
    }
    
    @Test
    void testUserReconnectionUpdatesOnlineStatus() throws Exception {
        // Given: User connects, disconnects, then reconnects
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.add("Authorization", testToken);
        headers.add("User-Id", testUser.getId());
        
        // First connection
        CompletableFuture<StompSession> session1Future = new CompletableFuture<>();
        stompClient.connect(wsUrl, headers, new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                session1Future.complete(session);
            }
        });
        
        StompSession session1 = session1Future.get(5, TimeUnit.SECONDS);
        assertTrue(onlineStatusService.isUserOnline(testUser.getId()));
        
        // Disconnect
        session1.disconnect();
        Thread.sleep(500);
        assertFalse(onlineStatusService.isUserOnline(testUser.getId()));
        
        // Reconnect
        CompletableFuture<StompSession> session2Future = new CompletableFuture<>();
        stompClient.connect(wsUrl, headers, new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                session2Future.complete(session);
            }
        });
        
        StompSession session2 = session2Future.get(5, TimeUnit.SECONDS);
        assertTrue(onlineStatusService.isUserOnline(testUser.getId()));
        
        // Cleanup
        session2.disconnect();
    }
}
