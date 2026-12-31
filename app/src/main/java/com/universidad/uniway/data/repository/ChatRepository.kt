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
import com.universidad.uniway.network.dto.MarkAsReadDto
import com.universidad.uniway.network.websocket.MessageListener
import com.universidad.uniway.network.websocket.TypingListener
import com.universidad.uniway.network.websocket.WebSocketManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.LocalDateTime
import java.util.UUID

/**
 * Repositorio para gestionar mensajes de chat y conversaciones.
 * Integra API REST, WebSocket en tiempo real y caché local con Room.
 * 
 * Requirements: 6.1, 6.2, 6.3, 6.5, 7.1, 7.2, 10.6
 */
class ChatRepository(
    private val apiService: ApiService,
    private val chatDao: ChatDao,
    private val webSocketManager: WebSocketManager,
    private val token: String,
    private val currentUserId: String
) {
    companion object {
        private const val TAG = "ChatRepository"
        private const val DEFAULT_PAGE_SIZE = 50
        private const val CACHE_EXPIRY_DAYS = 30L
    }
    
    // Scope para coroutines
    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    // Listeners de WebSocket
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
    
    init {
        // Registrar listeners de WebSocket
        webSocketManager.addMessageListener(messageListener)
        webSocketManager.addTypingListener(typingListener)
    }
    
    // ========================================================================
    // CONVERSACIONES
    // ========================================================================
    
    /**
     * Obtiene todas las conversaciones del usuario.
     * Primero intenta desde la caché local, luego sincroniza con el servidor.
     * Requirements: 7.1, 7.2, 10.6
     */
    fun getConversations(): Flow<Result<List<Conversation>>> = flow {
        // 1. Emitir datos de caché local primero (offline-first)
        chatDao.getAllConversations()
            .map { entities -> entities.map { it.toModel() } }
            .collect { cachedConversations ->
                emit(Result.success(cachedConversations))
                
                // 2. Sincronizar con el servidor en segundo plano
                try {
                    val response = apiService.getConversations("Bearer $token")
                    
                    if (response.isSuccessful && response.body() != null) {
                        val serverConversations = response.body()!!.conversations
                            .map { it.toModel() }
                        
                        // 3. Actualizar caché local
                        val entities = serverConversations.map { 
                            ConversationEntity.fromModel(it) 
                        }
                        chatDao.insertConversations(entities)
                        
                        Log.d(TAG, "Synced ${serverConversations.size} conversations from server")
                        
                        // 4. Emitir datos actualizados
                        emit(Result.success(serverConversations))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error syncing conversations", e)
                    // No emitimos error si ya tenemos datos en caché
                    if (cachedConversations.isEmpty()) {
                        emit(Result.failure(e))
                    }
                }
            }
    }.flowOn(Dispatchers.IO)
    
    /**
     * Obtiene una conversación específica con un amigo.
     * Requirements: 7.1
     */
    fun getConversation(friendId: String): Flow<Conversation?> {
        return chatDao.getConversationFlow(friendId)
            .map { it?.toModel() }
            .flowOn(Dispatchers.IO)
    }
    
    /**
     * Obtiene el contador total de conversaciones con mensajes no leídos.
     * Requirements: 7.3
     */
    suspend fun getUnreadConversationsCount(): Result<Int> {
        return withContext(Dispatchers.IO) {
            try {
                val count = chatDao.getConversationsWithUnreadCount()
                Result.success(count)
            } catch (e: Exception) {
                Log.e(TAG, "Error getting unread conversations count", e)
                Result.failure(e)
            }
        }
    }
    
    // ========================================================================
    // MENSAJES - LECTURA
    // ========================================================================
    
    /**
     * Obtiene todos los mensajes de una conversación.
     * Combina caché local con sincronización de servidor.
     * Requirements: 6.2, 10.6
     */
    fun getMessages(friendId: String): Flow<Result<List<ChatMessage>>> = flow {
        // 1. Emitir datos de caché local primero
        chatDao.getConversationMessages(currentUserId, friendId)
            .map { entities -> entities.map { it.toModel() } }
            .collect { cachedMessages ->
                emit(Result.success(cachedMessages))
                
                // 2. Sincronizar con el servidor
                try {
                    val response = apiService.getChatMessages(
                        "Bearer $token",
                        friendId,
                        page = 0,
                        size = DEFAULT_PAGE_SIZE
                    )
                    
                    if (response.isSuccessful && response.body() != null) {
                        val serverMessages = response.body()!!.messages
                            .map { it.toModel(currentUserId) }
                        
                        // 3. Guardar en caché local
                        val entities = serverMessages.map { 
                            ChatMessageEntity.fromModel(it) 
                        }
                        chatDao.insertMessages(entities)
                        
                        Log.d(TAG, "Synced ${serverMessages.size} messages with $friendId")
                        
                        // 4. Emitir datos actualizados
                        emit(Result.success(serverMessages))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error syncing messages", e)
                    // No emitimos error si ya tenemos datos en caché
                    if (cachedMessages.isEmpty()) {
                        emit(Result.failure(e))
                    }
                }
            }
    }.flowOn(Dispatchers.IO)
    
    /**
     * Carga más mensajes antiguos (paginación).
     * Requirements: 6.2
     */
    suspend fun loadMoreMessages(
        friendId: String,
        page: Int,
        pageSize: Int = DEFAULT_PAGE_SIZE
    ): Result<List<ChatMessage>> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getChatMessages(
                    "Bearer $token",
                    friendId,
                    page = page,
                    size = pageSize
                )
                
                if (response.isSuccessful && response.body() != null) {
                    val messages = response.body()!!.messages
                        .map { it.toModel(currentUserId) }
                    
                    // Guardar en caché local
                    val entities = messages.map { ChatMessageEntity.fromModel(it) }
                    chatDao.insertMessages(entities)
                    
                    Log.d(TAG, "Loaded page $page of messages (${messages.size} messages)")
                    Result.success(messages)
                } else {
                    val error = "Error loading messages: ${response.code()}"
                    Log.e(TAG, error)
                    Result.failure(Exception(error))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception loading messages", e)
                Result.failure(e)
            }
        }
    }
    
    /**
     * Obtiene el contador de mensajes no leídos de un amigo específico.
     * Requirements: 7.3, 10.2
     */
    suspend fun getUnreadCount(friendId: String): Result<Int> {
        return withContext(Dispatchers.IO) {
            try {
                val count = chatDao.getUnreadCountFrom(currentUserId, friendId)
                Result.success(count)
            } catch (e: Exception) {
                Log.e(TAG, "Error getting unread count", e)
                Result.failure(e)
            }
        }
    }
    
    // ========================================================================
    // MENSAJES - ENVÍO
    // ========================================================================
    
    /**
     * Envía un mensaje a través de WebSocket con soporte offline.
     * Requirements: 6.1, 6.3, 10.6
     */
    suspend fun sendMessage(friendId: String, content: String): Result<ChatMessage> {
        return withContext(Dispatchers.IO) {
            try {
                // Validar contenido
                if (content.isBlank() || content.length > 1000) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Contenido de mensaje inválido")
                    )
                }
                
                // Crear mensaje temporal con UUID
                val tempId = UUID.randomUUID().toString()
                val tempMessage = ChatMessage(
                    id = tempId,
                    senderId = currentUserId,
                    senderName = "", // Se actualizará con respuesta del servidor
                    receiverId = friendId,
                    receiverName = "", // Se actualizará con respuesta del servidor
                    content = content,
                    sentAt = LocalDateTime.now(),
                    status = MessageStatus.SENDING,
                    isSentByMe = true,
                    tempId = tempId
                )
                
                // Guardar mensaje temporal en caché
                chatDao.insertMessage(ChatMessageEntity.fromModel(tempMessage))
                
                // Enviar a través de WebSocket
                val sent = webSocketManager.sendMessage(friendId, content)
                
                if (sent) {
                    // Actualizar estado a SENT
                    val sentMessage = tempMessage.copy(status = MessageStatus.SENT)
                    chatDao.insertMessage(ChatMessageEntity.fromModel(sentMessage))
                    
                    // Actualizar conversación
                    updateConversationAfterMessage(friendId, sentMessage)
                    
                    Log.d(TAG, "Message sent successfully")
                    Result.success(sentMessage)
                } else {
                    // Marcar como ERROR si falla el envío
                    val errorMessage = tempMessage.copy(status = MessageStatus.ERROR)
                    chatDao.insertMessage(ChatMessageEntity.fromModel(errorMessage))
                    
                    Result.failure(Exception("Failed to send message via WebSocket"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception sending message", e)
                Result.failure(e)
            }
        }
    }
    
    /**
     * Reintenta enviar un mensaje que falló.
     * Requirements: 6.3
     */
    suspend fun retryMessage(messageId: String): Result<ChatMessage> {
        return withContext(Dispatchers.IO) {
            try {
                val entity = chatDao.getMessageById(messageId)
                    ?: return@withContext Result.failure(Exception("Message not found"))
                
                val message = entity.toModel()
                
                if (message.status != MessageStatus.ERROR) {
                    return@withContext Result.failure(
                        Exception("Can only retry failed messages")
                    )
                }
                
                // Reenviar mensaje
                sendMessage(message.receiverId, message.content)
            } catch (e: Exception) {
                Log.e(TAG, "Exception retrying message", e)
                Result.failure(e)
            }
        }
    }
    
    // ========================================================================
    // MENSAJES - ESTADO
    // ========================================================================
    
    /**
     * Marca todos los mensajes de un amigo como leídos.
     * Requirements: 10.2, 10.3
     */
    suspend fun markAsRead(friendId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val timestamp = System.currentTimeMillis()
                
                // Actualizar en caché local
                chatDao.markAllMessagesFromAsRead(currentUserId, friendId, timestamp)
                chatDao.resetUnreadCount(friendId)
                
                // Notificar al servidor
                val response = apiService.markMessagesAsRead(
                    "Bearer $token",
                    friendId
                )
                
                if (response.isSuccessful) {
                    Log.d(TAG, "Marked all messages from $friendId as read")
                    Result.success(Unit)
                } else {
                    Log.w(TAG, "Failed to notify server about read status: ${response.code()}")
                    // No retornamos error porque ya se actualizó localmente
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception marking as read", e)
                // Intentamos actualizar localmente aunque falle el servidor
                try {
                    val timestamp = System.currentTimeMillis()
                    chatDao.markAllMessagesFromAsRead(currentUserId, friendId, timestamp)
                    chatDao.resetUnreadCount(friendId)
                    Result.success(Unit)
                } catch (e2: Exception) {
                    Result.failure(e2)
                }
            }
        }
    }
    
    // ========================================================================
    // INDICADORES DE ESCRITURA (TYPING)
    // ========================================================================
    
    /**
     * Envía indicador de que el usuario está escribiendo.
     * Requirements: 8.1, 8.5
     */
    fun sendTypingIndicator(friendId: String, isTyping: Boolean) {
        webSocketManager.sendTypingEvent(friendId, isTyping)
    }
    
    /**
     * Maneja eventos de typing recibidos desde el WebSocket.
     * Requirements: 8.2
     */
    private fun handleTypingEvent(event: TypingEvent) {
        Log.d(TAG, "Typing event from ${event.userId}: ${event.isTyping}")
        
        // Actualizar estado de typing en la conversación
        repositoryScope.launch {
            try {
                chatDao.updateTypingStatus(event.userId, event.isTyping)
            } catch (e: Exception) {
                Log.e(TAG, "Error updating typing status", e)
            }
        }
    }
    
    // ========================================================================
    // MANEJO DE MENSAJES ENTRANTES
    // ========================================================================
    
    /**
     * Maneja mensajes entrantes desde el WebSocket.
     * Requirements: 6.5, 10.6
     */
    private fun handleIncomingMessage(message: ChatMessage) {
        Log.d(TAG, "Received message from ${message.senderId}")
        
        repositoryScope.launch {
            try {
                // Guardar mensaje en caché local
                chatDao.insertMessage(ChatMessageEntity.fromModel(message))
                
                // Actualizar o crear conversación
                updateConversationAfterMessage(message.senderId, message)
                
                // Incrementar contador de no leídos si no estoy en esa conversación
                // (esto se manejará desde la UI cuando el usuario esté viendo otra conversación)
                chatDao.incrementUnreadCount(message.senderId)
                
            } catch (e: Exception) {
                Log.e(TAG, "Error handling incoming message", e)
            }
        }
    }
    
    /**
     * Actualiza la conversación después de enviar o recibir un mensaje.
     */
    private suspend fun updateConversationAfterMessage(friendId: String, message: ChatMessage) {
        try {
            val existingConversation = chatDao.getConversation(friendId)
            
            if (existingConversation != null) {
                // Actualizar conversación existente
                val updated = existingConversation.copy(
                    lastMessageContent = message.content,
                    lastMessageTime = message.sentAt.atZone(java.time.ZoneId.systemDefault())
                        .toInstant().toEpochMilli(),
                    lastMessageSenderId = message.senderId
                )
                chatDao.updateConversation(updated)
            } else {
                // Crear nueva conversación (esto normalmente no debería pasar)
                // porque la conversación se crea cuando se obtiene la lista del servidor
                Log.w(TAG, "Conversation with $friendId not found in cache")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error updating conversation", e)
        }
    }
    
    // ========================================================================
    // ELIMINACIÓN
    // ========================================================================
    
    /**
     * Elimina un mensaje (soft delete).
     * Requirements: 6.7
     */
    suspend fun deleteMessage(messageId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                chatDao.softDeleteMessage(messageId)
                Log.d(TAG, "Message $messageId deleted")
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(TAG, "Error deleting message", e)
                Result.failure(e)
            }
        }
    }
    
    /**
     * Elimina toda una conversación.
     * Requirements: 7.4
     */
    suspend fun deleteConversation(friendId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                chatDao.deleteConversationCompletely(currentUserId, friendId)
                Log.d(TAG, "Conversation with $friendId deleted")
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(TAG, "Error deleting conversation", e)
                Result.failure(e)
            }
        }
    }
    
    // ========================================================================
    // LIMPIEZA DE CACHÉ
    // ========================================================================
    
    /**
     * Limpia mensajes antiguos de la caché local.
     * Requirements: 10.6
     */
    suspend fun cleanOldMessages(): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val expiryTime = System.currentTimeMillis() - 
                    (CACHE_EXPIRY_DAYS * 24 * 60 * 60 * 1000)
                
                chatDao.deleteOldMessages(expiryTime)
                Log.d(TAG, "Cleaned messages older than $CACHE_EXPIRY_DAYS days")
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(TAG, "Error cleaning old messages", e)
                Result.failure(e)
            }
        }
    }
    
    /**
     * Sincroniza mensajes no leídos desde el servidor.
     * Requirements: 10.3
     */
    suspend fun syncUnreadCounts(): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getUnreadCount("Bearer $token")
                
                if (response.isSuccessful && response.body() != null) {
                    val unreadData = response.body()!!
                    Log.d(TAG, "Total unread messages: ${unreadData.totalUnread}")
                    Result.success(Unit)
                } else {
                    Result.failure(Exception("Failed to sync unread counts"))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error syncing unread counts", e)
                Result.failure(e)
            }
        }
    }
    
    // ========================================================================
    // LIMPIEZA
    // ========================================================================
    
    /**
     * Limpia recursos cuando el repositorio ya no se use.
     */
    fun cleanup() {
        webSocketManager.removeMessageListener(messageListener)
        webSocketManager.removeTypingListener(typingListener)
        repositoryScope.cancel()
    }
}
