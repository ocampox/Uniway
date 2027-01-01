package com.universidad.uniway.ui.dialogs

import android.app.Dialog
import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.universidad.uniway.R
import com.universidad.uniway.databinding.DialogUserActionBinding
import com.universidad.uniway.data.model.FriendshipStatus
import com.universidad.uniway.ui.friends.FriendsViewModel

class UserActionDialog : DialogFragment() {

    private var _binding: DialogUserActionBinding? = null
    private val binding get() = _binding!!

    // Crear AndroidViewModel manualmente con Application
    private val viewModel: FriendsViewModel by lazy {
        ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(requireActivity().application)
        )[FriendsViewModel::class.java]
    }

    private val userId: String by lazy { 
        arguments?.getString(ARG_USER_ID) ?: "" 
    }
    private val userName: String by lazy { 
        arguments?.getString(ARG_USER_NAME) ?: "" 
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        _binding = DialogUserActionBinding.inflate(layoutInflater)

        setupUI()
        // NO observar aquí, esperar a onStart
        
        return MaterialAlertDialogBuilder(requireContext())
            .setView(binding.root)
            .create()
    }

    private var observersInitialized = false

    override fun onStart() {
        super.onStart()
        if (!observersInitialized) {
            observersInitialized = true
            setupObservers()
            viewModel.checkFriendshipStatus(userId)
        }
    }

    private fun setupUI() {
        binding.textViewUserName.text = userName
        
        // Cargar foto de perfil del usuario usando ProfileImageHelper
        com.universidad.uniway.util.ProfileImageHelper.loadUserProfileImage(
            context = requireContext(),
            imageView = binding.imageViewUserAvatar,
            userId = userId,
            defaultResId = R.drawable.ic_launcher_foreground
        )

        // Configurar acciones
        binding.buttonSendMessage.setOnClickListener {
            navigateToConversation()
        }

        binding.buttonAddFriend.setOnClickListener {
            sendFriendRequest()
        }

        binding.buttonCancelRequest.setOnClickListener {
            cancelFriendRequest()
        }

        binding.buttonAcceptRequest.setOnClickListener {
            acceptFriendRequest()
        }

        binding.buttonRejectRequest.setOnClickListener {
            rejectFriendRequest()
        }

        binding.buttonRemoveFriend.setOnClickListener {
            showRemoveFriendConfirmation()
        }
    }

    private fun setupObservers() {
        // Usar this como LifecycleOwner (el DialogFragment)
        viewModel.friendshipStatus.observe(this) { status ->
            if (_binding != null) {
                updateUIForStatus(status)
            }
        }

        viewModel.isLoading.observe(this) { isLoading ->
            _binding?.progressBar?.visibility = if (isLoading) View.VISIBLE else View.GONE
        }

        viewModel.error.observe(this) { error ->
            val b = _binding ?: return@observe
            if (!error.isNullOrEmpty()) {
                b.textViewError.text = error
                b.textViewError.visibility = View.VISIBLE
            } else {
                b.textViewError.visibility = View.GONE
            }
        }

        viewModel.successMessage.observe(this) { message ->
            if (!message.isNullOrEmpty() && isAdded) {
                android.widget.Toast.makeText(requireContext(), message, android.widget.Toast.LENGTH_SHORT).show()
                viewModel.clearSuccessMessage()
            }
        }
    }

    private fun updateUIForStatus(status: FriendshipStatus) {
        // Reset visibility
        binding.buttonSendMessage.visibility = View.GONE
        binding.buttonAddFriend.visibility = View.GONE
        binding.buttonCancelRequest.visibility = View.GONE
        binding.buttonAcceptRequest.visibility = View.GONE
        binding.buttonRejectRequest.visibility = View.GONE
        binding.buttonRemoveFriend.visibility = View.GONE

        when (status) {
            FriendshipStatus.NONE -> {
                binding.textViewFriendshipStatus.text = "No son amigos"
                binding.buttonAddFriend.visibility = View.VISIBLE
            }
            FriendshipStatus.PENDING_SENT -> {
                binding.textViewFriendshipStatus.text = "Solicitud enviada"
                binding.buttonCancelRequest.visibility = View.VISIBLE
            }
            FriendshipStatus.PENDING_RECEIVED -> {
                binding.textViewFriendshipStatus.text = "Solicitud recibida"
                binding.buttonAcceptRequest.visibility = View.VISIBLE
                binding.buttonRejectRequest.visibility = View.VISIBLE
            }
            FriendshipStatus.FRIENDS -> {
                binding.textViewFriendshipStatus.text = "Amigos"
                binding.buttonSendMessage.visibility = View.VISIBLE
                binding.buttonRemoveFriend.visibility = View.VISIBLE
            }
            FriendshipStatus.REJECTED -> {
                binding.textViewFriendshipStatus.text = "Solicitud rechazada"
                binding.buttonAddFriend.visibility = View.VISIBLE
            }
            FriendshipStatus.ERROR -> {
                binding.textViewFriendshipStatus.text = "Error al verificar estado"
            }
        }
    }

    private fun sendFriendRequest() {
        viewModel.sendFriendRequest(userId)
    }

    private fun acceptFriendRequest() {
        viewModel.acceptFriendRequestByUserId(userId)
    }

    private fun rejectFriendRequest() {
        viewModel.rejectFriendRequestByUserId(userId)
    }

    private fun cancelFriendRequest() {
        viewModel.cancelFriendRequestByUserId(userId)
    }

    private fun safeDismiss() {
        if (isAdded) {
            dismissAllowingStateLoss()
        }
    }

    private fun showRemoveFriendConfirmation() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Eliminar amigo")
            .setMessage("¿Estás seguro de que quieres eliminar a $userName de tus amigos?")
            .setPositiveButton("Eliminar") { _, _ ->
                removeFriend()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun removeFriend() {
        viewModel.removeFriend(userId)
        safeDismiss()
    }

    private fun navigateToConversation() {
        try {
            findNavController().navigate(
                R.id.nav_conversation,
                bundleOf(
                    "friendId" to userId,
                    "friendName" to userName
                )
            )
            safeDismiss()
        } catch (e: Exception) {
            _binding?.let {
                it.textViewError.text = "Error al abrir conversación"
                it.textViewError.visibility = View.VISIBLE
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        observersInitialized = false
        _binding = null
    }

    companion object {
        private const val ARG_USER_ID = "user_id"
        private const val ARG_USER_NAME = "user_name"

        fun newInstance(userId: String, userName: String): UserActionDialog {
            return UserActionDialog().apply {
                arguments = bundleOf(
                    ARG_USER_ID to userId,
                    ARG_USER_NAME to userName
                )
            }
        }
    }
}
