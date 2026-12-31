package com.universidad.uniway.ui.friends

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.universidad.uniway.R
import com.universidad.uniway.databinding.FragmentFriendsListBinding

/**
 * Fragment que muestra la lista de amigos del usuario.
 * Requirements: 3.1, 3.2, 3.3, 3.5, 3.6
 */
class FriendsListFragment : Fragment() {

    private var _binding: FragmentFriendsListBinding? = null
    private val binding get() = _binding!!

    // Shared ViewModel con el parent fragment usando requireParentFragment()
    private val viewModel: FriendsViewModel by lazy {
        ViewModelProvider(
            requireActivity(),
            ViewModelProvider.AndroidViewModelFactory.getInstance(requireActivity().application)
        )[FriendsViewModel::class.java]
    }

    private lateinit var friendAdapter: FriendAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFriendsListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupSearchBar()
        observeViewModel()
    }

    /**
     * Configura el RecyclerView de amigos.
     * Requirement 3.1, 3.2
     */
    private fun setupRecyclerView() {
        friendAdapter = FriendAdapter(
            onFriendClick = { friend ->
                // Click simple abre la conversación directa con el amigo
                navigateToConversation(friend.id, friend.fullName)
            },
            onSendMessageClick = { friend ->
                // Navegar a conversación con el amigo (Requirement 3.3, 5.1)
                navigateToConversation(friend.id, friend.fullName)
            },
            onViewProfileClick = { friend ->
                // TODO: Navegar al perfil del amigo
                Snackbar.make(binding.root, "Ver perfil de ${friend.fullName}", Snackbar.LENGTH_SHORT).show()
            },
            onDeleteFriendClick = { friend ->
                showDeleteFriendDialog(friend)
            }
        )

        binding.recyclerViewFriends.adapter = friendAdapter
    }

    /**
     * Navega a la pantalla de conversación con un amigo.
     * Requirements: 3.3, 5.1
     */
    private fun navigateToConversation(friendId: String, friendName: String) {
        try {
            val bundle = Bundle().apply {
                putString("friendId", friendId)
                putString("friendName", friendName)
            }
            findNavController().navigate(R.id.action_friends_to_conversation, bundle)
        } catch (e: Exception) {
            Snackbar.make(binding.root, "Error al abrir conversación", Snackbar.LENGTH_SHORT).show()
        }
    }

    /**
     * Configura la barra de búsqueda.
     * Requirement 3.5
     */
    private fun setupSearchBar() {
        binding.editTextSearch.addTextChangedListener { text ->
            viewModel.searchFriends(text?.toString() ?: "")
        }
    }

    /**
     * Observa los cambios en el ViewModel.
     */
    private fun observeViewModel() {
        // Observar lista de amigos filtrada (Requirement 3.5)
        viewModel.filteredFriends.observe(viewLifecycleOwner) { friends ->
            friendAdapter.submitList(friends)

            // Actualizar contador (Requirement 3.7)
            updateFriendCount(viewModel.friends.value?.size ?: 0, friends.size)

            // Mostrar/ocultar empty state (Requirement 3.6)
            if (friends.isEmpty() && binding.editTextSearch.text.isNullOrBlank()) {
                binding.layoutEmptyState.visibility = View.VISIBLE
                binding.recyclerViewFriends.visibility = View.GONE
            } else {
                binding.layoutEmptyState.visibility = View.GONE
                binding.recyclerViewFriends.visibility = View.VISIBLE
            }
        }

        // Observar estado de carga
        viewModel.isLoadingFriends.observe(viewLifecycleOwner) { isLoading ->
            binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        }

        // Observar errores
        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let {
                Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG)
                    .setAction("Reintentar") {
                        viewModel.loadFriends()
                    }
                    .show()
                viewModel.clearError()
            }
        }

        // Observar mensajes de éxito
        viewModel.successMessage.observe(viewLifecycleOwner) { message ->
            message?.let {
                Snackbar.make(binding.root, it, Snackbar.LENGTH_SHORT).show()
                viewModel.clearSuccessMessage()
            }
        }
    }

    /**
     * Actualiza el texto del contador de amigos.
     * Requirement 3.7
     */
    private fun updateFriendCount(total: Int, filtered: Int) {
        binding.textViewFriendCount.text = if (total == filtered) {
            "$total ${if (total == 1) "amigo" else "amigos"}"
        } else {
            "$filtered de $total ${if (total == 1) "amigo" else "amigos"}"
        }
    }

    /**
     * Muestra las opciones disponibles para un amigo.
     * Requirement 3.3
     */
    private fun showFriendOptions(@Suppress("UNUSED_PARAMETER") friend: com.universidad.uniway.data.model.Friend) {
        // Las opciones se muestran desde el PopupMenu en el adapter
        // Este método es placeholder para click directo en el item
    }

    /**
     * Muestra diálogo de confirmación para eliminar amigo.
     * Requirement 3.4
     */
    private fun showDeleteFriendDialog(friend: com.universidad.uniway.data.model.Friend) {
        AlertDialog.Builder(requireContext())
            .setTitle("Eliminar amigo")
            .setMessage("¿Estás seguro de que deseas eliminar a ${friend.fullName} de tus amigos?")
            .setPositiveButton("Eliminar") { _, _ ->
                viewModel.removeFriend(friend)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        fun newInstance() = FriendsListFragment()
    }
}
