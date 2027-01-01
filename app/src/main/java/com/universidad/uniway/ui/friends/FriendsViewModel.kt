package com.universidad.uniway.ui.friends

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.universidad.uniway.data.model.Friend
import com.universidad.uniway.data.model.FriendRequest
import com.universidad.uniway.data.repository.FriendRepository
import com.universidad.uniway.network.ApiClient
import com.universidad.uniway.network.TokenManager
import com.universidad.uniway.network.websocket.FriendRequestAcceptedListener
import com.universidad.uniway.network.websocket.WebSocketManager
import kotlinx.coroutines.launch

/**
 * ViewModel para la pantalla de amigos y solicitudes.
 * Requirements: 2.2, 2.3, 2.4, 3.1
 */
class FriendsViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "FriendsViewModel"
    }

    private val tokenManager = TokenManager(application)

    // Repository - lazy initialization para evitar crashes
    private val friendRepository: FriendRepository by lazy {
        val token = tokenManager.getToken().orEmpty()
        val currentUserId = tokenManager.getUserId().orEmpty()
        FriendRepository(
            apiService = ApiClient.apiService,
            token = token,
            currentUserId = currentUserId
        )
    }

    // LiveData para amigos
    private val _friends = MutableLiveData<List<Friend>>()
    val friends: LiveData<List<Friend>> = _friends

    private val _filteredFriends = MutableLiveData<List<Friend>>()
    val filteredFriends: LiveData<List<Friend>> = _filteredFriends

    // LiveData para solicitudes de amistad
    private val _friendRequests = MutableLiveData<List<FriendRequest>>()
    val friendRequests: LiveData<List<FriendRequest>> = _friendRequests

    private val _sentFriendRequests = MutableLiveData<List<FriendRequest>>()
    val sentFriendRequests: LiveData<List<FriendRequest>> = _sentFriendRequests

    // LiveData para contador de solicitudes pendientes (Requirement 2.1)
    private val _pendingRequestCount = MutableLiveData<Int>()
    val pendingRequestCount: LiveData<Int> = _pendingRequestCount

    // LiveData para estados de UI
    private val _isLoadingFriends = MutableLiveData<Boolean>()
    val isLoadingFriends: LiveData<Boolean> = _isLoadingFriends

    private val _isLoadingRequests = MutableLiveData<Boolean>()
    val isLoadingRequests: LiveData<Boolean> = _isLoadingRequests

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _successMessage = MutableLiveData<String?>()
    val successMessage: LiveData<String?> = _successMessage

    // Estado de amistad para un usuario específico
    private val _friendshipStatus = MutableLiveData<com.universidad.uniway.data.model.FriendshipStatus>()
    val friendshipStatus: LiveData<com.universidad.uniway.data.model.FriendshipStatus> = _friendshipStatus

    // Query de búsqueda (Requirement 3.5)
    private var currentSearchQuery: String = ""
    private var isInitialized = false

    // WebSocket listener para notificaciones de solicitudes aceptadas
    private var webSocketManager: WebSocketManager? = null
    
    private val friendRequestAcceptedListener = object : FriendRequestAcceptedListener {
        override fun onFriendRequestAccepted(requestId: String, receiverId: String) {
            Log.d(TAG, "Friend request accepted notification received: $requestId")
            // Refrescar las listas para quitar la solicitud enviada y agregar el amigo
            loadSentFriendRequests()
            loadFriends()
        }
    }

    /**
     * Inicializa los datos. Llamar desde onViewCreated del Fragment.
     */
    fun initialize() {
        if (!isInitialized) {
            isInitialized = true
            loadFriends()
            loadFriendRequests()
            loadSentFriendRequests()
            
            // Conectar al WebSocket para recibir notificaciones
            try {
                val token = tokenManager.getToken().orEmpty()
                val userId = tokenManager.getUserId().orEmpty()
                if (token.isNotBlank() && userId.isNotBlank()) {
                    webSocketManager = WebSocketManager.getInstance(token, userId)
                    webSocketManager?.addFriendRequestAcceptedListener(friendRequestAcceptedListener)
                    Log.d(TAG, "WebSocket listener registered for friend request notifications")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error registering WebSocket listener", e)
            }
        }
    }

    /**
     * Carga la lista de amigos.
     * Requirement 3.1
     */
    fun loadFriends() {
        viewModelScope.launch {
            _isLoadingFriends.value = true

            val result = friendRepository.getFriends()
            result.onSuccess { friendsList ->
                Log.d(TAG, "Loaded ${friendsList.size} friends")
                _friends.value = friendsList.sortedBy { it.fullName } // Orden alfabético
                applySearchFilter(currentSearchQuery)
            }.onFailure { exception ->
                Log.e(TAG, "Error loading friends", exception)
                _error.value = "Error al cargar amigos: ${exception.message}"
            }

            _isLoadingFriends.value = false
        }
    }

    /**
     * Carga las solicitudes de amistad pendientes.
     * Requirement 2.2
     */
    fun loadFriendRequests() {
        viewModelScope.launch {
            _isLoadingRequests.value = true

            val result = friendRepository.getFriendRequests()
            result.onSuccess { requests ->
                Log.d(TAG, "Loaded ${requests.size} friend requests")
                // Ordenar por fecha más reciente primero (Requirement 2.2)
                val sortedRequests = requests.sortedByDescending { it.createdAt }
                _friendRequests.value = sortedRequests
                _pendingRequestCount.value = sortedRequests.size
            }.onFailure { exception ->
                Log.e(TAG, "Error loading friend requests", exception)
                _error.value = "Error al cargar solicitudes: ${exception.message}"
            }

            _isLoadingRequests.value = false
        }
    }

    /**
     * Carga las solicitudes de amistad enviadas.
     */
    fun loadSentFriendRequests() {
        viewModelScope.launch {
            _isLoadingRequests.value = true

            val result = friendRepository.getSentFriendRequests()
            result.onSuccess { requests ->
                Log.d(TAG, "Loaded ${requests.size} sent friend requests")
                // Ordenar por fecha más reciente primero
                val sortedRequests = requests.sortedByDescending { it.createdAt }
                _sentFriendRequests.value = sortedRequests
            }.onFailure { exception ->
                Log.e(TAG, "Error loading sent friend requests", exception)
                _error.value = "Error al cargar solicitudes enviadas: ${exception.message}"
            }

            _isLoadingRequests.value = false
        }
    }

    /**
     * Acepta una solicitud de amistad.
     * Requirement 2.3
     */
    fun acceptFriendRequest(request: FriendRequest) {
        viewModelScope.launch {
            _isLoadingRequests.value = true

            val result = friendRepository.acceptFriendRequest(request.id)
            result.onSuccess { _ ->
                Log.d(TAG, "Friend request accepted: ${request.id}")
                _successMessage.value = "Ahora eres amigo de ${request.senderName}"
                
                // Recargar listas
                loadFriendRequests()
                loadFriends()
            }.onFailure { exception ->
                Log.e(TAG, "Error accepting friend request", exception)
                _error.value = "Error al aceptar solicitud: ${exception.message}"
            }

            _isLoadingRequests.value = false
        }
    }

    /**
     * Rechaza una solicitud de amistad.
     * Requirement 2.4
     */
    fun rejectFriendRequest(request: FriendRequest) {
        viewModelScope.launch {
            _isLoadingRequests.value = true

            val result = friendRepository.rejectFriendRequest(request.id)
            result.onSuccess {
                Log.d(TAG, "Friend request rejected: ${request.id}")
                _successMessage.value = "Solicitud rechazada"
                
                // Recargar solicitudes
                loadFriendRequests()
            }.onFailure { exception ->
                Log.e(TAG, "Error rejecting friend request", exception)
                _error.value = "Error al rechazar solicitud: ${exception.message}"
            }

            _isLoadingRequests.value = false
        }
    }

    /**
     * Ignora una solicitud de amistad (la oculta sin eliminarla).
     * Requirement 2.5
     */
    fun ignoreFriendRequest(request: FriendRequest) {
        viewModelScope.launch {
            _isLoadingRequests.value = true

            val result = friendRepository.ignoreFriendRequest(request.id)
            result.onSuccess {
                Log.d(TAG, "Friend request ignored: ${request.id}")
                
                // Recargar solicitudes
                loadFriendRequests()
            }.onFailure { exception ->
                Log.e(TAG, "Error ignoring friend request", exception)
                _error.value = "Error al ignorar solicitud: ${exception.message}"
            }

            _isLoadingRequests.value = false
        }
    }

    /**
     * Cancela una solicitud de amistad enviada.
     */
    fun cancelFriendRequest(requestId: String) {
        viewModelScope.launch {
            _isLoading.value = true

            val result = friendRepository.cancelFriendRequest(requestId)
            result.onSuccess {
                Log.d(TAG, "Friend request canceled: $requestId")
                _successMessage.value = "Solicitud cancelada"
                _friendshipStatus.value = com.universidad.uniway.data.model.FriendshipStatus.NONE
                
                // Recargar solicitudes enviadas
                loadSentFriendRequests()
            }.onFailure { exception ->
                Log.e(TAG, "Error canceling friend request", exception)
                _error.value = "Error al cancelar solicitud: ${exception.message}"
            }

            _isLoading.value = false
        }
    }

    /**
     * Cancela una solicitud de amistad por objeto FriendRequest.
     */
    fun cancelFriendRequest(request: FriendRequest) {
        cancelFriendRequest(request.id)
    }

    /**
     * Elimina un amigo.
     * Requirement 3.4
     */
    fun removeFriend(friend: Friend) {
        viewModelScope.launch {
            _isLoadingFriends.value = true

            val result = friendRepository.removeFriend(friend.id)
            result.onSuccess {
                Log.d(TAG, "Friend removed: ${friend.id}")
                _successMessage.value = "${friend.fullName} eliminado de tus amigos"
                
                // Recargar amigos
                loadFriends()
            }.onFailure { exception ->
                Log.e(TAG, "Error removing friend", exception)
                _error.value = "Error al eliminar amigo: ${exception.message}"
            }

            _isLoadingFriends.value = false
        }
    }

    /**
     * Busca amigos por nombre.
     * Requirement 3.5
     */
    fun searchFriends(query: String) {
        currentSearchQuery = query.trim()
        applySearchFilter(currentSearchQuery)
    }

    /**
     * Aplica el filtro de búsqueda a la lista de amigos.
     */
    private fun applySearchFilter(query: String) {
        val allFriends = _friends.value ?: emptyList()

        if (query.isBlank()) {
            _filteredFriends.value = allFriends
        } else {
            val filtered = allFriends.filter { friend ->
                friend.fullName.contains(query, ignoreCase = true) ||
                friend.email.contains(query, ignoreCase = true) ||
                friend.program?.contains(query, ignoreCase = true) == true
            }
            _filteredFriends.value = filtered
        }
    }

    /**
     * Limpia el mensaje de error.
     */
    fun clearError() {
        _error.value = null
    }

    /**
     * Limpia el mensaje de éxito.
     */
    fun clearSuccessMessage() {
        _successMessage.value = null
    }

    /**
     * Refresca todas las listas.
     */
    fun refresh() {
        loadFriends()
        loadFriendRequests()
        loadSentFriendRequests()
    }

    /**
     * Verifica el estado de amistad con un usuario específico.
     */
    fun checkFriendshipStatus(userId: String) {
        viewModelScope.launch {
            _isLoading.value = true

            val result = friendRepository.getFriendshipStatus(userId)
            result.onSuccess { status ->
                Log.d(TAG, "Friendship status with $userId: $status")
                _friendshipStatus.value = status
            }.onFailure { exception ->
                Log.e(TAG, "Error checking friendship status", exception)
                _error.value = "Error al verificar estado: ${exception.message}"
                _friendshipStatus.value = com.universidad.uniway.data.model.FriendshipStatus.ERROR
            }

            _isLoading.value = false
        }
    }

    /**
     * Envía una solicitud de amistad a un usuario.
     */
    fun sendFriendRequest(userId: String) {
        viewModelScope.launch {
            _isLoading.value = true

            val result = friendRepository.sendFriendRequest(userId)
            result.onSuccess {
                Log.d(TAG, "Friend request sent to $userId")
                _successMessage.value = "Solicitud enviada"
                _friendshipStatus.value = com.universidad.uniway.data.model.FriendshipStatus.PENDING_SENT
            }.onFailure { exception ->
                Log.e(TAG, "Error sending friend request", exception)
                _error.value = "Error al enviar solicitud: ${exception.message}"
            }

            _isLoading.value = false
        }
    }

    /**
     * Elimina un amigo por ID.
     */
    fun removeFriend(friendId: String) {
        viewModelScope.launch {
            _isLoading.value = true

            val result = friendRepository.removeFriend(friendId)
            result.onSuccess {
                Log.d(TAG, "Friend removed: $friendId")
                _successMessage.value = "Amigo eliminado"
                _friendshipStatus.value = com.universidad.uniway.data.model.FriendshipStatus.NONE
                loadFriends()
            }.onFailure { exception ->
                Log.e(TAG, "Error removing friend", exception)
                _error.value = "Error al eliminar amigo: ${exception.message}"
            }

            _isLoading.value = false
        }
    }

    /**
     * Acepta una solicitud de amistad por userId del remitente.
     * Bug #8 - Corregido: Permite aceptar desde UserActionDialog
     */
    fun acceptFriendRequestByUserId(senderId: String) {
        viewModelScope.launch {
            _isLoading.value = true

            // Primero obtener las solicitudes para encontrar el requestId
            val requestsResult = friendRepository.getFriendRequests()
            requestsResult.onSuccess { requests ->
                val request = requests.find { it.senderId == senderId }
                
                if (request != null) {
                    val result = friendRepository.acceptFriendRequest(request.id)
                    result.onSuccess {
                        Log.d(TAG, "Friend request accepted from $senderId")
                        _successMessage.value = "Solicitud aceptada"
                        // Actualizar estado de amistad
                        _friendshipStatus.value = com.universidad.uniway.data.model.FriendshipStatus.FRIENDS
                        // Recargar listas
                        loadFriends()
                        loadFriendRequests()
                    }.onFailure { exception ->
                        Log.e(TAG, "Error accepting friend request", exception)
                        _error.value = "Error al aceptar solicitud: ${exception.message}"
                    }
                } else {
                    _error.value = "No se encontró la solicitud de amistad"
                }
            }.onFailure { exception ->
                Log.e(TAG, "Error getting friend requests", exception)
                _error.value = "Error al obtener solicitudes: ${exception.message}"
            }

            _isLoading.value = false
        }
    }

    /**
     * Rechaza una solicitud de amistad por userId del remitente.
     * Bug #8 - Corregido: Permite rechazar desde UserActionDialog
     */
    fun rejectFriendRequestByUserId(senderId: String) {
        viewModelScope.launch {
            _isLoading.value = true

            // Primero obtener las solicitudes para encontrar el requestId
            val requestsResult = friendRepository.getFriendRequests()
            requestsResult.onSuccess { requests ->
                val request = requests.find { it.senderId == senderId }
                
                if (request != null) {
                    val result = friendRepository.rejectFriendRequest(request.id)
                    result.onSuccess {
                        Log.d(TAG, "Friend request rejected from $senderId")
                        _successMessage.value = "Solicitud rechazada"
                        // Actualizar estado de amistad
                        _friendshipStatus.value = com.universidad.uniway.data.model.FriendshipStatus.REJECTED
                        // Recargar solicitudes
                        loadFriendRequests()
                    }.onFailure { exception ->
                        Log.e(TAG, "Error rejecting friend request", exception)
                        _error.value = "Error al rechazar solicitud: ${exception.message}"
                    }
                } else {
                    _error.value = "No se encontró la solicitud de amistad"
                }
            }.onFailure { exception ->
                Log.e(TAG, "Error getting friend requests", exception)
                _error.value = "Error al obtener solicitudes: ${exception.message}"
            }

            _isLoading.value = false
        }
    }

    /**
     * Cancela una solicitud de amistad enviada por userId del receptor.
     */
    fun cancelFriendRequestByUserId(receiverId: String) {
        viewModelScope.launch {
            _isLoading.value = true

            // Obtener solicitudes enviadas para encontrar el requestId
            val result = friendRepository.cancelFriendRequestByReceiverId(receiverId)
            result.onSuccess {
                Log.d(TAG, "Friend request canceled to $receiverId")
                _successMessage.value = "Solicitud cancelada"
                // Actualizar estado de amistad
                _friendshipStatus.value = com.universidad.uniway.data.model.FriendshipStatus.NONE
            }.onFailure { exception ->
                Log.e(TAG, "Error canceling friend request", exception)
                _error.value = "Error al cancelar solicitud: ${exception.message}"
            }

            _isLoading.value = false
        }
    }
    
    /**
     * Limpia los recursos del ViewModel, incluyendo el listener de WebSocket
     */
    override fun onCleared() {
        super.onCleared()
        webSocketManager?.removeFriendRequestAcceptedListener(friendRequestAcceptedListener)
        Log.d(TAG, "WebSocket listener unregistered")
    }
}
