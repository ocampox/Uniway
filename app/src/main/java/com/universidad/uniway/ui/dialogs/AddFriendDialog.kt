package com.universidad.uniway.ui.dialogs

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.universidad.uniway.R
import com.universidad.uniway.data.model.FriendshipStatus
import com.universidad.uniway.data.repository.FriendRepository
import com.universidad.uniway.databinding.DialogAddFriendBinding
import com.universidad.uniway.network.ApiClient
import com.universidad.uniway.network.TokenManager
import kotlinx.coroutines.launch

/**
 * Diálogo para agregar amigos desde cualquier parte de la app.
 * Requirements: 1.1, 1.3, 1.7
 */
class AddFriendDialog : DialogFragment() {

    private var _binding: DialogAddFriendBinding? = null
    private val binding get() = _binding!!

    private lateinit var friendRepository: FriendRepository

    // Datos del usuario a agregar
    private var userId: String = ""
    private var userName: String = ""
    private var userProgram: String? = null
    private var userProfileUrl: String? = null
    private var friendshipStatus: FriendshipStatus = FriendshipStatus.NONE

    // Callback para notificar cuando se envía la solicitud
    private var onRequestSent: ((Boolean) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Obtener argumentos
        arguments?.let {
            userId = it.getString(ARG_USER_ID) ?: ""
            userName = it.getString(ARG_USER_NAME) ?: ""
            userProgram = it.getString(ARG_USER_PROGRAM)
            userProfileUrl = it.getString(ARG_USER_PROFILE_URL)
            val statusString = it.getString(ARG_FRIENDSHIP_STATUS) ?: "NONE"
            friendshipStatus = FriendshipStatus.valueOf(statusString)
        }

        // Inicializar repository
        val tokenManager = TokenManager(requireContext())
        val token = tokenManager.getToken().orEmpty()
        val currentUserId = tokenManager.getUserId().orEmpty()
        friendRepository = FriendRepository(
            apiService = ApiClient.apiService,
            token = token,
            currentUserId = currentUserId
        )
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        _binding = DialogAddFriendBinding.inflate(LayoutInflater.from(context))

        setupUI()
        setupButtons()

        return MaterialAlertDialogBuilder(requireContext())
            .setView(binding.root)
            .create()
    }

    /**
     * Configura la UI del diálogo.
     */
    private fun setupUI() {
        with(binding) {
            // Información del usuario
            textViewName.text = userName
            textViewProgram.text = userProgram ?: "Programa no especificado"

            // TODO: Cargar imagen de perfil cuando se implemente Glide/Coil
            // imageViewAvatar.load(userProfileUrl)

            // Ajustar mensaje y estado según friendshipStatus
            when (friendshipStatus) {
                FriendshipStatus.NONE -> {
                    textViewMessage.text = "¿Deseas enviar una solicitud de amistad a $userName?"
                    buttonConfirm.text = "Enviar Solicitud"
                    cardFriendshipStatus.visibility = View.GONE
                }
                FriendshipStatus.PENDING_SENT -> {
                    textViewMessage.text = "Ya has enviado una solicitud de amistad a $userName"
                    buttonConfirm.isEnabled = false
                    buttonConfirm.text = "Solicitud Enviada"
                    cardFriendshipStatus.visibility = View.VISIBLE
                    textViewFriendshipStatus.text = "Solicitud pendiente"
                    textViewFriendshipStatus.setTextColor(requireContext().getColor(R.color.warning))
                    cardFriendshipStatus.setCardBackgroundColor(requireContext().getColor(R.color.warning_container))
                }
                FriendshipStatus.PENDING_RECEIVED -> {
                    textViewMessage.text = "$userName te ha enviado una solicitud de amistad"
                    buttonConfirm.text = "Aceptar Solicitud"
                    cardFriendshipStatus.visibility = View.VISIBLE
                    textViewFriendshipStatus.text = "Solicitud recibida"
                    textViewFriendshipStatus.setTextColor(requireContext().getColor(R.color.info))
                }
                FriendshipStatus.FRIENDS -> {
                    textViewMessage.text = "Ya eres amigo de $userName"
                    buttonConfirm.isEnabled = false
                    buttonConfirm.text = "Amigos"
                    cardFriendshipStatus.visibility = View.VISIBLE
                    textViewFriendshipStatus.text = "Ya son amigos"
                    textViewFriendshipStatus.setTextColor(requireContext().getColor(R.color.success))
                    cardFriendshipStatus.setCardBackgroundColor(requireContext().getColor(R.color.success_container))
                }
                else -> {
                    textViewMessage.text = "No se puede enviar solicitud a $userName"
                    buttonConfirm.isEnabled = false
                    buttonConfirm.text = "No Disponible"
                    cardFriendshipStatus.visibility = View.GONE
                }
            }
        }
    }

    /**
     * Configura los botones del diálogo.
     */
    private fun setupButtons() {
        binding.buttonCancel.setOnClickListener {
            dismiss()
        }

        binding.buttonConfirm.setOnClickListener {
            when (friendshipStatus) {
                FriendshipStatus.NONE -> sendFriendRequest()
                FriendshipStatus.PENDING_RECEIVED -> acceptFriendRequest()
                else -> dismiss()
            }
        }
    }

    /**
     * Envía una solicitud de amistad.
     * Requirement 1.3
     */
    private fun sendFriendRequest() {
        lifecycleScope.launch {
            setLoading(true)

            val result = friendRepository.sendFriendRequest(userId)

            result.onSuccess {
                // Requirement 1.7: Mostrar mensaje de confirmación
                onRequestSent?.invoke(true)
                dismiss()
            }.onFailure { exception ->
                setLoading(false)
                binding.textViewMessage.text = "Error: ${exception.message}"
                binding.textViewMessage.setTextColor(requireContext().getColor(R.color.error))
                onRequestSent?.invoke(false)
            }
        }
    }

    /**
     * Acepta una solicitud de amistad recibida.
     */
    private fun acceptFriendRequest() {
        lifecycleScope.launch {
            setLoading(true)

            // Obtener solicitudes para encontrar el ID de la request
            val requestsResult = friendRepository.getFriendRequests()

            requestsResult.onSuccess { requests ->
                val request = requests.find { it.senderId == userId }

                if (request != null) {
                    val result = friendRepository.acceptFriendRequest(request.id)

                    result.onSuccess {
                        onRequestSent?.invoke(true)
                        dismiss()
                    }.onFailure { exception ->
                        setLoading(false)
                        binding.textViewMessage.text = "Error: ${exception.message}"
                        binding.textViewMessage.setTextColor(requireContext().getColor(R.color.error))
                        onRequestSent?.invoke(false)
                    }
                } else {
                    setLoading(false)
                    binding.textViewMessage.text = "No se encontró la solicitud"
                    binding.textViewMessage.setTextColor(requireContext().getColor(R.color.error))
                }
            }.onFailure { exception ->
                setLoading(false)
                binding.textViewMessage.text = "Error: ${exception.message}"
                binding.textViewMessage.setTextColor(requireContext().getColor(R.color.error))
                onRequestSent?.invoke(false)
            }
        }
    }

    /**
     * Muestra u oculta el progress bar.
     */
    private fun setLoading(loading: Boolean) {
        with(binding) {
            progressBar.visibility = if (loading) View.VISIBLE else View.GONE
            buttonConfirm.isEnabled = !loading
            buttonCancel.isEnabled = !loading
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_USER_ID = "user_id"
        private const val ARG_USER_NAME = "user_name"
        private const val ARG_USER_PROGRAM = "user_program"
        private const val ARG_USER_PROFILE_URL = "user_profile_url"
        private const val ARG_FRIENDSHIP_STATUS = "friendship_status"

        /**
         * Crea una nueva instancia del diálogo.
         */
        fun newInstance(
            userId: String,
            userName: String,
            userProgram: String? = null,
            userProfileUrl: String? = null,
            friendshipStatus: FriendshipStatus = FriendshipStatus.NONE,
            onRequestSent: ((Boolean) -> Unit)? = null
        ): AddFriendDialog {
            return AddFriendDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_USER_ID, userId)
                    putString(ARG_USER_NAME, userName)
                    putString(ARG_USER_PROGRAM, userProgram)
                    putString(ARG_USER_PROFILE_URL, userProfileUrl)
                    putString(ARG_FRIENDSHIP_STATUS, friendshipStatus.name)
                }
                this.onRequestSent = onRequestSent
            }
        }
    }
}
