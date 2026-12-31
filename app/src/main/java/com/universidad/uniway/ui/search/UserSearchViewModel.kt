package com.universidad.uniway.ui.search

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.universidad.uniway.data.repository.FriendRepository
import com.universidad.uniway.data.repository.UserSearchRepository
import com.universidad.uniway.data.repository.UserSearchResult
import com.universidad.uniway.network.ApiClient
import com.universidad.uniway.network.TokenManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * ViewModel para la búsqueda de usuarios con debouncing.
 * Requirements: 4.1, 4.2, 4.3
 */
class UserSearchViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "UserSearchViewModel"
        private const val DEBOUNCE_DELAY_MS = 500L // Requirement 4.3
        private const val MIN_QUERY_LENGTH = 3 // Requirement 4.2
    }

    // Repositories
    private val userSearchRepository: UserSearchRepository
    private val friendRepository: FriendRepository
    private val tokenManager = TokenManager(application)

    // LiveData para resultados de búsqueda
    private val _searchResults = MutableLiveData<List<UserSearchResult>>()
    val searchResults: LiveData<List<UserSearchResult>> = _searchResults

    // LiveData para estados de UI
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _successMessage = MutableLiveData<String?>()
    val successMessage: LiveData<String?> = _successMessage

    private val _showEmptyState = MutableLiveData<Boolean>()
    val showEmptyState: LiveData<Boolean> = _showEmptyState

    // Query actual y filtro de programa
    private var currentQuery: String = ""
    private var currentProgramFilter: String? = null

    // Job para manejo de debounce
    private var searchJob: Job? = null

    init {
        val token = tokenManager.getToken().orEmpty()
        val currentUserId = tokenManager.getUserId().orEmpty()

        userSearchRepository = UserSearchRepository(
            apiService = ApiClient.apiService,
            token = token,
            currentUserId = currentUserId
        )

        friendRepository = FriendRepository(
            apiService = ApiClient.apiService,
            token = token,
            currentUserId = currentUserId
        )
    }

    /**
     * Busca usuarios con debounce de 500ms.
     * Requirements: 4.1, 4.2, 4.3
     */
    fun searchUsers(query: String) {
        currentQuery = query.trim()

        // Cancelar búsqueda anterior
        searchJob?.cancel()

        // Si la query es muy corta, limpiar resultados
        if (currentQuery.length < MIN_QUERY_LENGTH) {
            _searchResults.value = emptyList()
            _showEmptyState.value = false
            return
        }

        // Aplicar debounce (Requirement 4.3: 500ms)
        searchJob = viewModelScope.launch {
            delay(DEBOUNCE_DELAY_MS)
            performSearch()
        }
    }

    /**
     * Ejecuta la búsqueda real.
     */
    private fun performSearch() {
        viewModelScope.launch {
            _isLoading.value = true
            _showEmptyState.value = false

            val result = userSearchRepository.searchUsers(
                query = currentQuery,
                program = currentProgramFilter
            )

            result.onSuccess { results ->
                Log.d(TAG, "Search found ${results.size} results for: $currentQuery")
                _searchResults.value = results

                // Mostrar empty state si no hay resultados (Requirement 4.6)
                _showEmptyState.value = results.isEmpty()
            }.onFailure { exception ->
                Log.e(TAG, "Error searching users", exception)
                _error.value = exception.message ?: "Error al buscar usuarios"
                _searchResults.value = emptyList()
                _showEmptyState.value = false
            }

            _isLoading.value = false
        }
    }

    /**
     * Aplica filtro por programa académico.
     * Requirement 4.5
     */
    fun filterByProgram(program: String?) {
        currentProgramFilter = program?.takeIf { it.isNotBlank() && it != "Todos" }

        // Volver a buscar con el nuevo filtro si hay query activa
        if (currentQuery.length >= MIN_QUERY_LENGTH) {
            searchJob?.cancel()
            performSearch()
        }
    }

    /**
     * Envía solicitud de amistad a un usuario.
     * Requirement 1.3
     */
    fun sendFriendRequest(user: UserSearchResult) {
        viewModelScope.launch {
            _isLoading.value = true

            val result = friendRepository.sendFriendRequest(user.id)

            result.onSuccess {
                Log.d(TAG, "Friend request sent to: ${user.id}")
                _successMessage.value = "Solicitud enviada a ${user.fullName}"

                // Actualizar el estado del usuario en la lista
                updateUserInList(user.id)
            }.onFailure { exception ->
                Log.e(TAG, "Error sending friend request", exception)
                _error.value = "Error al enviar solicitud: ${exception.message}"
            }

            _isLoading.value = false
        }
    }

    /**
     * Acepta una solicitud de amistad recibida.
     * Requirement 2.3
     */
    fun acceptFriendRequest(user: UserSearchResult) {
        viewModelScope.launch {
            _isLoading.value = true

            // Primero necesitamos obtener el ID de la solicitud
            // Por simplicidad, usaremos el friendRepository directamente
            val requestsResult = friendRepository.getFriendRequests()

            requestsResult.onSuccess { requests ->
                val request = requests.find { it.senderId == user.id }

                if (request != null) {
                    val result = friendRepository.acceptFriendRequest(request.id)

                    result.onSuccess {
                        Log.d(TAG, "Friend request accepted from: ${user.id}")
                        _successMessage.value = "Ahora eres amigo de ${user.fullName}"

                        // Actualizar el estado del usuario en la lista
                        updateUserInList(user.id)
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
     * Actualiza el estado de un usuario específico en la lista de resultados.
     */
    private fun updateUserInList(@Suppress("UNUSED_PARAMETER") userId: String) {
        // Reejecutar la búsqueda para obtener estados actualizados
        if (currentQuery.length >= MIN_QUERY_LENGTH) {
            performSearch()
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
     * Limpia los resultados de búsqueda.
     */
    fun clearResults() {
        currentQuery = ""
        currentProgramFilter = null
        _searchResults.value = emptyList()
        _showEmptyState.value = false
        searchJob?.cancel()
    }
}
