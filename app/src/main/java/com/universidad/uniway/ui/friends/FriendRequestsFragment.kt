package com.universidad.uniway.ui.friends

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.snackbar.Snackbar
import com.universidad.uniway.databinding.FragmentFriendRequestsBinding

/**
 * Fragment que muestra las solicitudes de amistad pendientes.
 * Requirements: 2.1, 2.2, 2.3, 2.4, 2.5, 2.6
 */
class FriendRequestsFragment : Fragment() {

    private var _binding: FragmentFriendRequestsBinding? = null
    private val binding get() = _binding!!

    // Shared ViewModel con el parent fragment usando requireParentFragment()
    private val viewModel: FriendsViewModel by lazy {
        ViewModelProvider(
            requireActivity(),
            ViewModelProvider.AndroidViewModelFactory.getInstance(requireActivity().application)
        )[FriendsViewModel::class.java]
    }

    private lateinit var requestAdapter: FriendRequestAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFriendRequestsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        observeViewModel()
    }

    /**
     * Configura el RecyclerView de solicitudes.
     * Requirement 2.2, 2.6
     */
    private fun setupRecyclerView() {
        requestAdapter = FriendRequestAdapter(
            onAcceptClick = { request ->
                showAcceptDialog(request)
            },
            onRejectClick = { request ->
                showRejectDialog(request)
            }
        )

        binding.recyclerViewRequests.adapter = requestAdapter
    }

    /**
     * Observa los cambios en el ViewModel.
     */
    private fun observeViewModel() {
        // Observar solicitudes de amistad (Requirement 2.2)
        viewModel.friendRequests.observe(viewLifecycleOwner) { requests ->
            requestAdapter.submitList(requests)

            // Mostrar/ocultar empty state
            if (requests.isEmpty()) {
                binding.layoutEmptyState.visibility = View.VISIBLE
                binding.recyclerViewRequests.visibility = View.GONE
            } else {
                binding.layoutEmptyState.visibility = View.GONE
                binding.recyclerViewRequests.visibility = View.VISIBLE
            }
        }

        // Observar estado de carga
        viewModel.isLoadingRequests.observe(viewLifecycleOwner) { isLoading ->
            binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        }

        // Observar errores
        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let {
                Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG)
                    .setAction("Reintentar") {
                        viewModel.loadFriendRequests()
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
     * Muestra diálogo de confirmación para aceptar solicitud.
     * Requirement 2.3
     */
    private fun showAcceptDialog(request: com.universidad.uniway.data.model.FriendRequest) {
        AlertDialog.Builder(requireContext())
            .setTitle("Aceptar solicitud")
            .setMessage("¿Deseas agregar a ${request.senderName} como amigo?")
            .setPositiveButton("Aceptar") { _, _ ->
                viewModel.acceptFriendRequest(request)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    /**
     * Muestra diálogo de confirmación para rechazar solicitud.
     * Requirement 2.4
     */
    private fun showRejectDialog(request: com.universidad.uniway.data.model.FriendRequest) {
        AlertDialog.Builder(requireContext())
            .setTitle("Rechazar solicitud")
            .setMessage("¿Estás seguro de que deseas rechazar la solicitud de ${request.senderName}?")
            .setPositiveButton("Rechazar") { _, _ ->
                viewModel.rejectFriendRequest(request)
            }
            .setNegativeButton("Cancelar", null)
            .setNeutralButton("Ignorar") { _, _ ->
                // Requirement 2.5: Ignorar solicitud
                viewModel.ignoreFriendRequest(request)
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        fun newInstance() = FriendRequestsFragment()
    }
}
