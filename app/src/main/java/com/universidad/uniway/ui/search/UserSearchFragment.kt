package com.universidad.uniway.ui.search

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.core.os.bundleOf
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.universidad.uniway.R
import com.universidad.uniway.data.model.FriendshipStatus
import com.universidad.uniway.databinding.FragmentUserSearchBinding

/**
 * Fragment para búsqueda de usuarios con barra de búsqueda y filtros.
 * Requirements: 4.1, 4.2, 4.5, 4.6
 */
class UserSearchFragment : Fragment() {

    private var _binding: FragmentUserSearchBinding? = null
    private val binding get() = _binding!!

    private val viewModel: UserSearchViewModel by viewModels()

    private lateinit var userSearchAdapter: UserSearchAdapter

    // Lista de programas académicos para el filtro
    private val academicPrograms = listOf(
        "Todos",
        "Ingeniería de Sistemas",
        "Ingeniería Civil",
        "Ingeniería Industrial",
        "Arquitectura",
        "Medicina",
        "Derecho",
        "Administración de Empresas",
        "Contaduría Pública",
        "Psicología",
        "Comunicación Social"
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentUserSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupToolbar()
        setupRecyclerView()
        setupSearchBar()
        setupProgramFilter()
        observeViewModel()
    }

    /**
     * Configura la toolbar con botón de retroceso.
     */
    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }
    }

    /**
     * Configura el RecyclerView de resultados.
     * Requirement 4.4
     */
    private fun setupRecyclerView() {
        userSearchAdapter = UserSearchAdapter(
            onUserClick = { user ->
                // TODO: Navegar al perfil del usuario
                Snackbar.make(binding.root, "Ver perfil de ${user.fullName}", Snackbar.LENGTH_SHORT).show()
            },
            onActionClick = { user ->
                handleActionClick(user)
            }
        )

        binding.recyclerViewResults.adapter = userSearchAdapter
    }

    /**
     * Configura la barra de búsqueda con debouncing.
     * Requirements: 4.1, 4.2, 4.3
     */
    private fun setupSearchBar() {
        binding.editTextSearch.addTextChangedListener { text ->
            val query = text?.toString() ?: ""
            viewModel.searchUsers(query)

            // Actualizar texto informativo
            if (query.length < 3) {
                binding.textViewResultInfo.text = "Escribe al menos 3 caracteres para buscar"
            }
        }
    }

    /**
     * Configura el dropdown de filtro por programa.
     * Requirement 4.5
     */
    private fun setupProgramFilter() {
        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_dropdown_item_1line,
            academicPrograms
        )

        binding.autoCompleteProgram.setAdapter(adapter)
        binding.autoCompleteProgram.setText("Todos", false)

        binding.autoCompleteProgram.setOnItemClickListener { _, _, position, _ ->
            val selectedProgram = academicPrograms[position]
            viewModel.filterByProgram(if (selectedProgram == "Todos") null else selectedProgram)
        }
    }

    /**
     * Observa los cambios en el ViewModel.
     */
    private fun observeViewModel() {
        // Observar resultados de búsqueda
        viewModel.searchResults.observe(viewLifecycleOwner) { results ->
            userSearchAdapter.submitList(results)

            // Actualizar texto informativo
            if (results.isNotEmpty()) {
                binding.textViewResultInfo.text = "${results.size} ${if (results.size == 1) "resultado encontrado" else "resultados encontrados"}"
            }

            // Mostrar/ocultar RecyclerView
            if (results.isNotEmpty()) {
                binding.recyclerViewResults.visibility = View.VISIBLE
            } else {
                binding.recyclerViewResults.visibility = View.GONE
            }
        }

        // Observar estado de carga
        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        }

        // Observar empty state (Requirement 4.6)
        viewModel.showEmptyState.observe(viewLifecycleOwner) { showEmpty ->
            if (showEmpty) {
                binding.layoutEmptyState.visibility = View.VISIBLE
                binding.textViewEmptyTitle.text = "No se encontraron usuarios"
                binding.textViewEmptySubtitle.text = "Intenta con otro nombre o programa"
            } else {
                binding.layoutEmptyState.visibility = View.GONE
            }
        }

        // Observar errores
        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let {
                Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG)
                    .setAction("Reintentar") {
                        // Reintentar búsqueda
                        val query = binding.editTextSearch.text?.toString() ?: ""
                        if (query.length >= 3) {
                            viewModel.searchUsers(query)
                        }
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
     * Maneja el click en el botón de acción según el estado de amistad.
     * Requirements: 1.3, 2.3
     * Bug #7 - Corregido: Ahora usa AddFriendDialog como alternativa visual
     */
    private fun handleActionClick(user: com.universidad.uniway.data.repository.UserSearchResult) {
        when (user.friendshipStatus) {
            FriendshipStatus.NONE, FriendshipStatus.PENDING_RECEIVED -> {
                // Mostrar AddFriendDialog para una experiencia más visual
                val dialog = com.universidad.uniway.ui.dialogs.AddFriendDialog.newInstance(
                    userId = user.id,
                    userName = user.fullName,
                    userProgram = user.program,
                    userProfileUrl = null,
                    friendshipStatus = user.friendshipStatus
                ) { success ->
                    if (success) {
                        // Recargar resultados de búsqueda después de enviar/aceptar solicitud
                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                            val query = binding.editTextSearch.text?.toString() ?: ""
                            if (query.length >= 3) {
                                viewModel.searchUsers(query)
                            }
                        }, 500)
                    }
                }
                dialog.show(childFragmentManager, "AddFriendDialog")
            }
            FriendshipStatus.FRIENDS -> {
                // Navegar a la conversación
                try {
                    findNavController().navigate(
                        R.id.nav_conversation,
                        bundleOf(
                            "friendId" to user.id,
                            "friendName" to user.fullName
                        )
                    )
                } catch (e: Exception) {
                    Snackbar.make(binding.root, "Error al abrir chat: ${e.message}", Snackbar.LENGTH_SHORT).show()
                }
            }
            else -> {
                // Para PENDING_SENT y otros estados, mostrar un mensaje
                Snackbar.make(
                    binding.root, 
                    "Solicitud ya enviada a ${user.fullName}", 
                    Snackbar.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        viewModel.clearResults()
        _binding = null
    }
}
