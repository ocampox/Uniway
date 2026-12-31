package com.uniway.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.uniway.dto.TypingIndicatorDto;
import com.uniway.dto.TypingStatusDto;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for WebSocket typing indicators.
 * Tests Requirements: 8.1, 8.2, 8.5
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class WebSocketTypingEventTest {
    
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
    private User user1;
    private User user2;
    
    @BeforeEach
    void setUp() {
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(objectMapper);
        stompClient.setMessageConverter(converter);
        
        wsUrl = String.format("ws://localhost:%d/ws", port);
        
        // Create user 1
        String u1 = UUID.randomUUID().toString();
        user1 = new User();
        user1.setId(u1);
        user1.setEmail("user1." + u1 + "@uniandes.edu.co");
        user1.setPasswordHash(passwordEncoder.encode("password123"));
        user1.setFullName("User One");
        user1.setRole(com.uniway.entity.UserRole.STUDENT);
        user1.setProgram("Ingeniería");
        user1 = userRepository.save(user1);
        
        // Create user 2
        String u2 = UUID.randomUUID().toString();
        user2 = new User();
        user2.setId(u2);
        user2.setEmail("user2." + u2 + "@uniandes.edu.co");
        user2.setPasswordHash(passwordEncoder.encode("password123"));
        user2.setFullName("User Two");
        user2.setRole(com.uniway.entity.UserRole.STUDENT);
        user2.setProgram("Ingeniería");
        user2 = userRepository.save(user2);
        
        // Create friendship
        Friendship friendship = new Friendship();
        friendship.setId(UUID.randomUUID().toString());
        friendship.setUserId1(user1.getId());
        friendship.setUserId2(user2.getId());
        friendship.setCreatedAt(LocalDateTime.now());
        friendshipRepository.save(friendship);
    }
    
    @Test
    void testTypingIndicatorIsSentToRecipient() throws Exception {
        // Given: Both users are connected
        WebSocketHttpHeaders headers1 = new WebSocketHttpHeaders();
        headers1.add("Authorization", "Bearer token1");
        headers1.add("User-Id", user1.getId());
        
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
        
        StompSession session1 = session1Future.get(5, TimeUnit.SECONDS);
        StompSession session2 = session2Future.get(5, TimeUnit.SECONDS);
        
        // When: User2 subscribes to typing indicators
        CompletableFuture<TypingStatusDto> typingFuture = new CompletableFuture<>();
        
        session2.subscribe("/user/queue/typing", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return TypingStatusDto.class;
            }
            
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                typingFuture.complete((TypingStatusDto) payload);
            }
        });
        
        // And: User1 sends typing indicator
        TypingIndicatorDto indicator = new TypingIndicatorDto(user2.getId(), true);
        session1.send("/app/chat.typing", indicator);
        
        // Then: User2 should receive typing indicator
        TypingStatusDto typingStatus = typingFuture.get(5, TimeUnit.SECONDS);
        
        assertNotNull(typingStatus);
        assertEquals(user1.getId(), typingStatus.getSenderId());
        assertEquals(user2.getId(), typingStatus.getReceiverId());
        assertTrue(typingStatus.isTyping());
        assertNotNull(typingStatus.getTimestamp());
        
        // Cleanup
        session1.disconnect();
        session2.disconnect();
    }
    
    @Test
    void testTypingStopIndicatorIsSent() throws Exception {
        // Given: Both users are connected
        WebSocketHttpHeaders headers1 = new WebSocketHttpHeaders();
        headers1.add("Authorization", "Bearer token1");
        headers1.add("User-Id", user1.getId());
        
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
        
        StompSession session1 = session1Future.get(5, TimeUnit.SECONDS);
        StompSession session2 = session2Future.get(5, TimeUnit.SECONDS);
        
        // When: User2 subscribes and receives two typing events
        List<TypingStatusDto> typingEvents = new ArrayList<>();
        CompletableFuture<Void> allEventsFuture = new CompletableFuture<>();
        
        session2.subscribe("/user/queue/typing", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return TypingStatusDto.class;
            }
            
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                typingEvents.add((TypingStatusDto) payload);
                if (typingEvents.size() == 2) {
                    allEventsFuture.complete(null);
                }
            }
        });
        
        // And: User1 sends typing start and stop
        TypingIndicatorDto startTyping = new TypingIndicatorDto(user2.getId(), true);
        session1.send("/app/chat.typing", startTyping);
        
        Thread.sleep(100); // Small delay between events
        
        TypingIndicatorDto stopTyping = new TypingIndicatorDto(user2.getId(), false);
        session1.send("/app/chat.typing", stopTyping);
        
        // Then: User2 should receive both events
        allEventsFuture.get(5, TimeUnit.SECONDS);
        
        assertEquals(2, typingEvents.size());
        assertTrue(typingEvents.get(0).isTyping());
        assertFalse(typingEvents.get(1).isTyping());
        
        // Cleanup
        session1.disconnect();
        session2.disconnect();
    }
    
    @Test
    void testTypingIndicatorToNonFriendIsIgnored() throws Exception {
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
        
        // And: User1 and stranger are connected
        WebSocketHttpHeaders headers1 = new WebSocketHttpHeaders();
        headers1.add("Authorization", "Bearer token1");
        headers1.add("User-Id", user1.getId());
        
        WebSocketHttpHeaders strangerHeaders = new WebSocketHttpHeaders();
        strangerHeaders.add("Authorization", "Bearer stranger_token");
        strangerHeaders.add("User-Id", stranger.getId());
        
        CompletableFuture<StompSession> session1Future = new CompletableFuture<>();
        CompletableFuture<StompSession> strangerSessionFuture = new CompletableFuture<>();
        
        stompClient.connect(wsUrl, headers1, new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                session1Future.complete(session);
            }
        });
        
        stompClient.connect(wsUrl, strangerHeaders, new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                strangerSessionFuture.complete(session);
            }
        });
        
        StompSession session1 = session1Future.get(5, TimeUnit.SECONDS);
        StompSession strangerSession = strangerSessionFuture.get(5, TimeUnit.SECONDS);
        
        // When: Stranger subscribes to typing indicators
        CompletableFuture<TypingStatusDto> typingFuture = new CompletableFuture<>();
        
        strangerSession.subscribe("/user/queue/typing", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return TypingStatusDto.class;
            }
            
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                typingFuture.complete((TypingStatusDto) payload);
            }
        });
        
        // And: User1 sends typing indicator to stranger
        TypingIndicatorDto indicator = new TypingIndicatorDto(stranger.getId(), true);
        session1.send("/app/chat.typing", indicator);
        
        // Then: Stranger should NOT receive typing indicator (timeout expected)
        try {
            typingFuture.get(2, TimeUnit.SECONDS);
            fail("Should not have received typing indicator from non-friend");
        } catch (Exception e) {
            // Expected timeout - typing indicator was correctly blocked
            assertTrue(e instanceof java.util.concurrent.TimeoutException ||
                       (e.getMessage() != null && e.getMessage().contains("timeout")));
        }
        
        // Cleanup
        session1.disconnect();
        strangerSession.disconnect();
    }
    
    @Test
    void testMultipleTypingIndicatorsAreHandledIndependently() throws Exception {
        // Given: User3 who is also friend with user2
        String u3 = UUID.randomUUID().toString();
        User user3 = new User();
        user3.setId(u3);
        user3.setEmail("user3." + u3 + "@uniandes.edu.co");
        user3.setPasswordHash(passwordEncoder.encode("password123"));
        user3.setFullName("User Three");
        user3.setRole(com.uniway.entity.UserRole.STUDENT);
        user3.setProgram("Ingeniería");
        user3 = userRepository.save(user3);
        
        Friendship friendship2 = new Friendship();
        friendship2.setId(UUID.randomUUID().toString());
        friendship2.setUserId1(user2.getId());
        friendship2.setUserId2(user3.getId());
        friendship2.setCreatedAt(LocalDateTime.now());
        friendshipRepository.save(friendship2);
        
        // And: All three users are connected
        WebSocketHttpHeaders headers1 = new WebSocketHttpHeaders();
        headers1.add("Authorization", "Bearer token1");
        headers1.add("User-Id", user1.getId());
        
        WebSocketHttpHeaders headers2 = new WebSocketHttpHeaders();
        headers2.add("Authorization", "Bearer token2");
        headers2.add("User-Id", user2.getId());
        
        WebSocketHttpHeaders headers3 = new WebSocketHttpHeaders();
        headers3.add("Authorization", "Bearer token3");
        headers3.add("User-Id", user3.getId());
        
        CompletableFuture<StompSession> session1Future = new CompletableFuture<>();
        CompletableFuture<StompSession> session2Future = new CompletableFuture<>();
        CompletableFuture<StompSession> session3Future = new CompletableFuture<>();
        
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
        
        stompClient.connect(wsUrl, headers3, new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                session3Future.complete(session);
            }
        });
        
        StompSession session1 = session1Future.get(5, TimeUnit.SECONDS);
        StompSession session2 = session2Future.get(5, TimeUnit.SECONDS);
        StompSession session3 = session3Future.get(5, TimeUnit.SECONDS);
        
        // When: User2 subscribes to typing indicators
        List<TypingStatusDto> user2TypingEvents = new ArrayList<>();
        CompletableFuture<Void> allEventsFuture = new CompletableFuture<>();
        
        session2.subscribe("/user/queue/typing", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return TypingStatusDto.class;
            }
            
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                user2TypingEvents.add((TypingStatusDto) payload);
                if (user2TypingEvents.size() == 2) {
                    allEventsFuture.complete(null);
                }
            }
        });
        
        // And: Both user1 and user3 send typing indicators to user2
        TypingIndicatorDto indicator1 = new TypingIndicatorDto(user2.getId(), true);
        session1.send("/app/chat.typing", indicator1);
        
        TypingIndicatorDto indicator3 = new TypingIndicatorDto(user2.getId(), true);
        session3.send("/app/chat.typing", indicator3);
        
        // Then: User2 should receive both typing indicators
        allEventsFuture.get(5, TimeUnit.SECONDS);
        
        assertEquals(2, user2TypingEvents.size());
        
        // Verify both are typing indicators
        assertTrue(user2TypingEvents.stream().allMatch(TypingStatusDto::isTyping));
        
        // Verify they come from different senders
        List<String> senderIds = user2TypingEvents.stream()
            .map(TypingStatusDto::getSenderId)
            .toList();
        
        assertTrue(senderIds.contains(user1.getId()));
        assertTrue(senderIds.contains(user3.getId()));
        
        // Cleanup
        session1.disconnect();
        session2.disconnect();
        session3.disconnect();
    }
}
