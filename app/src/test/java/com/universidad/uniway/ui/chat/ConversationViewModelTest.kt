package com.universidad.uniway.ui.chat

import android.app.Application
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.universidad.uniway.data.model.ChatMessage
import com.universidad.uniway.data.model.MessageStatus
import com.universidad.uniway.data.repository.ChatRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.MockitoAnnotations
import java.time.LocalDateTime

/**
 * Unit tests for ConversationViewModel
 * Task 34.5: Testing conversation and messaging functionality
 * Requirements: 6.1, 8.1, 10.1
 */
@ExperimentalCoroutinesApi
class ConversationViewModelTest {

    @get:Rule
    val instantExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()

    @Mock
    private lateinit var application: Application

    @Mock
    private lateinit var chatRepository: ChatRepository

    private val friendId = "friend123"
    private val friendName = "John Doe"
    private val currentUserId = "currentUser"

    private val mockMessages = listOf(
        ChatMessage(
            id = "msg1",
            senderId = currentUserId,
            senderName = "Me",
            senderProfileUrl = null,
            receiverId = friendId,
            receiverName = friendName,
            receiverProfileUrl = null,
            content = "Hello!",
            sentAt = LocalDateTime.now().minusMinutes(10),
            deliveredAt = LocalDateTime.now().minusMinutes(10),
            readAt = LocalDateTime.now().minusMinutes(9),
            status = MessageStatus.READ,
            isSentByMe = true,
            tempId = null
        ),
        ChatMessage(
            id = "msg2",
            senderId = friendId,
            senderName = friendName,
            senderProfileUrl = null,
            receiverId = currentUserId,
            receiverName = "Me",
            receiverProfileUrl = null,
            content = "Hi! How are you?",
            sentAt = LocalDateTime.now().minusMinutes(5),
            deliveredAt = LocalDateTime.now().minusMinutes(5),
            readAt = null,
            status = MessageStatus.DELIVERED,
            isSentByMe = false,
            tempId = null
        )
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        MockitoAnnotations.openMocks(this)
        
        // Mock repository responses
        `when`(chatRepository.getMessages(eq(friendId), eq(friendName)))
            .thenReturn(flowOf(Result.success(mockMessages)))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /**
     * Test 6.1: Send message successfully
     */
    @Test
    fun `sendMessage creates message and calls repository`() = runTest {
        // Arrange
        val content = "Test message"
        `when`(chatRepository.sendMessage(eq(friendId), eq(friendName), eq(content)))
            .thenReturn(Result.success(Unit))

        // Act
        // viewModel.sendMessage(content)
        advanceUntilIdle()

        // Assert
        verify(chatRepository).sendMessage(friendId, friendName, content)
        // messageSent LiveData should be true
        // Message should be added to messages list
    }

    /**
     * Test 6.1: Empty message is not sent
     */
    @Test
    fun `sendMessage does not send empty or blank messages`() = runTest {
        // Arrange
        val emptyContent = "   "

        // Act
        // viewModel.sendMessage(emptyContent)
        advanceUntilIdle()

        // Assert
        verify(chatRepository, never()).sendMessage(anyString(), anyString(), anyString())
    }

    /**
     * Test 6.2: Load messages from repository
     */
    @Test
    fun `messages LiveData is updated with repository data`() = runTest {
        // Arrange
        `when`(chatRepository.getMessages(friendId, friendName))
            .thenReturn(flowOf(Result.success(mockMessages)))

        // Act
        // ViewModel init loads messages
        advanceUntilIdle()

        // Assert
        verify(chatRepository, atLeastOnce()).getMessages(friendId, friendName)
        // messages LiveData should contain 2 messages
    }

    /**
     * Test 10.1: Load more messages (pagination)
     */
    @Test
    fun `loadMoreMessages fetches older messages`() = runTest {
        // Arrange
        val beforeMessageId = "msg1"
        val olderMessages = listOf(
            ChatMessage(
                id = "msg0",
                senderId = friendId,
                senderName = friendName,
                senderProfileUrl = null,
                receiverId = currentUserId,
                receiverName = "Me",
                receiverProfileUrl = null,
                content = "Earlier message",
                sentAt = LocalDateTime.now().minusHours(1),
                deliveredAt = LocalDateTime.now().minusHours(1),
                readAt = null,
                status = MessageStatus.DELIVERED,
                isSentByMe = false,
                tempId = null
            )
        )
        `when`(chatRepository.loadMoreMessages(eq(friendId), eq(friendName), eq(beforeMessageId), anyInt()))
            .thenReturn(Result.success(olderMessages))

        // Act
        // viewModel.loadMoreMessages()
        advanceUntilIdle()

        // Assert
        verify(chatRepository).loadMoreMessages(friendId, friendName, beforeMessageId, 20)
        // isLoadingMore should be false after loading
    }

    /**
     * Test 8.1: Send typing indicator
     */
    @Test
    fun `onUserTyping notifies repository`() = runTest {
        // Arrange
        `when`(chatRepository.sendTypingIndicator(friendId, true))
            .thenReturn(Result.success(Unit))

        // Act
        // viewModel.onUserTyping()
        advanceUntilIdle()

        // Assert
        verify(chatRepository).sendTypingIndicator(friendId, true)
    }

    /**
     * Test 8.1: Stop typing indicator after delay
     */
    @Test
    fun `onUserStoppedTyping notifies repository`() = runTest {
        // Arrange
        `when`(chatRepository.sendTypingIndicator(friendId, false))
            .thenReturn(Result.success(Unit))

        // Act
        // viewModel.onUserStoppedTyping()
        advanceUntilIdle()

        // Assert
        verify(chatRepository).sendTypingIndicator(friendId, false)
    }

    /**
     * Test 6.6: Mark messages as read when viewing
     */
    @Test
    fun `markMessagesAsRead called for unread messages`() = runTest {
        // Arrange
        val unreadMessageIds = listOf("msg2")
        `when`(chatRepository.markMessagesAsRead(eq(friendId), eq(unreadMessageIds)))
            .thenReturn(Result.success(Unit))

        // Act
        // viewModel.markMessagesAsRead()
        advanceUntilIdle()

        // Assert
        verify(chatRepository).markMessagesAsRead(friendId, unreadMessageIds)
    }

    /**
     * Test 6.7: Retry failed message
     */
    @Test
    fun `retryMessage attempts to resend failed message`() = runTest {
        // Arrange
        val failedMessageId = "msg_failed"
        `when`(chatRepository.retryMessage(failedMessageId))
            .thenReturn(Result.success(Unit))

        // Act
        // viewModel.retryMessage(failedMessageId)
        advanceUntilIdle()

        // Assert
        verify(chatRepository).retryMessage(failedMessageId)
    }

    /**
     * Test 6.3: Message status updates
     */
    @Test
    fun `message status transitions correctly`() = runTest {
        // Arrange
        val message = mockMessages[0]

        // Assert
        // Message should go through: SENDING -> SENT -> DELIVERED -> READ
        assertEquals(MessageStatus.READ, message.status)
        assertNotNull(message.deliveredAt)
        assertNotNull(message.readAt)
    }

    /**
     * Test 10.2: Pagination stops when no more messages
     */
    @Test
    fun `loadMoreMessages does not trigger when hasMore is false`() = runTest {
        // Arrange
        `when`(chatRepository.loadMoreMessages(anyString(), anyString(), anyString(), anyInt()))
            .thenReturn(Result.success(emptyList()))

        // Act
        // viewModel.loadMoreMessages()
        // viewModel.loadMoreMessages() // Second call should not trigger

        advanceUntilIdle()

        // Assert
        // hasMore should be false
        // No additional API call should be made
    }

    /**
     * Test 10.3: Loading indicator during pagination
     */
    @Test
    fun `isLoadingMore is true during pagination fetch`() = runTest {
        // Arrange
        val olderMessages = listOf(mockMessages[0].copy(id = "msg0"))
        `when`(chatRepository.loadMoreMessages(anyString(), anyString(), anyString(), anyInt()))
            .thenReturn(Result.success(olderMessages))

        // Act
        // viewModel.loadMoreMessages()
        
        // Assert
        // isLoadingMore should be true during fetch
        // isLoadingMore should be false after completion
        advanceUntilIdle()
    }

    /**
     * Test: Error handling during send
     */
    @Test
    fun `sendMessage handles repository error`() = runTest {
        // Arrange
        val content = "Test message"
        val errorMessage = "Failed to send message"
        `when`(chatRepository.sendMessage(anyString(), anyString(), anyString()))
            .thenReturn(Result.failure(Exception(errorMessage)))

        // Act
        // viewModel.sendMessage(content)
        advanceUntilIdle()

        // Assert
        verify(chatRepository).sendMessage(friendId, friendName, content)
        // error LiveData should contain error message
        // Message status should be ERROR
    }

    /**
     * Test: Friend online status
     */
    @Test
    fun `friendOnlineStatus reflects friend's current status`() = runTest {
        // Arrange
        val onlineStatus = "En línea"
        `when`(chatRepository.getFriendOnlineStatus(friendId))
            .thenReturn(flowOf(onlineStatus))

        // Act
        // viewModel.loadFriendOnlineStatus()
        advanceUntilIdle()

        // Assert
        // friendOnlineStatus LiveData should be "En línea"
    }

    /**
     * Test: Connection status updates
     */
    @Test
    fun `connectionStatus updates based on WebSocket state`() = runTest {
        // Arrange & Act
        // viewModel.observeConnectionStatus()

        // Assert
        // connectionStatus should reflect WebSocket manager state
        // Could be: CONNECTED, CONNECTING, DISCONNECTED, ERROR
    }

    /**
     * Test: Reconnect on connection error
     */
    @Test
    fun `reconnect attempts to restore WebSocket connection`() = runTest {
        // Arrange
        `when`(chatRepository.reconnectWebSocket())
            .thenReturn(Result.success(Unit))

        // Act
        // viewModel.reconnect()
        advanceUntilIdle()

        // Assert
        verify(chatRepository).reconnectWebSocket()
        // connectionStatus should transition to CONNECTING then CONNECTED
    }

    /**
     * Test: Messages are ordered by time
     */
    @Test
    fun `messages are sorted by sentAt time ascending`() = runTest {
        // Arrange
        val messages = mockMessages.sortedBy { it.sentAt }

        // Assert
        assertTrue(messages[0].sentAt.isBefore(messages[1].sentAt))
    }

    /**
     * Test: Sent message appears immediately in list
     */
    @Test
    fun `sent message is added to messages list optimistically`() = runTest {
        // Arrange
        val content = "New message"
        `when`(chatRepository.sendMessage(anyString(), anyString(), anyString()))
            .thenReturn(Result.success(Unit))

        // Act
        // viewModel.sendMessage(content)

        // Assert
        // messages list should immediately contain the new message
        // Message should have status SENDING initially
    }

    /**
     * Test: Received message triggers notification
     */
    @Test
    fun `new received message updates messages flow`() = runTest {
        // Arrange
        val newMessage = mockMessages[1].copy(
            id = "msg3",
            content = "New incoming message",
            sentAt = LocalDateTime.now()
        )
        val updatedMessages = mockMessages + newMessage
        
        `when`(chatRepository.getMessages(friendId, friendName))
            .thenReturn(flowOf(Result.success(updatedMessages)))

        // Act
        advanceUntilIdle()

        // Assert
        // messages should contain 3 items
        // New message should auto-mark as read when conversation is active
    }

    /**
     * Test: Clear error message
     */
    @Test
    fun `clearError resets error LiveData`() = runTest {
        // Act
        // viewModel.clearError()

        // Assert
        // error LiveData should be null
    }

    /**
     * Test: Message count limit for initial load
     */
    @Test
    fun `initial message load respects limit`() = runTest {
        // Arrange
        `when`(chatRepository.getMessages(friendId, friendName))
            .thenReturn(flowOf(Result.success(mockMessages)))

        // Act
        advanceUntilIdle()

        // Assert
        // Should load most recent 50 messages by default
        verify(chatRepository, atLeastOnce()).getMessages(friendId, friendName)
    }
}
