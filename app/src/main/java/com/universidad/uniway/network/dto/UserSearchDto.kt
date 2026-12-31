package com.universidad.uniway.network.dto

import com.google.gson.annotations.SerializedName
import com.universidad.uniway.data.model.FriendshipStatus

data class UserSearchResponseDto(
    @SerializedName(value = "id", alternate = ["userId"])
    val id: String,

    @SerializedName(value = "fullName", alternate = ["username"])
    val fullName: String,

    @SerializedName("email")
    val email: String,

    @SerializedName(value = "profileImageUrl", alternate = ["profileUrl"])
    val profileImageUrl: String?,

    @SerializedName("program")
    val program: String?,

    @SerializedName("friendshipStatus")
    val friendshipStatus: String,

    @SerializedName("isOnline")
    val isOnline: Boolean = false
) {
    fun getFriendshipStatusEnum(): FriendshipStatus {
        return when (friendshipStatus.uppercase()) {
            "FRIEND", "FRIENDS" -> FriendshipStatus.FRIENDS
            "PENDING_SENT" -> FriendshipStatus.PENDING_SENT
            "PENDING_RECEIVED" -> FriendshipStatus.PENDING_RECEIVED
            "REJECTED" -> FriendshipStatus.REJECTED
            "NONE", "EXPIRED" -> FriendshipStatus.NONE
            else -> FriendshipStatus.ERROR
        }
    }
}

data class UserSearchListResponseDto(
    @SerializedName("users")
    val users: List<UserSearchResponseDto> = emptyList(),

    @SerializedName(value = "totalCount", alternate = ["count"])
    val totalCount: Int = 0,

    @SerializedName("query")
    val query: String? = null
)

data class UserProfileResponseDto(
    @SerializedName(value = "id", alternate = ["userId"])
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
