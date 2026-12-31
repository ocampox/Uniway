package com.universidad.uniway.ui.friends

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.google.android.material.badge.BadgeDrawable
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayoutMediator
import com.universidad.uniway.R
import com.universidad.uniway.databinding.FragmentFriendsBinding

/**
 * Fragment principal para la pantalla de amigos con TabLayout.
 * Requirements: 2.1, 3.1, 3.5, 3.6
 */
class FriendsFragment : Fragment() {

    private var _binding: FragmentFriendsBinding? = null
    private val binding get() = _binding!!

    // Crear AndroidViewModel con factory que provee Application
    private val viewModel: FriendsViewModel by lazy {
        ViewModelProvider(
            requireActivity(),
            ViewModelProvider.AndroidViewModelFactory.getInstance(requireActivity().application)
        )[FriendsViewModel::class.java]
    }

    private lateinit var pagerAdapter: FriendsPagerAdapter
    private var requestsBadge: BadgeDrawable? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFriendsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Inicializar ViewModel
        viewModel.initialize()

        setupViewPager()
        setupTabLayout()
        setupFab()
        observeViewModel()
    }

    /**
     * Configura el ViewPager2.
     */
    private fun setupViewPager() {
        pagerAdapter = FriendsPagerAdapter(this)
        binding.viewPager.adapter = pagerAdapter
    }

    /**
     * Configura el TabLayout con el ViewPager2.
     * Requirements: 3.1, 2.1
     */
    private fun setupTabLayout() {
        TabLayoutMediator(binding.tabLayout, binding.viewPager) { tab, position ->
            tab.text = when (position) {
                FriendsPagerAdapter.TAB_FRIENDS -> "Mis Amigos"
                FriendsPagerAdapter.TAB_REQUESTS -> "Solicitudes"
                else -> ""
            }
        }.attach()

        // Configurar badge para solicitudes pendientes (Requirement 2.1)
        requestsBadge = binding.tabLayout.getTabAt(FriendsPagerAdapter.TAB_REQUESTS)?.orCreateBadge
        requestsBadge?.isVisible = false
    }

    /**
     * Configura el FAB para buscar usuarios.
     */
    private fun setupFab() {
        binding.fabSearchUsers.setOnClickListener {
            // Navegar a pantalla de búsqueda de usuarios
            try {
                findNavController().navigate(R.id.action_friends_to_search)
            } catch (e: Exception) {
                Snackbar.make(binding.root, "Error al abrir búsqueda", Snackbar.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * Observa los cambios en el ViewModel.
     */
    private fun observeViewModel() {
        // Observar contador de solicitudes pendientes (Requirement 2.1)
        viewModel.pendingRequestCount.observe(viewLifecycleOwner) { count ->
            updateRequestsBadge(count)
        }

        // Observar errores generales
        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let {
                Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG)
                    .setAction("Reintentar") {
                        viewModel.refresh()
                    }
                    .show()
                viewModel.clearError()
            }
        }
    }

    /**
     * Actualiza el badge con el número de solicitudes pendientes.
     * Requirement 2.1
     */
    private fun updateRequestsBadge(count: Int) {
        requestsBadge?.let { badge ->
            if (count > 0) {
                badge.isVisible = true
                badge.number = count
                badge.backgroundColor = requireContext().getColor(com.universidad.uniway.R.color.error)
            } else {
                badge.isVisible = false
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Refrescar datos cuando el fragment se hace visible
        viewModel.refresh()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
