# Fix: Crash al Abrir Pantalla de Amigos

## Problema
La app se cierra al tocar el botón "Amigos" en el menú inferior.

## Causa Probable
`FriendsViewModel` es un `AndroidViewModel(Application)` y usa `by activityViewModels()`. Aunque esto debería funcionar automáticamente, puede haber un problema si:

1. Los fragmentos hijos (FriendsListFragment, FriendRequestsFragment) no tienen acceso correcto a la Activity
2. Hay un problema de inicialización en el ViewModel
3. El ViewPager2 está intentando crear los fragmentos antes de tiempo

## Solución Implementada

### Cambio 1: Usar activityViewModels() consistentemente

**FriendsFragment.kt:**
```kotlin
// ANTES:
private val viewModel: FriendsViewModel by viewModels()

// AHORA:
private val viewModel: FriendsViewModel by activityViewModels()
```

### Cambio 2: Lazy initialization en FriendsViewModel

Verificar que el `friendRepository` se inicializa correctamente:

```kotlin
// Repository
private val friendRepository: FriendRepository by lazy {
    val token = tokenManager.getToken().orEmpty()
    val currentUserId = tokenManager.getUserId().orEmpty()
    FriendRepository(
        apiService = ApiClient.apiService,
        token = token,
        currentUserId = currentUserId
    )
}
```

## Instrucciones de Testing

1. Compilar la app
2. Instalar en dispositivo/emulador
3. Tocar botón "Amigos" en menú inferior
4. Si sigue crasheando, revisar logcat:

```bash
# En Android Studio Terminal:
adb logcat | Select-String "AndroidRuntime|FriendsFragment|FriendsViewModel"
```

## Fallback: Si Sigue Crasheando

Si el problema persiste, implementar inicialización manual con try-catch:

```kotlin
class FriendsFragment : Fragment() {
    private val viewModel: FriendsViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        try {
            setupViewPager()
            setupTabLayout()
            setupFab()
            observeViewModel()
        } catch (e: Exception) {
            Log.e("FriendsFragment", "Error initializing", e)
            Snackbar.make(binding.root, "Error al cargar amigos: ${e.message}", Snackbar.LENGTH_LONG).show()
        }
    }
}
```

## Logs para Revisar

Buscar en logcat:
- `java.lang.IllegalStateException`
- `java.lang.RuntimeException`
- `No application found`
- `Could not create an instance of class FriendsViewModel`
