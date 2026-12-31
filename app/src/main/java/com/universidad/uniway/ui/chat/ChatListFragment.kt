package com.universidad.uniway.ui.chat

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.universidad.uniway.R
import com.universidad.uniway.databinding.FragmentChatListBinding
import com.universidad.uniway.network.TokenManager

/**
 * Fragment para mostrar la lista de conversaciones activas.
 * Requirements: 7.1, 7.3, 7.6
 */
class ChatListFragment : Fragment() {

    private var _binding: FragmentChatListBinding? = null
    private val binding get() = _binding!!
    
    private val viewModel: ChatListViewModel by viewModels()
    private lateinit var adapter: ConversationAdapter
    
    private val currentUserId: String by lazy {
        TokenManager(requireContext()).getUserId().orEmpty()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentChatListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupRecyclerView()
        setupSwipeRefresh()
        setupFab()
        setupSwipeToDelete()
        observeViewModel()
    }

    /**
     * Configura el RecyclerView de conversaciones.
     * Requirements: 7.1, 15.4
     */
    private fun setupRecyclerView() {
        adapter = ConversationAdapter(currentUserId) { conversation ->
            // Navegar a la pantalla de conversación
            navigateToConversation(conversation.friendId, conversation.friendName)
        }
        
        binding.recyclerViewConversations.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@ChatListFragment.adapter
            setHasFixedSize(true)
        }
    }

    /**
     * Configura el SwipeRefreshLayout.
     */
    private fun setupSwipeRefresh() {
        binding.swipeRefreshLayout.setOnRefreshListener {
            viewModel.refreshConversations()
        }
    }

    /**
     * Configura el FAB para nuevo chat.
     */
    private fun setupFab() {
        binding.fabNewChat.setOnClickListener {
            // Navegar a la pantalla de selección de amigos
            navigateToFriendsList()
        }
    }

    /**
     * Configura swipe-to-delete en las conversaciones.
     * Requirements: 7.7, 7.8
     */
    private fun setupSwipeToDelete() {
        val itemTouchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            0,
            ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.adapterPosition
                val conversation = adapter.currentList[position]
                
                // Mostrar diálogo de confirmación
                showDeleteConfirmationDialog(conversation.friendId, conversation.friendName)
                
                // Restaurar el item (se eliminará solo si el usuario confirma)
                adapter.notifyItemChanged(position)
            }
        })
        
        itemTouchHelper.attachToRecyclerView(binding.recyclerViewConversations)
    }

    /**
     * Muestra un diálogo de confirmación antes de eliminar una conversación.
     * Requirements: 7.8
     */
    private fun showDeleteConfirmationDialog(friendId: String, friendName: String) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Eliminar conversación")
            .setMessage("¿Estás seguro de que quieres eliminar la conversación con $friendName? Esta acción no se puede deshacer.")
            .setPositiveButton("Eliminar") { _, _ ->
                viewModel.deleteConversation(friendId)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    /**
     * Observa los cambios en el ViewModel.
     * Requirements: 7.5 (actualización en tiempo real)
     */
    private fun observeViewModel() {
        // Observar conversaciones
        viewModel.conversations.observe(viewLifecycleOwner) { conversations ->
            adapter.submitList(conversations)
            
            // Mostrar/ocultar empty state (Requirement 7.6)
            if (conversations.isEmpty()) {
                binding.recyclerViewConversations.visibility = View.GONE
                binding.layoutEmptyState.visibility = View.VISIBLE
            } else {
                binding.recyclerViewConversations.visibility = View.VISIBLE
                binding.layoutEmptyState.visibility = View.GONE
            }
        }
        
        // Observar estado de carga
        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.swipeRefreshLayout.isRefreshing = isLoading
        }
        
        // Observar errores
        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let {
                Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG)
                    .setAction("Reintentar") {
                        viewModel.refreshConversations()
                    }
                    .show()
                viewModel.clearError()
            }
        }
        
        // Observar estado de conexión (Requirement 11.5)
        viewModel.connectionState.observe(viewLifecycleOwner) { state ->
            when (state) {
                ConnectionState.CONNECTING -> {
                    binding.cardConnectionStatus.visibility = View.VISIBLE
                    binding.textViewConnectionStatus.text = "Conectando..."
                    binding.progressBarConnection.visibility = View.VISIBLE
                }
                ConnectionState.CONNECTED -> {
                    binding.cardConnectionStatus.visibility = View.GONE
                }
                ConnectionState.DISCONNECTED -> {
                    binding.cardConnectionStatus.visibility = View.VISIBLE
                    binding.textViewConnectionStatus.text = "Desconectado - Reintentando..."
                    binding.progressBarConnection.visibility = View.VISIBLE
                }
                ConnectionState.ERROR -> {
                    binding.cardConnectionStatus.visibility = View.VISIBLE
                    binding.textViewConnectionStatus.text = "Error de conexión"
                    binding.progressBarConnection.visibility = View.GONE
                }
            }
        }
    }

    /**
     * Navega a la pantalla de conversación individual.
     * Requirements: 7.3
     */
    private fun navigateToConversation(friendId: String, friendName: String) {
        try {
            findNavController().navigate(
                R.id.nav_conversation,
                bundleOf(
                    "friendId" to friendId,
                    "friendName" to friendName
                )
            )
        } catch (e: Exception) {
            Snackbar.make(binding.root, "Error al abrir conversación: ${e.message}", Snackbar.LENGTH_SHORT).show()
        }
    }

    /**
     * Navega a la lista de amigos para iniciar un nuevo chat.
     */
    private fun navigateToFriendsList() {
        try {
            findNavController().navigate(R.id.nav_friends)
        } catch (e: Exception) {
            Snackbar.make(binding.root, "Error al abrir amigos: ${e.message}", Snackbar.LENGTH_SHORT).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
