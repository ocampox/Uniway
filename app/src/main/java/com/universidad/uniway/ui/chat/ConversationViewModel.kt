package com.universidad.uniway.ui.chat

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.universidad.uniway.data.local.AppDatabase
import com.universidad.uniway.data.model.ChatMessage
import com.universidad.uniway.data.repository.ChatRepository
import com.universidad.uniway.network.ApiClient
import com.universidad.uniway.network.TokenManager
import com.universidad.uniway.network.websocket.MessageListener
import com.universidad.uniway.network.websocket.TypingListener
import com.universidad.uniway.network.websocket.WebSocketManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * ViewModel para la pantalla de conversación individual.
 * Requirements: 5.1, 6.1, 6.5, 10.1
 */
class ConversationViewModel(
    application: Application,
    private val friendId: String,
    private val friendName: String
) : AndroidViewModel(application) {
    
    companion object {
        private const val TAG = "ConversationViewModel"
        private const val TYPING_TIMEOUT_MS = 3000L // 3 seconds (Requirement 8.3)
    }
    
    // Repository y managers
    private val chatRepository: ChatRepository
    private val webSocketManager: WebSocketManager
    
    // LiveData observables
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading
    
    private val _isLoadingMore = MutableLiveData<Boolean>()
    val isLoadingMore: LiveData<Boolean> = _isLoadingMore
    
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error
    
    private val _messageSent = MutableLiveData<Boolean>()
    val messageSent: LiveData<Boolean> = _messageSent
    
    private val _friendIsTyping = MutableLiveData<Boolean>()
    val friendIsTyping: LiveData<Boolean> = _friendIsTyping
    
    private val _scrollToBottom = MutableLiveData<Boolean>()
    val scrollToBottom: LiveData<Boolean> = _scrollToBottom
    
    // Flow de mensajes convertido a LiveData (Requirements: 6.2, 10.6)
    val messages: LiveData<List<ChatMessage>>
    
    // Paginación (Requirement 10.1)
    private var currentPage = 0
    private val pageSize = 50
    private var hasMoreMessages = true
    
    // Control de typing events
    private var typingTimeoutJob: Job? = null
    private var localUserIsTyping = false
    
    // Listeners registrados para limpiarlos en onCleared()
    private lateinit var messageListener: MessageListener
    private lateinit var typingListener: TypingListener
    
    // ID del usuario actual desde TokenManager
    private val currentUserId: String
    
    init {
        val tokenManager = TokenManager(application)
        val token = tokenManager.getToken().orEmpty()
        currentUserId = tokenManager.getUserId().orEmpty()
        
        // Inicializar repositorio con instancia compartida de WebSocketManager
        val database = AppDatabase.getInstance(application)
        webSocketManager = WebSocketManager.getInstance(token = token, userId = currentUserId)
        if (!webSocketManager.isConnected() && !webSocketManager.isConnecting()) {
            webSocketManager.connect()
        }
        chatRepository = ChatRepository.getInstance(
            apiService = ApiClient.apiService,
            chatDao = database.chatDao(),
            webSocketManager = webSocketManager,
            token = token,
            currentUserId = currentUserId
        )
        
        // Observar mensajes desde el repository (Requirements: 6.2, 10.6)
        messages = chatRepository.getMessages(friendId)
            .map { result ->
                result.getOrNull() ?: emptyList()
            }
            .catch { exception ->
                Log.e(TAG, "Error loading messages", exception)
                _error.postValue("Error al cargar mensajes: ${exception.message}")
                emit(emptyList())
            }
            .asLiveData(viewModelScope.coroutineContext)
        
        // Configurar listeners de WebSocket
        setupWebSocketListeners()
        
        // Marcar mensajes como leídos (Requirement 6.6, 7.4)
        markMessagesAsRead()
    }
    
    /**
     * Configura los listeners del WebSocket para mensajes y typing events.
     * Requirements: 6.5, 8.2
     */
    private fun setupWebSocketListeners() {
        messageListener = object : MessageListener {
            override fun onMessageReceived(message: ChatMessage) {
                if (message.senderId == friendId) {
                    Log.d(TAG, "New message received from $friendName")
                    _scrollToBottom.postValue(true)
                    markMessagesAsRead()
                }
            }
        }
        webSocketManager.addMessageListener(messageListener)
        
        typingListener = object : TypingListener {
            override fun onTypingEvent(event: com.universidad.uniway.data.model.TypingEvent) {
                if (event.userId == friendId) {
                    _friendIsTyping.postValue(event.isTyping)
                    if (event.isTyping) {
                        scheduleTypingTimeout()
                    }
                }
            }
        }
        webSocketManager.addTypingListener(typingListener)
    }
    
    /**
     * Envía un mensaje de texto.
     * Requirements: 6.1, 6.3
     */
    fun sendMessage(content: String) {
        if (content.isBlank()) {
            _error.value = "El mensaje no puede estar vacío"
            return
        }
        
        val maxLength = com.universidad.uniway.config.AppConfig.Chat.MAX_MESSAGE_LENGTH
        if (content.length > maxLength) {
            _error.value = "El mensaje es demasiado largo (máximo $maxLength caracteres)"
            return
        }
        
        viewModelScope.launch {
            _isLoading.value = true
            
            val result = chatRepository.sendMessage(friendId, content.trim())
            result.onSuccess {
                Log.d(TAG, "Message sent successfully")
                _messageSent.value = true
                _scrollToBottom.value = true
                
                // Enviar evento "dejó de escribir" (Requirement 8.4)
                if (localUserIsTyping) {
                    sendTypingEvent(false)
                    localUserIsTyping = false
                }
            }.onFailure { exception ->
                Log.e(TAG, "Error sending message", exception)
                _error.value = "Error al enviar mensaje: ${exception.message}"
            }
            
            _isLoading.value = false
        }
    }
    
    /**
     * Carga más mensajes antiguos (paginación).
     * Requirements: 10.1, 10.2, 10.3
     */
    fun loadMoreMessages() {
        if (_isLoadingMore.value == true || !hasMoreMessages) {
            return
        }
        
        viewModelScope.launch {
            _isLoadingMore.value = true
            
            currentPage++
            val result = chatRepository.loadMoreMessages(friendId, currentPage, pageSize)
            
            result.onSuccess { newMessages ->
                Log.d(TAG, "Loaded ${newMessages.size} more messages")
                
                // Si recibimos menos mensajes que el pageSize, no hay más
                if (newMessages.size < pageSize) {
                    hasMoreMessages = false
                }
            }.onFailure { exception ->
                Log.e(TAG, "Error loading more messages", exception)
                currentPage-- // Revertir el incremento
                _error.value = "Error al cargar mensajes: ${exception.message}"
            }
            
            _isLoadingMore.value = false
        }
    }
    
    /**
     * Marca todos los mensajes de la conversación como leídos.
     * Requirements: 6.6, 7.4, 10.2, 10.3
     */
    private fun markMessagesAsRead() {
        viewModelScope.launch {
            val result = chatRepository.markAsRead(friendId)
            result.onFailure { exception ->
                Log.e(TAG, "Error marking messages as read", exception)
            }
        }
    }
    
    /**
     * Envía un evento de typing al amigo.
     * Requirements: 8.1, 8.5
     */
    fun onUserTyping() {
        if (!localUserIsTyping) {
            sendTypingEvent(true)
            localUserIsTyping = true
        }
    }
    
    /**
     * Envía un evento de que dejó de escribir.
     * Requirements: 8.4
     */
    fun onUserStoppedTyping() {
        if (localUserIsTyping) {
            sendTypingEvent(false)
            localUserIsTyping = false
        }
    }
    
    /**
     * Envía el evento de typing vía WebSocket.
     * Requirements: 8.1, 8.5 (con throttling de 1 segundo)
     */
    private fun sendTypingEvent(isTyping: Boolean) {
        chatRepository.sendTypingIndicator(friendId, isTyping)
    }
    
    /**
     * Programa el timeout para ocultar el indicador de typing.
     * Requirements: 8.3 (ocultar después de 3 segundos)
     */
    private fun scheduleTypingTimeout() {
        typingTimeoutJob?.cancel()
        typingTimeoutJob = viewModelScope.launch {
            delay(TYPING_TIMEOUT_MS)
            _friendIsTyping.value = false
        }
    }
    
    /**
     * Reintenta enviar un mensaje fallido.
     * Requirements: 6.3
     */
    fun retryMessage(messageId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            
            val result = chatRepository.retryMessage(messageId)
            result.onSuccess {
                Log.d(TAG, "Message retry successful")
            }.onFailure { exception ->
                Log.e(TAG, "Error retrying message", exception)
                _error.value = "Error al reenviar mensaje: ${exception.message}"
            }
            
            _isLoading.value = false
        }
    }
    
    /**
     * Resetea el flag de mensaje enviado.
     */
    fun resetMessageSent() {
        _messageSent.value = false
    }
    
    /**
     * Resetea el flag de scroll to bottom.
     */
    fun resetScrollToBottom() {
        _scrollToBottom.value = false
    }
    
    /**
     * Limpia el error actual.
     */
    fun clearError() {
        _error.value = null
    }
    
    override fun onCleared() {
        super.onCleared()
        if (localUserIsTyping) {
            sendTypingEvent(false)
        }
        typingTimeoutJob?.cancel()
        webSocketManager.removeMessageListener(messageListener)
        webSocketManager.removeTypingListener(typingListener)
        chatRepository.cleanup()
    }
}
