# Bugs Encontrados y Correcciones - Sistema Chat y Amigos

**Fecha de Revisión:** $(Get-Date -Format "yyyy-MM-dd HH:mm")  
**Alcance:** Revisión exhaustiva de todos los archivos relacionados con chat y amigos

---

## 🔴 BUGS CRÍTICOS

### Bug #1: Memory Leak en ConversationFragment
**Archivo:** `ConversationFragment.kt`  
**Línea:** 49  
**Severidad:** Alta

**Problema:**
```kotlin
private val scope = MainScope()
```

El `MainScope()` nunca se cancela en `onDestroyView()`, causando un memory leak. Las coroutines siguen corriendo después de que el Fragment se destruye.

**Impacto:**
- Memory leak cada vez que se abre una conversación
- Las coroutines de typing siguen ejecutándose aunque el Fragment esté destruido
- Acumulación de memoria con el uso

**Corrección:**
```kotlin
// ANTES:
private val scope = MainScope()

override fun onDestroyView() {
    super.onDestroyView()
    typingJob?.cancel()
    _binding = null
}

// DESPUÉS:
private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

override fun onDestroyView() {
    super.onDestroyView()
    typingJob?.cancel()
    scope.cancel() // ✅ Cancelar todas las coroutines
    _binding = null
}
```

---

### Bug #2: Estado "En línea" hardcodeado
**Archivo:** `ConversationFragment.kt`  
**Línea:** ~110  
**Severidad:** Media

**Problema:**
El estado de "En línea" / "Última vez" está como TODO y no se actualiza.

**Impacto:**
- Los usuarios no ven si su amigo está conectado
- No se muestra "Última vez" cuando el usuario está offline

**Corrección:**
```kotlin
// En setupToolbar()
private fun setupToolbar() {
    binding.textViewFriendName.text = friendName
    
    // Observar estado de conexión del amigo
    viewModel.friendOnlineStatus.observe(viewLifecycleOwner) { online ->
        binding.textViewFriendStatus.text = if (online) {
            "En línea"
        } else {
            viewModel.friendLastSeen.value?.let { lastSeen ->
                "Última vez: ${formatLastSeen(lastSeen)}"
            } ?: "Desconectado"
        }
    }
    
    // ... resto del código
}
```

**Requiere:**
- Agregar `friendOnlineStatus: LiveData<Boolean>` en `ConversationViewModel`
- Agregar `friendLastSeen: LiveData<LocalDateTime>` en `ConversationViewModel`
- Implementar `formatLastSeen()` helper

---

### Bug #3: Múltiples instancias de ChatRepository
**Archivo:** `ChatListViewModel.kt`, `ConversationViewModel.kt`  
**Severidad:** Media

**Problema:**
Cada ViewModel crea su propia instancia de `ChatRepository`, y cada instancia registra sus propios listeners en `WebSocketManager`.

**Impacto:**
- Cada mensaje entrante se procesa múltiples veces
- El contador de mensajes no leídos se incrementa de 2 en 2
- Mayor consumo de memoria y CPU

**Estado Actual:**
```kotlin
// ChatListViewModel
chatRepository = ChatRepository(
    apiService = ApiClient.apiService,
    chatDao = database.chatDao(),
    webSocketManager = webSocketManager,
    token = token,
    currentUserId = userId
)

// ConversationViewModel
chatRepository = ChatRepository(
    apiService = ApiClient.apiService,
    chatDao = database.chatDao(),
    webSocketManager = webSocketManager,
    token = token,
    currentUserId = userId
)
```

**Corrección Recomendada:**
Crear un singleton de `ChatRepository`:

```kotlin
// ChatRepository.kt
companion object {
    @Volatile
    private var instance: ChatRepository? = null

    fun getInstance(
        apiService: ApiService,
        chatDao: ChatDao,
        webSocketManager: WebSocketManager,
        token: String,
        currentUserId: String
    ): ChatRepository {
        return instance ?: synchronized(this) {
            instance ?: ChatRepository(
                apiService, chatDao, webSocketManager, token, currentUserId
            ).also { instance = it }
        }
    }

    fun resetInstance() {
        synchronized(this) {
            instance?.cleanup()
            instance = null
        }
    }
}
```

**Uso en ViewModels:**
```kotlin
chatRepository = ChatRepository.getInstance(
    apiService = ApiClient.apiService,
    chatDao = database.chatDao(),
    webSocketManager = webSocketManager,
    token = token,
    currentUserId = userId
)
```

---

## 🟠 BUGS IMPORTANTES

### Bug #4: Logout no desconecta WebSocket
**Archivo:** `ProfileFragment.kt`  
**Línea:** ~167-177  
**Severidad:** Media

**Problema:**
Al cerrar sesión, el `WebSocketManager` (singleton) no se desconecta y sigue con las credenciales del usuario anterior.

**Impacto:**
- El siguiente usuario puede recibir mensajes del usuario anterior
- Los mensajes se entregan al usuario incorrecto
- Problemas de privacidad y seguridad

**Corrección:**
```kotlin
// ProfileFragment.kt
private fun logout() {
    MaterialAlertDialogBuilder(requireContext())
        .setTitle("Cerrar sesión")
        .setMessage("¿Estás seguro de que deseas cerrar sesión?")
        .setPositiveButton("Sí") { _, _ ->
            // ✅ Desconectar WebSocket
            WebSocketManager.getInstance(
                token = tokenManager.getToken().orEmpty(),
                userId = tokenManager.getUserId().orEmpty()
            ).disconnect()
            
            // ✅ Limpiar base de datos local
            lifecycleScope.launch {
                AppDatabase.getInstance(requireContext())
                    .chatDao()
                    .deleteAllConversations()
                AppDatabase.getInstance(requireContext())
                    .chatDao()
                    .deleteAllMessages()
            }
            
            // ✅ Resetear singleton de ChatRepository
            ChatRepository.resetInstance()
            
            // Limpiar token
            tokenManager.clearToken()
            
            // Navegar a login
            findNavController().navigate(R.id.action_profile_to_login)
        }
        .setNegativeButton("No", null)
        .show()
}
```

---

### Bug #5: Base de datos Room sin filtrar por usuario
**Archivo:** `ChatDao.kt`  
**Línea:** 220  
**Severidad:** Alta

**Problema:**
Los queries de Room no filtran por `currentUserId`, causando que un usuario vea conversaciones de otro usuario.

**Queries Afectados:**
- `getAllConversations()`
- `getMessagesForConversation()`
- `getUnreadMessagesCount()`

**Corrección:**
```kotlin
// ChatDao.kt

// ANTES:
@Query("SELECT * FROM conversations ORDER BY lastMessageTimestamp DESC")
fun getAllConversations(): Flow<List<ConversationEntity>>

// DESPUÉS:
@Query("SELECT * FROM conversations WHERE currentUserId = :userId ORDER BY lastMessageTimestamp DESC")
fun getAllConversations(userId: String): Flow<List<ConversationEntity>>

// Aplicar mismo patrón a:
@Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId AND currentUserId = :userId ORDER BY timestamp ASC")
fun getMessagesForConversation(conversationId: String, userId: String): Flow<List<ChatMessageEntity>>

@Query("SELECT COUNT(*) FROM chat_messages WHERE isRead = 0 AND senderId != :userId AND currentUserId = :userId")
suspend fun getUnreadMessagesCount(userId: String): Int
```

**También actualizar ChatRepository:**
```kotlin
fun getConversations(): Flow<Result<List<Conversation>>> {
    return chatDao.getAllConversations(currentUserId) // ✅ Pasar userId
        .map { entities ->
            Result.success(entities.map { it.toModel() })
        }
}
```

---

### Bug #6: Login fallback no guarda token
**Archivo:** `LoginViewModel.kt`  
**Línea:** 81-88  
**Severidad:** Alta

**Problema:**
Cuando se usa el modo fallback (sin backend), no se guarda el token ni el userId, causando que chat y amigos fallen con 401.

**Código Actual:**
```kotlin
// Fallback: simular login exitoso si el backend no responde
val fakeUser = User(
    id = "user_${email.hashCode()}",
    email = email,
    fullName = "Usuario de Prueba"
)
_loginResult.value = LoginResult.Success(fakeUser)
// ❌ No guarda token ni userId
```

**Corrección:**
```kotlin
// Fallback: simular login exitoso si el backend no responde
val fakeUserId = "user_${email.hashCode()}"
val fakeToken = "fake_jwt_token_${System.currentTimeMillis()}"

val fakeUser = User(
    id = fakeUserId,
    email = email,
    fullName = "Usuario de Prueba"
)

// ✅ Guardar credenciales en TokenManager
tokenManager.saveToken(fakeToken)
tokenManager.saveUserId(fakeUserId)
tokenManager.saveUserRole("STUDENT")

_loginResult.value = LoginResult.Success(fakeUser)
```

---

## 🟡 BUGS MENORES

### Bug #7: AddFriendDialog no se usa
**Archivo:** `AddFriendDialog.kt`  
**Severidad:** Baja

**Problema:**
El archivo `AddFriendDialog.kt` existe pero nunca se usa en ninguna parte del código. Es código muerto.

**Impacto:**
- Código innecesario que confunde
- Aumenta el tamaño del APK

**Corrección:**
Eliminar el archivo o comentar su uso futuro.

---

### Bug #8: Falta manejo de errores en UserActionDialog
**Archivo:** `UserActionDialog.kt`  
**Línea:** 145-157  
**Severidad:** Baja

**Problema:**
Los métodos `acceptFriendRequest()` y `rejectFriendRequest()` están como TODO y solo cierran el diálogo.

**Impacto:**
- Los usuarios no pueden aceptar/rechazar solicitudes desde el diálogo
- Deben ir a la pantalla de amigos

**Corrección:**
Requiere que el backend incluya `requestId` en la respuesta de `getFriendshipStatus`:

```kotlin
// Backend DTO necesita cambio:
data class FriendshipStatusResponseDto(
    val status: String,
    val requestId: String? = null // ✅ Agregar esto
)

// Luego en UserActionDialog:
private var pendingRequestId: String? = null

private fun updateUIForStatus(status: FriendshipStatus) {
    // ... código existente ...
    
    when (status) {
        FriendshipStatus.PENDING_RECEIVED -> {
            binding.textViewFriendshipStatus.text = "Solicitud recibida"
            binding.buttonAcceptRequest.visibility = View.VISIBLE
            binding.buttonRejectRequest.visibility = View.VISIBLE
            
            // ✅ Obtener requestId del ViewModel
            viewModel.currentRequestId.observe(this) { requestId ->
                pendingRequestId = requestId
            }
        }
        // ... resto del código
    }
}

private fun acceptFriendRequest() {
    pendingRequestId?.let { requestId ->
        viewModel.acceptFriendRequest(requestId)
        dismiss()
    }
}

private fun rejectFriendRequest() {
    pendingRequestId?.let { requestId ->
        viewModel.rejectFriendRequest(requestId)
        dismiss()
    }
}
```

---

### Bug #9: URL hardcodeada para emulador
**Archivo:** `ApiClient.kt`, `WebSocketManager.kt`  
**Línea:** ApiClient.kt:38, WebSocketManager.kt:34  
**Severidad:** Baja

**Problema:**
La URL está fija en `10.0.2.2:8080` (emulador). No funciona en dispositivos físicos.

**Impacto:**
- La app no funciona en dispositivos físicos
- Requiere recompilar para cambiar entre emulador y físico

**Corrección:**
```kotlin
// Crear clase de configuración
object AppConfig {
    private const val EMULATOR_IP = "10.0.2.2"
    private const val LOCALHOST = "192.168.1.100" // IP de desarrollo
    
    val BASE_URL: String
        get() = if (isEmulator()) {
            "http://$EMULATOR_IP:8080/"
        } else {
            "http://$LOCALHOST:8080/"
        }
    
    val WS_URL: String
        get() = if (isEmulator()) {
            "ws://$EMULATOR_IP:8080/ws"
        } else {
            "ws://$LOCALHOST:8080/ws"
        }
    
    private fun isEmulator(): Boolean {
        return (android.os.Build.FINGERPRINT.startsWith("generic")
                || android.os.Build.FINGERPRINT.startsWith("unknown")
                || android.os.Build.MODEL.contains("google_sdk")
                || android.os.Build.MODEL.contains("Emulator")
                || android.os.Build.MODEL.contains("Android SDK built for x86")
                || android.os.Build.MANUFACTURER.contains("Genymotion")
                || (android.os.Build.BRAND.startsWith("generic") && android.os.Build.DEVICE.startsWith("generic"))
                || "google_sdk" == android.os.Build.PRODUCT)
    }
}

// Usar en ApiClient:
private const val BASE_URL = AppConfig.BASE_URL

// Usar en WebSocketManager:
const val DEFAULT_WS_URL = AppConfig.WS_URL
```

---

### Bug #10: Sin RxJava error handler global
**Archivo:** `Application` (no existe actualmente)  
**Severidad:** Media

**Problema:**
No hay `RxJavaPlugins.setErrorHandler()`, lo que puede causar crashes por `UndeliverableException` cuando el WebSocket se desconecta.

**Impacto:**
- La app puede cerrarse inesperadamente al desconectarse el WebSocket
- Errores no manejados de RxJava

**Corrección:**
```kotlin
// Crear UniWayApplication.kt
class UniWayApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        
        // ✅ Configurar error handler de RxJava
        RxJavaPlugins.setErrorHandler { throwable ->
            if (throwable is UndeliverableException) {
                Log.e("RxJava", "Undeliverable exception", throwable.cause)
            } else {
                Log.e("RxJava", "Unexpected RxJava error", throwable)
            }
        }
    }
}

// Agregar en AndroidManifest.xml:
<application
    android:name=".UniWayApplication"
    ...>
```

---

## 📋 RESUMEN DE BUGS

| # | Bug | Severidad | Archivo | Impacto |
|---|-----|-----------|---------|---------|
| 1 | Memory leak MainScope | Alta | ConversationFragment.kt | Memory leak constante |
| 2 | Estado en línea hardcodeado | Media | ConversationFragment.kt | Funcionalidad incompleta |
| 3 | Múltiples instancias ChatRepository | Media | ViewModels | Mensajes duplicados |
| 4 | Logout sin desconectar WebSocket | Media | ProfileFragment.kt | Privacidad |
| 5 | Room sin filtrar por usuario | Alta | ChatDao.kt | Mezcla de datos |
| 6 | Login fallback sin token | Alta | LoginViewModel.kt | 401 en todas las peticiones |
| 7 | AddFriendDialog no usado | Baja | AddFriendDialog.kt | Código muerto |
| 8 | Aceptar/rechazar desde diálogo | Baja | UserActionDialog.kt | UX incompleta |
| 9 | URL hardcodeada | Baja | ApiClient, WebSocketManager | No funciona en físico |
| 10 | Sin RxJava error handler | Media | Application | Crashes inesperados |

---

## 🎯 PRIORIDAD DE CORRECCIÓN

### Alta Prioridad (Bloquean funcionalidades)
1. Bug #5: Room sin filtrar por usuario
2. Bug #6: Login fallback sin token
3. Bug #1: Memory leak MainScope

### Media Prioridad (Afectan UX)
4. Bug #3: Múltiples instancias ChatRepository
5. Bug #4: Logout sin desconectar WebSocket
6. Bug #10: Sin RxJava error handler

### Baja Prioridad (Mejoras)
7. Bug #2: Estado en línea hardcodeado
8. Bug #8: Aceptar/rechazar desde diálogo
9. Bug #9: URL hardcodeada
10. Bug #7: AddFriendDialog no usado

---

## ✅ PLAN DE CORRECCIÓN

### Fase 1: Bugs Críticos (1-2 horas)
- [x] Identificar bugs
- [ ] Corregir Bug #1 (Memory leak)
- [ ] Corregir Bug #5 (Room filtrado)
- [ ] Corregir Bug #6 (Login fallback)

### Fase 2: Bugs Importantes (2-3 horas)
- [ ] Corregir Bug #3 (Singleton ChatRepository)
- [ ] Corregir Bug #4 (Logout completo)
- [ ] Corregir Bug #10 (RxJava error handler)

### Fase 3: Mejoras (1-2 horas)
- [ ] Corregir Bug #2 (Estado en línea)
- [ ] Corregir Bug #8 (Aceptar/rechazar)
- [ ] Corregir Bug #9 (URL dinámica)
- [ ] Eliminar Bug #7 (Código muerto)

---

**Total de bugs encontrados:** 10  
**Bugs críticos:** 3  
**Bugs importantes:** 3  
**Bugs menores:** 4  

**Tiempo estimado de corrección:** 6-8 horas
