package com.universidad.uniway.ui.friends

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import com.universidad.uniway.databinding.FragmentFriendRequestsBinding

/**
 * Fragment que muestra las solicitudes de amistad pendientes (recibidas y enviadas).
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

    private lateinit var receivedRequestAdapter: FriendRequestAdapter
    private lateinit var sentRequestAdapter: SentFriendRequestAdapter
    
    private var currentTab = 0 // 0 = Recibidas, 1 = Enviadas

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

        setupTabs()
        setupRecyclerView()
        observeViewModel()
    }

    /**
     * Configura las pestañas para recibidas/enviadas
     */
    private fun setupTabs() {
        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                currentTab = tab?.position ?: 0
                updateRecyclerViewForTab()
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })
    }

    /**
     * Configura el RecyclerView de solicitudes.
     * Requirement 2.2, 2.6
     */
    private fun setupRecyclerView() {
        receivedRequestAdapter = FriendRequestAdapter(
            onAcceptClick = { request ->
                showAcceptDialog(request)
            },
            onRejectClick = { request ->
                showRejectDialog(request)
            }
        )

        sentRequestAdapter = SentFriendRequestAdapter(
            onCancelClick = { request ->
                showCancelDialog(request)
            }
        )

        // Inicialmente mostrar solicitudes recibidas
        binding.recyclerViewRequests.adapter = receivedRequestAdapter
    }

    /**
     * Actualiza el adapter del RecyclerView según la pestaña seleccionada
     */
    private fun updateRecyclerViewForTab() {
        when (currentTab) {
            0 -> { // Recibidas
                binding.recyclerViewRequests.adapter = receivedRequestAdapter
                val requests = viewModel.friendRequests.value ?: emptyList()
                receivedRequestAdapter.submitList(requests)
                updateEmptyState(requests.isEmpty(), "recibidas")
            }
            1 -> { // Enviadas
                binding.recyclerViewRequests.adapter = sentRequestAdapter
                val requests = viewModel.sentFriendRequests.value ?: emptyList()
                sentRequestAdapter.submitList(requests)
                updateEmptyState(requests.isEmpty(), "enviadas")
            }
        }
    }

    /**
     * Observa los cambios en el ViewModel.
     */
    private fun observeViewModel() {
        // Observar solicitudes recibidas (Requirement 2.2)
        viewModel.friendRequests.observe(viewLifecycleOwner) { requests ->
            if (currentTab == 0) {
                receivedRequestAdapter.submitList(requests)
                updateEmptyState(requests.isEmpty(), "recibidas")
            }
        }

        // Observar solicitudes enviadas
        viewModel.sentFriendRequests.observe(viewLifecycleOwner) { requests ->
            if (currentTab == 1) {
                sentRequestAdapter.submitList(requests)
                updateEmptyState(requests.isEmpty(), "enviadas")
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
                        viewModel.loadSentFriendRequests()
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
     * Actualiza el estado vacío según las solicitudes
     */
    private fun updateEmptyState(isEmpty: Boolean, type: String) {
        if (isEmpty) {
            binding.layoutEmptyState.visibility = View.VISIBLE
            binding.recyclerViewRequests.visibility = View.GONE
            
            binding.textViewEmptyTitle.text = when (type) {
                "recibidas" -> "No tienes solicitudes pendientes"
                "enviadas" -> "No has enviado solicitudes"
                else -> "No hay solicitudes"
            }
            
            binding.textViewEmptyMessage.text = when (type) {
                "recibidas" -> "Cuando recibas solicitudes de amistad\naparecerán aquí"
                "enviadas" -> "Las solicitudes que envíes\naparecerán aquí"
                else -> ""
            }
        } else {
            binding.layoutEmptyState.visibility = View.GONE
            binding.recyclerViewRequests.visibility = View.VISIBLE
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

    /**
     * Muestra diálogo de confirmación para cancelar solicitud enviada.
     */
    private fun showCancelDialog(request: com.universidad.uniway.data.model.FriendRequest) {
        AlertDialog.Builder(requireContext())
            .setTitle("Cancelar solicitud")
            .setMessage("¿Estás seguro de que deseas cancelar la solicitud enviada a ${request.receiverName}?")
            .setPositiveButton("Cancelar solicitud") { _, _ ->
                viewModel.cancelFriendRequest(request)
            }
            .setNegativeButton("No", null)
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
