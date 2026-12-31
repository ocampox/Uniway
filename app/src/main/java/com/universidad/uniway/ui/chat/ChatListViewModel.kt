package com.universidad.uniway.ui.chat

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.universidad.uniway.data.local.AppDatabase
import com.universidad.uniway.data.model.Conversation
import com.universidad.uniway.data.repository.ChatRepository
import com.universidad.uniway.network.ApiClient
import com.universidad.uniway.network.websocket.ConnectionListener
import com.universidad.uniway.network.websocket.WebSocketManager
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * ViewModel para la lista de conversaciones.
 * Requirements: 7.1, 7.5
 */
class ChatListViewModel(application: Application) : AndroidViewModel(application) {
    
    companion object {
        private const val TAG = "ChatListViewModel"
    }
    
    // Repository y managers
    private val chatRepository: ChatRepository
    private val webSocketManager: WebSocketManager
    
    // LiveData observables
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading
    
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error
    
    private val _connectionState = MutableLiveData<ConnectionState>()
    val connectionState: LiveData<ConnectionState> = _connectionState
    
    private val _unreadConversationsCount = MutableLiveData<Int>()
    val unreadConversationsCount: LiveData<Int> = _unreadConversationsCount
    
    // Flow de conversaciones convertido a LiveData
    val conversations: LiveData<List<Conversation>>
    
    init {
        // Obtener token y userId (en producción, estos vendrían del UserRepository/SharedPreferences)
        // Por ahora usamos placeholders
        val token = "dummy_token" // TODO: Obtener del SessionManager
        val userId = "current_user_id" // TODO: Obtener del SessionManager
        
        // Inicializar repositorio
        val database = AppDatabase.getInstance(application)
        webSocketManager = WebSocketManager(token = token, userId = userId)
        chatRepository = ChatRepository(
            apiService = ApiClient.apiService,
            chatDao = database.chatDao(),
            webSocketManager = webSocketManager,
            token = token,
            currentUserId = userId
        )
        
        // Observar conversaciones desde el repository (Requirements: 7.1, 7.5)
        conversations = chatRepository.getConversations()
            .map { result ->
                result.getOrNull() ?: emptyList()
            }
            .catch { exception ->
                Log.e(TAG, "Error loading conversations", exception)
                _error.postValue("Error al cargar conversaciones: ${exception.message}")
                emit(emptyList())
            }
            .asLiveData(viewModelScope.coroutineContext)
        
        // Configurar listeners de WebSocket
        setupWebSocketListeners()
        
        // Conectar WebSocket
        connectWebSocket()
        
        // Cargar contador de conversaciones con no leídos
        loadUnreadConversationsCount()
    }
    
    /**
     * Configura los listeners del WebSocket para estado de conexión.
     * Requirements: 11.5
     */
    private fun setupWebSocketListeners() {
        webSocketManager.addConnectionListener(object : ConnectionListener {
            override fun onConnected() {
                Log.d(TAG, "WebSocket connected")
                _connectionState.postValue(ConnectionState.CONNECTED)
            }
            
            override fun onDisconnected() {
                Log.d(TAG, "WebSocket disconnected")
                _connectionState.postValue(ConnectionState.DISCONNECTED)
            }
            
            override fun onError(error: Throwable) {
                Log.e(TAG, "WebSocket error", error)
                _connectionState.postValue(ConnectionState.ERROR)
            }
        })
    }
    
    /**
     * Conecta al WebSocket para recibir mensajes en tiempo real.
     * Requirements: 11.1, 11.2
     */
    private fun connectWebSocket() {
        _connectionState.value = ConnectionState.CONNECTING
        webSocketManager.connect()
    }
    
    /**
     * Recarga las conversaciones desde el servidor.
     * Requirements: 7.1
     */
    fun refreshConversations() {
        viewModelScope.launch {
            _isLoading.value = true
            
            // El repository automáticamente sincroniza con el servidor
            // cuando se observa el Flow, así que solo necesitamos
            // limpiar errores previos
            _error.value = null
            
            _isLoading.value = false
        }
    }
    
    /**
     * Carga el contador de conversaciones con mensajes no leídos.
     * Requirements: 7.3
     */
    private fun loadUnreadConversationsCount() {
        viewModelScope.launch {
            val result = chatRepository.getUnreadConversationsCount()
            result.onSuccess { count ->
                _unreadConversationsCount.value = count
            }.onFailure { exception ->
                Log.e(TAG, "Error loading unread conversations count", exception)
            }
        }
    }
    
    /**
     * Elimina una conversación.
     * Requirements: 7.7, 7.8
     */
    fun deleteConversation(friendId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            
            val result = chatRepository.deleteConversation(friendId)
            result.onSuccess {
                Log.d(TAG, "Conversation deleted successfully")
                // El Flow se actualizará automáticamente
                loadUnreadConversationsCount()
            }.onFailure { exception ->
                Log.e(TAG, "Error deleting conversation", exception)
                _error.value = "Error al eliminar conversación: ${exception.message}"
            }
            
            _isLoading.value = false
        }
    }
    
    /**
     * Limpia mensajes antiguos de la caché.
     * Requirements: 10.6
     */
    fun cleanOldMessages() {
        viewModelScope.launch {
            val result = chatRepository.cleanOldMessages()
            result.onSuccess {
                Log.d(TAG, "Old messages cleaned successfully")
            }.onFailure { exception ->
                Log.e(TAG, "Error cleaning old messages", exception)
            }
        }
    }
    
    /**
     * Limpia el error actual.
     */
    fun clearError() {
        _error.value = null
    }
    
    override fun onCleared() {
        super.onCleared()
        // Desconectar WebSocket cuando el ViewModel se destruye
        webSocketManager.disconnect()
        chatRepository.cleanup()
    }
}

/**
 * Estados de conexión del WebSocket.
 * Requirements: 11.5
 */
enum class ConnectionState {
    CONNECTING,
    CONNECTED,
    DISCONNECTED,
    ERROR
}
