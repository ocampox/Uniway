package com.universidad.uniway.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.universidad.uniway.data.model.ChatMessage
import com.universidad.uniway.data.model.MessageStatus

/**
 * Entidad Room para mensajes de chat almacenados localmente.
 * Requirements: 10.6
 */
@Entity(
    tableName = "chat_messages",
    indices = [
        Index(value = ["sender_id", "receiver_id", "sent_at"]),
        Index(value = ["receiver_id", "read_at"]),
        Index(value = ["is_deleted"])
    ]
)
data class ChatMessageEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    
    @ColumnInfo(name = "sender_id")
    val senderId: String,
    
    @ColumnInfo(name = "sender_name")
    val senderName: String,
    
    @ColumnInfo(name = "sender_profile_url")
    val senderProfileUrl: String?,
    
    @ColumnInfo(name = "receiver_id")
    val receiverId: String,
    
    @ColumnInfo(name = "receiver_name")
    val receiverName: String,
    
    @ColumnInfo(name = "receiver_profile_url")
    val receiverProfileUrl: String?,
    
    @ColumnInfo(name = "content")
    val content: String,
    
    @ColumnInfo(name = "sent_at")
    val sentAt: Long, // Timestamp en milisegundos
    
    @ColumnInfo(name = "delivered_at")
    val deliveredAt: Long?, // Timestamp en milisegundos
    
    @ColumnInfo(name = "read_at")
    val readAt: Long?, // Timestamp en milisegundos
    
    @ColumnInfo(name = "status")
    val status: String, // SENT, DELIVERED, READ, ERROR, SENDING
    
    @ColumnInfo(name = "is_sent_by_me")
    val isSentByMe: Boolean,
    
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false,
    
    @ColumnInfo(name = "temp_id")
    val tempId: String? = null
) {
    companion object {
        /**
         * Convierte un ChatMessage a Entity para guardar en Room.
         */
        fun fromModel(message: ChatMessage): ChatMessageEntity {
            return ChatMessageEntity(
                id = message.id,
                senderId = message.senderId,
                senderName = message.senderName,
                senderProfileUrl = message.senderProfileUrl,
                receiverId = message.receiverId,
                receiverName = message.receiverName,
                receiverProfileUrl = message.receiverProfileUrl,
                content = message.content,
                sentAt = java.time.ZoneId.systemDefault().rules
                    .getOffset(java.time.Instant.now()).totalSeconds * 1000 + 
                    message.sentAt.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
                deliveredAt = message.deliveredAt?.atZone(java.time.ZoneId.systemDefault())
                    ?.toInstant()?.toEpochMilli(),
                readAt = message.readAt?.atZone(java.time.ZoneId.systemDefault())
                    ?.toInstant()?.toEpochMilli(),
                status = message.status.name,
                isSentByMe = message.isSentByMe,
                tempId = message.tempId
            )
        }
    }
    
    /**
     * Convierte la Entity a modelo de dominio ChatMessage.
     */
    fun toModel(): ChatMessage {
        return ChatMessage(
            id = id,
            senderId = senderId,
            senderName = senderName,
            senderProfileUrl = senderProfileUrl,
            receiverId = receiverId,
            receiverName = receiverName,
            receiverProfileUrl = receiverProfileUrl,
            content = content,
            sentAt = java.time.LocalDateTime.ofInstant(
                java.time.Instant.ofEpochMilli(sentAt),
                java.time.ZoneId.systemDefault()
            ),
            deliveredAt = deliveredAt?.let {
                java.time.LocalDateTime.ofInstant(
                    java.time.Instant.ofEpochMilli(it),
                    java.time.ZoneId.systemDefault()
                )
            },
            readAt = readAt?.let {
                java.time.LocalDateTime.ofInstant(
                    java.time.Instant.ofEpochMilli(it),
                    java.time.ZoneId.systemDefault()
                )
            },
            status = MessageStatus.valueOf(status),
            isSentByMe = isSentByMe,
            tempId = tempId
        )
    }
}
