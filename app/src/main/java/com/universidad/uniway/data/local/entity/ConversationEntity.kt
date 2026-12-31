package com.universidad.uniway.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.universidad.uniway.data.model.Conversation

/**
 * Entidad Room para conversaciones almacenadas localmente.
 * Requirements: 10.6
 */
@Entity(
    tableName = "conversations",
    indices = [
        Index(value = ["last_message_time"], orders = [Index.Order.DESC]),
        Index(value = ["unread_count"])
    ]
)
data class ConversationEntity(
    @PrimaryKey
    @ColumnInfo(name = "friend_id")
    val friendId: String,
    
    @ColumnInfo(name = "friend_name")
    val friendName: String,
    
    @ColumnInfo(name = "friend_email")
    val friendEmail: String,
    
    @ColumnInfo(name = "friend_profile_url")
    val friendProfileUrl: String?,
    
    @ColumnInfo(name = "is_online")
    val isOnline: Boolean = false,
    
    @ColumnInfo(name = "last_seen")
    val lastSeen: Long?, // Timestamp en milisegundos
    
    @ColumnInfo(name = "last_message_content")
    val lastMessageContent: String,
    
    @ColumnInfo(name = "last_message_time")
    val lastMessageTime: Long, // Timestamp en milisegundos
    
    @ColumnInfo(name = "last_message_sender_id")
    val lastMessageSenderId: String,
    
    @ColumnInfo(name = "unread_count")
    val unreadCount: Int = 0,
    
    @ColumnInfo(name = "is_typing")
    val isTyping: Boolean = false
) {
    companion object {
        /**
         * Convierte un Conversation a Entity para guardar en Room.
         */
        fun fromModel(conversation: Conversation): ConversationEntity {
            return ConversationEntity(
                friendId = conversation.friendId,
                friendName = conversation.friendName,
                friendEmail = conversation.friendEmail,
                friendProfileUrl = conversation.friendProfileUrl,
                isOnline = conversation.isOnline,
                lastSeen = conversation.lastSeen?.atZone(java.time.ZoneId.systemDefault())
                    ?.toInstant()?.toEpochMilli(),
                lastMessageContent = conversation.lastMessageContent,
                lastMessageTime = conversation.lastMessageTime
                    .atZone(java.time.ZoneId.systemDefault())
                    .toInstant().toEpochMilli(),
                lastMessageSenderId = conversation.lastMessageSenderId,
                unreadCount = conversation.unreadCount,
                isTyping = conversation.isTyping
            )
        }
    }
    
    /**
     * Convierte la Entity a modelo de dominio Conversation.
     */
    fun toModel(): Conversation {
        return Conversation(
            friendId = friendId,
            friendName = friendName,
            friendEmail = friendEmail,
            friendProfileUrl = friendProfileUrl,
            isOnline = isOnline,
            lastSeen = lastSeen?.let {
                java.time.LocalDateTime.ofInstant(
                    java.time.Instant.ofEpochMilli(it),
                    java.time.ZoneId.systemDefault()
                )
            },
            lastMessageContent = lastMessageContent,
            lastMessageTime = java.time.LocalDateTime.ofInstant(
                java.time.Instant.ofEpochMilli(lastMessageTime),
                java.time.ZoneId.systemDefault()
            ),
            lastMessageSenderId = lastMessageSenderId,
            unreadCount = unreadCount,
            isTyping = isTyping
        )
    }
}
