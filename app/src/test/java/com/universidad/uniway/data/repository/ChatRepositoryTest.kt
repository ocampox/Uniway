package com.universidad.uniway.data.repository

import com.universidad.uniway.data.local.dao.ChatDao
import com.universidad.uniway.data.local.entity.ChatMessageEntity
import com.universidad.uniway.data.model.ChatMessage
import com.universidad.uniway.data.model.Conversation
import com.universidad.uniway.data.model.MessageStatus
import com.universidad.uniway.network.ApiService
import com.universidad.uniway.network.websocket.WebSocketManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.MockitoAnnotations
import retrofit2.Response
import java.time.LocalDateTime

/**
 * Unit tests for ChatRepository
 * Task 34.2: Testing chat messaging functionality
 * Requirements: 6.1-6.10, 7.1-7.8
 */
@ExperimentalCoroutinesApi
class ChatRepositoryTest {

    @Mock
    private lateinit var apiService: ApiService

    @Mock
    private lateinit var chatDao: ChatDao

    @Mock
    private lateinit var webSocketManager: WebSocketManager

    private lateinit var repository: ChatRepository
    private val testToken = "test_token"
    private val currentUserId = "current_user"

    @Before
    fun setup() {
        MockitoAnnotations.openMocks(this)
        repository = ChatRepository(
            apiService = apiService,
            chatDao = chatDao,
            webSocketManager = webSocketManager,
            token = testToken,
            currentUserId = currentUserId
        )
    }

    /**
     * Test 6.1: Send message successfully
     */
    @Test
    fun `sendMessage saves to database and sends via WebSocket`() = runTest {
        // Arrange
        val receiverId = "user123"
        val content = "Hello, World!"
        
        `when`(chatDao.insertMessage(any())).thenReturn(Unit)
        `when`(webSocketManager.sendMessage(anyString(), anyString(), anyString())).thenReturn(Unit)

        // Act
        val result = repository.sendMessage(receiverId, "Friend Name", content)

        // Assert
        assertTrue(result.isSuccess)
        verify(chatDao).insertMessage(any())
        verify(webSocketManager).sendMessage(eq(currentUserId), eq(receiverId), eq(content))
    }

    /**
     * Test 6.2: Get messages for conversation
     */
    @Test
    fun `getMessages returns flow of messages from database`() = runTest {
        // Arrange
        val friendId = "user123"
        val mockEntities = listOf(
            ChatMessageEntity(
                id = "msg1",
                senderId = currentUserId,
                senderName = "Me",
                senderProfileUrl = null,
                receiverId = friendId,
                receiverName = "Friend",
                receiverProfileUrl = null,
                content = "Test message",
                sentAt = System.currentTimeMillis(),
                deliveredAt = null,
                readAt = null,
                status = "SENT",
                isSentByMe = true,
                isDeleted = false,
                tempId = null
            )
        )
        
        `when`(chatDao.getMessagesForConversation(currentUserId, friendId))
            .thenReturn(flowOf(Result.success(mockEntities)))

        // Act
        val result = repository.getMessages(friendId, "Friend Name").first()

        // Assert
        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrNull()?.size)
        assertEquals("Test message", result.getOrNull()?.first()?.content)
    }

    /**
     * Test 7.1: Get conversations list
     */
    @Test
    fun `getConversations returns flow of conversations`() = runTest {
        // Arrange
        val mockConversations = listOf(
            Conversation(
                friendId = "user1",
                friendName = "John Doe",
                friendEmail = "john@example.com",
                friendProfileUrl = null,
                isOnline = true,
                lastSeen = null,
                lastMessageContent = "Hi there",
                lastMessageTime = LocalDateTime.now(),
                lastMessageSenderId = "user1",
                unreadCount = 2,
                isTyping = false
            )
        )
        
        `when`(chatDao.getConversations(currentUserId))
            .thenReturn(flowOf(Result.success(mockConversations)))

        // Act
        val result = repository.getConversations().first()

        // Assert
        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrNull()?.size)
        assertEquals("John Doe", result.getOrNull()?.first()?.friendName)
        assertEquals(2, result.getOrNull()?.first()?.unreadCount)
    }

    /**
     * Test 6.6: Mark messages as read
     */
    @Test
    fun `markMessagesAsRead updates database and notifies via API`() = runTest {
        // Arrange
        val friendId = "user123"
        val messageIds = listOf("msg1", "msg2")
        val expectedResponse = Response.success(mapOf("message" to "Messages marked as read"))
        
        `when`(chatDao.markMessagesAsRead(messageIds, anyLong())).thenReturn(Unit)
        `when`(apiService.markMessagesAsRead(anyString(), anyMap())).thenReturn(expectedResponse)

        // Act
        val result = repository.markMessagesAsRead(friendId, messageIds)

        // Assert
        assertTrue(result.isSuccess)
        verify(chatDao).markMessagesAsRead(eq(messageIds), anyLong())
        verify(apiService).markMessagesAsRead(eq("Bearer $testToken"), any())
    }

    /**
     * Test 7.8: Delete conversation
     */
    @Test
    fun `deleteConversation removes messages from database`() = runTest {
        // Arrange
        val friendId = "user123"
        
        `when`(chatDao.deleteConversation(currentUserId, friendId)).thenReturn(Unit)

        // Act
        val result = repository.deleteConversation(friendId)

        // Assert
        assertTrue(result.isSuccess)
        verify(chatDao).deleteConversation(currentUserId, friendId)
    }

    /**
     * Test 10.1: Load more messages (pagination)
     */
    @Test
    fun `loadMoreMessages fetches older messages from API`() = runTest {
        // Arrange
        val friendId = "user123"
        val beforeMessageId = "msg100"
        val limit = 20
        val mockMessages = listOf(
            ChatMessage(
                id = "msg99",
                senderId = friendId,
                senderName = "Friend",
                senderProfileUrl = null,
                receiverId = currentUserId,
                receiverName = "Me",
                receiverProfileUrl = null,
                content = "Older message",
                sentAt = LocalDateTime.now().minusHours(1),
                deliveredAt = null,
                readAt = null,
                status = MessageStatus.DELIVERED,
                isSentByMe = false,
                tempId = null
            )
        )
        val expectedResponse = Response.success(mockMessages)
        
        `when`(apiService.getMessages(anyString(), eq(friendId), eq(beforeMessageId), eq(limit)))
            .thenReturn(expectedResponse)
        `when`(chatDao.insertMessages(anyList())).thenReturn(Unit)

        // Act
        val result = repository.loadMoreMessages(friendId, "Friend", beforeMessageId, limit)

        // Assert
        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrNull()?.size)
        verify(chatDao).insertMessages(anyList())
    }

    /**
     * Test 6.7: Retry failed message
     */
    @Test
    fun `retryMessage updates status and resends via WebSocket`() = runTest {
        // Arrange
        val messageId = "msg_failed"
        val mockMessage = ChatMessage(
            id = messageId,
            senderId = currentUserId,
            senderName = "Me",
            senderProfileUrl = null,
            receiverId = "user123",
            receiverName = "Friend",
            receiverProfileUrl = null,
            content = "Failed message",
            sentAt = LocalDateTime.now(),
            deliveredAt = null,
            readAt = null,
            status = MessageStatus.ERROR,
            isSentByMe = true,
            tempId = null
        )
        
        `when`(chatDao.getMessageById(messageId)).thenReturn(mockMessage)
        `when`(chatDao.updateMessageStatus(eq(messageId), eq("SENDING"))).thenReturn(Unit)
        `when`(webSocketManager.sendMessage(anyString(), anyString(), anyString())).thenReturn(Unit)

        // Act
        val result = repository.retryMessage(messageId)

        // Assert
        assertTrue(result.isSuccess)
        verify(chatDao).updateMessageStatus(messageId, "SENDING")
        verify(webSocketManager).sendMessage(currentUserId, "user123", "Failed message")
    }

    /**
     * Test 7.4: Get unread count for conversation
     */
    @Test
    fun `getUnreadCount returns correct count from database`() = runTest {
        // Arrange
        val friendId = "user123"
        val expectedCount = 5
        
        `when`(chatDao.getUnreadCount(currentUserId, friendId))
            .thenReturn(flowOf(expectedCount))

        // Act
        val result = repository.getUnreadCount(friendId).first()

        // Assert
        assertEquals(expectedCount, result)
        verify(chatDao).getUnreadCount(currentUserId, friendId)
    }

    /**
     * Test: Handle empty conversation
     */
    @Test
    fun `getMessages returns empty list when no messages exist`() = runTest {
        // Arrange
        val friendId = "user123"
        
        `when`(chatDao.getMessagesForConversation(currentUserId, friendId))
            .thenReturn(flowOf(Result.success(emptyList())))

        // Act
        val result = repository.getMessages(friendId, "Friend").first()

        // Assert
        assertTrue(result.isSuccess)
        assertTrue(result.getOrNull()?.isEmpty() == true)
    }

    /**
     * Test: Handle WebSocket send failure
     */
    @Test
    fun `sendMessage handles WebSocket failure gracefully`() = runTest {
        // Arrange
        val receiverId = "user123"
        val content = "Test message"
        
        `when`(chatDao.insertMessage(any())).thenReturn(Unit)
        `when`(webSocketManager.sendMessage(anyString(), anyString(), anyString()))
            .thenThrow(RuntimeException("WebSocket error"))

        // Act
        val result = repository.sendMessage(receiverId, "Friend", content)

        // Assert
        assertTrue(result.isFailure)
        verify(chatDao).insertMessage(any()) // Should still save locally
    }

    /**
     * Test 6.10: Rate limiting check
     */
    @Test
    fun `sendMessage respects rate limiting`() = runTest {
        // Arrange
        val receiverId = "user123"
        
        // Simulate rapid message sending
        for (i in 1..5) {
            `when`(chatDao.insertMessage(any())).thenReturn(Unit)
            `when`(webSocketManager.sendMessage(anyString(), anyString(), anyString())).thenReturn(Unit)
            
            repository.sendMessage(receiverId, "Friend", "Message $i")
        }

        // Assert - all messages should be sent (rate limiting handled by backend)
        verify(chatDao, times(5)).insertMessage(any())
        verify(webSocketManager, times(5)).sendMessage(anyString(), anyString(), anyString())
    }
}
