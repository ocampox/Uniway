package com.universidad.uniway.network.dto

import com.google.gson.annotations.SerializedName
import com.universidad.uniway.data.model.Friend
import com.universidad.uniway.data.model.FriendRequest
import com.universidad.uniway.data.model.FriendRequestStatus
import com.universidad.uniway.data.model.FriendshipStatus
import java.time.LocalDateTime

internal fun parseIsoLocalDateTime(raw: String?): LocalDateTime? {
    if (raw.isNullOrBlank()) return null
    return runCatching {
        LocalDateTime.parse(raw.trim().removeSuffix("Z"))
    }.getOrNull()
}

// ============================================================================
// REQUEST DTOs
// ============================================================================

data class SendFriendRequestDto(
    @SerializedName("receiverId")
    val receiverId: String
)

data class RespondFriendRequestDto(
    @SerializedName("requestId")
    val requestId: String,

    @SerializedName("accept")
    val accept: Boolean
)

// ============================================================================
// RESPONSE DTOs
// ============================================================================

data class FriendRequestResponseDto(
    @SerializedName("id")
    val id: String,

    @SerializedName("senderId")
    val senderId: String,

    @SerializedName("senderName")
    val senderName: String,

    @SerializedName("senderEmail")
    val senderEmail: String,

    @SerializedName(value = "senderProfileImageUrl", alternate = ["senderProfileUrl"])
    val senderProfileImageUrl: String?,

    @SerializedName("senderProgram")
    val senderProgram: String?,

    @SerializedName("receiverId")
    val receiverId: String,

    @SerializedName("receiverName")
    val receiverName: String?,

    @SerializedName("receiverEmail")
    val receiverEmail: String?,

    @SerializedName(value = "receiverProfileImageUrl", alternate = ["receiverProfileUrl"])
    val receiverProfileImageUrl: String?,

    @SerializedName("receiverProgram")
    val receiverProgram: String?,

    @SerializedName("status")
    val status: String,

    @SerializedName("createdAt")
    val createdAt: String?,

    @SerializedName("updatedAt")
    val updatedAt: String?
) {
    fun toModel(): FriendRequest {
        return FriendRequest(
            id = id,
            senderId = senderId,
            senderName = senderName,
            senderEmail = senderEmail,
            senderProfileImageUrl = senderProfileImageUrl,
            senderProgram = senderProgram,
            receiverId = receiverId,
            receiverName = receiverName,
            receiverEmail = receiverEmail,
            receiverProfileImageUrl = receiverProfileImageUrl,
            receiverProgram = receiverProgram,
            status = when (status.uppercase()) {
                "ACCEPTED" -> FriendRequestStatus.ACCEPTED
                "REJECTED" -> FriendRequestStatus.REJECTED
                else -> FriendRequestStatus.PENDING
            },
            createdAt = parseIsoLocalDateTime(createdAt) ?: LocalDateTime.now(),
            updatedAt = parseIsoLocalDateTime(updatedAt)
        )
    }
}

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
    val friendsSince: String?,

    @SerializedName("isOnline")
    val isOnline: Boolean = false,

    @SerializedName("lastSeen")
    val lastSeen: String?,

    @SerializedName("unreadCount")
    val unreadCount: Int = 0
) {
    fun toModel(): Friend {
        return Friend(
            id = id,
            fullName = fullName,
            email = email,
            profileImageUrl = profileImageUrl,
            program = program,
            friendsSince = parseIsoLocalDateTime(friendsSince) ?: LocalDateTime.now(),
            isOnline = isOnline,
            lastSeen = parseIsoLocalDateTime(lastSeen),
            unreadCount = unreadCount
        )
    }
}

data class FriendshipStatusResponseDto(
    @SerializedName("userId")
    val userId: String?,

    @SerializedName("status")
    val status: String,

    @SerializedName("requestId")
    val requestId: String?
) {
    fun toStatus(): FriendshipStatus {
        return when (status.uppercase()) {
            "FRIEND", "FRIENDS" -> FriendshipStatus.FRIENDS
            "PENDING_SENT" -> FriendshipStatus.PENDING_SENT
            "PENDING_RECEIVED" -> FriendshipStatus.PENDING_RECEIVED
            "REJECTED" -> FriendshipStatus.REJECTED
            "NONE", "EXPIRED" -> FriendshipStatus.NONE
            else -> FriendshipStatus.ERROR
        }
    }
}

data class FriendRequestListResponseDto(
    @SerializedName("requests")
    val requests: List<FriendRequestResponseDto> = emptyList(),

    @SerializedName(value = "totalCount", alternate = ["count"])
    val totalCount: Int = 0
)

data class FriendListResponseDto(
    @SerializedName("friends")
    val friends: List<FriendResponseDto> = emptyList(),

    @SerializedName(value = "totalCount", alternate = ["count"])
    val totalCount: Int = 0
)
