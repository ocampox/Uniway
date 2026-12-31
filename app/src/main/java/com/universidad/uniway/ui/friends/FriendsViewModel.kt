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
import kotlinx.coroutines.launch

/**
 * ViewModel para la pantalla de amigos y solicitudes.
 * Requirements: 2.2, 2.3, 2.4, 3.1
 */
class FriendsViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "FriendsViewModel"
    }

    // Repository
    private val friendRepository: FriendRepository
    private val tokenManager = TokenManager(application)

    // LiveData para amigos
    private val _friends = MutableLiveData<List<Friend>>()
    val friends: LiveData<List<Friend>> = _friends

    private val _filteredFriends = MutableLiveData<List<Friend>>()
    val filteredFriends: LiveData<List<Friend>> = _filteredFriends

    // LiveData para solicitudes de amistad
    private val _friendRequests = MutableLiveData<List<FriendRequest>>()
    val friendRequests: LiveData<List<FriendRequest>> = _friendRequests

    // LiveData para contador de solicitudes pendientes (Requirement 2.1)
    private val _pendingRequestCount = MutableLiveData<Int>()
    val pendingRequestCount: LiveData<Int> = _pendingRequestCount

    // LiveData para estados de UI
    private val _isLoadingFriends = MutableLiveData<Boolean>()
    val isLoadingFriends: LiveData<Boolean> = _isLoadingFriends

    private val _isLoadingRequests = MutableLiveData<Boolean>()
    val isLoadingRequests: LiveData<Boolean> = _isLoadingRequests

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _successMessage = MutableLiveData<String?>()
    val successMessage: LiveData<String?> = _successMessage

    // Query de búsqueda (Requirement 3.5)
    private var currentSearchQuery: String = ""

    init {
        val token = tokenManager.getToken().orEmpty()
        val currentUserId = tokenManager.getUserId().orEmpty()
        friendRepository = FriendRepository(
            apiService = ApiClient.apiService,
            token = token,
            currentUserId = currentUserId
        )

        // Cargar datos iniciales
        loadFriends()
        loadFriendRequests()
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
    }
}
