package com.universidad.uniway.network.websocket

import android.util.Log
import com.google.gson.Gson
import com.universidad.uniway.data.model.ChatMessage
import com.universidad.uniway.data.model.MessageStatus
import com.universidad.uniway.data.model.TypingEvent
import com.universidad.uniway.network.dto.ChatMessageResponseDto
import com.universidad.uniway.network.dto.SendMessageDto
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.disposables.CompositeDisposable
import io.reactivex.disposables.Disposable
import io.reactivex.schedulers.Schedulers
import ua.naiksoftware.stomp.Stomp
import ua.naiksoftware.stomp.StompClient
import ua.naiksoftware.stomp.dto.LifecycleEvent
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Administrador de conexión WebSocket para mensajería en tiempo real.
 * Utiliza protocolo STOMP sobre WebSocket.
 * 
 * Requirements: 11.1, 11.2, 11.3, 11.4
 */
class WebSocketManager(
    private val baseUrl: String = "ws://10.0.2.2:8080/ws",
    private val token: String,
    private val userId: String
) {
    companion object {
        private const val TAG = "WebSocketManager"
        
        // Intervalos de reconexión (exponential backoff)
        private const val INITIAL_RETRY_DELAY_MS = 1000L
        private const val MAX_RETRY_DELAY_MS = 30000L
        private const val RETRY_MULTIPLIER = 2
        
        // Intervalo de heartbeat
        private const val HEARTBEAT_INTERVAL_MS = 30000L
        
        // Throttling para typing events
        private const val TYPING_THROTTLE_MS = 1000L
    }
    
    private var stompClient: StompClient? = null
    private val compositeDisposable = CompositeDisposable()
    private val gson = Gson()
    
    // Estado de conexión
    private var isConnected = false
    private var isConnecting = false
    private var reconnectAttempts = 0
    private var reconnectDisposable: Disposable? = null
    
    // Listeners
    private val messageListeners = mutableListOf<MessageListener>()
    private val typingListeners = mutableListOf<TypingListener>()
    private val connectionListeners = mutableListOf<ConnectionListener>()
    
    // Control de throttling para typing events
    private var lastTypingEventTime = 0L
    private var typingEventDisposable: Disposable? = null
    
    /**
     * Conecta al servidor WebSocket con autenticación JWT.
     * Requirements: 11.1, 13.6
     */
    fun connect() {
        if (isConnected || isConnecting) {
            Log.w(TAG, "Already connected or connecting")
            return
        }
        
        isConnecting = true
        Log.d(TAG, "Connecting to WebSocket: $baseUrl")
        
        try {
            // Crear cliente STOMP
            stompClient = Stomp.over(
                Stomp.ConnectionProvider.OKHTTP,
                baseUrl
            ).apply {
                // Configurar headers de conexión (JWT + User-Id)
                val headers = mutableListOf<ua.naiksoftware.stomp.dto.StompHeader>()
                headers.add(ua.naiksoftware.stomp.dto.StompHeader("Authorization", "Bearer $token"))
                headers.add(ua.naiksoftware.stomp.dto.StompHeader("User-Id", userId))
                
                withClientHeartbeat(HEARTBEAT_INTERVAL_MS.toInt())
                withServerHeartbeat(HEARTBEAT_INTERVAL_MS.toInt())
                
                // Escuchar eventos de ciclo de vida
                lifecycle()
                    .subscribeOn(Schedulers.io())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe(
                        { event -> handleLifecycleEvent(event) },
                        { error -> handleConnectionError(error) }
                    )
                    .also { compositeDisposable.add(it) }
                
                // Conectar con headers
                connect(headers)
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Error creating STOMP client", e)
            isConnecting = false
            notifyConnectionError(e)
        }
    }
    
    /**
     * Suscribe a mensajes entrantes del usuario actual.
     * Requirements: 6.5, 11.4
     */
    private fun subscribeToMessages() {
        stompClient?.let { client ->
            // Suscribirse a cola personal de mensajes
            client.topic("/user/queue/messages")
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { message ->
                        try {
                            val messageDto = gson.fromJson(
                                message.payload,
                                ChatMessageResponseDto::class.java
                            )
                            val chatMessage = messageDto.toModel(userId)
                            notifyMessageReceived(chatMessage)
                        } catch (e: Exception) {
                            Log.e(TAG, "Error parsing message", e)
                        }
                    },
                    { error ->
                        Log.e(TAG, "Error in message subscription", error)
                    }
                )
                .also { compositeDisposable.add(it) }
            
            Log.d(TAG, "Subscribed to /user/queue/messages")
        }
    }
    
    /**
     * Suscribe a eventos de escritura (typing indicators).
     * Requirements: 8.1, 8.2
     */
    private fun subscribeToTypingEvents() {
        stompClient?.let { client ->
            // Suscribirse a cola personal de typing events
            client.topic("/user/queue/typing")
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { message ->
                        try {
                            val typingEvent = gson.fromJson(
                                message.payload,
                                TypingEventDto::class.java
                            )
                            notifyTypingEvent(typingEvent.toModel())
                        } catch (e: Exception) {
                            Log.e(TAG, "Error parsing typing event", e)
                        }
                    },
                    { error ->
                        Log.e(TAG, "Error in typing subscription", error)
                    }
                )
                .also { compositeDisposable.add(it) }
            
            Log.d(TAG, "Subscribed to /user/queue/typing")
        }
    }
    
    /**
     * Suscribe a errores del WebSocket.
     */
    private fun subscribeToErrors() {
        stompClient?.let { client ->
            client.topic("/user/queue/errors")
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { message ->
                        Log.w(TAG, "WebSocket error received: ${message.payload}")
                    },
                    { error ->
                        Log.e(TAG, "Error in error subscription", error)
                    }
                )
                .also { compositeDisposable.add(it) }
        }
    }
    
    /**
     * Envía un mensaje de chat a través de WebSocket.
     * Requirements: 6.1, 6.3
     */
    fun sendMessage(receiverId: String, content: String): Boolean {
        if (!isConnected) {
            Log.w(TAG, "Cannot send message: not connected")
            return false
        }
        
        try {
            val messageDto = SendMessageDto(receiverId, content)
            val json = gson.toJson(messageDto)
            
            stompClient?.send("/app/chat.send", json)
                ?.subscribeOn(Schedulers.io())
                ?.observeOn(AndroidSchedulers.mainThread())
                ?.subscribe(
                    {
                        Log.d(TAG, "Message sent successfully")
                    },
                    { error ->
                        Log.e(TAG, "Error sending message", error)
                    }
                )
                ?.also { compositeDisposable.add(it) }
            
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Exception sending message", e)
            return false
        }
    }
    
    /**
     * Envía un evento de typing con throttling.
     * Requirements: 8.1, 8.5
     */
    fun sendTypingEvent(receiverId: String, isTyping: Boolean) {
        if (!isConnected) return
        
        val currentTime = System.currentTimeMillis()
        
        // Throttling: no enviar más de un evento por segundo
        if (currentTime - lastTypingEventTime < TYPING_THROTTLE_MS) {
            // Cancelar evento anterior programado si existe
            typingEventDisposable?.dispose()
            
            // Programar envío después del throttle
            typingEventDisposable = io.reactivex.Observable.timer(
                TYPING_THROTTLE_MS - (currentTime - lastTypingEventTime),
                TimeUnit.MILLISECONDS
            )
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe {
                    sendTypingEventImmediate(receiverId, isTyping)
                }
                .also { compositeDisposable.add(it) }
            
            return
        }
        
        sendTypingEventImmediate(receiverId, isTyping)
    }
    
    /**
     * Envía un evento de typing inmediatamente (sin throttling).
     */
    private fun sendTypingEventImmediate(receiverId: String, isTyping: Boolean) {
        try {
            val typingDto = TypingIndicatorDto(receiverId, isTyping)
            val json = gson.toJson(typingDto)
            
            stompClient?.send("/app/chat.typing", json)
                ?.subscribeOn(Schedulers.io())
                ?.observeOn(AndroidSchedulers.mainThread())
                ?.subscribe(
                    {
                        Log.d(TAG, "Typing event sent: isTyping=$isTyping")
                        lastTypingEventTime = System.currentTimeMillis()
                    },
                    { error ->
                        Log.e(TAG, "Error sending typing event", error)
                    }
                )
                ?.also { compositeDisposable.add(it) }
            
        } catch (e: Exception) {
            Log.e(TAG, "Exception sending typing event", e)
        }
    }
    
    /**
     * Envía heartbeat para mantener conexión activa.
     */
    private fun sendHeartbeat() {
        if (!isConnected) return
        
        stompClient?.send("/app/heartbeat", "")
            ?.subscribeOn(Schedulers.io())
            ?.subscribe(
                { Log.d(TAG, "Heartbeat sent") },
                { error -> Log.e(TAG, "Error sending heartbeat", error) }
            )
            ?.also { compositeDisposable.add(it) }
    }
    
    /**
     * Desconecta del servidor WebSocket.
     * Requirements: 11.7
     */
    fun disconnect() {
        Log.d(TAG, "Disconnecting from WebSocket")
        
        isConnected = false
        isConnecting = false
        reconnectAttempts = 0
        
        reconnectDisposable?.dispose()
        reconnectDisposable = null
        
        stompClient?.disconnect()
        compositeDisposable.clear()
        
        notifyDisconnected()
    }
    
    /**
     * Maneja eventos del ciclo de vida de la conexión.
     */
    private fun handleLifecycleEvent(event: LifecycleEvent) {
        when (event.type) {
            LifecycleEvent.Type.OPENED -> {
                Log.i(TAG, "WebSocket connection opened")
                isConnected = true
                isConnecting = false
                reconnectAttempts = 0
                
                // Suscribirse a topics
                subscribeToMessages()
                subscribeToTypingEvents()
                subscribeToErrors()
                
                notifyConnected()
            }
            
            LifecycleEvent.Type.CLOSED -> {
                Log.i(TAG, "WebSocket connection closed")
                isConnected = false
                isConnecting = false
                
                notifyDisconnected()
                
                // Intentar reconexión si no fue desconexión manual
                if (reconnectAttempts < Int.MAX_VALUE) {
                    scheduleReconnect()
                }
            }
            
            LifecycleEvent.Type.ERROR -> {
                Log.e(TAG, "WebSocket error: ${event.message}")
                isConnecting = false
                
                if (!isConnected) {
                    scheduleReconnect()
                }
            }
            
            LifecycleEvent.Type.FAILED_SERVER_HEARTBEAT -> {
                Log.w(TAG, "Server heartbeat failed")
                // El cliente automáticamente reconectará
            }
        }
    }
    
    /**
     * Maneja errores de conexión.
     */
    private fun handleConnectionError(error: Throwable) {
        Log.e(TAG, "Connection error", error)
        isConnecting = false
        isConnected = false
        
        notifyConnectionError(error)
        scheduleReconnect()
    }
    
    /**
     * Programa un intento de reconexión con exponential backoff.
     * Requirements: 11.3, 11.4
     */
    private fun scheduleReconnect() {
        // Cancelar reconexión anterior si existe
        reconnectDisposable?.dispose()
        
        // Calcular delay con exponential backoff
        val delay = calculateReconnectDelay()
        
        Log.d(TAG, "Scheduling reconnect in ${delay}ms (attempt ${reconnectAttempts + 1})")
        
        reconnectDisposable = io.reactivex.Observable.timer(delay, TimeUnit.MILLISECONDS)
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe {
                Log.d(TAG, "Attempting reconnection...")
                reconnectAttempts++
                connect()
            }
            .also { compositeDisposable.add(it) }
    }
    
    /**
     * Calcula el delay para el próximo intento de reconexión (exponential backoff).
     */
    private fun calculateReconnectDelay(): Long {
        val delay = INITIAL_RETRY_DELAY_MS * Math.pow(
            RETRY_MULTIPLIER.toDouble(),
            reconnectAttempts.toDouble()
        ).toLong()
        
        return delay.coerceIn(INITIAL_RETRY_DELAY_MS, MAX_RETRY_DELAY_MS)
    }
    
    // ========================================================================
    // LISTENER MANAGEMENT
    // ========================================================================
    
    fun addMessageListener(listener: MessageListener) {
        if (!messageListeners.contains(listener)) {
            messageListeners.add(listener)
        }
    }
    
    fun removeMessageListener(listener: MessageListener) {
        messageListeners.remove(listener)
    }
    
    fun addTypingListener(listener: TypingListener) {
        if (!typingListeners.contains(listener)) {
            typingListeners.add(listener)
        }
    }
    
    fun removeTypingListener(listener: TypingListener) {
        typingListeners.remove(listener)
    }
    
    fun addConnectionListener(listener: ConnectionListener) {
        if (!connectionListeners.contains(listener)) {
            connectionListeners.add(listener)
        }
    }
    
    fun removeConnectionListener(listener: ConnectionListener) {
        connectionListeners.remove(listener)
    }
    
    private fun notifyMessageReceived(message: ChatMessage) {
        messageListeners.forEach { it.onMessageReceived(message) }
    }
    
    private fun notifyTypingEvent(event: TypingEvent) {
        typingListeners.forEach { it.onTypingEvent(event) }
    }
    
    private fun notifyConnected() {
        connectionListeners.forEach { it.onConnected() }
    }
    
    private fun notifyDisconnected() {
        connectionListeners.forEach { it.onDisconnected() }
    }
    
    private fun notifyConnectionError(error: Throwable) {
        connectionListeners.forEach { it.onError(error) }
    }
    
    // ========================================================================
    // GETTERS
    // ========================================================================
    
    fun isConnected(): Boolean = isConnected
    
    fun isConnecting(): Boolean = isConnecting
    
    fun getReconnectAttempts(): Int = reconnectAttempts
}

// ============================================================================
// LISTENER INTERFACES
// ============================================================================

/**
 * Listener para mensajes entrantes.
 * Requirements: 6.5
 */
interface MessageListener {
    fun onMessageReceived(message: ChatMessage)
}

/**
 * Listener para eventos de typing.
 * Requirements: 8.2
 */
interface TypingListener {
    fun onTypingEvent(event: TypingEvent)
}

/**
 * Listener para estado de conexión.
 */
interface ConnectionListener {
    fun onConnected()
    fun onDisconnected()
    fun onError(error: Throwable)
}

// ============================================================================
// DTOs INTERNOS
// ============================================================================

/**
 * DTO para typing indicator (envío).
 */
private data class TypingIndicatorDto(
    val receiverId: String,
    val typing: Boolean
)

/**
 * DTO para typing status (recepción).
 */
private data class TypingEventDto(
    val senderId: String,
    val receiverId: String,
    val typing: Boolean,
    val timestamp: String
) {
    fun toModel(): TypingEvent {
        return TypingEvent(
            userId = senderId,
            receiverId = receiverId,
            isTyping = typing,
            timestamp = LocalDateTime.parse(timestamp)
        )
    }
}
