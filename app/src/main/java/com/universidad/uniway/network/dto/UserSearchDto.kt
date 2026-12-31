package com.universidad.uniway.network.dto

import com.google.gson.annotations.SerializedName
import com.universidad.uniway.data.model.FriendshipStatus

// ============================================================================
// RESPONSE DTOs
// ============================================================================

/**
 * DTO de respuesta para un usuario en búsqueda.
 * Requirements: 4.2, 4.4
 */
data class UserSearchResponseDto(
    @SerializedName("id")
    val id: String,
    
    @SerializedName("fullName")
    val fullName: String,
    
    @SerializedName("email")
    val email: String,
    
    @SerializedName("profileImageUrl")
    val profileImageUrl: String?,
    
    @SerializedName("program")
    val program: String?,
    
    @SerializedName("friendshipStatus")
    val friendshipStatus: String,
    
    @SerializedName("isOnline")
    val isOnline: Boolean = false
) {
    /**
     * Convierte el status string a enum.
     */
    fun getFriendshipStatusEnum(): FriendshipStatus {
        return when (friendshipStatus.uppercase()) {
            "FRIENDS" -> FriendshipStatus.FRIENDS
            "PENDING_SENT" -> FriendshipStatus.PENDING_SENT
            "PENDING_RECEIVED" -> FriendshipStatus.PENDING_RECEIVED
            "REJECTED" -> FriendshipStatus.REJECTED
            "NONE" -> FriendshipStatus.NONE
            else -> FriendshipStatus.ERROR
        }
    }
}

/**
 * DTO de respuesta para lista de usuarios encontrados.
 */
data class UserSearchListResponseDto(
    @SerializedName("users")
    val users: List<UserSearchResponseDto>,
    
    @SerializedName("totalCount")
    val totalCount: Int,
    
    @SerializedName("query")
    val query: String
)

/**
 * DTO de respuesta para perfil de usuario.
 * Requirements: 4.5
 */
data class UserProfileResponseDto(
    @SerializedName("id")
    val id: String,
    
    @SerializedName("fullName")
    val fullName: String,
    
    @SerializedName("email")
    val email: String,
    
    @SerializedName("profileImageUrl")
    val profileImageUrl: String?,
    
    @SerializedName("program")
    val program: String?,
    
    @SerializedName("studentId")
    val studentId: String?,
    
    @SerializedName("phone")
    val phone: String?,
    
    @SerializedName("friendshipStatus")
    val friendshipStatus: String,
    
    @SerializedName("isOnline")
    val isOnline: Boolean = false,
    
    @SerializedName("lastSeen")
    val lastSeen: String?,
    
    @SerializedName("mutualFriendsCount")
    val mutualFriendsCount: Int = 0
)
