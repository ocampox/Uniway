package com.universidad.uniway.data.model

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime

/**
 * Unit tests for Conversation data model
 * Tests business logic and helper methods
 */
class ConversationTest {

    private fun createTestConversation(
        unreadCount: Int = 0,
        lastMessageSenderId: String = "friend123",
        lastMessageContent: String = "Hello World",
        isTyping: Boolean = false
    ): Conversation {
        return Conversation(
            friendId = "friend123",
            friendName = "John Doe",
            friendEmail = "john@example.com",
            friendProfileUrl = null,
            isOnline = true,
            lastSeen = null,
            lastMessageContent = lastMessageContent,
            lastMessageTime = LocalDateTime.now(),
            lastMessageSenderId = lastMessageSenderId,
            unreadCount = unreadCount,
            isTyping = isTyping
        )
    }

    @Test
    fun `hasUnreadMessages returns true when unreadCount is greater than zero`() {
        // Arrange
        val conversation = createTestConversation(unreadCount = 5)

        // Act
        val result = conversation.hasUnreadMessages()

        // Assert
        assertTrue(result)
    }

    @Test
    fun `hasUnreadMessages returns false when unreadCount is zero`() {
        // Arrange
        val conversation = createTestConversation(unreadCount = 0)

        // Act
        val result = conversation.hasUnreadMessages()

        // Assert
        assertFalse(result)
    }

    @Test
    fun `isLastMessageFromCurrentUser returns true when sender is current user`() {
        // Arrange
        val currentUserId = "current_user"
        val conversation = createTestConversation(lastMessageSenderId = currentUserId)

        // Act
        val result = conversation.isLastMessageFromCurrentUser(currentUserId)

        // Assert
        assertTrue(result)
    }

    @Test
    fun `isLastMessageFromCurrentUser returns false when sender is friend`() {
        // Arrange
        val currentUserId = "current_user"
        val conversation = createTestConversation(lastMessageSenderId = "friend123")

        // Act
        val result = conversation.isLastMessageFromCurrentUser(currentUserId)

        // Assert
        assertFalse(result)
    }

    @Test
    fun `getLastMessagePreview includes Tu prefix when sent by current user`() {
        // Arrange
        val currentUserId = "current_user"
        val messageContent = "Hello there"
        val conversation = createTestConversation(
            lastMessageSenderId = currentUserId,
            lastMessageContent = messageContent
        )

        // Act
        val preview = conversation.getLastMessagePreview(currentUserId)

        // Assert
        assertTrue(preview.startsWith("Tú: "))
        assertTrue(preview.contains(messageContent))
    }

    @Test
    fun `getLastMessagePreview does not include Tu prefix when sent by friend`() {
        // Arrange
        val currentUserId = "current_user"
        val messageContent = "Hello there"
        val conversation = createTestConversation(
            lastMessageSenderId = "friend123",
            lastMessageContent = messageContent
        )

        // Act
        val preview = conversation.getLastMessagePreview(currentUserId)

        // Assert
        assertFalse(preview.startsWith("Tú: "))
        assertTrue(preview.startsWith(messageContent))
    }

    @Test
    fun `getLastMessagePreview truncates long messages with ellipsis`() {
        // Arrange
        val currentUserId = "current_user"
        val longMessage = "A".repeat(100)
        val conversation = createTestConversation(
            lastMessageSenderId = "friend123",
            lastMessageContent = longMessage
        )

        // Act
        val preview = conversation.getLastMessagePreview(currentUserId, maxLength = 50)

        // Assert
        assertTrue(preview.length <= 53) // 50 chars + "..."
        assertTrue(preview.endsWith("..."))
    }

    @Test
    fun `getLastMessagePreview does not truncate short messages`() {
        // Arrange
        val currentUserId = "current_user"
        val shortMessage = "Hi"
        val conversation = createTestConversation(
            lastMessageSenderId = "friend123",
            lastMessageContent = shortMessage
        )

        // Act
        val preview = conversation.getLastMessagePreview(currentUserId, maxLength = 50)

        // Assert
        assertFalse(preview.endsWith("..."))
        assertEquals(shortMessage, preview)
    }

    @Test
    fun `getUnreadBadgeText returns null when no unread messages`() {
        // Arrange
        val conversation = createTestConversation(unreadCount = 0)

        // Act
        val badge = conversation.getUnreadBadgeText()

        // Assert
        assertNull(badge)
    }

    @Test
    fun `getUnreadBadgeText returns count as string when less than 99`() {
        // Arrange
        val conversation = createTestConversation(unreadCount = 5)

        // Act
        val badge = conversation.getUnreadBadgeText()

        // Assert
        assertEquals("5", badge)
    }

    @Test
    fun `getUnreadBadgeText returns 99+ when count is 99 or more`() {
        // Arrange
        val conversation = createTestConversation(unreadCount = 150)

        // Act
        val badge = conversation.getUnreadBadgeText()

        // Assert
        assertEquals("99+", badge)
    }

    @Test
    fun `getUnreadBadgeText returns exactly 99 for 99 messages`() {
        // Arrange
        val conversation = createTestConversation(unreadCount = 99)

        // Act
        val badge = conversation.getUnreadBadgeText()

        // Assert
        assertEquals("99", badge)
    }

    @Test
    fun `getLastMessageTimeText returns Ahora for very recent messages`() {
        // Arrange
        val conversation = Conversation(
            friendId = "friend123",
            friendName = "John Doe",
            friendEmail = "john@example.com",
            friendProfileUrl = null,
            isOnline = true,
            lastSeen = null,
            lastMessageContent = "Hello",
            lastMessageTime = LocalDateTime.now(),
            lastMessageSenderId = "friend123",
            unreadCount = 0,
            isTyping = false
        )

        // Act
        val timeText = conversation.getLastMessageTimeText()

        // Assert
        assertEquals("Ahora", timeText)
    }
}
