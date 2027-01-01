package com.universidad.uniway.ui.profile

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import com.universidad.uniway.R
import com.universidad.uniway.data.User
import com.universidad.uniway.data.UserRole
import com.universidad.uniway.databinding.FragmentProfileBinding
import com.universidad.uniway.ui.ViewModelFactory
import kotlinx.coroutines.launch
import com.yalantis.ucrop.UCrop
import java.io.File

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    
    private val viewModel: ProfileViewModel by lazy {
        ViewModelProvider(this, ViewModelFactory(requireContext()))[ProfileViewModel::class.java]
    }
    
    // Launcher para seleccionar imagen del carnet
    private val cardImagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data: Intent? = result.data
            data?.data?.let { uri ->
                // Abrir editor de recorte de imagen para el carnet
                startCropActivity(uri, isProfilePhoto = false)
            }
        }
    }
    
    // Launcher para seleccionar foto de perfil
    private val profileImagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data: Intent? = result.data
            data?.data?.let { uri ->
                // Abrir editor de recorte de imagen
                startCropActivity(uri, isProfilePhoto = true)
            }
        }
    }
    
    // Launcher para el resultado del recorte de foto de perfil
    private val profileCropLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val resultUri = com.yalantis.ucrop.UCrop.getOutput(result.data!!)
            resultUri?.let { uri ->
                // Mostrar la foto de perfil recortada
                displayProfileImage(uri)
                
                // Guardar la URI de la foto de perfil
                saveProfileImageUri(uri)
                
                Toast.makeText(context, "Foto de perfil guardada", Toast.LENGTH_SHORT).show()
            }
        } else if (result.resultCode == com.yalantis.ucrop.UCrop.RESULT_ERROR) {
            val cropError = com.yalantis.ucrop.UCrop.getError(result.data!!)
            Toast.makeText(context, "Error al recortar imagen: ${cropError?.message}", Toast.LENGTH_SHORT).show()
        }
    }
    
    // Launcher para el resultado del recorte de imagen del carnet
    private val cardCropLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val resultUri = com.yalantis.ucrop.UCrop.getOutput(result.data!!)
            resultUri?.let { uri ->
                // Mostrar la imagen del carnet recortada
                displayCardImage(uri)
                
                // Guardar la URI de la imagen del carnet
                saveCardImageUri(uri)
                
                Toast.makeText(context, "Imagen del carnet guardada", Toast.LENGTH_SHORT).show()
            }
        } else if (result.resultCode == com.yalantis.ucrop.UCrop.RESULT_ERROR) {
            val cropError = com.yalantis.ucrop.UCrop.getError(result.data!!)
            Toast.makeText(context, "Error al recortar imagen: ${cropError?.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupObservers()
        setupClickListeners()
        loadUserProfile()
    }
    
    override fun onResume() {
        super.onResume()
        // Recargar datos del usuario cuando el fragment se vuelve visible
        loadUserProfile()
    }

    private fun setupObservers() {
        viewModel.userProfile.observe(viewLifecycleOwner, Observer { user ->
            user?.let { updateUI(it) }
        })

        viewModel.updateResult.observe(viewLifecycleOwner, Observer { result ->
            when (result) {
                is ProfileUpdateResult.Success -> {
                    Toast.makeText(context, "Perfil actualizado exitosamente", Toast.LENGTH_SHORT).show()
                }
                is ProfileUpdateResult.Error -> {
                    Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                }
            }
        })

        viewModel.isLoading.observe(viewLifecycleOwner, Observer { isLoading ->
            binding.buttonUpdateProfile.isEnabled = !isLoading
            binding.buttonUpdateProfile.text = if (isLoading) "Actualizando..." else "Actualizar Perfil"
        })
    }

    private fun setupClickListeners() {
        binding.buttonUpdateProfile.setOnClickListener {
            updateProfile()
        }
        
        binding.buttonAttachCard.setOnClickListener {
            selectCardImage()
        }
        
        binding.buttonEditProfilePhoto.setOnClickListener {
            selectProfileImage()
        }
        
        binding.buttonLogout.setOnClickListener {
            logout()
        }
    }

    private fun loadUserProfile() {
        // Limpiar datos de usuario anterior antes de cargar el nuevo
        viewModel.clearOldUserData()
        // Cargar perfil del usuario actual
        viewModel.loadCurrentUser()
    }

    private fun updateUI(user: User) {
        android.util.Log.d("ProfileFragment", "Updating UI with user: ${user.fullName} (${user.email})")
        android.util.Log.d("ProfileFragment", "User data - ID: ${user.id}, Name: ${user.fullName}, Email: ${user.email}, Phone: ${user.phone}, Address: ${user.address}")
        
        // Verificar que el usuario tiene datos válidos
        if (user.fullName.isBlank() || user.email.isBlank()) {
            android.util.Log.w("ProfileFragment", "User data is incomplete, not updating UI")
            return
        }
        
        // Verificar que el email del usuario coincide con el usuario logueado
        val tokenManager = com.universidad.uniway.network.TokenManager(requireContext())
        val loggedEmail = tokenManager.getUserEmail()
        if (loggedEmail != null && user.email != loggedEmail) {
            android.util.Log.w("ProfileFragment", "User email mismatch: User=${user.email}, Logged=${loggedEmail}")
            return
        }
        
        // Extraer el primer nombre para el saludo
        val firstName = user.fullName.split(" ").firstOrNull() ?: user.fullName
        binding.textViewWelcome.text = "¡Bienvenido $firstName!"
        
        binding.editTextFullName.setText(user.fullName)
        binding.editTextEmail.setText(user.email)
        binding.editTextPhone.setText(user.phone)
        binding.editTextAddress.setText(user.address)
        
        // Actualizar información del carnet
        binding.textViewStudentName.text = user.fullName
        binding.textViewStudentId.text = "ID: ${user.studentId}"
        binding.textViewProgram.text = user.program
        
        // Cargar imagen del carnet si existe
        loadSavedCardImage()
        
        // Cargar foto de perfil si existe
        loadSavedProfileImage()
        
        android.util.Log.d("ProfileFragment", "UI updated successfully for user: ${user.email}")
    }

    private fun updateProfile() {
        val fullName = binding.editTextFullName.text.toString().trim()
        val email = binding.editTextEmail.text.toString().trim()
        val phone = binding.editTextPhone.text.toString().trim()
        val address = binding.editTextAddress.text.toString().trim()

        if (fullName.isBlank() || email.isBlank()) {
            Toast.makeText(context, "Por favor completa los campos obligatorios", Toast.LENGTH_SHORT).show()
            return
        }

        viewModel.updateProfile(fullName, email, phone, address)
    }
    
    private fun selectCardImage() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        intent.type = "image/*"
        cardImagePickerLauncher.launch(intent)
    }
    
    /**
     * Abre el selector de imágenes para la foto de perfil.
     */
    private fun selectProfileImage() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        intent.type = "image/*"
        profileImagePickerLauncher.launch(intent)
    }
    
    /**
     * Inicia la actividad de recorte de imagen (uCrop).
     */
    private fun startCropActivity(sourceUri: Uri, isProfilePhoto: Boolean) {
        try {
            // Crear archivo temporal para la imagen recortada
            val timeStamp = System.currentTimeMillis()
            val fileName = if (isProfilePhoto) "profile_$timeStamp.jpg" else "card_$timeStamp.jpg"
            val destinationFile = File(requireContext().cacheDir, fileName)
            
            // Usar FileProvider para obtener URI segura
            val destinationUri = androidx.core.content.FileProvider.getUriForFile(
                requireContext(),
                "${requireContext().packageName}.fileprovider",
                destinationFile
            )
            
            val uCrop = UCrop.of(sourceUri, destinationUri)
            
            if (isProfilePhoto) {
                // Foto de perfil: recorte cuadrado 1:1 (circular)
                uCrop.withAspectRatio(1f, 1f)
                    .withMaxResultSize(500, 500)
                    .withOptions(getUCropOptions("Ajustar Foto de Perfil"))
                
                profileCropLauncher.launch(uCrop.getIntent(requireContext()))
            } else {
                // Imagen del carnet: recorte libre o 16:10
                uCrop.withAspectRatio(16f, 10f)
                    .withMaxResultSize(1000, 625)
                    .withOptions(getUCropOptions("Ajustar Imagen del Carnet"))
                
                cardCropLauncher.launch(uCrop.getIntent(requireContext()))
            }
        } catch (e: Exception) {
            android.util.Log.e("ProfileFragment", "Error starting crop activity", e)
            Toast.makeText(context, "Error al abrir editor de imagen: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
    
    /**
     * Configuración de opciones para uCrop.
     */
    private fun getUCropOptions(title: String): UCrop.Options {
        val options = UCrop.Options()
        
        // Colores de la interfaz
        options.setToolbarColor(requireContext().getColor(R.color.primary))
        options.setStatusBarColor(requireContext().getColor(R.color.primary_dark))
        options.setActiveControlsWidgetColor(requireContext().getColor(R.color.primary))
        options.setToolbarWidgetColor(requireContext().getColor(android.R.color.white))
        
        // Título
        options.setToolbarTitle(title)
        
        // Configuración de recorte
        options.setCompressionQuality(90)
        options.setCompressionFormat(android.graphics.Bitmap.CompressFormat.JPEG)
        
        // Permitir recorte libre
        options.setFreeStyleCropEnabled(true)
        
        // Controles visuales
        options.setHideBottomControls(false)
        options.setShowCropGrid(true)
        options.setShowCropFrame(true)
        
        // Configuración de la toolbar para respetar system bars
        options.setToolbarCancelDrawable(R.drawable.ic_close)
        options.setToolbarCropDrawable(R.drawable.ic_check)
        
        return options
    }
    
    /**
     * Muestra la imagen del carnet en el ImageView.
     */
    private fun displayCardImage(uri: Uri) {
        binding.imageViewCardPhoto.setImageURI(uri)
        binding.imageViewCardPhoto.visibility = View.VISIBLE
        binding.textViewNoCardImage.visibility = View.GONE
    }
    
    /**
     * Guarda la URI de la imagen del carnet en SharedPreferences.
     */
    private fun saveCardImageUri(uri: Uri) {
        try {
            val tokenManager = com.universidad.uniway.network.TokenManager(requireContext())
            val userId = tokenManager.getUserId() ?: return
            
            val prefs = requireContext().getSharedPreferences("uniway_prefs", android.content.Context.MODE_PRIVATE)
            prefs.edit().putString("card_image_uri_$userId", uri.toString()).apply()
            
            // Dar permisos persistentes a la URI para que no se pierda al reiniciar
            requireContext().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (e: Exception) {
            android.util.Log.e("ProfileFragment", "Error saving card image URI", e)
        }
    }
    
    /**
     * Carga la imagen del carnet guardada si existe.
     */
    private fun loadSavedCardImage() {
        try {
            val tokenManager = com.universidad.uniway.network.TokenManager(requireContext())
            val userId = tokenManager.getUserId()
            
            if (userId == null) {
                binding.imageViewCardPhoto.visibility = View.GONE
                binding.textViewNoCardImage.visibility = View.VISIBLE
                return
            }
            
            val prefs = requireContext().getSharedPreferences("uniway_prefs", android.content.Context.MODE_PRIVATE)
            val uriString = prefs.getString("card_image_uri_$userId", null)
            
            if (uriString != null) {
                val uri = Uri.parse(uriString)
                try {
                    // Verificar que la URI todavía es accesible
                    requireContext().contentResolver.openInputStream(uri)?.close()
                    binding.imageViewCardPhoto.setImageURI(uri)
                    binding.imageViewCardPhoto.visibility = View.VISIBLE
                    binding.textViewNoCardImage.visibility = View.GONE
                } catch (e: Exception) {
                    // La URI ya no es válida, eliminarla
                    android.util.Log.w("ProfileFragment", "Card image URI no longer valid, removing", e)
                    prefs.edit().remove("card_image_uri_$userId").apply()
                    binding.imageViewCardPhoto.visibility = View.GONE
                    binding.textViewNoCardImage.visibility = View.VISIBLE
                }
            } else {
                // No hay imagen guardada
                binding.imageViewCardPhoto.visibility = View.GONE
                binding.textViewNoCardImage.visibility = View.VISIBLE
            }
        } catch (e: Exception) {
            android.util.Log.e("ProfileFragment", "Error loading saved card image", e)
            binding.imageViewCardPhoto.visibility = View.GONE
            binding.textViewNoCardImage.visibility = View.VISIBLE
        }
    }
    
    /**
     * Muestra la foto de perfil en el ImageView circular.
     */
    private fun displayProfileImage(uri: Uri) {
        binding.imageViewProfile.setImageURI(uri)
    }
    
    /**
     * Guarda la URI de la foto de perfil en SharedPreferences.
     */
    private fun saveProfileImageUri(uri: Uri) {
        try {
            val tokenManager = com.universidad.uniway.network.TokenManager(requireContext())
            val userId = tokenManager.getUserId() ?: return
            
            val prefs = requireContext().getSharedPreferences("uniway_prefs", android.content.Context.MODE_PRIVATE)
            prefs.edit().putString("profile_image_uri_$userId", uri.toString()).apply()
            
            // Dar permisos persistentes a la URI
            requireContext().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (e: Exception) {
            android.util.Log.e("ProfileFragment", "Error saving profile image URI", e)
        }
    }
    
    /**
     * Carga la foto de perfil guardada si existe.
     */
    private fun loadSavedProfileImage() {
        try {
            val tokenManager = com.universidad.uniway.network.TokenManager(requireContext())
            val userId = tokenManager.getUserId()
            
            if (userId == null) {
                return // Mantener imagen por defecto
            }
            
            val prefs = requireContext().getSharedPreferences("uniway_prefs", android.content.Context.MODE_PRIVATE)
            val uriString = prefs.getString("profile_image_uri_$userId", null)
            
            if (uriString != null) {
                val uri = Uri.parse(uriString)
                try {
                    // Verificar que la URI todavía es accesible
                    requireContext().contentResolver.openInputStream(uri)?.close()
                    binding.imageViewProfile.setImageURI(uri)
                } catch (e: Exception) {
                    // La URI ya no es válida, eliminarla y mantener imagen por defecto
                    android.util.Log.w("ProfileFragment", "Profile image URI no longer valid, removing", e)
                    prefs.edit().remove("profile_image_uri_$userId").apply()
                }
            }
            // Si no hay imagen guardada, se mantiene la imagen por defecto del layout
        } catch (e: Exception) {
            android.util.Log.e("ProfileFragment", "Error loading saved profile image", e)
            // Si hay error, se mantiene la imagen por defecto
        }
    }
    
    /**
     * Obtiene la URI de la foto de perfil del usuario actual.
     * Método público para ser usado desde otros fragmentos.
     */
    companion object {
        fun getProfileImageUri(context: android.content.Context): Uri? {
            return try {
                val tokenManager = com.universidad.uniway.network.TokenManager(context)
                val userId = tokenManager.getUserId() ?: return null
                
                val prefs = context.getSharedPreferences("uniway_prefs", android.content.Context.MODE_PRIVATE)
                val uriString = prefs.getString("profile_image_uri_$userId", null)
                
                if (uriString != null) Uri.parse(uriString) else null
            } catch (e: Exception) {
                null
            }
        }
        
        fun getUserProfileImageUri(context: android.content.Context, userId: String): Uri? {
            return try {
                val prefs = context.getSharedPreferences("uniway_prefs", android.content.Context.MODE_PRIVATE)
                val uriString = prefs.getString("profile_image_uri_$userId", null)
                
                if (uriString != null) Uri.parse(uriString) else null
            } catch (e: Exception) {
                null
            }
        }
    }
    
    private fun logout() {
        // Limpiar datos de sesión
        val tokenManager = com.universidad.uniway.network.TokenManager(requireContext())
        tokenManager.clearAllData()
        
        // Limpiar usuario actual
        val userRepository = com.universidad.uniway.data.UserRepository(requireContext())
        userRepository.logout()
        
        // Desconectar WebSocket, limpiar ChatRepository y borrar caché Room del usuario (Bug #4)
        try {
            com.universidad.uniway.network.websocket.WebSocketManager.clearInstance()
            com.universidad.uniway.data.repository.ChatRepository.clearInstance()
            val appContext = requireContext().applicationContext
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                runCatching {
                    com.universidad.uniway.data.local.AppDatabase.getInstance(appContext).clearAllTables()
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("ProfileFragment", "Error cleaning up WebSocket/ChatRepository", e)
        }
        
        // Redirigir al login
        val intent = Intent(requireContext(), com.universidad.uniway.AuthActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        requireActivity().finish()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

