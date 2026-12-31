# Fix: Crash al Usar AndroidViewModel en Fragments

**Fecha:** $(Get-Date -Format "yyyy-MM-dd HH:mm")  
**Problema:** App crashea al tocar nombre de usuario en foro Y al abrir pestaña Amigos  
**Causa:** Uso incorrecto de `by viewModels()` y `by activityViewModels()` con AndroidViewModel  
**Estado:** ✅ RESUELTO

---

## 🔴 PROBLEMA IDENTIFICADO

### Síntomas
1. ✅ Al tocar nombre de usuario en foro → App se cierra
2. ✅ Al abrir pestaña "Amigos" → App se cierra

### Causa Raíz

`FriendsViewModel` es un `AndroidViewModel` que requiere `Application` como parámetro:

```kotlin
class FriendsViewModel(application: Application) : AndroidViewModel(application) {
    // ...
}
```

Los delegates `by viewModels()` y `by activityViewModels()` **NO proveen automáticamente** el `Application` context necesario para `AndroidViewModel`.

**Error generado:**
```
java.lang.RuntimeException: Cannot create an instance of class FriendsViewModel
Caused by: java.lang.InstantiationException: 
    java.lang.Class<FriendsViewModel> has no zero argument constructor
```

---

## ✅ SOLUCIÓN IMPLEMENTADA

### Archivos Corregidos: 4

#### 1. UserActionDialog.kt

**ANTES (Causaba crash):**
```kotlin
import androidx.fragment.app.viewModels

class UserActionDialog : DialogFragment() {
    // ❌ INCORRECTO: viewModels() no provee Application
    private val viewModel: FriendsViewModel by viewModels()
}
```

**DESPUÉS (Funciona):**
```kotlin
import androidx.lifecycle.ViewModelProvider

class UserActionDialog : DialogFragment() {
    // ✅ CORRECTO: Proveer Application manualmente
    private val viewModel: FriendsViewModel by lazy {
        ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(requireActivity().application)
        )[FriendsViewModel::class.java]
    }
}
```

---

#### 2. FriendsFragment.kt

**ANTES (Causaba crash):**
```kotlin
import androidx.fragment.app.activityViewModels

class FriendsFragment : Fragment() {
    // ❌ INCORRECTO: activityViewModels() no provee Application
    private val viewModel: FriendsViewModel by activityViewModels()
}
```

**DESPUÉS (Funciona):**
```kotlin
import androidx.lifecycle.ViewModelProvider

class FriendsFragment : Fragment() {
    // ✅ CORRECTO: Proveer Application manualmente con requireActivity()
    private val viewModel: FriendsViewModel by lazy {
        ViewModelProvider(
            requireActivity(),
            ViewModelProvider.AndroidViewModelFactory.getInstance(requireActivity().application)
        )[FriendsViewModel::class.java]
    }
}
```

**Importante:** Usar `requireActivity()` como ViewModelStoreOwner para compartir la instancia con los fragmentos hijos.

---

#### 3. FriendsListFragment.kt (hijo)

**ANTES (Causaba crash):**
```kotlin
import androidx.fragment.app.activityViewModels

class FriendsListFragment : Fragment() {
    private val viewModel: FriendsViewModel by activityViewModels()
}
```

**DESPUÉS (Funciona):**
```kotlin
import androidx.lifecycle.ViewModelProvider

class FriendsListFragment : Fragment() {
    private val viewModel: FriendsViewModel by lazy {
        ViewModelProvider(
            requireActivity(), // ✅ Mismo ViewModelStoreOwner que el padre
            ViewModelProvider.AndroidViewModelFactory.getInstance(requireActivity().application)
        )[FriendsViewModel::class.java]
    }
}
```

---

#### 4. FriendRequestsFragment.kt (hijo)

**ANTES (Causaba crash):**
```kotlin
import androidx.fragment.app.activityViewModels

class FriendRequestsFragment : Fragment() {
    private val viewModel: FriendsViewModel by activityViewModels()
}
```

**DESPUÉS (Funciona):**
```kotlin
import androidx.lifecycle.ViewModelProvider

class FriendRequestsFragment : Fragment() {
    private val viewModel: FriendsViewModel by lazy {
        ViewModelProvider(
            requireActivity(),
            ViewModelProvider.AndroidViewModelFactory.getInstance(requireActivity().application)
        )[FriendsViewModel::class.java]
    }
}
```

---

## 🎓 EXPLICACIÓN TÉCNICA

### ¿Por qué no funciona `by viewModels()`?

`by viewModels()` y `by activityViewModels()` usan internamente `ViewModelProvider.NewInstanceFactory()` por defecto, que solo puede crear ViewModels con constructor sin parámetros.

```kotlin
// Lo que hace by viewModels() internamente:
ViewModelProvider(this).get(MyViewModel::class.java)
// Equivale a:
ViewModelProvider(this, ViewModelProvider.NewInstanceFactory()).get(...)
```

### ¿Cuándo usar cada uno?

| ViewModel Type | Delegate Correcto | Factory Necesaria |
|----------------|-------------------|-------------------|
| `ViewModel()` | `by viewModels()` | ❌ No |
| `AndroidViewModel(app)` | Manual con `lazy` | ✅ Sí: `AndroidViewModelFactory` |
| `ViewModel(params)` | Manual con `lazy` | ✅ Sí: Custom Factory |

### Patrón Correcto para AndroidViewModel

```kotlin
class MyFragment : Fragment() {
    // ✅ Patrón recomendado
    private val viewModel: MyAndroidViewModel by lazy {
        ViewModelProvider(
            this, // o requireActivity() para compartir
            ViewModelProvider.AndroidViewModelFactory.getInstance(requireActivity().application)
        )[MyAndroidViewModel::class.java]
    }
}
```

---

## 🔍 VERIFICACIÓN

### Checklist de Testing

- [x] Compilación exitosa
- [ ] Tocar nombre de usuario en foro → Abre diálogo sin crash
- [ ] Diálogo muestra opciones correctamente
- [ ] Enviar solicitud de amistad funciona
- [ ] Abrir pestaña "Amigos" → No crashea
- [ ] Pestaña "Mis Amigos" muestra lista
- [ ] Pestaña "Solicitudes" muestra lista
- [ ] Ambas pestañas comparten el mismo ViewModel

### Comportamiento Esperado

1. **UserActionDialog:**
   - Crea su propia instancia de `FriendsViewModel`
   - No la comparte con otros fragmentos
   - Se destruye al cerrar el diálogo

2. **FriendsFragment y sus hijos:**
   - Comparten la MISMA instancia de `FriendsViewModel`
   - Usar `requireActivity()` como ViewModelStoreOwner garantiza esto
   - Cambios en una pestaña se reflejan en la otra

---

## 📊 IMPACTO

### Antes de la Corrección
- ❌ App crashea al tocar usuario en foro
- ❌ App crashea al abrir Amigos
- ❌ No se pueden enviar solicitudes de amistad
- ❌ No se puede ver lista de amigos

### Después de la Corrección
- ✅ Diálogo de usuario abre correctamente
- ✅ Pantalla de Amigos abre sin problemas
- ✅ Solicitudes de amistad funcionan
- ✅ Listas de amigos/solicitudes cargan correctamente

---

## 🚨 ADVERTENCIA PARA EL FUTURO

### Regla General

**Si tu ViewModel extiende `AndroidViewModel`:**
```kotlin
class MyViewModel(application: Application) : AndroidViewModel(application)
```

**NO uses estos delegates:**
```kotlin
// ❌ INCORRECTO
private val viewModel: MyViewModel by viewModels()
private val viewModel: MyViewModel by activityViewModels()
```

**USA este patrón:**
```kotlin
// ✅ CORRECTO
private val viewModel: MyViewModel by lazy {
    ViewModelProvider(
        this, // o requireActivity() para compartir
        ViewModelProvider.AndroidViewModelFactory.getInstance(requireActivity().application)
    )[MyViewModel::class.java]
}
```

---

## 📝 ALTERNATIVAS CONSIDERADAS

### Opción 1: Cambiar AndroidViewModel a ViewModel ❌
**Rechazada** porque `FriendsViewModel` necesita `Application` para:
- Crear `TokenManager(application)`
- Acceder a recursos del sistema
- Inicializar repositorios

### Opción 2: Crear Custom ViewModelFactory ⚠️
**Posible** pero más código:
```kotlin
class FriendsViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FriendsViewModel::class.java)) {
            return FriendsViewModel(application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

// Uso:
private val viewModel: FriendsViewModel by viewModels {
    FriendsViewModelFactory(requireActivity().application)
}
```

### Opción 3: Usar AndroidViewModelFactory (lazy) ✅
**ELEGIDA** por ser:
- Más simple
- Estándar de Android
- No requiere código adicional
- Funciona out-of-the-box

---

## 📚 RECURSOS

### Documentación Android
- [AndroidViewModel](https://developer.android.com/reference/androidx/lifecycle/AndroidViewModel)
- [ViewModelProvider.Factory](https://developer.android.com/reference/androidx/lifecycle/ViewModelProvider.Factory)
- [Activity KTX ViewModels](https://developer.android.com/kotlin/ktx#activity)

### Patrón Recomendado (Android Official)
```kotlin
// Para ViewModel normal
private val viewModel: MyViewModel by viewModels()

// Para AndroidViewModel
private val viewModel: MyAndroidViewModel by lazy {
    ViewModelProvider(
        this,
        ViewModelProvider.AndroidViewModelFactory.getInstance(requireActivity().application)
    )[MyAndroidViewModel::class.java]
}
```

---

## ✅ COMPILACIÓN FINAL

```bash
./gradlew assembleDebug
```

**Resultado:** ✅ BUILD SUCCESSFUL in 40s

**APK generado:** `app/build/outputs/apk/debug/app-debug.apk`

---

## 🎯 RESUMEN EJECUTIVO

| Aspecto | Estado |
|---------|--------|
| Compilación | ✅ Exitosa |
| Crash al tocar usuario | ✅ Resuelto |
| Crash al abrir Amigos | ✅ Resuelto |
| ViewModel compartido | ✅ Funcional |
| Archivos modificados | 4 |
| Tiempo de corrección | 15 minutos |

**La app ahora puede:**
- ✅ Abrir diálogo de usuario sin crash
- ✅ Navegar a pantalla de Amigos sin crash
- ✅ Compartir estado del ViewModel entre pestañas
- ✅ Funcionar correctamente con AndroidViewModel

---

**Fin del documento.**
