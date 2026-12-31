package com.universidad.uniway.data.local.dao

import androidx.room.*
import com.universidad.uniway.data.local.entity.ChatMessageEntity
import com.universidad.uniway.data.local.entity.ConversationEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO para operaciones de chat en la base de datos local.
 * Requirements: 10.6
 */
@Dao
interface ChatDao {
    
    // ========================================================================
    // MENSAJES - QUERIES
    // ========================================================================
    
    /**
     * Obtiene todos los mensajes de una conversación específica, ordenados por fecha.
     * @param userId1 ID del primer usuario (el actual o el amigo)
     * @param userId2 ID del segundo usuario (el amigo o el actual)
     * @return Flow de lista de mensajes
     */
    @Query("""
        SELECT * FROM chat_messages 
        WHERE ((sender_id = :userId1 AND receiver_id = :userId2) 
           OR (sender_id = :userId2 AND receiver_id = :userId1))
        AND is_deleted = 0
        ORDER BY sent_at ASC
    """)
    fun getConversationMessages(userId1: String, userId2: String): Flow<List<ChatMessageEntity>>
    
    /**
     * Obtiene los últimos N mensajes de una conversación (paginación).
     */
    @Query("""
        SELECT * FROM chat_messages 
        WHERE ((sender_id = :userId1 AND receiver_id = :userId2) 
           OR (sender_id = :userId2 AND receiver_id = :userId1))
        AND is_deleted = 0
        ORDER BY sent_at DESC
        LIMIT :limit OFFSET :offset
    """)
    suspend fun getConversationMessagesPaged(
        userId1: String,
        userId2: String,
        limit: Int,
        offset: Int
    ): List<ChatMessageEntity>
    
    /**
     * Obtiene un mensaje específico por ID.
     */
    @Query("SELECT * FROM chat_messages WHERE id = :messageId LIMIT 1")
    suspend fun getMessageById(messageId: String): ChatMessageEntity?
    
    /**
     * Obtiene mensajes por temp_id (para mensajes pendientes).
     */
    @Query("SELECT * FROM chat_messages WHERE temp_id = :tempId LIMIT 1")
    suspend fun getMessageByTempId(tempId: String): ChatMessageEntity?
    
    /**
     * Cuenta mensajes no leídos de un usuario específico.
     */
    @Query("""
        SELECT COUNT(*) FROM chat_messages 
        WHERE receiver_id = :userId 
        AND read_at IS NULL 
        AND is_deleted = 0
    """)
    suspend fun getUnreadCount(userId: String): Int
    
    /**
     * Cuenta mensajes no leídos de un amigo específico.
     */
    @Query("""
        SELECT COUNT(*) FROM chat_messages 
        WHERE receiver_id = :currentUserId 
        AND sender_id = :friendId
        AND read_at IS NULL 
        AND is_deleted = 0
    """)
    suspend fun getUnreadCountFrom(currentUserId: String, friendId: String): Int
    
    /**
     * Obtiene el último mensaje de una conversación.
     */
    @Query("""
        SELECT * FROM chat_messages 
        WHERE ((sender_id = :userId1 AND receiver_id = :userId2) 
           OR (sender_id = :userId2 AND receiver_id = :userId1))
        AND is_deleted = 0
        ORDER BY sent_at DESC
        LIMIT 1
    """)
    suspend fun getLastMessage(userId1: String, userId2: String): ChatMessageEntity?
    
    // ========================================================================
    // MENSAJES - INSERCIONES Y ACTUALIZACIONES
    // ========================================================================
    
    /**
     * Inserta un mensaje.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity)
    
    /**
     * Inserta múltiples mensajes.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<ChatMessageEntity>)
    
    /**
     * Actualiza un mensaje.
     */
    @Update
    suspend fun updateMessage(message: ChatMessageEntity)
    
    /**
     * Actualiza el estado de un mensaje.
     */
    @Query("UPDATE chat_messages SET status = :status WHERE id = :messageId")
    suspend fun updateMessageStatus(messageId: String, status: String)
    
    /**
     * Marca un mensaje como entregado.
     */
    @Query("""
        UPDATE chat_messages 
        SET delivered_at = :timestamp, status = 'DELIVERED' 
        WHERE id = :messageId
    """)
    suspend fun markAsDelivered(messageId: String, timestamp: Long)
    
    /**
     * Marca un mensaje como leído.
     */
    @Query("""
        UPDATE chat_messages 
        SET read_at = :timestamp, status = 'READ' 
        WHERE id = :messageId
    """)
    suspend fun markAsRead(messageId: String, timestamp: Long)
    
    /**
     * Marca todos los mensajes de un amigo como leídos.
     */
    @Query("""
        UPDATE chat_messages 
        SET read_at = :timestamp, status = 'READ' 
        WHERE receiver_id = :currentUserId 
        AND sender_id = :friendId
        AND read_at IS NULL
    """)
    suspend fun markAllMessagesFromAsRead(
        currentUserId: String,
        friendId: String,
        timestamp: Long
    )
    
    /**
     * Soft delete de un mensaje.
     */
    @Query("UPDATE chat_messages SET is_deleted = 1 WHERE id = :messageId")
    suspend fun softDeleteMessage(messageId: String)
    
    /**
     * Elimina físicamente un mensaje.
     */
    @Delete
    suspend fun deleteMessage(message: ChatMessageEntity)
    
    /**
     * Elimina todos los mensajes de una conversación (hard delete).
     */
    @Query("""
        DELETE FROM chat_messages 
        WHERE (sender_id = :userId1 AND receiver_id = :userId2) 
           OR (sender_id = :userId2 AND receiver_id = :userId1)
    """)
    suspend fun deleteConversationMessages(userId1: String, userId2: String)
    
    /**
     * Elimina mensajes antiguos (más de N días).
     */
    @Query("DELETE FROM chat_messages WHERE sent_at < :timestampMillis")
    suspend fun deleteOldMessages(timestampMillis: Long)
    
    @Query("DELETE FROM chat_messages WHERE id = :tempId OR temp_id = :tempId")
    suspend fun deleteByTempId(tempId: String)
    
    /**
     * Conserva únicamente los últimos :keepLimit mensajes por conversación (Req 10.6: 200 mensajes).
     */
    @Query("""
        DELETE FROM chat_messages 
        WHERE ((sender_id = :userId1 AND receiver_id = :userId2) 
           OR (sender_id = :userId2 AND receiver_id = :userId1))
        AND id NOT IN (
            SELECT id FROM chat_messages
            WHERE ((sender_id = :userId1 AND receiver_id = :userId2) 
               OR (sender_id = :userId2 AND receiver_id = :userId1))
            AND is_deleted = 0
            ORDER BY sent_at DESC
            LIMIT :keepLimit
        )
    """)
    suspend fun pruneConversationCache(userId1: String, userId2: String, keepLimit: Int = 200)
    
    // ========================================================================
    // CONVERSACIONES - QUERIES
    // ========================================================================
    
    /**
     * Obtiene todas las conversaciones ordenadas por último mensaje.
     * Nota: Usa friend_id como clave única. Si necesitas multi-usuario, 
     * agrega current_user_id a la tabla y filtra aquí.
     */
    @Query("SELECT * FROM conversations ORDER BY last_message_time DESC")
    fun getAllConversations(): Flow<List<ConversationEntity>>
    
    /**
     * Obtiene una conversación específica.
     */
    @Query("SELECT * FROM conversations WHERE friend_id = :friendId LIMIT 1")
    suspend fun getConversation(friendId: String): ConversationEntity?
    
    /**
     * Obtiene una conversación como Flow.
     */
    @Query("SELECT * FROM conversations WHERE friend_id = :friendId LIMIT 1")
    fun getConversationFlow(friendId: String): Flow<ConversationEntity?>
    
    /**
     * Cuenta conversaciones con mensajes no leídos.
     */
    @Query("SELECT COUNT(*) FROM conversations WHERE unread_count > 0")
    suspend fun getConversationsWithUnreadCount(): Int
    
    // ========================================================================
    // CONVERSACIONES - INSERCIONES Y ACTUALIZACIONES
    // ========================================================================
    
    /**
     * Inserta o actualiza una conversación.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: ConversationEntity)
    
    /**
     * Inserta o actualiza múltiples conversaciones.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversations(conversations: List<ConversationEntity>)
    
    /**
     * Actualiza una conversación.
     */
    @Update
    suspend fun updateConversation(conversation: ConversationEntity)
    
    /**
     * Actualiza el contador de no leídos de una conversación.
     */
    @Query("UPDATE conversations SET unread_count = :count WHERE friend_id = :friendId")
    suspend fun updateUnreadCount(friendId: String, count: Int)
    
    /**
     * Incrementa el contador de no leídos de una conversación.
     */
    @Query("UPDATE conversations SET unread_count = unread_count + 1 WHERE friend_id = :friendId")
    suspend fun incrementUnreadCount(friendId: String)
    
    /**
     * Resetea el contador de no leídos de una conversación.
     */
    @Query("UPDATE conversations SET unread_count = 0 WHERE friend_id = :friendId")
    suspend fun resetUnreadCount(friendId: String)
    
    /**
     * Actualiza el estado de escritura de una conversación.
     */
    @Query("UPDATE conversations SET is_typing = :isTyping WHERE friend_id = :friendId")
    suspend fun updateTypingStatus(friendId: String, isTyping: Boolean)
    
    /**
     * Actualiza el estado en línea de una conversación.
     */
    @Query("UPDATE conversations SET is_online = :isOnline, last_seen = :lastSeen WHERE friend_id = :friendId")
    suspend fun updateOnlineStatus(friendId: String, isOnline: Boolean, lastSeen: Long?)
    
    /**
     * Elimina una conversación.
     */
    @Delete
    suspend fun deleteConversation(conversation: ConversationEntity)
    
    /**
     * Elimina una conversación por ID del amigo.
     */
    @Query("DELETE FROM conversations WHERE friend_id = :friendId")
    suspend fun deleteConversationById(friendId: String)
    
    // ========================================================================
    // TRANSACCIONES
    // ========================================================================
    
    /**
     * Elimina una conversación completa (mensajes + metadata).
     */
    @Transaction
    suspend fun deleteConversationCompletely(currentUserId: String, friendId: String) {
        deleteConversationMessages(currentUserId, friendId)
        deleteConversationById(friendId)
    }
}
