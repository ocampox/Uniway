package com.universidad.uniway.data.repository

import android.util.Log
import com.universidad.uniway.data.model.Friend
import com.universidad.uniway.data.model.FriendRequest
import com.universidad.uniway.data.model.FriendshipStatus
import com.universidad.uniway.network.ApiService
import com.universidad.uniway.network.dto.SendFriendRequestDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Repositorio para gestionar amigos y solicitudes de amistad.
 * Requirements: 1.1, 1.3, 2.3, 2.4, 2.5, 3.1
 */
class FriendRepository(
    private val apiService: ApiService,
    private val token: String,
    private val currentUserId: String? = null
) {
    companion object {
        private const val TAG = "FriendRepository"
    }

    private val authHeader get() = "Bearer $token"
    private val userIdHeader get() = currentUserId?.takeIf { it.isNotBlank() }

    suspend fun sendFriendRequest(receiverId: String): Result<FriendRequest> {
        return withContext(Dispatchers.IO) {
            try {
                val request = SendFriendRequestDto(receiverId)
                val response = apiService.sendFriendRequest(authHeader, request, userIdHeader)

                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!.toModel())
                } else {
                    Result.failure(Exception("Error sending friend request: ${response.code()}"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception sending friend request", e)
                Result.failure(e)
            }
        }
    }

    suspend fun getFriendRequests(): Result<List<FriendRequest>> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getFriendRequests(authHeader, userIdHeader)

                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!.requests.map { it.toModel() })
                } else {
                    Result.failure(Exception("Error getting friend requests: ${response.code()}"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception getting friend requests", e)
                Result.failure(e)
            }
        }
    }

    suspend fun getSentFriendRequests(): Result<List<FriendRequest>> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getSentFriendRequests(authHeader, userIdHeader)

                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!.requests.map { it.toModel() })
                } else {
                    Result.failure(Exception("Error getting sent friend requests: ${response.code()}"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception getting sent friend requests", e)
                Result.failure(e)
            }
        }
    }

    suspend fun acceptFriendRequest(requestId: String): Result<Friend> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.acceptFriendRequest(authHeader, requestId, userIdHeader)

                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!.toModel())
                } else {
                    Result.failure(Exception("Error accepting friend request: ${response.code()}"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception accepting friend request", e)
                Result.failure(e)
            }
        }
    }

    suspend fun rejectFriendRequest(requestId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.rejectFriendRequest(authHeader, requestId, userIdHeader)
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(Exception("Error rejecting friend request: ${response.code()}"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception rejecting friend request", e)
                Result.failure(e)
            }
        }
    }

    suspend fun ignoreFriendRequest(requestId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.ignoreFriendRequest(authHeader, requestId, userIdHeader)
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(Exception("Error ignoring friend request: ${response.code()}"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception ignoring friend request", e)
                Result.failure(e)
            }
        }
    }

    suspend fun cancelFriendRequest(requestId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.cancelFriendRequest(authHeader, requestId, userIdHeader)
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(Exception("Error canceling friend request: ${response.code()}"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception canceling friend request", e)
                Result.failure(e)
            }
        }
    }

    suspend fun cancelFriendRequestByReceiverId(receiverId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                // Obtener el estado de amistad, que incluye el requestId si hay solicitud pendiente
                val statusResponse = apiService.getFriendshipStatus(authHeader, receiverId, userIdHeader)
                
                if (statusResponse.isSuccessful && statusResponse.body() != null) {
                    val status = statusResponse.body()!!
                    val requestId = status.requestId
                    
                    if (requestId != null) {
                        // Cancelar la solicitud usando el requestId
                        val cancelResponse = apiService.cancelFriendRequest(authHeader, requestId, userIdHeader)
                        if (cancelResponse.isSuccessful) {
                            Result.success(Unit)
                        } else {
                            Result.failure(Exception("Error canceling friend request: ${cancelResponse.code()}"))
                        }
                    } else {
                        Result.failure(Exception("No hay solicitud pendiente para cancelar"))
                    }
                } else {
                    Result.failure(Exception("Error getting friendship status: ${statusResponse.code()}"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception canceling friend request by receiver ID", e)
                Result.failure(e)
            }
        }
    }

    suspend fun getFriends(): Result<List<Friend>> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getFriends(
                    token = authHeader,
                    detailed = true,
                    currentUserId = userIdHeader
                )

                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!.friends.map { it.toModel() })
                } else {
                    Result.failure(Exception("Error getting friends: ${response.code()}"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception getting friends", e)
                Result.failure(e)
            }
        }
    }

    suspend fun removeFriend(friendId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.removeFriend(authHeader, friendId, userIdHeader)
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(Exception("Error removing friend: ${response.code()}"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception removing friend", e)
                Result.failure(e)
            }
        }
    }

    suspend fun getFriendshipStatus(userId: String): Result<FriendshipStatus> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getFriendshipStatus(authHeader, userId, userIdHeader)

                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!.toStatus())
                } else {
                    Result.failure(Exception("Error getting friendship status: ${response.code()}"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception getting friendship status", e)
                Result.failure(e)
            }
        }
    }
}
