package com.universidad.uniway.network.dto

import com.google.gson.annotations.SerializedName
import com.universidad.uniway.data.model.ChatMessage
import com.universidad.uniway.data.model.Conversation
import com.universidad.uniway.data.model.MessageStatus
import java.time.LocalDateTime

// ============================================================================
// REQUEST DTOs
// ============================================================================

data class SendMessageDto(
    @SerializedName("receiverId")
    val receiverId: String,

    @SerializedName("content")
    val content: String,

    @SerializedName("tempId")
    val tempId: String? = null
)

data class MarkAsReadDto(
    @SerializedName("conversationWithUserId")
    val friendId: String
)

// ============================================================================
// RESPONSE DTOs
// ============================================================================

data class ChatMessageResponseDto(
    @SerializedName("id")
    val id: String,

    @SerializedName("tempId")
    val tempId: String? = null,

    @SerializedName("senderId")
    val senderId: String,

    @SerializedName("senderName")
    val senderName: String? = null,

    @SerializedName("senderProfileUrl")
    val senderProfileUrl: String? = null,

    @SerializedName("receiverId")
    val receiverId: String,

    @SerializedName("receiverName")
    val receiverName: String? = null,

    @SerializedName("receiverProfileUrl")
    val receiverProfileUrl: String? = null,

    @SerializedName("content")
    val content: String,

    @SerializedName("sentAt")
    val sentAt: String?,

    @SerializedName("deliveredAt")
    val deliveredAt: String? = null,

    @SerializedName("readAt")
    val readAt: String? = null,

    @SerializedName("isRead")
    val isRead: Boolean = false
) {
    fun toModel(currentUserId: String): ChatMessage {
        val status = when {
            readAt != null || isRead -> MessageStatus.READ
            deliveredAt != null -> MessageStatus.DELIVERED
            else -> MessageStatus.SENT
        }

        return ChatMessage(
            id = id,
            senderId = senderId,
            senderName = senderName ?: "",
            senderProfileUrl = senderProfileUrl,
            receiverId = receiverId,
            receiverName = receiverName ?: "",
            receiverProfileUrl = receiverProfileUrl,
            content = content,
            sentAt = parseIsoLocalDateTime(sentAt) ?: LocalDateTime.now(),
            deliveredAt = parseIsoLocalDateTime(deliveredAt),
            readAt = parseIsoLocalDateTime(readAt),
            status = status,
            isSentByMe = senderId == currentUserId,
            tempId = tempId
        )
    }
}

/**
 * DTO de respuesta para una conversación alineado con ConversationDto del backend.
 */
data class ConversationResponseDto(
    @SerializedName("friendId")
    val friendId: String,

    @SerializedName("friendName")
    val friendName: String,

    @SerializedName("friendEmail")
    val friendEmail: String? = null,

    @SerializedName("friendProfileUrl")
    val friendProfileUrl: String? = null,

    @SerializedName("friendProgram")
    val friendProgram: String? = null,

    @SerializedName("isOnline")
    val isOnline: Boolean = false,

    @SerializedName("lastSeen")
    val lastSeen: String? = null,

    @SerializedName("lastMessage")
    val lastMessage: String? = null,

    @SerializedName("lastMessageTime")
    val lastMessageTime: String? = null,

    @SerializedName("lastMessageSenderId")
    val lastMessageSenderId: String? = null,

    @SerializedName("unreadCount")
    val unreadCount: Int = 0
) {
    fun toModel(): Conversation {
        return Conversation(
            friendId = friendId,
            friendName = friendName,
            friendEmail = friendEmail ?: "",
            friendProfileUrl = friendProfileUrl,
            isOnline = isOnline,
            lastSeen = parseIsoLocalDateTime(lastSeen),
            lastMessageContent = lastMessage ?: "",
            lastMessageTime = parseIsoLocalDateTime(lastMessageTime) ?: LocalDateTime.now(),
            lastMessageSenderId = lastMessageSenderId ?: friendId,
            unreadCount = unreadCount
        )
    }
}

data class ConversationListResponseDto(
    @SerializedName("conversations")
    val conversations: List<ConversationResponseDto> = emptyList(),

    @SerializedName(value = "totalCount", alternate = ["count"])
    val totalCount: Int = 0
)

data class MessageListResponseDto(
    @SerializedName("messages")
    val messages: List<ChatMessageResponseDto> = emptyList(),

    @SerializedName(value = "totalCount", alternate = ["totalMessages"])
    val totalCount: Int = 0,

    @SerializedName(value = "page", alternate = ["currentPage"])
    val page: Int = 0,

    @SerializedName("pageSize")
    val pageSize: Int = 50,

    @SerializedName("hasMore")
    val hasMore: Boolean = false
)

data class UnreadCountResponseDto(
    @SerializedName(value = "totalUnread", alternate = ["count"])
    val totalUnread: Int = 0,

    @SerializedName("conversationsWithUnread")
    val conversationsWithUnread: Int = 0
)
