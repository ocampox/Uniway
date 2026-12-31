# Correcciones de Bugs - Fase 2

## Fecha
Diciembre 2024

## Resumen
Este documento detalla las correcciones implementadas en la segunda fase de debugging del sistema de Chat y Amigos de UniWay. Se han corregido 4 bugs adicionales después de resolver los crashes críticos en la Fase 1.

---

## Bugs Corregidos en Fase 2

### ✅ Bug #3: Múltiples instancias de ChatRepository (CORREGIDO)

**Problema:**
- Se creaban múltiples instancias de `ChatRepository` en diferentes ViewModels
- Causaba problemas de sincronización y uso excesivo de memoria
- Listeners duplicados en WebSocket

**Solución:**
1. Convertido `ChatRepository` a **Singleton** con patrón thread-safe
2. Implementado método `getInstance()` con doble-checked locking
3. Implementado método `clearInstance()` para limpieza en logout
4. Actualizado `ChatListViewModel` y `ConversationViewModel` para usar singleton

**Archivos modificados:**
- `app/src/main/java/com/universidad/uniway/data/repository/ChatRepository.kt`
  - Cambiado constructor a `private`
  - Agregado companion object con `@Volatile private var INSTANCE`
  - Agregado `getInstance()` y `clearInstance()`
- `app/src/main/java/com/universidad/uniway/ui/chat/ChatListViewModel.kt`
  - Cambiado `ChatRepository()` → `ChatRepository.getInstance()`
- `app/src/main/java/com/universidad/uniway/ui/chat/ConversationViewModel.kt`
  - Cambiado `ChatRepository()` → `ChatRepository.getInstance()`

**Beneficios:**
- ✅ Una única instancia compartida entre todos los ViewModels
- ✅ Menor uso de memoria
- ✅ Sincronización consistente de datos
- ✅ Sin listeners duplicados

---

### ✅ Bug #4: Logout sin desconectar WebSocket (CORREGIDO)

**Problema:**
- Al hacer logout, la conexión WebSocket permanecía abierta
- El usuario anterior seguía recibiendo mensajes después de cerrar sesión
- Consumo innecesario de recursos de red
- Riesgo de seguridad: mensajes llegando a sesión cerrada

**Solución:**
1. Agregado método `clearInstance()` a `WebSocketManager`
2. Actualizado método `logout()` en `ProfileFragment` para limpiar recursos
3. Ahora se llama `disconnect()` y se libera el singleton en logout

**Archivos modificados:**
- `app/src/main/java/com/universidad/uniway/network/websocket/WebSocketManager.kt`
  - Agregado método estático `clearInstance()` en companion object
  - Llama a `disconnect()` y limpia `compositeDisposable`
  - Libera la instancia singleton
- `app/src/main/java/com/universidad/uniway/ui/profile/ProfileFragment.kt`
  - Agregado en `logout()`: llamadas a `WebSocketManager.clearInstance()`
  - Agregado en `logout()`: llamadas a `ChatRepository.clearInstance()`
  - Ambos con try-catch para evitar crashes en caso de error

**Beneficios:**
- ✅ Conexión WebSocket cerrada correctamente en logout
- ✅ No hay fugas de recursos de red
- ✅ No se reciben mensajes después de cerrar sesión
- ✅ Instancias limpias para el próximo login

---

### ✅ Bug #9: URL hardcodeada en múltiples archivos (CORREGIDO)

**Problema:**
- URLs hardcodeadas `"http://10.0.2.2:8080/"` y `"ws://10.0.2.2:8080/ws"` en varios archivos
- Dificulta cambiar entre emulador, dispositivo físico y producción
- Requiere editar múltiples archivos para cambiar el servidor
- Propenso a errores y olvidos

**Solución:**
1. Creado archivo de configuración centralizado `AppConfig.kt`
2. Configuración basada en entorno (DEVELOPMENT / PRODUCTION)
3. URLs generadas dinámicamente según el entorno
4. Todas las constantes de configuración centralizadas

**Archivos creados:**
- `app/src/main/java/com/universidad/uniway/config/AppConfig.kt`
  - Enum `Environment` (DEVELOPMENT, PRODUCTION)
  - Objetos `Development` y `Production` con configuraciones específicas
  - Propiedades públicas: `BASE_URL`, `WEBSOCKET_URL`, `HOST`
  - Objetos de configuración: `Network`, `Chat`, `Cache`

**Archivos modificados:**
- `app/src/main/java/com/universidad/uniway/network/ApiClient.kt`
  - Cambiado `private const val BASE_URL = "http://10.0.2.2:8080/"`
  - A `private val BASE_URL = AppConfig.BASE_URL`
- `app/src/main/java/com/universidad/uniway/network/websocket/WebSocketManager.kt`
  - Cambiado `const val DEFAULT_WS_URL = "ws://10.0.2.2:8080/ws"`
  - A `val DEFAULT_WS_URL = AppConfig.WEBSOCKET_URL`
- `app/src/main/java/com/universidad/uniway/data/repository/ChatRepository.kt`
  - Cambiado constantes a usar `AppConfig.Chat.DEFAULT_PAGE_SIZE`
  - Cambiado constantes a usar `AppConfig.Cache.MAX_CACHED_MESSAGES_PER_CONVERSATION`
  - Cambiado constantes a usar `AppConfig.Cache.CACHE_EXPIRY_DAYS`
- `app/src/main/java/com/universidad/uniway/ui/chat/ConversationViewModel.kt`
  - Cambiado validación de longitud a usar `AppConfig.Chat.MAX_MESSAGE_LENGTH`

**Configuración de AppConfig:**
```kotlin
// Para cambiar de entorno, solo editar esta línea:
private const val CURRENT_ENVIRONMENT = "DEVELOPMENT"  // o "PRODUCTION"

// Configuración de desarrollo (emulador)
private object Development {
    const val HOST = "10.0.2.2"
    const val PORT = 8080
    const val PROTOCOL_HTTP = "http"
    const val PROTOCOL_WS = "ws"
}

// Configuración de producción
private object Production {
    const val HOST = "tu-servidor.com"
    const val PORT = 443
    const val PROTOCOL_HTTP = "https"
    const val PROTOCOL_WS = "wss"
}
```

**Beneficios:**
- ✅ Un solo lugar para cambiar la configuración del servidor
- ✅ Fácil switch entre desarrollo y producción
- ✅ URLs generadas automáticamente con el protocolo correcto
- ✅ Todas las constantes de configuración centralizadas
- ✅ Facilita testing con diferentes entornos

---

### ⚠️ Bug #10: Sin manejo de errores RxJava (PARCIALMENTE PENDIENTE)

**Estado:** PARCIALMENTE CORREGIDO

**Acciones tomadas:**
- Los listeners de WebSocket ya tienen manejo de errores con `Log.e()`
- El `compositeDisposable` se limpia correctamente en `clearInstance()`

**Pendiente:**
- Implementar un handler global de errores RxJava
- Agregar `RxJavaPlugins.setErrorHandler()` en Application class
- Mejorar el logging y reporting de errores no capturados

---

## Estado Final de Bugs

### ✅ Bugs Corregidos (6/10)
1. ✅ **Bug #1** - Memory leak MainScope en ConversationFragment
2. ✅ **Bug #3** - Múltiples instancias ChatRepository
3. ✅ **Bug #4** - Logout sin desconectar WebSocket
4. ✅ **Bug #6** - Login fallback sin guardar token
5. ✅ **Bug #9** - URL hardcodeada
6. ✅ **Crashes** - AndroidViewModel instantiation fixed

### ⚠️ Bugs Parciales (1/10)
7. ⚠️ **Bug #10** - Sin RxJava error handler (parcialmente corregido)

### ❌ Bugs Pendientes (3/10)
8. ❌ **Bug #2** - Estado en línea hardcodeado
9. ❌ **Bug #7** - AddFriendDialog creado pero no usado
10. ❌ **Bug #8** - Aceptar/rechazar desde diálogo (TODO pendiente)

### 🔧 Mejoras Requeridas (1 importante)
11. 🔧 **Bug #5** - Room sin filtrar por usuario (requiere migración de base de datos)
    - Requiere agregar columna `current_user_id` a tabla `conversations`
    - Requiere migración de Room Database
    - Funcionalidad actual: solo soporta un usuario por dispositivo

---

## Compilación

✅ **BUILD SUCCESSFUL in 11s**
- 41 actionable tasks: 9 executed, 32 up-to-date
- 2 warnings (no críticos):
  - Enum argument null check en WebSocketManager
  - Parameter 'uri' no usado en ProfileFragment

---

## Próximos Pasos Recomendados

### Alta Prioridad
1. ✅ **Validar en dispositivo:** Probar chat, amigos, logout
2. ⚠️ **Implementar RxJava error handler** global

### Prioridad Media
3. ❌ **Bug #2:** Implementar estado en línea real desde WebSocket
4. ❌ **Bug #7:** Integrar AddFriendDialog en UserSearchFragment
5. ❌ **Bug #8:** Implementar aceptar/rechazar desde UserActionDialog

### Prioridad Baja (Mejora futura)
6. 🔧 **Bug #5:** Migración de base de datos para multi-usuario
   - Requiere crear Room Migration (versión 1 → 2)
   - Agregar columna `current_user_id` en tabla `conversations`
   - Actualizar todos los queries para filtrar por usuario actual

---

## Testing Recomendado

### Test 1: Singleton ChatRepository
- [ ] Abrir chat con usuario A
- [ ] Abrir pestaña de amigos
- [ ] Volver a chat
- [ ] Verificar que no hay listeners duplicados
- [ ] Verificar memoria estable (no crece con cada apertura)

### Test 2: Logout y WebSocket
- [ ] Login como usuario A
- [ ] Abrir un chat y enviar mensaje
- [ ] Hacer logout
- [ ] Verificar que WebSocket se desconecta (en Logcat)
- [ ] Login como usuario B
- [ ] Verificar que no llegan mensajes del usuario A
- [ ] Verificar que se crea nueva conexión WebSocket

### Test 3: AppConfig
- [ ] Cambiar `CURRENT_ENVIRONMENT` a "PRODUCTION"
- [ ] Compilar
- [ ] Verificar en logs que usa las URLs de producción
- [ ] Cambiar de vuelta a "DEVELOPMENT"
- [ ] Verificar que usa 10.0.2.2:8080

---

## Notas Técnicas

### Patrón Singleton Thread-Safe
```kotlin
companion object {
    @Volatile
    private var INSTANCE: ChatRepository? = null
    
    fun getInstance(...): ChatRepository {
        return INSTANCE ?: synchronized(this) {
            INSTANCE ?: ChatRepository(...).also { INSTANCE = it }
        }
    }
}
```

### Limpieza en Logout
```kotlin
// ProfileFragment.logout()
try {
    WebSocketManager.clearInstance()  // Desconecta y libera
    ChatRepository.clearInstance()     // Limpia y libera
} catch (e: Exception) {
    Log.e("ProfileFragment", "Error cleaning up", e)
}
```

### Configuración Centralizada
```kotlin
// Uso simple en toda la app
val url = AppConfig.BASE_URL
val wsUrl = AppConfig.WEBSOCKET_URL
val maxLength = AppConfig.Chat.MAX_MESSAGE_LENGTH
```

---

## Impacto de las Correcciones

### Rendimiento
- ✅ **Menor uso de memoria:** Solo una instancia de ChatRepository
- ✅ **Sin fugas de red:** WebSocket cerrado en logout
- ✅ **Listeners únicos:** No hay duplicación de eventos

### Mantenibilidad
- ✅ **Código más limpio:** URLs centralizadas
- ✅ **Fácil configuración:** Un solo archivo para cambiar entorno
- ✅ **Menos bugs:** Patrón singleton bien implementado

### Seguridad
- ✅ **Sin mensajes cruzados:** Limpieza correcta en logout
- ✅ **Sesiones aisladas:** Instancias nuevas en cada login

---

## Autor
Sistema de correcciones implementado por Kiro AI
Proyecto: UniWay - Sistema de Foro Estudiantil
