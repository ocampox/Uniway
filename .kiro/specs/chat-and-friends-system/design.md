# Design Document

## Overview

This design document describes the technical architecture for the Chat and Friends system in UniWay. The system enables real-time messaging between students who have established a friendship connection, extending the social interaction capabilities of the forum application.

### Key Design Decisions

1. **WebSocket for Real-Time Communication**: Using STOMP over WebSocket for bidirectional, low-latency message delivery
2. **Friendship Prerequisite**: Only users who are friends can chat, maintaining privacy and preventing spam
3. **REST API + WebSocket Hybrid**: REST for CRUD operations on friendships/users, WebSocket for real-time messaging
4. **Local Caching**: Messages and conversations cached locally for offline viewing and quick load times
5. **Pagination Strategy**: Load 50 messages at a time to optimize performance
6. **Security First**: JWT authentication on WebSocket, server-side validation of all actions

---

## Glossary

**STOMP**: Simple Text Oriented Messaging Protocol, a messaging protocol used over WebSocket.

**WebSocket**: Protocol providing full-duplex communication channels over a single TCP connection.

**JWT (JSON Web Token)**: Compact token format used for secure authentication.

**Rate Limiting**: Technique to control the rate of requests a user can make.

**Debouncing**: Technique to delay processing until after user stops performing an action.

**Backoff Exponential**: Retry strategy where wait time increases exponentially with each attempt.

**ViewHolder Pattern**: Android pattern for efficient RecyclerView item recycling.

**Repository Pattern**: Design pattern that abstracts data sources from business logic.

**ViewModel**: Android component that holds UI-related data surviving configuration changes.

**LiveData**: Android lifecycle-aware observable data holder.

**Coroutines**: Kotlin feature for asynchronous programming.

---

## Architecture

### High-Level Architecture Diagram

```mermaid
graph TB
    subgraph "Android Client"
        UI[UI Layer<br/>Fragments/Activities]
        VM[ViewModel Layer<br/>ViewModels]
        REPO[Repository Layer<br/>Data Management]
        WS[WebSocketManager<br/>Real-time Connection]
        API[ApiService<br/>REST Client]
        DB[Local Cache<br/>Room Database]
    end
    
    subgraph "Spring Boot Backend"
        CTRL[Controllers<br/>REST Endpoints]
        WSC[WebSocket Config<br/>STOMP Broker]
        SVC[Services<br/>Business Logic]
        REPO_BE[Repositories<br/>Data Access]
        MYSQL[(MySQL<br/>Database)]
    end
    
    UI --> VM
    VM --> REPO
    REPO --> API
    REPO --> WS
    REPO --> DB
    API --> CTRL
    WS --> WSC
    CTRL --> SVC
    WSC --> SVC
    SVC --> REPO_BE
    REPO_BE --> MYSQL
```

### Technology Stack

**Backend:**
- Spring Boot 3.2.0
- Spring WebSocket with STOMP
- MySQL 8.0
- JWT Authentication
- Maven

**Frontend:**
- Kotlin
- Android Jetpack (ViewModel, LiveData, Navigation)
- Coroutines
- Retrofit for REST
- OkHttp WebSocket
- Room for local cache
- Material Design 3

---

## Components and Interfaces

### Backend Components

#### 1. Database Schema

```sql
-- Friendships table
CREATE TABLE friendships (
    id VARCHAR(36) PRIMARY KEY,
    user_id_1 VARCHAR(36) NOT NULL,
    user_id_2 VARCHAR(36) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id_1) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (user_id_2) REFERENCES users(id) ON DELETE CASCADE,
    UNIQUE KEY unique_friendship (LEAST(user_id_1, user_id_2), GREATEST(user_id_1, user_id_2)),
    INDEX idx_user1 (user_id_1),
    INDEX idx_user2 (user_id_2)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Friend requests table
CREATE TABLE friend_requests (
    id VARCHAR(36) PRIMARY KEY,
    sender_id VARCHAR(36) NOT NULL,
    receiver_id VARCHAR(36) NOT NULL,
    status ENUM('PENDING', 'ACCEPTED', 'REJECTED') DEFAULT 'PENDING',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (receiver_id) REFERENCES users(id) ON DELETE CASCADE,
    UNIQUE KEY unique_request (sender_id, receiver_id),
    INDEX idx_receiver_status (receiver_id, status),
    INDEX idx_sender (sender_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Chat messages table
CREATE TABLE chat_messages (
    id VARCHAR(36) PRIMARY KEY,
    sender_id VARCHAR(36) NOT NULL,
    receiver_id VARCHAR(36) NOT NULL,
    content TEXT NOT NULL,
    sent_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    read_at TIMESTAMP NULL DEFAULT NULL,
    is_deleted BOOLEAN DEFAULT FALSE,
    FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (receiver_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_conversation (sender_id, receiver_id, sent_at DESC),
    INDEX idx_unread (receiver_id, read_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- User online status table (optional, can use in-memory cache)
CREATE TABLE user_online_status (
    user_id VARCHAR(36) PRIMARY KEY,
    is_online BOOLEAN DEFAULT FALSE,
    last_seen TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

#### 2. Entity Classes

**Friendship.java**
```java
@Entity
@Table(name = "friendships")
public class Friendship {
    @Id
    private String id;
    
    @Column(name = "user_id_1")
    private String userId1;
    
    @Column(name = "user_id_2")
    private String userId2;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    // Getters, setters, constructors
}
```

**FriendRequest.java**
```java
@Entity
@Table(name = "friend_requests")
public class FriendRequest {
    @Id
    private String id;
    
    @Column(name = "sender_id")
    private String senderId;
    
    @Column(name = "receiver_id")
    private String receiverId;
    
    @Enumerated(EnumType.STRING)
    private FriendRequestStatus status;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    // Getters, setters, constructors
}

enum FriendRequestStatus {
    PENDING, ACCEPTED, REJECTED
}
```

**ChatMessage.java**
```java
@Entity
@Table(name = "chat_messages")
public class ChatMessage {
    @Id
    private String id;
    
    @Column(name = "sender_id")
    private String senderId;
    
    @Column(name = "receiver_id")
    private String receiverId;
    
    @Column(columnDefinition = "TEXT")
    private String content;
    
    @Column(name = "sent_at")
    private LocalDateTime sentAt;
    
    @Column(name = "read_at")
    private LocalDateTime readAt;
    
    @Column(name = "is_deleted")
    private Boolean isDeleted;
    
    // Getters, setters, constructors
}
```

#### 3. REST API Endpoints

**FriendController.java**
```java
@RestController
@RequestMapping("/friends")
public class FriendController {
    
    // Send friend request
    POST   /request
    Body: { "receiverId": "uuid" }
    Response: { "request": FriendRequest, "message": "Friend request sent" }
    
    // Get pending requests (received)
    GET    /requests
    Response: { "requests": [FriendRequest] }
    
    // Accept friend request
    POST   /accept/{requestId}
    Response: { "friendship": Friendship, "message": "Friend request accepted" }
    
    // Reject friend request
    POST   /reject/{requestId}
    Response: { "message": "Friend request rejected" }
    
    // Get friends list
    GET    /
    Response: { "friends": [User] }
    
    // Delete friend
    DELETE /{friendId}
    Response: { "message": "Friend removed" }
    
    // Check friendship status
    GET    /status/{userId}
    Response: { "status": "FRIEND|PENDING_SENT|PENDING_RECEIVED|NONE" }
}
```

**ChatController.java**
```java
@RestController
@RequestMapping("/chats")
public class ChatController {
    
    // Get all conversations
    GET    /conversations
    Response: { "conversations": [Conversation] }
    
    // Get messages with a friend
    GET    /{friendId}/messages?page=0&size=50
    Response: { "messages": [ChatMessage], "hasMore": boolean }
    
    // Mark messages as read
    PUT    /mark-read/{friendId}
    Response: { "message": "Messages marked as read" }
    
    // Delete conversation (soft delete)
    DELETE /conversations/{friendId}
    Response: { "message": "Conversation deleted" }
}
```

**UserController.java (extend existing)**
```java
@RestController
@RequestMapping("/users")
public class UserController {
    
    // Search users
    GET    /search?q={query}&program={program}&page=0&size=50
    Response: { "users": [User], "hasMore": boolean }
    
    // Get user profile
    GET    /{userId}/profile
    Response: { "user": User, "friendshipStatus": string }
}
```

#### 4. WebSocket Configuration

**WebSocketConfig.java**
```java
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    
    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic", "/queue");
        config.setApplicationDestinationPrefixes("/app");
        config.setUserDestinationPrefix("/user");
    }
    
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")
                .withSockJS();
    }
    
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new JwtChannelInterceptor());
    }
}
```

**WebSocket Endpoints:**
```java
@MessageMapping("/chat.send")
@SendToUser("/queue/messages")
public ChatMessage sendMessage(@Payload ChatMessageDTO message, 
                               Principal principal) {
    // Validate friendship
    // Save message
    // Send to receiver
    // Return confirmation to sender
}

@MessageMapping("/chat.typing")
@SendToUser("/queue/typing")
public TypingEvent sendTyping(@Payload TypingDTO typing, 
                               Principal principal) {
    // Broadcast typing event to receiver
}
```

**WebSocket Topics/Queues:**
- `/user/{userId}/queue/messages` - Receive new messages
- `/user/{userId}/queue/typing` - Receive typing events
- `/topic/online/{userId}` - Broadcast online status

#### 5. Service Layer

**FriendService.java**
```java
@Service
public class FriendService {
    
    public FriendRequest sendFriendRequest(String senderId, String receiverId);
    
    public FriendRequest acceptFriendRequest(String requestId, String userId);
    
    public void rejectFriendRequest(String requestId, String userId);
    
    public List<FriendRequest> getPendingRequests(String userId);
    
    public List<User> getFriends(String userId);
    
    public void removeFriend(String userId, String friendId);
    
    public boolean areFriends(String userId1, String userId2);
    
    public FriendshipStatus getFriendshipStatus(String userId, String otherUserId);
}
```

**ChatService.java**
```java
@Service
public class ChatService {
    
    public ChatMessage sendMessage(String senderId, String receiverId, String content);
    
    public Page<ChatMessage> getMessages(String userId, String friendId, Pageable pageable);
    
    public List<Conversation> getConversations(String userId);
    
    public void markMessagesAsRead(String userId, String friendId);
    
    public void deleteConversation(String userId, String friendId);
    
    public long getUnreadCount(String userId, String friendId);
}
```

**OnlineStatusService.java**
```java
@Service
public class OnlineStatusService {
    
    private final Map<String, UserSession> onlineUsers = new ConcurrentHashMap<>();
    
    public void userConnected(String userId, String sessionId);
    
    public void userDisconnected(String userId);
    
    public boolean isUserOnline(String userId);
    
    public LocalDateTime getLastSeen(String userId);
    
    public Set<String> getOnlineFriends(String userId);
}
```

---

### Frontend Components

#### 1. Data Models

**Friend.kt**
```kotlin
data class Friend(
    val id: String,
    val email: String,
    val fullName: String,
    val program: String,
    val profileImageUrl: String?,
    val isOnline: Boolean = false,
    val lastSeen: Date? = null
)

data class FriendRequest(
    val id: String,
    val senderId: String,
    val senderName: String,
    val senderProfileUrl: String?,
    val senderProgram: String,
    val receiverId: String,
    val status: FriendRequestStatus,
    val createdAt: Date
)

enum class FriendRequestStatus {
    PENDING, ACCEPTED, REJECTED
}

enum class FriendshipStatus {
    FRIEND, PENDING_SENT, PENDING_RECEIVED, NONE
}
```

**ChatMessage.kt**
```kotlin
data class ChatMessage(
    val id: String,
    val senderId: String,
    val receiverId: String,
    val content: String,
    val sentAt: Date,
    val readAt: Date? = null,
    val status: MessageStatus = MessageStatus.SENDING
)

enum class MessageStatus {
    SENDING, SENT, DELIVERED, READ, ERROR
}

data class Conversation(
    val friendId: String,
    val friendName: String,
    val friendProfileUrl: String?,
    val lastMessage: String?,
    val lastMessageTime: Date?,
    val unreadCount: Int,
    val isOnline: Boolean = false
)

data class TypingEvent(
    val userId: String,
    val isTyping: Boolean
)
```

#### 2. Network Layer

**ApiService.kt (extend existing)**
```kotlin
interface ApiService {
    
    // Friend endpoints
    @POST("friends/request")
    suspend fun sendFriendRequest(@Body request: SendFriendRequestDTO): Response<FriendRequestResponse>
    
    @GET("friends/requests")
    suspend fun getPendingRequests(): Response<List<FriendRequestResponse>>
    
    @POST("friends/accept/{requestId}")
    suspend fun acceptFriendRequest(@Path("requestId") requestId: String): Response<FriendshipResponse>
    
    @POST("friends/reject/{requestId}")
    suspend fun rejectFriendRequest(@Path("requestId") requestId: String): Response<MessageResponse>
    
    @GET("friends")
    suspend fun getFriends(): Response<List<UserResponse>>
    
    @DELETE("friends/{friendId}")
    suspend fun removeFriend(@Path("friendId") friendId: String): Response<MessageResponse>
    
    @GET("friends/status/{userId}")
    suspend fun getFriendshipStatus(@Path("userId") userId: String): Response<FriendshipStatusResponse>
    
    // Chat endpoints
    @GET("chats/conversations")
    suspend fun getConversations(): Response<List<ConversationResponse>>
    
    @GET("chats/{friendId}/messages")
    suspend fun getMessages(
        @Path("friendId") friendId: String,
        @Query("page") page: Int,
        @Query("size") size: Int
    ): Response<MessagesPageResponse>
    
    @PUT("chats/mark-read/{friendId}")
    suspend fun markMessagesAsRead(@Path("friendId") friendId: String): Response<MessageResponse>
    
    @DELETE("chats/conversations/{friendId}")
    suspend fun deleteConversation(@Path("friendId") friendId: String): Response<MessageResponse>
    
    // User search
    @GET("users/search")
    suspend fun searchUsers(
        @Query("q") query: String,
        @Query("program") program: String?,
        @Query("page") page: Int,
        @Query("size") size: Int
    ): Response<UserSearchResponse>
}
```

**WebSocketManager.kt**
```kotlin
class WebSocketManager(
    private val token: String,
    private val userId: String
) {
    private var stompClient: StompClient? = null
    private val messageListeners = mutableListOf<(ChatMessage) -> Unit>()
    private val typingListeners = mutableListOf<(TypingEvent) -> Unit>()
    
    fun connect() {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .addHeader("Authorization", "Bearer $token")
                    .build()
                chain.proceed(request)
            }
            .build()
        
        stompClient = Stomp.over(Stomp.ConnectionProvider.OKHTTP, "ws://10.0.2.2:8080/ws")
        
        stompClient?.connect()
        
        // Subscribe to personal message queue
        stompClient?.topic("/user/queue/messages")?.subscribe { message ->
            val chatMessage = Gson().fromJson(message.payload, ChatMessage::class.java)
            messageListeners.forEach { it(chatMessage) }
        }
        
        // Subscribe to typing events
        stompClient?.topic("/user/queue/typing")?.subscribe { message ->
            val typingEvent = Gson().fromJson(message.payload, TypingEvent::class.java)
            typingListeners.forEach { it(typingEvent) }
        }
    }
    
    fun sendMessage(message: ChatMessage) {
        stompClient?.send("/app/chat.send", Gson().toJson(message))?.subscribe()
    }
    
    fun sendTypingEvent(receiverId: String, isTyping: Boolean) {
        val event = TypingEvent(receiverId, isTyping)
        stompClient?.send("/app/chat.typing", Gson().toJson(event))?.subscribe()
    }
    
    fun disconnect() {
        stompClient?.disconnect()
    }
    
    fun onMessageReceived(listener: (ChatMessage) -> Unit) {
        messageListeners.add(listener)
    }
    
    fun onTypingEvent(listener: (TypingEvent) -> Unit) {
        typingListeners.add(listener)
    }
}
```

#### 3. Repository Layer

**FriendRepository.kt**
```kotlin
class FriendRepository(
    private val apiService: ApiService
) {
    suspend fun sendFriendRequest(receiverId: String): ApiResult<FriendRequest> {
        return safeApiCall {
            apiService.sendFriendRequest(SendFriendRequestDTO(receiverId))
        }
    }
    
    suspend fun getPendingRequests(): ApiResult<List<FriendRequest>> = safeApiCall {
        apiService.getPendingRequests()
    }
    
    suspend fun acceptRequest(requestId: String): ApiResult<Friend> = safeApiCall {
        apiService.acceptFriendRequest(requestId)
    }
    
    suspend fun rejectRequest(requestId: String): ApiResult<String> = safeApiCall {
        apiService.rejectFriendRequest(requestId)
    }
    
    suspend fun getFriends(): ApiResult<List<Friend>> = safeApiCall {
        apiService.getFriends()
    }
    
    suspend fun removeFriend(friendId: String): ApiResult<String> = safeApiCall {
        apiService.removeFriend(friendId)
    }
    
    suspend fun getFriendshipStatus(userId: String): ApiResult<FriendshipStatus> = safeApiCall {
        apiService.getFriendshipStatus(userId)
    }
}
```

**ChatRepository.kt**
```kotlin
class ChatRepository(
    private val apiService: ApiService,
    private val webSocketManager: WebSocketManager,
    private val chatDao: ChatDao
) {
    private val _newMessages = MutableLiveData<ChatMessage>()
    val newMessages: LiveData<ChatMessage> = _newMessages
    
    private val _typingEvents = MutableLiveData<TypingEvent>()
    val typingEvents: LiveData<TypingEvent> = _typingEvents
    
    init {
        webSocketManager.onMessageReceived { message ->
            _newMessages.postValue(message)
            // Cache locally
            chatDao.insertMessage(message)
        }
        
        webSocketManager.onTypingEvent { event ->
            _typingEvents.postValue(event)
        }
    }
    
    suspend fun getConversations(): ApiResult<List<Conversation>> = safeApiCall {
        apiService.getConversations()
    }
    
    suspend fun getMessages(friendId: String, page: Int): ApiResult<List<ChatMessage>> = safeApiCall {
        val response = apiService.getMessages(friendId, page, 50)
        // Cache locally
        response.body()?.messages?.let { chatDao.insertMessages(it) }
        response
    }
    
    fun sendMessage(message: ChatMessage) {
        webSocketManager.sendMessage(message)
        // Optimistically add to local cache
        chatDao.insertMessage(message)
    }
    
    fun sendTyping(receiverId: String, isTyping: Boolean) {
        webSocketManager.sendTypingEvent(receiverId, isTyping)
    }
    
    suspend fun markAsRead(friendId: String): ApiResult<String> = safeApiCall {
        apiService.markMessagesAsRead(friendId)
    }
    
    suspend fun deleteConversation(friendId: String): ApiResult<String> = safeApiCall {
        apiService.deleteConversation(friendId)
    }
    
    fun getCachedMessages(friendId: String): LiveData<List<ChatMessage>> {
        return chatDao.getMessagesWithFriend(friendId)
    }
}
```

#### 4. ViewModel Layer

**ChatListViewModel.kt**
```kotlin
class ChatListViewModel(
    private val chatRepository: ChatRepository
) : ViewModel() {
    
    private val _conversations = MutableLiveData<List<Conversation>>()
    val conversations: LiveData<List<Conversation>> = _conversations
    
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading
    
    init {
        loadConversations()
        observeNewMessages()
    }
    
    fun loadConversations() {
        viewModelScope.launch {
            _isLoading.value = true
            when (val result = chatRepository.getConversations()) {
                is ApiResult.Success -> _conversations.value = result.data
                is ApiResult.Error -> // Handle error
            }
            _isLoading.value = false
        }
    }
    
    private fun observeNewMessages() {
        chatRepository.newMessages.observeForever { message ->
            // Update conversation list with new message
            updateConversationWithNewMessage(message)
        }
    }
    
    fun deleteConversation(friendId: String) {
        viewModelScope.launch {
            chatRepository.deleteConversation(friendId)
            loadConversations()
        }
    }
}
```

**ConversationViewModel.kt**
```kotlin
class ConversationViewModel(
    private val chatRepository: ChatRepository,
    private val friendId: String
) : ViewModel() {
    
    private val _messages = MutableLiveData<List<ChatMessage>>()
    val messages: LiveData<List<ChatMessage>> = _messages
    
    private val _typingStatus = MutableLiveData<Boolean>()
    val typingStatus: LiveData<Boolean> = _typingStatus
    
    private var currentPage = 0
    private var typingJob: Job? = null
    
    init {
        loadMessages()
        observeIncomingMessages()
        observeTypingEvents()
    }
    
    fun loadMessages(page: Int = 0) {
        viewModelScope.launch {
            when (val result = chatRepository.getMessages(friendId, page)) {
                is ApiResult.Success -> {
                    if (page == 0) {
                        _messages.value = result.data
                    } else {
                        _messages.value = _messages.value?.plus(result.data)
                    }
                    currentPage = page
                }
                is ApiResult.Error -> // Handle error
            }
        }
    }
    
    fun sendMessage(content: String) {
        val message = ChatMessage(
            id = UUID.randomUUID().toString(),
            senderId = getCurrentUserId(),
            receiverId = friendId,
            content = content,
            sentAt = Date(),
            status = MessageStatus.SENDING
        )
        
        chatRepository.sendMessage(message)
        
        // Optimistically add to UI
        _messages.value = _messages.value?.plus(message)
    }
    
    fun onTyping() {
        typingJob?.cancel()
        chatRepository.sendTyping(friendId, true)
        
        typingJob = viewModelScope.launch {
            delay(3000)
            chatRepository.sendTyping(friendId, false)
        }
    }
    
    fun markAsRead() {
        viewModelScope.launch {
            chatRepository.markAsRead(friendId)
        }
    }
    
    private fun observeIncomingMessages() {
        chatRepository.newMessages.observeForever { message ->
            if (message.senderId == friendId) {
                _messages.value = _messages.value?.plus(message)
                markAsRead()
            }
        }
    }
    
    private fun observeTypingEvents() {
        chatRepository.typingEvents.observeForever { event ->
            if (event.userId == friendId) {
                _typingStatus.value = event.isTyping
            }
        }
    }
}
```

**FriendsViewModel.kt**
```kotlin
class FriendsViewModel(
    private val friendRepository: FriendRepository
) : ViewModel() {
    
    private val _friends = MutableLiveData<List<Friend>>()
    val friends: LiveData<List<Friend>> = _friends
    
    private val _pendingRequests = MutableLiveData<List<FriendRequest>>()
    val pendingRequests: LiveData<List<FriendRequest>> = _pendingRequests
    
    fun loadFriends() {
        viewModelScope.launch {
            when (val result = friendRepository.getFriends()) {
                is ApiResult.Success -> _friends.value = result.data
                is ApiResult.Error -> // Handle error
            }
        }
    }
    
    fun loadPendingRequests() {
        viewModelScope.launch {
            when (val result = friendRepository.getPendingRequests()) {
                is ApiResult.Success -> _pendingRequests.value = result.data
                is ApiResult.Error -> // Handle error
            }
        }
    }
    
    fun acceptRequest(requestId: String) {
        viewModelScope.launch {
            when (friendRepository.acceptRequest(requestId)) {
                is ApiResult.Success -> {
                    loadFriends()
                    loadPendingRequests()
                }
                is ApiResult.Error -> // Handle error
            }
        }
    }
    
    fun rejectRequest(requestId: String) {
        viewModelScope.launch {
            when (friendRepository.rejectRequest(requestId)) {
                is ApiResult.Success -> loadPendingRequests()
                is ApiResult.Error -> // Handle error
            }
        }
    }
    
    fun removeFriend(friendId: String) {
        viewModelScope.launch {
            when (friendRepository.removeFriend(friendId)) {
                is ApiResult.Success -> loadFriends()
                is ApiResult.Error -> // Handle error
            }
        }
    }
}
```

---

## Data Models

### Request/Response DTOs

**Backend DTOs:**
```java
// Friend DTOs
public class SendFriendRequestDTO {
    private String receiverId;
}

public class FriendRequestResponse {
    private String id;
    private String senderId;
    private String senderName;
    private String senderProfileUrl;
    private String senderProgram;
    private String receiverId;
    private String status;
    private LocalDateTime createdAt;
}

public class FriendshipStatusResponse {
    private String status; // FRIEND, PENDING_SENT, PENDING_RECEIVED, NONE
    private String requestId; // If pending
}

// Chat DTOs
public class ChatMessageDTO {
    private String receiverId;
    private String content;
}

public class ConversationResponse {
    private String friendId;
    private String friendName;
    private String friendProfileUrl;
    private String lastMessage;
    private LocalDateTime lastMessageTime;
    private int unreadCount;
    private boolean isOnline;
}

public class MessagesPageResponse {
    private List<ChatMessage> messages;
    private boolean hasMore;
    private int currentPage;
}

public class TypingDTO {
    private String receiverId;
    private boolean isTyping;
}
```

---

## Error Handling

### Backend Error Responses

```java
@ExceptionHandler(FriendshipException.class)
public ResponseEntity<ErrorResponse> handleFriendshipException(FriendshipException ex) {
    return ResponseEntity
        .status(HttpStatus.BAD_REQUEST)
        .body(new ErrorResponse(ex.getMessage()));
}

@ExceptionHandler(UnauthorizedException.class)
public ResponseEntity<ErrorResponse> handleUnauthorized(UnauthorizedException ex) {
    return ResponseEntity
        .status(HttpStatus.FORBIDDEN)
        .body(new ErrorResponse("Not authorized to perform this action"));
}
```

### Frontend Error Handling

```kotlin
sealed class ChatError {
    object NotFriends : ChatError()
    object RateLimited : ChatError()
    object ConnectionLost : ChatError()
    data class ServerError(val message: String) : ChatError()
}

fun handleChatError(error: ChatError) {
    when (error) {
        is ChatError.NotFriends -> showSnackbar("You must be friends to chat")
        is ChatError.RateLimited -> showSnackbar("Slow down! Too many messages")
        is ChatError.ConnectionLost -> showConnectionLostDialog()
        is ChatError.ServerError -> showSnackbar(error.message)
    }
}
```

---

## Testing Strategy

### Backend Testing

**Unit Tests:**
- Service layer methods
- Friendship validation logic
- Message sanitization

**Integration Tests:**
- REST endpoints with MockMvc
- Database operations
- WebSocket connection and messaging

**Example Test:**
```java
@Test
public void testSendFriendRequest_Success() {
    // Given
    String senderId = "user1";
    String receiverId = "user2";
    
    // When
    FriendRequest request = friendService.sendFriendRequest(senderId, receiverId);
    
    // Then
    assertThat(request.getStatus()).isEqualTo(FriendRequestStatus.PENDING);
    assertThat(request.getSenderId()).isEqualTo(senderId);
}
```

### Frontend Testing

**Unit Tests (with JUnit):**
- ViewModel logic
- Repository methods
- Data transformations

**UI Tests (with Espresso):**
- Fragment navigation
- Message sending flow
- Friend request acceptance

**Example Test:**
```kotlin
@Test
fun testSendMessage_UpdatesUI() {
    // Given
    val viewModel = ConversationViewModel(mockRepository, "friend123")
    
    // When
    viewModel.sendMessage("Hello!")
    
    // Then
    val messages = viewModel.messages.value
    assertThat(messages).isNotEmpty()
    assertThat(messages?.last()?.content).isEqualTo("Hello!")
}
```

---

## Correctness Properties

### Property 1: Friendship Mutual Exclusivity

**Validates: Requirements 1.4, 1.5, 2.3**

FOR ALL users u1, u2:
- IF friendship(u1, u2) EXISTS THEN friendRequest(u1, u2) MUST NOT exist
- IF friendRequest(u1, u2) with status PENDING EXISTS THEN friendship(u1, u2) MUST NOT exist
- IF friendship(u1, u2) EXISTS THEN friendship(u2, u1) MUST also exist (bidirectional invariant)

### Property 2: Message Delivery Ordering

**Validates: Requirements 6.1, 6.5, 10.1**

FOR ALL messages m1, m2 sent from sender S to receiver R:
- IF m1.sentAt < m2.sentAt THEN m1 MUST appear before m2 in receiver's conversation view
- IF m1 is delivered THEN all messages with sentAt < m1.sentAt MUST also be delivered

### Property 3: Chat Authorization

**Validates: Requirements 5.7, 13.1, 13.2**

FOR ALL chat messages m from sender S to receiver R:
- m can be sent IF AND ONLY IF friendship(S, R) EXISTS
- IF friendship(S, R) DOES NOT exist THEN sendMessage(S, R, content) MUST fail with 403 Forbidden

### Property 4: Request Status Transitions

**Validates: Requirements 2.3, 2.4**

FOR ALL friend requests req:
- IF req.status = PENDING AND accept(req) THEN req.status transitions to ACCEPTED AND friendship is created
- IF req.status = PENDING AND reject(req) THEN req.status transitions to REJECTED AND NO friendship is created
- Status transitions are PENDING -> {ACCEPTED | REJECTED}, no other transitions allowed

### Property 5: Read Status Monotonicity

**Validates: Requirements 6.6, 6.8**

FOR ALL messages m:
- IF m.readAt IS NOT NULL THEN m.readAt >= m.sentAt
- Once m.readAt is set, it MUST NOT become NULL again
- IF m.readAt IS NOT NULL THEN m.status MUST be READ

### Property 6: Online Status Consistency

**Validates: Requirements 12.1, 12.2, 12.3**

FOR ALL users u:
- IF u has active WebSocket connection THEN u.isOnline = TRUE
- IF u.isOnline = TRUE THEN u.lastSeen MUST be updated continuously
- IF WebSocket connection closes THEN u.isOnline transitions to FALSE AND u.lastSeen is set to disconnection time

### Property 7: Conversation Participant Invariant

**Validates: Requirements 5.3, 7.2**

FOR ALL conversations conv(u1, u2):
- conv contains messages WHERE senderId IN {u1, u2} AND receiverId IN {u1, u2}
- NO message m exists in conv WHERE m.senderId NOT IN {u1, u2} OR m.receiverId NOT IN {u1, u2}

### Property 8: Rate Limiting Enforcement

**Validates: Requirements 6.10**

FOR ALL users u in time window W of 60 seconds:
- COUNT(messages sent by u in W) MUST be <= 10
- IF user attempts to send message AND count >= 10 THEN request MUST be rejected with 429 Too Many Requests

### Property 9: Typing Event Timeout

**Validates: Requirements 8.3, 8.4**

FOR ALL typing events e:
- IF e.isTyping = TRUE AND no new typing event within 3 seconds THEN UI MUST show isTyping = FALSE
- IF user clears text field THEN typing event with isTyping = FALSE MUST be sent

### Property 10: Pagination Consistency

**Validates: Requirements 10.1, 10.2, 10.4**

FOR ALL message page requests for conversation C:
- page(0) returns most recent 50 messages ordered by sentAt DESC
- page(n) returns messages (50*n) to (50*(n+1) - 1) ordered by sentAt DESC
- IF page(n) returns fewer than 50 messages THEN no more messages exist (hasMore = false)

---

## Performance Considerations

### Backend Optimizations

1. **Database Indexing:**
   - Composite index on (sender_id, receiver_id, sent_at) for fast conversation queries
   - Index on (receiver_id, read_at) for unread count queries
   - Covering index on friendships for quick friendship checks

2. **Caching:**
   - Redis cache for online status (avoid DB hits)
   - Cache friendship relationships for 5 minutes
   - Cache conversation lists for 1 minute

3. **Query Optimization:**
   - Use pagination on all list endpoints
   - Lazy loading of user profiles
   - Batch fetch friend information

### Frontend Optimizations

1. **RecyclerView:**
   - ViewHolder pattern for message and conversation lists
   - DiffUtil for efficient list updates
   - Pagination with prefetch of 10 items

2. **Image Loading:**
   - Glide/Coil for profile image caching
   - Placeholder images
   - Downsampling for memory efficiency

3. **WebSocket:**
   - Single shared connection for entire app
   - Reconnection with exponential backoff
   - Heartbeat every 30 seconds

4. **Local Caching:**
   - Room database for offline message viewing
   - Cache last 200 messages per conversation
   - Cache conversation list

---

## Security Considerations

### Authentication & Authorization

1. **JWT Validation:**
   - Validate JWT on every REST request
   - Validate JWT on WebSocket connection
   - Expire WebSocket sessions with token

2. **Friendship Validation:**
   - Server-side check on every message send
   - Prevent unauthorized conversation access
   - Rate limit friend requests (5 per hour)

3. **Content Sanitization:**
   - Strip HTML tags from messages
   - Limit message length (1000 characters)
   - Block malicious URLs

### Privacy

1. **Data Access:**
   - Users can only see messages in their conversations
   - Profile visibility controlled by friendship
   - Delete removes messages only for requesting user

2. **Online Status:**
   - Optional: Allow users to hide online status
   - Last seen only visible to friends

---

## Deployment Considerations

### Backend Deployment

1. **Environment Variables:**
```yaml
SPRING_WEBSOCKET_ALLOWED_ORIGINS=${ALLOWED_ORIGINS:*}
CHAT_RATE_LIMIT_PER_MINUTE=${RATE_LIMIT:10}
REDIS_HOST=${REDIS_HOST:localhost}
REDIS_PORT=${REDIS_PORT:6379}
```

2. **Scaling:**
   - Stateless REST API for horizontal scaling
   - Redis for shared WebSocket session state
   - Load balancer with sticky sessions for WebSocket

### Frontend Deployment

1. **Build Configuration:**
   - WebSocket URL from BuildConfig
   - Separate staging/production endpoints
   - ProGuard rules for STOMP library

2. **Testing:**
   - Test on multiple Android versions (API 24+)
   - Test with varying network conditions
   - Test offline behavior

---

## Migration & Rollout Plan

### Phase 1: Backend Foundation (Week 1)
- Database tables
- Entity classes
- Repository layer
- Basic REST endpoints

### Phase 2: REST API Complete (Week 1-2)
- Complete all friend endpoints
- Complete all chat endpoints
- Unit tests
- Integration tests

### Phase 3: WebSocket (Week 2)
- WebSocket configuration
- Message broadcasting
- Typing events
- Online status

### Phase 4: Frontend Base (Week 3)
- Data models
- Repository layer
- ViewModels
- Basic UI layouts

### Phase 5: UI Implementation (Week 3-4)
- Chat list screen
- Conversation screen
- Friends screen
- Search screen

### Phase 6: Integration & Polish (Week 4)
- WebSocket integration
- Notifications
- Error handling
- Performance tuning

### Phase 7: Testing & Launch (Week 5)
- End-to-end testing
- Beta testing
- Bug fixes
- Production deployment

---

## Monitoring & Metrics

### Backend Metrics

- WebSocket connection count
- Message delivery latency
- Failed message rate
- Friend request acceptance rate
- API endpoint response times

### Frontend Metrics

- Message send success rate
- WebSocket reconnection frequency
- UI render times
- Crash rate
- User engagement (messages per session)

---

This design provides a complete, production-ready architecture for the chat and friends system. All components are designed to work together seamlessly while maintaining security, performance, and user experience standards.
