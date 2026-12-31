package com.universidad.uniway.data.repository

import android.util.Log
import com.universidad.uniway.data.model.FriendshipStatus
import com.universidad.uniway.network.ApiService
import com.universidad.uniway.network.dto.UserProfileResponseDto
import com.universidad.uniway.network.dto.UserSearchResponseDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Repositorio para búsqueda de usuarios y visualización de perfiles.
 * Requirements: 4.1, 4.2, 4.3, 4.4, 4.5
 */
class UserSearchRepository(
    private val apiService: ApiService,
    private val token: String,
    private val currentUserId: String? = null
) {
    companion object {
        private const val TAG = "UserSearchRepository"
        private const val MIN_QUERY_LENGTH = 3
    }
    
    /**
     * Busca usuarios por nombre o email con filtro opcional de programa académico.
     * Requirements: 4.1, 4.2, 4.5
     */
    suspend fun searchUsers(query: String, program: String? = null): Result<List<UserSearchResult>> {
        return withContext(Dispatchers.IO) {
            try {
                if (query.trim().length < MIN_QUERY_LENGTH) {
                    return@withContext Result.failure(
                        IllegalArgumentException(
                            "La búsqueda debe tener al menos $MIN_QUERY_LENGTH caracteres"
                        )
                    )
                }
                
                val response = apiService.searchUsers(
                    token = "Bearer $token",
                    query = query.trim(),
                    program = program?.takeIf { it.isNotBlank() },
                    currentUserId = currentUserId?.takeIf { it.isNotBlank() }
                )
                
                if (response.isSuccessful && response.body() != null) {
                    val results = response.body()!!.users.map { it.toSearchResult() }
                    Log.d(TAG, "Found ${results.size} users for query: $query")
                    Result.success(results)
                } else {
                    val error = "Error searching users: ${response.code()} - ${response.message()}"
                    Log.e(TAG, error)
                    Result.failure(Exception(error))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception searching users", e)
                Result.failure(e)
            }
        }
    }
    
    /**
     * Obtiene el perfil detallado de un usuario.
     * Requirements: 4.5
     * 
     * @param userId ID del usuario
     * @return Result con el perfil del usuario
     */
    suspend fun getUserProfile(userId: String): Result<UserProfile> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getUserProfileWithFriendshipStatus(
                    token = "Bearer $token",
                    userId = userId,
                    currentUserId = currentUserId?.takeIf { it.isNotBlank() }
                )
                
                if (response.isSuccessful && response.body() != null) {
                    val profile = response.body()!!.toProfile()
                    Log.d(TAG, "Retrieved profile for user: $userId")
                    Result.success(profile)
                } else {
                    val error = "Error getting user profile: ${response.code()} - ${response.message()}"
                    Log.e(TAG, error)
                    Result.failure(Exception(error))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception getting user profile", e)
                Result.failure(e)
            }
        }
    }
}

// ============================================================================
// MODELOS DE DATOS
// ============================================================================

/**
 * Resultado de búsqueda de usuario.
 * Requirements: 4.2, 4.4
 */
data class UserSearchResult(
    val id: String,
    val fullName: String,
    val email: String,
    val profileImageUrl: String?,
    val program: String?,
    val friendshipStatus: FriendshipStatus,
    val isOnline: Boolean
) {
    /**
     * Verifica si se puede enviar solicitud de amistad.
     */
    fun canSendFriendRequest(): Boolean {
        return friendshipStatus == FriendshipStatus.NONE
    }
    
    /**
     * Verifica si se puede aceptar solicitud de amistad.
     */
    fun canAcceptFriendRequest(): Boolean {
        return friendshipStatus == FriendshipStatus.PENDING_RECEIVED
    }
    
    /**
     * Verifica si ya son amigos.
     */
    fun areFriends(): Boolean {
        return friendshipStatus == FriendshipStatus.FRIENDS
    }
    
    /**
     * Obtiene el texto del botón de acción según el estado de amistad.
     */
    fun getActionButtonText(): String {
        return when (friendshipStatus) {
            FriendshipStatus.NONE -> "Agregar"
            FriendshipStatus.PENDING_SENT -> "Solicitud enviada"
            FriendshipStatus.PENDING_RECEIVED -> "Aceptar"
            FriendshipStatus.FRIENDS -> "Amigos"
            FriendshipStatus.REJECTED -> "No disponible"
            FriendshipStatus.ERROR -> "Error"
        }
    }
    
    /**
     * Verifica si el botón de acción debe estar habilitado.
     */
    fun isActionButtonEnabled(): Boolean {
        return friendshipStatus in listOf(
            FriendshipStatus.NONE,
            FriendshipStatus.PENDING_RECEIVED
        )
    }
}

/**
 * Perfil completo de usuario.
 * Requirements: 4.5
 */
data class UserProfile(
    val id: String,
    val fullName: String,
    val email: String,
    val profileImageUrl: String?,
    val program: String?,
    val studentId: String?,
    val phone: String?,
    val friendshipStatus: FriendshipStatus,
    val isOnline: Boolean,
    val lastSeen: java.time.LocalDateTime?,
    val mutualFriendsCount: Int
) {
    /**
     * Verifica si se puede enviar mensaje (deben ser amigos).
     */
    fun canSendMessage(): Boolean {
        return friendshipStatus == FriendshipStatus.FRIENDS
    }
    
    /**
     * Verifica si se puede enviar solicitud de amistad.
     */
    fun canSendFriendRequest(): Boolean {
        return friendshipStatus == FriendshipStatus.NONE
    }
    
    /**
     * Verifica si se puede aceptar solicitud de amistad.
     */
    fun canAcceptFriendRequest(): Boolean {
        return friendshipStatus == FriendshipStatus.PENDING_RECEIVED
    }
    
    /**
     * Obtiene el texto de estado en línea.
     */
    fun getOnlineStatusText(): String {
        return when {
            isOnline -> "En línea"
            lastSeen != null -> {
                val now = java.time.LocalDateTime.now()
                val minutes = java.time.Duration.between(lastSeen, now).toMinutes()
                when {
                    minutes < 1 -> "Visto hace un momento"
                    minutes < 60 -> "Visto hace ${minutes}m"
                    minutes < 1440 -> "Visto hace ${minutes / 60}h"
                    else -> "Visto hace ${minutes / 1440}d"
                }
            }
            else -> "Desconectado"
        }
    }
    
    /**
     * Obtiene el texto de amigos en común.
     */
    fun getMutualFriendsText(): String {
        return when (mutualFriendsCount) {
            0 -> "Sin amigos en común"
            1 -> "1 amigo en común"
            else -> "$mutualFriendsCount amigos en común"
        }
    }
}

// ============================================================================
// EXTENSIONES DE CONVERSION
// ============================================================================

/**
 * Convierte UserSearchResponseDto a UserSearchResult.
 */
private fun UserSearchResponseDto.toSearchResult(): UserSearchResult {
    return UserSearchResult(
        id = id,
        fullName = fullName,
        email = email,
        profileImageUrl = profileImageUrl,
        program = program,
        friendshipStatus = getFriendshipStatusEnum(),
        isOnline = isOnline
    )
}

/**
 * Convierte UserProfileResponseDto a UserProfile.
 */
private fun UserProfileResponseDto.toProfile(): UserProfile {
    return UserProfile(
        id = id,
        fullName = fullName,
        email = email,
        profileImageUrl = profileImageUrl,
        program = program,
        studentId = studentId,
        phone = phone,
        friendshipStatus = when (friendshipStatus.uppercase()) {
            "FRIEND", "FRIENDS" -> FriendshipStatus.FRIENDS
            "PENDING_SENT" -> FriendshipStatus.PENDING_SENT
            "PENDING_RECEIVED" -> FriendshipStatus.PENDING_RECEIVED
            "REJECTED" -> FriendshipStatus.REJECTED
            "NONE", "EXPIRED" -> FriendshipStatus.NONE
            else -> FriendshipStatus.ERROR
        },
        isOnline = isOnline,
        lastSeen = com.universidad.uniway.network.dto.parseIsoLocalDateTime(lastSeen),
        mutualFriendsCount = mutualFriendsCount
    )
}
