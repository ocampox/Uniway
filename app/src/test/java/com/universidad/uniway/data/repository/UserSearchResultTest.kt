package com.universidad.uniway.data.repository

import com.universidad.uniway.data.model.FriendshipStatus
import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests for UserSearchResult helper methods
 * Tests button text and enabled state based on friendship status
 */
class UserSearchResultTest {

    private fun createTestUser(
        friendshipStatus: FriendshipStatus = FriendshipStatus.NONE,
        isOnline: Boolean = false
    ): UserSearchResult {
        return UserSearchResult(
            userId = "user123",
            fullName = "John Doe",
            email = "john@example.com",
            profileImageUrl = null,
            program = "Ingeniería",
            isOnline = isOnline,
            friendshipStatus = friendshipStatus
        )
    }

    @Test
    fun `getActionButtonText returns Agregar Amigo when no friendship`() {
        // Arrange
        val user = createTestUser(friendshipStatus = FriendshipStatus.NONE)

        // Act
        val buttonText = user.getActionButtonText()

        // Assert
        assertEquals("Agregar Amigo", buttonText)
    }

    @Test
    fun `getActionButtonText returns Solicitud Enviada when pending sent`() {
        // Arrange
        val user = createTestUser(friendshipStatus = FriendshipStatus.PENDING_SENT)

        // Act
        val buttonText = user.getActionButtonText()

        // Assert
        assertEquals("Solicitud Enviada", buttonText)
    }

    @Test
    fun `getActionButtonText returns Aceptar Solicitud when pending received`() {
        // Arrange
        val user = createTestUser(friendshipStatus = FriendshipStatus.PENDING_RECEIVED)

        // Act
        val buttonText = user.getActionButtonText()

        // Assert
        assertEquals("Aceptar Solicitud", buttonText)
    }

    @Test
    fun `getActionButtonText returns Amigos when already friends`() {
        // Arrange
        val user = createTestUser(friendshipStatus = FriendshipStatus.FRIENDS)

        // Act
        val buttonText = user.getActionButtonText()

        // Assert
        assertEquals("Amigos", buttonText)
    }

    @Test
    fun `isActionButtonEnabled returns true when no friendship`() {
        // Arrange
        val user = createTestUser(friendshipStatus = FriendshipStatus.NONE)

        // Act
        val isEnabled = user.isActionButtonEnabled()

        // Assert
        assertTrue(isEnabled)
    }

    @Test
    fun `isActionButtonEnabled returns false when pending sent`() {
        // Arrange
        val user = createTestUser(friendshipStatus = FriendshipStatus.PENDING_SENT)

        // Act
        val isEnabled = user.isActionButtonEnabled()

        // Assert
        assertFalse(isEnabled)
    }

    @Test
    fun `isActionButtonEnabled returns true when pending received`() {
        // Arrange
        val user = createTestUser(friendshipStatus = FriendshipStatus.PENDING_RECEIVED)

        // Act
        val isEnabled = user.isActionButtonEnabled()

        // Assert
        assertTrue(isEnabled)
    }

    @Test
    fun `isActionButtonEnabled returns false when already friends`() {
        // Arrange
        val user = createTestUser(friendshipStatus = FriendshipStatus.FRIENDS)

        // Act
        val isEnabled = user.isActionButtonEnabled()

        // Assert
        assertFalse(isEnabled)
    }

    @Test
    fun `online status is reflected correctly`() {
        // Arrange
        val onlineUser = createTestUser(isOnline = true)
        val offlineUser = createTestUser(isOnline = false)

        // Assert
        assertTrue(onlineUser.isOnline)
        assertFalse(offlineUser.isOnline)
    }

    @Test
    fun `user has required fields`() {
        // Arrange
        val user = createTestUser()

        // Assert
        assertNotNull(user.userId)
        assertNotNull(user.fullName)
        assertNotNull(user.email)
        assertNotNull(user.friendshipStatus)
    }

    @Test
    fun `program can be null`() {
        // Arrange
        val user = UserSearchResult(
            userId = "user123",
            fullName = "John Doe",
            email = "john@example.com",
            profileImageUrl = null,
            program = null,
            isOnline = false,
            friendshipStatus = FriendshipStatus.NONE
        )

        // Assert
        assertNull(user.program)
    }

    @Test
    fun `profileImageUrl can be null`() {
        // Arrange
        val user = createTestUser()

        // Assert
        assertNull(user.profileImageUrl)
    }

    @Test
    fun `profileImageUrl can be set`() {
        // Arrange
        val imageUrl = "https://example.com/avatar.jpg"
        val user = UserSearchResult(
            userId = "user123",
            fullName = "John Doe",
            email = "john@example.com",
            profileImageUrl = imageUrl,
            program = "Ingeniería",
            isOnline = false,
            friendshipStatus = FriendshipStatus.NONE
        )

        // Assert
        assertEquals(imageUrl, user.profileImageUrl)
    }
}
