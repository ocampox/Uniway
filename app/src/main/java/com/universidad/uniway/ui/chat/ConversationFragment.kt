package com.universidad.uniway.ui.chat

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import com.universidad.uniway.databinding.FragmentConversationBinding
import com.universidad.uniway.util.HapticFeedbackHelper
import com.universidad.uniway.util.PrefetchingLinearLayoutManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Fragment para la pantalla de conversación individual con un amigo.
 * Requirements: 5.6, 6.1, 14.7
 */
class ConversationFragment : Fragment() {

    private var _binding: FragmentConversationBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var viewModel: ConversationViewModel
    private lateinit var messageAdapter: MessageAdapter
    
    // ID del usuario actual - obtener desde TokenManager
    private val currentUserId: String by lazy {
        com.universidad.uniway.network.TokenManager(requireContext()).getUserId().orEmpty()
    }
    
    // Control de scroll
    private var isNearBottom = true
    private var isLoadingMore = false
    
    // Control de typing
    private var typingJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    
    // Arguments
    private lateinit var friendId: String
    private lateinit var friendName: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Obtener argumentos (en producción vendrían de Safe Args)
        friendId = arguments?.getString("friendId") ?: ""
        friendName = arguments?.getString("friendName") ?: "Amigo"
        
        // Crear ViewModel con factory
        val factory = ConversationViewModelFactory(
            requireActivity().application,
            friendId,
            friendName
        )
        viewModel = ViewModelProvider(this, factory)[ConversationViewModel::class.java]
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentConversationBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupToolbar()
        setupRecyclerView()
        setupInputField()
        setupSendButton()
        setupScrollToBottomFab()
        observeViewModel()
    }

    /**
     * Configura la toolbar con información del amigo.
     */
    private fun setupToolbar() {
        binding.textViewFriendName.text = friendName
        
        binding.buttonBack.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }
        
        binding.buttonOptions.setOnClickListener {
            // TODO: Mostrar menú de opciones (bloquear, eliminar conversación, etc)
            Snackbar.make(binding.root, "Opciones próximamente", Snackbar.LENGTH_SHORT).show()
        }
    }

    /**
     * Configura el RecyclerView de mensajes con infinite scroll.
     * Requirements: 10.1, 10.2, 10.3, 10.5
     * Task 32.2: Optimizado con RecycledViewPool para mejor rendimiento
     */
    private fun setupRecyclerView() {
        messageAdapter = MessageAdapter(currentUserId) { message ->
            // Long click para opciones del mensaje
            if (message.status == com.universidad.uniway.data.model.MessageStatus.ERROR) {
                showRetryDialog(message.id)
            }
        }
        
        val layoutManager = PrefetchingLinearLayoutManager(requireContext()).apply {
            stackFromEnd = true  // Los mensajes nuevos aparecen abajo
        }
        
        binding.recyclerViewMessages.apply {
            this.layoutManager = layoutManager
            adapter = messageAdapter
            setHasFixedSize(false)
            
            // Task 32.2: Configurar pool de ViewHolders reciclados
            setItemViewCacheSize(20) // Cache para 20 mensajes fuera de pantalla
            recycledViewPool.setMaxRecycledViews(1, 15) // 15 ViewHolders para mensajes enviados
            recycledViewPool.setMaxRecycledViews(2, 15) // 15 ViewHolders para mensajes recibidos
            
            // Listener para infinite scroll (Task 24.8)
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    super.onScrolled(recyclerView, dx, dy)
                    
                    // Verificar si está cerca del bottom para auto-scroll
                    val lastVisiblePosition = layoutManager.findLastVisibleItemPosition()
                    val totalItems = messageAdapter.itemCount
                    isNearBottom = (totalItems - lastVisiblePosition) <= 3
                    
                    // Mostrar/ocultar FAB según posición (Requirement 14.6)
                    if (isNearBottom) {
                        binding.fabScrollToBottom.hide()
                    } else if (totalItems > 10) {
                        binding.fabScrollToBottom.show()
                    }
                    
                    // Cargar más mensajes al llegar arriba (Requirement 10.2)
                    val firstVisiblePosition = layoutManager.findFirstVisibleItemPosition()
                    if (firstVisiblePosition == 0 && !isLoadingMore && dy < 0) {
                        loadMoreMessages()
                    }
                }
            })
        }
    }

    /**
     * Configura el campo de texto con typing indicators.
     * Requirements: 8.1, 8.4, 14.7
     */
    private fun setupInputField() {
        // TextWatcher para typing indicator (Requirement 8.1)
        binding.editTextMessage.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val hasText = !s.isNullOrBlank()
                
                if (hasText) {
                    // Usuario está escribiendo
                    viewModel.onUserTyping()
                    scheduleStopTyping()
                } else {
                    // Usuario borró todo el texto (Requirement 8.4)
                    viewModel.onUserStoppedTyping()
                    typingJob?.cancel()
                }
            }
            
            override fun afterTextChanged(s: Editable?) {}
        })
        
        // IME action para enviar con teclado (Requirement 14.7)
        binding.editTextMessage.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage()
                true
            } else {
                false
            }
        }
    }

    /**
     * Programa el evento "dejó de escribir" después de 3 segundos de inactividad.
     * Requirement 8.3
     */
    private fun scheduleStopTyping() {
        typingJob?.cancel()
        typingJob = scope.launch {
            delay(3000) // 3 segundos
            viewModel.onUserStoppedTyping()
        }
    }

    /**
     * Configura el botón de envío.
     * Requirements: 6.1
     * Task 33.5: Con haptic feedback
     */
    private fun setupSendButton() {
        binding.buttonSend.setOnClickListener {
            HapticFeedbackHelper.performHeavyClick(it) // Task 33.5
            sendMessage()
        }
    }

    /**
     * Envía el mensaje escrito.
     * Requirements: 6.1, 6.3
     */
    private fun sendMessage() {
        val content = binding.editTextMessage.text?.toString() ?: ""
        
        if (content.isBlank()) {
            Snackbar.make(binding.root, "Escribe un mensaje", Snackbar.LENGTH_SHORT).show()
            return
        }
        
        viewModel.sendMessage(content)
        binding.editTextMessage.text?.clear()
    }

    /**
     * Configura el FAB de scroll to bottom.
     * Requirement 14.6
     * Task 33.4: Con haptic feedback
     */
    private fun setupScrollToBottomFab() {
        binding.fabScrollToBottom.setOnClickListener {
            HapticFeedbackHelper.performClick(it) // Task 33.4
            scrollToBottom(smooth = true)
        }
        binding.fabScrollToBottom.hide() // Inicialmente oculto
    }

    /**
     * Observa los cambios en el ViewModel.
     * Requirements: 6.5, 7.5, 8.2, 14.5
     */
    private fun observeViewModel() {
        // Observar mensajes (Requirement 6.2, 6.5)
        viewModel.messages.observe(viewLifecycleOwner) { messages ->
            val previousCount = messageAdapter.itemCount
            messageAdapter.submitList(messages) {
                // Callback después de que DiffUtil termine
                
                // Auto-scroll si es un mensaje nuevo y está cerca del bottom
                // (Requirement 14.5)
                if (messages.size > previousCount && isNearBottom) {
                    scrollToBottom(smooth = true)
                }
            }
            
            // Mostrar/ocultar empty state
            if (messages.isEmpty()) {
                binding.layoutEmptyState.visibility = View.VISIBLE
                binding.recyclerViewMessages.visibility = View.GONE
            } else {
                binding.layoutEmptyState.visibility = View.GONE
                binding.recyclerViewMessages.visibility = View.VISIBLE
            }
        }
        
        // Observar estado de carga
        viewModel.isLoading.observe(viewLifecycleOwner) { _ ->
            // Loading general (no afecta el RecyclerView)
        }
        
        // Observar loading more (Requirement 10.3)
        viewModel.isLoadingMore.observe(viewLifecycleOwner) { loading ->
            isLoadingMore = loading
            binding.progressBarLoadingMore.visibility = if (loading) View.VISIBLE else View.GONE
        }
        
        // Observar errores
        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let {
                Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG)
                    .setAction("Reintentar") {
                        // Recargar mensajes
                    }
                    .show()
                viewModel.clearError()
            }
        }
        
        // Observar mensaje enviado exitosamente
        viewModel.messageSent.observe(viewLifecycleOwner) { sent ->
            if (sent) {
                // Mensaje enviado, el observer de messages ya hará scroll
                viewModel.resetMessageSent()
            }
        }
        
        // Observar si el amigo está escribiendo (Requirement 8.2)
        viewModel.friendIsTyping.observe(viewLifecycleOwner) { isTyping ->
            binding.textViewStatus.text = if (isTyping) {
                "Escribiendo..."
            } else {
                "En línea" // TODO: Obtener estado real del amigo
            }
        }
        
        // Observar scroll to bottom trigger
        viewModel.scrollToBottom.observe(viewLifecycleOwner) { shouldScroll ->
            if (shouldScroll) {
                scrollToBottom(smooth = true)
                viewModel.resetScrollToBottom()
            }
        }
    }

    /**
     * Carga más mensajes antiguos (paginación).
     * Requirements: 10.1, 10.2
     */
    private fun loadMoreMessages() {
        if (isLoadingMore) return
        
        val firstVisiblePosition = (binding.recyclerViewMessages.layoutManager as? LinearLayoutManager)
            ?.findFirstVisibleItemPosition() ?: 0
        
        // Guardar posición antes de cargar
        val firstVisibleItemId = messageAdapter.currentList.getOrNull(firstVisiblePosition)?.id
        
        viewModel.loadMoreMessages()
        
        // Después de cargar, restaurar posición (Requirement 10.5)
        if (firstVisibleItemId != null) {
            binding.recyclerViewMessages.post {
                val newPosition = messageAdapter.currentList.indexOfFirst { it.id == firstVisibleItemId }
                if (newPosition >= 0) {
                    (binding.recyclerViewMessages.layoutManager as? LinearLayoutManager)
                        ?.scrollToPositionWithOffset(newPosition, 0)
                }
            }
        }
    }

    /**
     * Hace scroll al final de la conversación.
     * Requirements: 14.5, 14.6
     */
    private fun scrollToBottom(smooth: Boolean = false) {
        val position = messageAdapter.itemCount - 1
        if (position >= 0) {
            if (smooth) {
                binding.recyclerViewMessages.smoothScrollToPosition(position)
            } else {
                binding.recyclerViewMessages.scrollToPosition(position)
            }
        }
    }

    /**
     * Muestra un diálogo para reintentar un mensaje fallido.
     * Requirement 6.3
     */
    private fun showRetryDialog(messageId: String) {
        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle("Reenviar mensaje")
            .setMessage("¿Quieres intentar enviar este mensaje de nuevo?")
            .setPositiveButton("Reenviar") { _, _ ->
                viewModel.retryMessage(messageId)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        typingJob?.cancel()
        scope.cancel() // Cancelar todas las coroutines
        _binding = null
    }
}

/**
 * Factory para crear ConversationViewModel con parámetros.
 */
class ConversationViewModelFactory(
    private val application: android.app.Application,
    private val friendId: String,
    private val friendName: String
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ConversationViewModel::class.java)) {
            return ConversationViewModel(application, friendId, friendName) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
