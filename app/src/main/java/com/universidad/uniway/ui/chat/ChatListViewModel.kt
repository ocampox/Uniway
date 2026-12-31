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
import com.universidad.uniway.network.TokenManager
import com.universidad.uniway.network.websocket.ConnectionListener
import com.universidad.uniway.network.websocket.WebSocketManager
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * ViewModel para la lista de conversaciones.
 * Usa TokenManager y la instancia compartida de WebSocketManager.
 */
class ChatListViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "ChatListViewModel"
    }

    private val chatRepository: ChatRepository
    private val webSocketManager: WebSocketManager
    private val connectionListener: ConnectionListener

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _connectionState = MutableLiveData<ConnectionState>()
    val connectionState: LiveData<ConnectionState> = _connectionState

    private val _unreadConversationsCount = MutableLiveData<Int>()
    val unreadConversationsCount: LiveData<Int> = _unreadConversationsCount

    val conversations: LiveData<List<Conversation>>

    init {
        val tokenManager = TokenManager(application)
        val token = tokenManager.getToken().orEmpty()
        val userId = tokenManager.getUserId().orEmpty()

        val database = AppDatabase.getInstance(application)
        webSocketManager = WebSocketManager.getInstance(token = token, userId = userId)
        chatRepository = ChatRepository.getInstance(
            apiService = ApiClient.apiService,
            chatDao = database.chatDao(),
            webSocketManager = webSocketManager,
            token = token,
            currentUserId = userId
        )

        conversations = chatRepository.getConversations()
            .map { result ->
                result.onFailure { ex ->
                    _error.postValue("Error al cargar conversaciones: ${ex.message}")
                }
                result.getOrNull() ?: emptyList()
            }
            .catch { exception ->
                Log.e(TAG, "Error loading conversations", exception)
                _error.postValue("Error al cargar conversaciones: ${exception.message}")
                emit(emptyList())
            }
            .asLiveData(viewModelScope.coroutineContext)

        connectionListener = object : ConnectionListener {
            override fun onConnected() {
                _connectionState.postValue(ConnectionState.CONNECTED)
            }

            override fun onDisconnected() {
                _connectionState.postValue(ConnectionState.DISCONNECTED)
            }

            override fun onError(error: Throwable) {
                Log.e(TAG, "WebSocket error", error)
                _connectionState.postValue(ConnectionState.ERROR)
            }
        }
        webSocketManager.addConnectionListener(connectionListener)

        connectWebSocketIfNeeded()
        loadUnreadConversationsCount()
    }

    private fun connectWebSocketIfNeeded() {
        when {
            webSocketManager.isConnected() -> _connectionState.value = ConnectionState.CONNECTED
            webSocketManager.isConnecting() -> _connectionState.value = ConnectionState.CONNECTING
            else -> {
                _connectionState.value = ConnectionState.CONNECTING
                webSocketManager.connect()
            }
        }
    }

    fun refreshConversations() {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null

            val result = chatRepository.refreshConversations()
            result.onFailure { ex ->
                _error.value = "Error al sincronizar conversaciones: ${ex.message}"
            }
            loadUnreadConversationsCount()

            _isLoading.value = false
        }
    }

    private fun loadUnreadConversationsCount() {
        viewModelScope.launch {
            chatRepository.getUnreadConversationsCount().onSuccess { count ->
                _unreadConversationsCount.value = count
            }
        }
    }

    fun deleteConversation(friendId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            chatRepository.deleteConversation(friendId)
                .onSuccess { loadUnreadConversationsCount() }
                .onFailure { ex ->
                    _error.value = "Error al eliminar conversación: ${ex.message}"
                }
            _isLoading.value = false
        }
    }

    fun cleanOldMessages() {
        viewModelScope.launch {
            chatRepository.cleanOldMessages()
        }
    }

    fun clearError() {
        _error.value = null
    }

    override fun onCleared() {
        super.onCleared()
        webSocketManager.removeConnectionListener(connectionListener)
        chatRepository.cleanup()
    }
}

enum class ConnectionState {
    CONNECTING,
    CONNECTED,
    DISCONNECTED,
    ERROR
}
