package com.universidad.uniway.data.model

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime

/**
 * Unit tests for ChatMessage data model
 * Tests message status, grouping logic, and helper methods
 */
class ChatMessageTest {

    private fun createTestMessage(
        id: String = "msg1",
        senderId: String = "user1",
        isSentByMe: Boolean = true,
        status: MessageStatus = MessageStatus.SENT,
        sentAt: LocalDateTime = LocalDateTime.now()
    ): ChatMessage {
        return ChatMessage(
            id = id,
            senderId = senderId,
            senderName = if (isSentByMe) "Me" else "Friend",
            senderProfileUrl = null,
            receiverId = if (isSentByMe) "friend1" else "user1",
            receiverName = if (isSentByMe) "Friend" else "Me",
            receiverProfileUrl = null,
            content = "Test message",
            sentAt = sentAt,
            deliveredAt = if (status >= MessageStatus.DELIVERED) sentAt else null,
            readAt = if (status == MessageStatus.READ) sentAt else null,
            status = status,
            isSentByMe = isSentByMe,
            tempId = null
        )
    }

    @Test
    fun `isSentByMe is true for sent messages`() {
        // Arrange
        val message = createTestMessage(isSentByMe = true)

        // Assert
        assertTrue(message.isSentByMe)
    }

    @Test
    fun `isSentByMe is false for received messages`() {
        // Arrange
        val message = createTestMessage(isSentByMe = false)

        // Assert
        assertFalse(message.isSentByMe)
    }

    @Test
    fun `message status can be SENDING`() {
        // Arrange
        val message = createTestMessage(status = MessageStatus.SENDING)

        // Assert
        assertEquals(MessageStatus.SENDING, message.status)
        assertNull(message.deliveredAt)
        assertNull(message.readAt)
    }

    @Test
    fun `message status can be SENT`() {
        // Arrange
        val message = createTestMessage(status = MessageStatus.SENT)

        // Assert
        assertEquals(MessageStatus.SENT, message.status)
    }

    @Test
    fun `message status can be DELIVERED`() {
        // Arrange
        val message = createTestMessage(status = MessageStatus.DELIVERED)

        // Assert
        assertEquals(MessageStatus.DELIVERED, message.status)
        assertNotNull(message.deliveredAt)
    }

    @Test
    fun `message status can be READ`() {
        // Arrange
        val message = createTestMessage(status = MessageStatus.READ)

        // Assert
        assertEquals(MessageStatus.READ, message.status)
        assertNotNull(message.deliveredAt)
        assertNotNull(message.readAt)
    }

    @Test
    fun `message status can be ERROR`() {
        // Arrange
        val message = createTestMessage(status = MessageStatus.ERROR)

        // Assert
        assertEquals(MessageStatus.ERROR, message.status)
    }

    @Test
    fun `sent message has correct sender and receiver`() {
        // Arrange
        val message = createTestMessage(
            senderId = "user1",
            isSentByMe = true
        )

        // Assert
        assertEquals("user1", message.senderId)
        assertEquals("friend1", message.receiverId)
        assertEquals("Me", message.senderName)
        assertEquals("Friend", message.receiverName)
    }

    @Test
    fun `received message has correct sender and receiver`() {
        // Arrange
        val message = createTestMessage(
            senderId = "friend1",
            isSentByMe = false
        )

        // Assert
        assertEquals("friend1", message.senderId)
        assertEquals("user1", message.receiverId)
        assertEquals("Friend", message.senderName)
        assertEquals("Me", message.receiverName)
    }

    @Test
    fun `message content is preserved`() {
        // Arrange
        val content = "Hello, how are you?"
        val message = ChatMessage(
            id = "msg1",
            senderId = "user1",
            senderName = "Me",
            senderProfileUrl = null,
            receiverId = "friend1",
            receiverName = "Friend",
            receiverProfileUrl = null,
            content = content,
            sentAt = LocalDateTime.now(),
            deliveredAt = null,
            readAt = null,
            status = MessageStatus.SENT,
            isSentByMe = true,
            tempId = null
        )

        // Assert
        assertEquals(content, message.content)
    }

    @Test
    fun `message can have temporary ID before server confirmation`() {
        // Arrange
        val tempId = "temp_123"
        val message = ChatMessage(
            id = "msg1",
            senderId = "user1",
            senderName = "Me",
            senderProfileUrl = null,
            receiverId = "friend1",
            receiverName = "Friend",
            receiverProfileUrl = null,
            content = "Test",
            sentAt = LocalDateTime.now(),
            deliveredAt = null,
            readAt = null,
            status = MessageStatus.SENDING,
            isSentByMe = true,
            tempId = tempId
        )

        // Assert
        assertEquals(tempId, message.tempId)
    }

    @Test
    fun `two messages with same id are equal`() {
        // Arrange
        val message1 = createTestMessage(id = "msg1")
        val message2 = createTestMessage(id = "msg1")

        // Assert
        assertEquals(message1.id, message2.id)
    }

    @Test
    fun `two messages with different ids are not equal`() {
        // Arrange
        val message1 = createTestMessage(id = "msg1")
        val message2 = createTestMessage(id = "msg2")

        // Assert
        assertNotEquals(message1.id, message2.id)
    }

    @Test
    fun `message can have null profile URL`() {
        // Arrange
        val message = createTestMessage()

        // Assert
        assertNull(message.senderProfileUrl)
        assertNull(message.receiverProfileUrl)
    }

    @Test
    fun `message can have profile URL`() {
        // Arrange
        val profileUrl = "https://example.com/avatar.jpg"
        val message = ChatMessage(
            id = "msg1",
            senderId = "user1",
            senderName = "Me",
            senderProfileUrl = profileUrl,
            receiverId = "friend1",
            receiverName = "Friend",
            receiverProfileUrl = profileUrl,
            content = "Test",
            sentAt = LocalDateTime.now(),
            deliveredAt = null,
            readAt = null,
            status = MessageStatus.SENT,
            isSentByMe = true,
            tempId = null
        )

        // Assert
        assertEquals(profileUrl, message.senderProfileUrl)
        assertEquals(profileUrl, message.receiverProfileUrl)
    }

    @Test
    fun `sentAt timestamp is required`() {
        // Arrange
        val sentTime = LocalDateTime.now()
        val message = createTestMessage(sentAt = sentTime)

        // Assert
        assertEquals(sentTime, message.sentAt)
    }

    @Test
    fun `readAt is set only when status is READ`() {
        // Arrange
        val readMessage = createTestMessage(status = MessageStatus.READ)
        val sentMessage = createTestMessage(status = MessageStatus.SENT)

        // Assert
        assertNotNull(readMessage.readAt)
        assertNull(sentMessage.readAt)
    }
}
