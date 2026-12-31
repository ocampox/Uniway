package com.universidad.uniway.network.dto

import com.google.gson.annotations.SerializedName
import com.universidad.uniway.data.model.Friend
import com.universidad.uniway.data.model.FriendRequest
import com.universidad.uniway.data.model.FriendRequestStatus
import com.universidad.uniway.data.model.FriendshipStatus
import java.time.LocalDateTime

// ============================================================================
// REQUEST DTOs
// ============================================================================

/**
 * DTO para enviar una solicitud de amistad.
 * Requirements: 1.3
 */
data class SendFriendRequestDto(
    @SerializedName("receiverId")
    val receiverId: String
)

/**
 * DTO para aceptar/rechazar una solicitud de amistad.
 * Requirements: 2.3, 2.4
 */
data class RespondFriendRequestDto(
    @SerializedName("requestId")
    val requestId: String,
    
    @SerializedName("accept")
    val accept: Boolean
)

// ============================================================================
// RESPONSE DTOs
// ============================================================================

/**
 * DTO de respuesta para una solicitud de amistad.
 * Requirements: 2.2
 */
data class FriendRequestResponseDto(
    @SerializedName("id")
    val id: String,
    
    @SerializedName("senderId")
    val senderId: String,
    
    @SerializedName("senderName")
    val senderName: String,
    
    @SerializedName("senderEmail")
    val senderEmail: String,
    
    @SerializedName("senderProfileImageUrl")
    val senderProfileImageUrl: String?,
    
    @SerializedName("senderProgram")
    val senderProgram: String?,
    
    @SerializedName("receiverId")
    val receiverId: String,
    
    @SerializedName("status")
    val status: String,
    
    @SerializedName("createdAt")
    val createdAt: String,
    
    @SerializedName("updatedAt")
    val updatedAt: String?
) {
    /**
     * Convierte el DTO a modelo de dominio.
     */
    fun toModel(): FriendRequest {
        return FriendRequest(
            id = id,
            senderId = senderId,
            senderName = senderName,
            senderEmail = senderEmail,
            senderProfileImageUrl = senderProfileImageUrl,
            senderProgram = senderProgram,
            receiverId = receiverId,
            status = when (status.uppercase()) {
                "ACCEPTED" -> FriendRequestStatus.ACCEPTED
                "REJECTED" -> FriendRequestStatus.REJECTED
                else -> FriendRequestStatus.PENDING
            },
            createdAt = LocalDateTime.parse(createdAt),
            updatedAt = updatedAt?.let { LocalDateTime.parse(it) }
        )
    }
}

/**
 * DTO de respuesta para un amigo.
 * Requirements: 3.1, 3.2
 */
data class FriendResponseDto(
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
    
    @SerializedName("friendsSince")
    val friendsSince: String,
    
    @SerializedName("isOnline")
    val isOnline: Boolean = false,
    
    @SerializedName("lastSeen")
    val lastSeen: String?,
    
    @SerializedName("unreadCount")
    val unreadCount: Int = 0
) {
    /**
     * Convierte el DTO a modelo de dominio.
     */
    fun toModel(): Friend {
        return Friend(
            id = id,
            fullName = fullName,
            email = email,
            profileImageUrl = profileImageUrl,
            program = program,
            friendsSince = LocalDateTime.parse(friendsSince),
            isOnline = isOnline,
            lastSeen = lastSeen?.let { LocalDateTime.parse(it) },
            unreadCount = unreadCount
        )
    }
}

/**
 * DTO de respuesta para el estado de amistad.
 * Requirements: 1.4, 1.5
 */
data class FriendshipStatusResponseDto(
    @SerializedName("userId")
    val userId: String,
    
    @SerializedName("status")
    val status: String,
    
    @SerializedName("requestId")
    val requestId: String?
) {
    /**
     * Convierte el DTO a enum de estado.
     */
    fun toStatus(): FriendshipStatus {
        return when (status.uppercase()) {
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
 * DTO de respuesta para lista de solicitudes.
 */
data class FriendRequestListResponseDto(
    @SerializedName("requests")
    val requests: List<FriendRequestResponseDto>,
    
    @SerializedName("totalCount")
    val totalCount: Int
)

/**
 * DTO de respuesta para lista de amigos.
 */
data class FriendListResponseDto(
    @SerializedName("friends")
    val friends: List<FriendResponseDto>,
    
    @SerializedName("totalCount")
    val totalCount: Int
)
