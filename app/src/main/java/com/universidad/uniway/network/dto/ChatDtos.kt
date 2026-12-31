package com.universidad.uniway.network.dto

import com.google.gson.annotations.SerializedName
import com.universidad.uniway.data.model.ChatMessage
import com.universidad.uniway.data.model.Conversation
import com.universidad.uniway.data.model.MessageStatus
import java.time.LocalDateTime

// ============================================================================
// REQUEST DTOs
// ============================================================================

/**
 * DTO para enviar un mensaje de chat.
 * Requirements: 6.1
 */
data class SendMessageDto(
    @SerializedName("receiverId")
    val receiverId: String,
    
    @SerializedName("content")
    val content: String
)

/**
 * DTO para marcar mensajes como leídos.
 * Requirements: 10.2
 */
data class MarkAsReadDto(
    @SerializedName("friendId")
    val friendId: String
)

// ============================================================================
// RESPONSE DTOs
// ============================================================================

/**
 * DTO de respuesta para un mensaje de chat.
 * Requirements: 6.1, 6.5
 */
data class ChatMessageResponseDto(
    @SerializedName("id")
    val id: String,
    
    @SerializedName("senderId")
    val senderId: String,
    
    @SerializedName("senderName")
    val senderName: String,
    
    @SerializedName("senderProfileUrl")
    val senderProfileUrl: String?,
    
    @SerializedName("receiverId")
    val receiverId: String,
    
    @SerializedName("receiverName")
    val receiverName: String,
    
    @SerializedName("receiverProfileUrl")
    val receiverProfileUrl: String?,
    
    @SerializedName("content")
    val content: String,
    
    @SerializedName("sentAt")
    val sentAt: String,
    
    @SerializedName("deliveredAt")
    val deliveredAt: String?,
    
    @SerializedName("readAt")
    val readAt: String?,
    
    @SerializedName("isRead")
    val isRead: Boolean = false
) {
    /**
     * Convierte el DTO a modelo de dominio.
     */
    fun toModel(currentUserId: String): ChatMessage {
        val status = when {
            readAt != null -> MessageStatus.READ
            deliveredAt != null -> MessageStatus.DELIVERED
            else -> MessageStatus.SENT
        }
        
        return ChatMessage(
            id = id,
            senderId = senderId,
            senderName = senderName,
            senderProfileUrl = senderProfileUrl,
            receiverId = receiverId,
            receiverName = receiverName,
            receiverProfileUrl = receiverProfileUrl,
            content = content,
            sentAt = LocalDateTime.parse(sentAt),
            deliveredAt = deliveredAt?.let { LocalDateTime.parse(it) },
            readAt = readAt?.let { LocalDateTime.parse(it) },
            status = status,
            isSentByMe = senderId == currentUserId
        )
    }
}

/**
 * DTO de respuesta para una conversación.
 * Requirements: 7.1, 7.2
 */
data class ConversationResponseDto(
    @SerializedName("friendId")
    val friendId: String,
    
    @SerializedName("friendName")
    val friendName: String,
    
    @SerializedName("friendEmail")
    val friendEmail: String,
    
    @SerializedName("friendProfileUrl")
    val friendProfileUrl: String?,
    
    @SerializedName("isOnline")
    val isOnline: Boolean = false,
    
    @SerializedName("lastSeen")
    val lastSeen: String?,
    
    @SerializedName("lastMessage")
    val lastMessage: ChatMessageResponseDto,
    
    @SerializedName("unreadCount")
    val unreadCount: Int = 0
) {
    /**
     * Convierte el DTO a modelo de dominio.
     */
    fun toModel(): Conversation {
        return Conversation(
            friendId = friendId,
            friendName = friendName,
            friendEmail = friendEmail,
            friendProfileUrl = friendProfileUrl,
            isOnline = isOnline,
            lastSeen = lastSeen?.let { LocalDateTime.parse(it) },
            lastMessageContent = lastMessage.content,
            lastMessageTime = LocalDateTime.parse(lastMessage.sentAt),
            lastMessageSenderId = lastMessage.senderId,
            unreadCount = unreadCount
        )
    }
}

/**
 * DTO de respuesta para lista de conversaciones.
 */
data class ConversationListResponseDto(
    @SerializedName("conversations")
    val conversations: List<ConversationResponseDto>,
    
    @SerializedName("totalCount")
    val totalCount: Int
)

/**
 * DTO de respuesta para lista de mensajes.
 */
data class MessageListResponseDto(
    @SerializedName("messages")
    val messages: List<ChatMessageResponseDto>,
    
    @SerializedName("totalCount")
    val totalCount: Int,
    
    @SerializedName("page")
    val page: Int,
    
    @SerializedName("pageSize")
    val pageSize: Int,
    
    @SerializedName("hasMore")
    val hasMore: Boolean
)

/**
 * DTO de respuesta para contador de mensajes no leídos.
 */
data class UnreadCountResponseDto(
    @SerializedName("totalUnread")
    val totalUnread: Int,
    
    @SerializedName("conversationsWithUnread")
    val conversationsWithUnread: Int
)
