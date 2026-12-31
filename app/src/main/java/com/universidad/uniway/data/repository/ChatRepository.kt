package com.universidad.uniway.data.repository

import android.util.Log
import com.universidad.uniway.data.local.dao.ChatDao
import com.universidad.uniway.data.local.entity.ChatMessageEntity
import com.universidad.uniway.data.local.entity.ConversationEntity
import com.universidad.uniway.data.model.ChatMessage
import com.universidad.uniway.data.model.Conversation
import com.universidad.uniway.data.model.MessageStatus
import com.universidad.uniway.data.model.TypingEvent
import com.universidad.uniway.network.ApiService
import com.universidad.uniway.network.dto.SendMessageDto
import com.universidad.uniway.network.websocket.ConnectionListener
import com.universidad.uniway.network.websocket.MessageListener
import com.universidad.uniway.network.websocket.OnlineStatusListener
import com.universidad.uniway.network.websocket.TypingListener
import com.universidad.uniway.network.websocket.WebSocketManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

/**
 * Repositorio para gestionar mensajes de chat y conversaciones.
 * Integra API REST, WebSocket en tiempo real y caché local Room sin bucles de emisión.
 * Implementado como Singleton para evitar múltiples instancias.
 */
class ChatRepository internal constructor(
    private val apiService: ApiService,
    private val chatDao: ChatDao,
    private val webSocketManager: WebSocketManager,
    private val token: String,
    private val currentUserId: String
) {
    companion object {
        private const val TAG = "ChatRepository"
        private val DEFAULT_PAGE_SIZE = com.universidad.uniway.config.AppConfig.Chat.DEFAULT_PAGE_SIZE
        private val MAX_CACHED_MESSAGES_PER_CONVERSATION = com.universidad.uniway.config.AppConfig.Cache.MAX_CACHED_MESSAGES_PER_CONVERSATION
        private val CACHE_EXPIRY_DAYS = com.universidad.uniway.config.AppConfig.Cache.CACHE_EXPIRY_DAYS
        
        @Volatile
        private var INSTANCE: ChatRepository? = null
        
        fun getInstance(
            apiService: ApiService,
            chatDao: ChatDao,
            webSocketManager: WebSocketManager,
            token: String,
            currentUserId: String
        ): ChatRepository {
            val existing = INSTANCE
            if (existing != null && existing.currentUserId == currentUserId && existing.token == token) {
                return existing
            }
            return synchronized(this) {
                val current = INSTANCE
                if (current != null && current.currentUserId == currentUserId && current.token == token) {
                    current
                } else {
                    current?.cleanup()
                    ChatRepository(
                        apiService,
                        chatDao,
                        webSocketManager,
                        token,
                        currentUserId
                    ).also { INSTANCE = it }
                }
            }
        }
        
        fun clearInstance() {
            synchronized(this) {
                INSTANCE?.cleanup()
                INSTANCE = null
            }
        }
    }

    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val authHeader get() = "Bearer $token"
    private val userIdHeader get() = currentUserId.takeIf { it.isNotBlank() }

    private val messageListener = object : MessageListener {
        override fun onMessageReceived(message: ChatMessage) {
            handleIncomingMessage(message)
        }
    }

    private val typingListener = object : TypingListener {
        override fun onTypingEvent(event: TypingEvent) {
            handleTypingEvent(event)
        }
    }

    private val onlineStatusListener = object : OnlineStatusListener {
        override fun onOnlineStatusChanged(userId: String, isOnline: Boolean, lastSeen: LocalDateTime?) {
            repositoryScope.launch {
                try {
                    val lastSeenMillis = lastSeen?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
                    chatDao.updateOnlineStatus(userId, isOnline, lastSeenMillis)
                } catch (e: Exception) {
                    Log.e(TAG, "Error updating online status in Room", e)
                }
            }
        }
    }

    private val connectionListener = object : ConnectionListener {
        override fun onConnected() {
            // Sincronizar conversaciones perdidas tras reconexión (Requirement 11.4)
            repositoryScope.launch {
                refreshConversations()
            }
        }

        override fun onDisconnected() {}
        override fun onError(error: Throwable) {}
    }

    init {
        webSocketManager.addMessageListener(messageListener)
        webSocketManager.addTypingListener(typingListener)
        webSocketManager.addOnlineStatusListener(onlineStatusListener)
        webSocketManager.addConnectionListener(connectionListener)
    }

    // ========================================================================
    // CONVERSACIONES
    // ========================================================================

    /**
     * Observa las conversaciones desde Room y dispara una única sincronización inicial
     * con el servidor (sin re-disparar HTTP en cada emisión de Room).
     */
    fun getConversations(): Flow<Result<List<Conversation>>> = flow {
        val initialCache = runCatching {
            chatDao.getAllConversations().first().map { it.toModel() }
        }.getOrDefault(emptyList())

        if (initialCache.isNotEmpty()) {
            emit(Result.success(initialCache))
        }

        val syncResult = refreshConversations()
        if (syncResult.isFailure && initialCache.isEmpty()) {
            emit(Result.failure(syncResult.exceptionOrNull() ?: Exception("Error al sincronizar conversaciones")))
        }

        emitAll(
            chatDao.getAllConversations().map { entities ->
                Result.success(entities.map { it.toModel() })
            }
        )
    }.flowOn(Dispatchers.IO)

    suspend fun refreshConversations(): Result<List<Conversation>> {
        return withContext(Dispatchers.IO) {
            try {
                if (currentUserId.isBlank() && token.isBlank()) {
                    return@withContext Result.success(emptyList())
                }
                val response = apiService.getConversations(authHeader, userIdHeader)
                if (response.isSuccessful && response.body() != null) {
                    val serverConversations = response.body()!!.conversations.map { it.toModel() }
                    val entities = serverConversations.map { ConversationEntity.fromModel(it) }
                    chatDao.insertConversations(entities)
                    Result.success(serverConversations)
                } else {
                    Result.failure(Exception("Error al obtener conversaciones (${response.code()})"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error syncing conversations", e)
                Result.failure(e)
            }
        }
    }

    fun getConversation(friendId: String): Flow<Conversation?> {
        return chatDao.getConversationFlow(friendId)
            .map { it?.toModel() }
            .flowOn(Dispatchers.IO)
    }

    suspend fun getUnreadConversationsCount(): Result<Int> {
        return withContext(Dispatchers.IO) {
            try {
                Result.success(chatDao.getConversationsWithUnreadCount())
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    // ========================================================================
    // MENSAJES - LECTURA
    // ========================================================================

    fun getMessages(friendId: String): Flow<Result<List<ChatMessage>>> = flow {
        val initialCache = runCatching {
            chatDao.getConversationMessages(currentUserId, friendId).first().map { it.toModel() }
        }.getOrDefault(emptyList())

        if (initialCache.isNotEmpty()) {
            emit(Result.success(initialCache))
        }

        val syncResult = syncLatestMessages(friendId)
        if (syncResult.isFailure && initialCache.isEmpty()) {
            emit(Result.failure(syncResult.exceptionOrNull() ?: Exception("Error al sincronizar mensajes")))
        }

        emitAll(
            chatDao.getConversationMessages(currentUserId, friendId).map { entities ->
                Result.success(entities.map { it.toModel() })
            }
        )
    }.flowOn(Dispatchers.IO)

    suspend fun syncLatestMessages(friendId: String): Result<List<ChatMessage>> {
        return withContext(Dispatchers.IO) {
            try {
                if (currentUserId.isBlank() && token.isBlank()) {
                    return@withContext Result.success(emptyList())
                }
                val response = apiService.getChatMessages(
                    token = authHeader,
                    friendId = friendId,
                    page = 0,
                    size = DEFAULT_PAGE_SIZE,
                    currentUserId = userIdHeader
                )
                if (response.isSuccessful && response.body() != null) {
                    val serverMessages = response.body()!!.messages.map { it.toModel(currentUserId) }
                    chatDao.insertMessages(serverMessages.map { ChatMessageEntity.fromModel(it) })
                    chatDao.pruneConversationCache(currentUserId, friendId, MAX_CACHED_MESSAGES_PER_CONVERSATION)
                    Result.success(serverMessages)
                } else {
                    Result.failure(Exception("Error al cargar mensajes (${response.code()})"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error syncing messages", e)
                Result.failure(e)
            }
        }
    }

    suspend fun loadMoreMessages(
        friendId: String,
        page: Int,
        pageSize: Int = DEFAULT_PAGE_SIZE
    ): Result<List<ChatMessage>> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getChatMessages(
                    token = authHeader,
                    friendId = friendId,
                    page = page,
                    size = pageSize,
                    currentUserId = userIdHeader
                )
                if (response.isSuccessful && response.body() != null) {
                    val messages = response.body()!!.messages.map { it.toModel(currentUserId) }
                    chatDao.insertMessages(messages.map { ChatMessageEntity.fromModel(it) })
                    Result.success(messages)
                } else {
                    Result.failure(Exception("Error loading messages: ${response.code()}"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception loading messages", e)
                Result.failure(e)
            }
        }
    }

    suspend fun getUnreadCount(friendId: String): Result<Int> {
        return withContext(Dispatchers.IO) {
            try {
                Result.success(chatDao.getUnreadCountFrom(currentUserId, friendId))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    // ========================================================================
    // MENSAJES - ENVÍO
    // ========================================================================

    suspend fun sendMessage(
        friendId: String,
        content: String,
        existingTempId: String? = null
    ): Result<ChatMessage> {
        return withContext(Dispatchers.IO) {
            val trimmed = content.trim()
            if (trimmed.isEmpty() || trimmed.length > 1000) {
                return@withContext Result.failure(
                    IllegalArgumentException("Contenido de mensaje inválido")
                )
            }

            val tempId = existingTempId ?: UUID.randomUUID().toString()
            val tempMessage = ChatMessage(
                id = tempId,
                senderId = currentUserId,
                senderName = "",
                receiverId = friendId,
                receiverName = "",
                content = trimmed,
                sentAt = LocalDateTime.now(),
                status = MessageStatus.SENDING,
                isSentByMe = true,
                tempId = tempId
            )

            try {
                chatDao.insertMessage(ChatMessageEntity.fromModel(tempMessage))

                // 1. Intentar envío en tiempo real vía WebSocket
                val sentViaWs = webSocketManager.sendMessage(friendId, trimmed, tempId)
                if (sentViaWs) {
                    updateConversationAfterMessage(friendId, tempMessage)
                    return@withContext Result.success(tempMessage)
                }

                // 2. Fallback vía REST si el WebSocket está reconectando
                val restResponse = apiService.sendChatMessage(
                    token = authHeader,
                    message = SendMessageDto(friendId, trimmed, tempId),
                    currentUserId = userIdHeader
                )
                if (restResponse.isSuccessful && restResponse.body() != null) {
                    val confirmed = restResponse.body()!!.toModel(currentUserId)
                    if (confirmed.id != tempId) {
                        chatDao.deleteByTempId(tempId)
                    }
                    chatDao.insertMessage(ChatMessageEntity.fromModel(confirmed))
                    updateConversationAfterMessage(friendId, confirmed)
                    return@withContext Result.success(confirmed)
                }

                val errorMessage = tempMessage.copy(status = MessageStatus.ERROR)
                chatDao.insertMessage(ChatMessageEntity.fromModel(errorMessage))
                Result.failure(Exception("No se pudo enviar el mensaje (${restResponse.code()})"))
            } catch (e: Exception) {
                Log.e(TAG, "Exception sending message", e)
                val errorMessage = tempMessage.copy(status = MessageStatus.ERROR)
                runCatching { chatDao.insertMessage(ChatMessageEntity.fromModel(errorMessage)) }
                Result.failure(e)
            }
        }
    }

    suspend fun retryMessage(messageId: String): Result<ChatMessage> {
        return withContext(Dispatchers.IO) {
            val entity = chatDao.getMessageById(messageId)
                ?: return@withContext Result.failure(Exception("Mensaje no encontrado"))
            val message = entity.toModel()
            if (message.status != MessageStatus.ERROR) {
                return@withContext Result.failure(Exception("Solo se pueden reenviar mensajes fallidos"))
            }
            sendMessage(message.receiverId, message.content, existingTempId = message.id)
        }
    }

    // ========================================================================
    // MENSAJES - ESTADO Y EVENTOS ENTRANTES
    // ========================================================================

    suspend fun markAsRead(friendId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            val timestamp = System.currentTimeMillis()
            runCatching {
                chatDao.markAllMessagesFromAsRead(currentUserId, friendId, timestamp)
                chatDao.resetUnreadCount(friendId)
            }
            try {
                apiService.markMessagesAsRead(authHeader, friendId, userIdHeader)
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(TAG, "Exception notifying server markAsRead", e)
                Result.success(Unit)
            }
        }
    }

    fun sendTypingIndicator(friendId: String, isTyping: Boolean) {
        webSocketManager.sendTypingEvent(friendId, isTyping)
    }

    private fun handleTypingEvent(event: TypingEvent) {
        repositoryScope.launch {
            try {
                chatDao.updateTypingStatus(event.userId, event.isTyping)
            } catch (e: Exception) {
                Log.e(TAG, "Error updating typing status", e)
            }
        }
    }

    private fun handleIncomingMessage(message: ChatMessage) {
        repositoryScope.launch {
            try {
                // Reconciliar mensaje optimista para evitar duplicados en Room
                val tempId = message.tempId
                if (!tempId.isNullOrBlank() && tempId != message.id) {
                    chatDao.deleteByTempId(tempId)
                }

                chatDao.insertMessage(ChatMessageEntity.fromModel(message))

                val partnerId = if (message.senderId == currentUserId) {
                    message.receiverId
                } else {
                    message.senderId
                }
                val partnerName = if (message.senderId == currentUserId) {
                    message.receiverName
                } else {
                    message.senderName
                }
                val partnerProfileUrl = if (message.senderId == currentUserId) {
                    message.receiverProfileUrl
                } else {
                    message.senderProfileUrl
                }

                updateConversationAfterMessage(
                    friendId = partnerId,
                    message = message,
                    fallbackName = partnerName,
                    fallbackProfileUrl = partnerProfileUrl
                )

                // Solo incrementar no leídos cuando el mensaje proviene del otro usuario
                if (message.senderId != currentUserId) {
                    chatDao.incrementUnreadCount(partnerId)
                }

                chatDao.pruneConversationCache(
                    currentUserId,
                    partnerId,
                    MAX_CACHED_MESSAGES_PER_CONVERSATION
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error handling incoming message", e)
            }
        }
    }

    private suspend fun updateConversationAfterMessage(
        friendId: String,
        message: ChatMessage,
        fallbackName: String = "",
        fallbackProfileUrl: String? = null
    ) {
        try {
            val messageEpochMillis = message.sentAt
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            val existing = chatDao.getConversation(friendId)

            if (existing != null) {
                chatDao.updateConversation(
                    existing.copy(
                        lastMessageContent = message.content,
                        lastMessageTime = messageEpochMillis,
                        lastMessageSenderId = message.senderId
                    )
                )
            } else {
                chatDao.insertConversation(
                    ConversationEntity(
                        friendId = friendId,
                        friendName = fallbackName.ifBlank { friendId },
                        friendEmail = "",
                        friendProfileUrl = fallbackProfileUrl,
                        isOnline = false,
                        lastSeen = null,
                        lastMessageContent = message.content,
                        lastMessageTime = messageEpochMillis,
                        lastMessageSenderId = message.senderId,
                        unreadCount = 0
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error updating conversation metadata", e)
        }
    }

    // ========================================================================
    // ELIMINACIÓN Y LIMPIEZA
    // ========================================================================

    suspend fun deleteMessage(messageId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                chatDao.softDeleteMessage(messageId)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    /**
     * Elimina la conversación tanto en el servidor (unilateral para el usuario actual - Req 7.8)
     * como en la base local Room.
     */
    suspend fun deleteConversation(friendId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.deleteConversation(authHeader, friendId, userIdHeader)
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        Exception("No se pudo eliminar la conversación en el servidor (${response.code()})")
                    )
                }
                chatDao.deleteConversationCompletely(currentUserId, friendId)
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(TAG, "Error deleting conversation", e)
                Result.failure(e)
            }
        }
    }

    suspend fun cleanOldMessages(): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val expiryTime = System.currentTimeMillis() -
                        (CACHE_EXPIRY_DAYS * 24 * 60 * 60 * 1000)
                chatDao.deleteOldMessages(expiryTime)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun syncUnreadCounts(): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getUnreadCount(authHeader, userIdHeader)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(Unit)
                } else {
                    Result.failure(Exception("Failed to sync unread counts"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    fun cleanup() {
        webSocketManager.removeMessageListener(messageListener)
        webSocketManager.removeTypingListener(typingListener)
        webSocketManager.removeOnlineStatusListener(onlineStatusListener)
        webSocketManager.removeConnectionListener(connectionListener)
        repositoryScope.cancel()
    }
}
