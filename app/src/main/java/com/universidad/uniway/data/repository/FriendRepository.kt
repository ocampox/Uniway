package com.universidad.uniway.data.repository

import android.util.Log
import com.universidad.uniway.data.model.Friend
import com.universidad.uniway.data.model.FriendRequest
import com.universidad.uniway.data.model.FriendshipStatus
import com.universidad.uniway.network.ApiService
import com.universidad.uniway.network.dto.SendFriendRequestDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Response

/**
 * Repositorio para gestionar amigos y solicitudes de amistad.
 * Requirements: 1.1, 1.3, 2.3, 2.4, 3.1
 */
class FriendRepository(
    private val apiService: ApiService,
    private val token: String
) {
    companion object {
        private const val TAG = "FriendRepository"
    }
    
    // ========================================================================
    // SOLICITUDES DE AMISTAD
    // ========================================================================
    
    /**
     * Envía una solicitud de amistad a otro usuario.
     * Requirements: 1.1, 1.3
     */
    suspend fun sendFriendRequest(receiverId: String): Result<FriendRequest> {
        return withContext(Dispatchers.IO) {
            try {
                val request = SendFriendRequestDto(receiverId)
                val response = apiService.sendFriendRequest("Bearer $token", request)
                
                if (response.isSuccessful && response.body() != null) {
                    val friendRequest = response.body()!!.toModel()
                    Log.d(TAG, "Friend request sent successfully to user $receiverId")
                    Result.success(friendRequest)
                } else {
                    val error = "Error sending friend request: ${response.code()} - ${response.message()}"
                    Log.e(TAG, error)
                    Result.failure(Exception(error))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception sending friend request", e)
                Result.failure(e)
            }
        }
    }
    
    /**
     * Obtiene todas las solicitudes de amistad pendientes.
     * Requirements: 2.1, 2.2
     */
    suspend fun getFriendRequests(): Result<List<FriendRequest>> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getFriendRequests("Bearer $token")
                
                if (response.isSuccessful && response.body() != null) {
                    val requests = response.body()!!.requests.map { it.toModel() }
                    Log.d(TAG, "Retrieved ${requests.size} friend requests")
                    Result.success(requests)
                } else {
                    val error = "Error getting friend requests: ${response.code()}"
                    Log.e(TAG, error)
                    Result.failure(Exception(error))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception getting friend requests", e)
                Result.failure(e)
            }
        }
    }
    
    /**
     * Acepta una solicitud de amistad.
     * Requirements: 2.3
     */
    suspend fun acceptFriendRequest(requestId: String): Result<Friend> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.acceptFriendRequest("Bearer $token", requestId)
                
                if (response.isSuccessful && response.body() != null) {
                    val friend = response.body()!!.toModel()
                    Log.d(TAG, "Friend request $requestId accepted successfully")
                    Result.success(friend)
                } else {
                    val error = "Error accepting friend request: ${response.code()}"
                    Log.e(TAG, error)
                    Result.failure(Exception(error))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception accepting friend request", e)
                Result.failure(e)
            }
        }
    }
    
    /**
     * Rechaza una solicitud de amistad.
     * Requirements: 2.4
     */
    suspend fun rejectFriendRequest(requestId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.rejectFriendRequest("Bearer $token", requestId)
                
                if (response.isSuccessful) {
                    Log.d(TAG, "Friend request $requestId rejected successfully")
                    Result.success(Unit)
                } else {
                    val error = "Error rejecting friend request: ${response.code()}"
                    Log.e(TAG, error)
                    Result.failure(Exception(error))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception rejecting friend request", e)
                Result.failure(e)
            }
        }
    }
    
    // ========================================================================
    // AMIGOS
    // ========================================================================
    
    /**
     * Obtiene la lista de amigos del usuario actual.
     * Requirements: 3.1
     */
    suspend fun getFriends(): Result<List<Friend>> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getFriends("Bearer $token")
                
                if (response.isSuccessful && response.body() != null) {
                    val friends = response.body()!!.friends.map { it.toModel() }
                    Log.d(TAG, "Retrieved ${friends.size} friends")
                    Result.success(friends)
                } else {
                    val error = "Error getting friends: ${response.code()}"
                    Log.e(TAG, error)
                    Result.failure(Exception(error))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception getting friends", e)
                Result.failure(e)
            }
        }
    }
    
    /**
     * Elimina un amigo de la lista.
     * Requirements: 3.4
     */
    suspend fun removeFriend(friendId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.removeFriend("Bearer $token", friendId)
                
                if (response.isSuccessful) {
                    Log.d(TAG, "Friend $friendId removed successfully")
                    Result.success(Unit)
                } else {
                    val error = "Error removing friend: ${response.code()}"
                    Log.e(TAG, error)
                    Result.failure(Exception(error))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception removing friend", e)
                Result.failure(e)
            }
        }
    }
    
    /**
     * Obtiene el estado de amistad con un usuario específico.
     * Requirements: 1.4, 1.5
     */
    suspend fun getFriendshipStatus(userId: String): Result<FriendshipStatus> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getFriendshipStatus("Bearer $token", userId)
                
                if (response.isSuccessful && response.body() != null) {
                    val status = response.body()!!.toStatus()
                    Log.d(TAG, "Friendship status with $userId: $status")
                    Result.success(status)
                } else {
                    val error = "Error getting friendship status: ${response.code()}"
                    Log.e(TAG, error)
                    Result.failure(Exception(error))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception getting friendship status", e)
                Result.failure(e)
            }
        }
    }
}
