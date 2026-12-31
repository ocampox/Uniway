package com.universidad.uniway.data.repository

import com.universidad.uniway.data.model.Friend
import com.universidad.uniway.data.model.FriendRequest
import com.universidad.uniway.data.model.FriendRequestStatus
import com.universidad.uniway.data.model.FriendshipStatus
import com.universidad.uniway.network.ApiService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.MockitoAnnotations
import retrofit2.Response
import java.time.LocalDateTime

/**
 * Unit tests for FriendRepository
 * Task 34.1: Testing friend management functionality
 * Requirements: 1.1-1.7, 2.1-2.7
 */
@ExperimentalCoroutinesApi
class FriendRepositoryTest {

    @Mock
    private lateinit var apiService: ApiService

    private lateinit var repository: FriendRepository
    private val testToken = "test_token"

    @Before
    fun setup() {
        MockitoAnnotations.openMocks(this)
        repository = FriendRepository(apiService, testToken)
    }

    /**
     * Test 1.1: Send friend request successfully
     */
    @Test
    fun `sendFriendRequest returns success when API call succeeds`() = runTest {
        // Arrange
        val receiverId = "user123"
        val requestBody = mapOf("receiverId" to receiverId)
        val expectedResponse = Response.success(mapOf("message" to "Friend request sent"))
        `when`(apiService.sendFriendRequest("Bearer $testToken", requestBody))
            .thenReturn(expectedResponse)

        // Act
        val result = repository.sendFriendRequest(receiverId)

        // Assert
        assertTrue(result.isSuccess)
        verify(apiService).sendFriendRequest(eq("Bearer $testToken"), eq(requestBody))
    }

    /**
     * Test 1.1: Send friend request fails with error
     */
    @Test
    fun `sendFriendRequest returns failure when API call fails`() = runTest {
        // Arrange
        val receiverId = "user123"
        val requestBody = mapOf("receiverId" to receiverId)
        val errorResponse = Response.error<Map<String, String>>(
            400,
            "Bad Request".toResponseBody()
        )
        `when`(apiService.sendFriendRequest("Bearer $testToken", requestBody))
            .thenReturn(errorResponse)

        // Act
        val result = repository.sendFriendRequest(receiverId)

        // Assert
        assertTrue(result.isFailure)
    }

    /**
     * Test 2.3: Accept friend request successfully
     */
    @Test
    fun `acceptFriendRequest returns success when API call succeeds`() = runTest {
        // Arrange
        val requestId = "req123"
        val expectedResponse = Response.success(mapOf("message" to "Friend request accepted"))
        `when`(apiService.acceptFriendRequest(anyString(), eq(requestId))).thenReturn(expectedResponse)

        // Act
        val result = repository.acceptFriendRequest(requestId)

        // Assert
        assertTrue(result.isSuccess)
        verify(apiService).acceptFriendRequest(eq("Bearer $testToken"), eq(requestId))
    }

    /**
     * Test 2.4: Reject friend request successfully
     */
    @Test
    fun `rejectFriendRequest returns success when API call succeeds`() = runTest {
        // Arrange
        val requestId = "req123"
        val expectedResponse = Response.success(mapOf("message" to "Friend request rejected"))
        `when`(apiService.rejectFriendRequest(anyString(), eq(requestId))).thenReturn(expectedResponse)

        // Act
        val result = repository.rejectFriendRequest(requestId)

        // Assert
        assertTrue(result.isSuccess)
        verify(apiService).rejectFriendRequest(eq("Bearer $testToken"), eq(requestId))
    }

    /**
     * Test 2.5: Ignore friend request successfully
     */
    @Test
    fun `ignoreFriendRequest returns success when API call succeeds`() = runTest {
        // Arrange
        val requestId = "req123"
        val expectedResponse = Response.success(mapOf("message" to "Friend request ignored"))
        `when`(apiService.ignoreFriendRequest(anyString(), eq(requestId))).thenReturn(expectedResponse)

        // Act
        val result = repository.ignoreFriendRequest(requestId)

        // Assert
        assertTrue(result.isSuccess)
        verify(apiService).ignoreFriendRequest(eq("Bearer $testToken"), eq(requestId))
    }

    /**
     * Test 2.2: Get friend requests returns list
     */
    @Test
    fun `getFriendRequests returns list of requests when API call succeeds`() = runTest {
        // Arrange
        val mockRequests = listOf(
            FriendRequest(
                id = "req1",
                senderId = "user1",
                senderName = "John Doe",
                senderEmail = "john@example.com",
                senderProfileImageUrl = null,
                senderProgram = "Ingeniería",
                receiverId = "currentUser",
                status = FriendRequestStatus.PENDING,
                createdAt = LocalDateTime.now(),
                respondedAt = null
            )
        )
        val expectedResponse = Response.success(mockRequests)
        `when`(apiService.getFriendRequests(anyString())).thenReturn(expectedResponse)

        // Act
        val result = repository.getFriendRequests()

        // Assert
        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrNull()?.size)
        assertEquals("John Doe", result.getOrNull()?.first()?.senderName)
    }

    /**
     * Test 3.1: Get friends list returns list
     */
    @Test
    fun `getFriends returns list of friends when API call succeeds`() = runTest {
        // Arrange
        val mockFriends = listOf(
            Friend(
                userId = "user1",
                fullName = "Jane Smith",
                email = "jane@example.com",
                profileImageUrl = null,
                program = "Medicina",
                isOnline = true,
                lastSeen = null,
                friendshipStatus = FriendshipStatus.FRIENDS,
                createdAt = LocalDateTime.now()
            )
        )
        val expectedResponse = Response.success(mockFriends)
        `when`(apiService.getFriends(anyString())).thenReturn(expectedResponse)

        // Act
        val result = repository.getFriends()

        // Assert
        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrNull()?.size)
        assertEquals("Jane Smith", result.getOrNull()?.first()?.fullName)
        assertTrue(result.getOrNull()?.first()?.isOnline == true)
    }

    /**
     * Test 3.4: Remove friend successfully
     */
    @Test
    fun `removeFriend returns success when API call succeeds`() = runTest {
        // Arrange
        val friendId = "user123"
        val expectedResponse = Response.success(mapOf("message" to "Friend removed"))
        `when`(apiService.removeFriend(anyString(), eq(friendId))).thenReturn(expectedResponse)

        // Act
        val result = repository.removeFriend(friendId)

        // Assert
        assertTrue(result.isSuccess)
        verify(apiService).removeFriend(eq("Bearer $testToken"), eq(friendId))
    }

    /**
     * Test 1.7: Check friendship status
     */
    @Test
    fun `checkFriendshipStatus returns correct status`() = runTest {
        // Arrange
        val userId = "user123"
        val expectedResponse = Response.success(mapOf("status" to "FRIENDS"))
        `when`(apiService.checkFriendshipStatus(anyString(), eq(userId))).thenReturn(expectedResponse)

        // Act
        val result = repository.checkFriendshipStatus(userId)

        // Assert
        assertTrue(result.isSuccess)
        assertEquals(FriendshipStatus.FRIENDS, result.getOrNull())
    }

    /**
     * Test: Handle empty friends list
     */
    @Test
    fun `getFriends returns empty list when no friends exist`() = runTest {
        // Arrange
        val expectedResponse = Response.success(emptyList<Friend>())
        `when`(apiService.getFriends(anyString())).thenReturn(expectedResponse)

        // Act
        val result = repository.getFriends()

        // Assert
        assertTrue(result.isSuccess)
        assertTrue(result.getOrNull()?.isEmpty() == true)
    }

    /**
     * Test: Handle null response body
     */
    @Test
    fun `repository handles null response body gracefully`() = runTest {
        // Arrange
        val expectedResponse = Response.success<List<Friend>>(null)
        `when`(apiService.getFriends(anyString())).thenReturn(expectedResponse)

        // Act
        val result = repository.getFriends()

        // Assert
        assertTrue(result.isSuccess)
        assertTrue(result.getOrNull()?.isEmpty() == true)
    }
}
