package com.universidad.uniway.network.websocket

import android.util.Log
import com.google.gson.Gson
import com.universidad.uniway.data.model.ChatMessage
import com.universidad.uniway.data.model.TypingEvent
import com.universidad.uniway.network.dto.ChatMessageResponseDto
import com.universidad.uniway.network.dto.SendMessageDto
import com.universidad.uniway.network.dto.parseIsoLocalDateTime
import io.reactivex.Observable
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.disposables.CompositeDisposable
import io.reactivex.disposables.Disposable
import io.reactivex.schedulers.Schedulers
import ua.naiksoftware.stomp.Stomp
import ua.naiksoftware.stomp.StompClient
import ua.naiksoftware.stomp.dto.LifecycleEvent
import ua.naiksoftware.stomp.dto.StompHeader
import java.time.LocalDateTime
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

/**
 * Administrador singleton/compartido de conexión WebSocket con protocolo STOMP.
 * Requirements: 11.1, 11.2, 11.3, 11.4, 11.6, 11.7, 12.4
 */
class WebSocketManager(
    private val baseUrl: String = DEFAULT_WS_URL,
    @Volatile private var token: String,
    @Volatile private var userId: String
) {
    companion object {
        private const val TAG = "WebSocketManager"
        val DEFAULT_WS_URL = com.universidad.uniway.config.AppConfig.WEBSOCKET_URL

        private const val INITIAL_RETRY_DELAY_MS = 1000L
        private const val MAX_RETRY_DELAY_MS = 16000L
        private const val RETRY_MULTIPLIER = 2
        private const val HEARTBEAT_INTERVAL_MS = 30000L
        private const val TYPING_THROTTLE_MS = 1000L

        @Volatile
        private var instance: WebSocketManager? = null

        fun getInstance(
            token: String,
            userId: String,
            baseUrl: String = DEFAULT_WS_URL
        ): WebSocketManager {
            return instance?.also { existing ->
                existing.updateCredentialsIfNeeded(token, userId)
            } ?: synchronized(this) {
                instance?.also { existing ->
                    existing.updateCredentialsIfNeeded(token, userId)
                } ?: WebSocketManager(baseUrl = baseUrl, token = token, userId = userId).also {
                    instance = it
                }
            }
        }
        
        fun clearInstance() {
            synchronized(this) {
                instance?.let { manager ->
                    manager.disconnect()
                    manager.compositeDisposable.clear()
                }
                instance = null
                Log.d(TAG, "WebSocketManager instance cleared")
            }
        }
    }

    private var stompClient: StompClient? = null
    private val compositeDisposable = CompositeDisposable()
    private val gson = Gson()

    @Volatile
    private var isConnected = false
    @Volatile
    private var isConnecting = false
    @Volatile
    private var manualDisconnect = false
    private var reconnectAttempts = 0
    private var reconnectDisposable: Disposable? = null
    private var heartbeatDisposable: Disposable? = null

    private val messageListeners = CopyOnWriteArrayList<MessageListener>()
    private val typingListeners = CopyOnWriteArrayList<TypingListener>()
    private val connectionListeners = CopyOnWriteArrayList<ConnectionListener>()
    private val onlineStatusListeners = CopyOnWriteArrayList<OnlineStatusListener>()
    private val friendRequestAcceptedListeners = CopyOnWriteArrayList<FriendRequestAcceptedListener>()

    private var lastTypingEventTime = 0L
    private var typingEventDisposable: Disposable? = null

    @Synchronized
    fun updateCredentialsIfNeeded(newToken: String, newUserId: String) {
        val changed = (newToken != token && newToken.isNotBlank()) ||
                (newUserId != userId && newUserId.isNotBlank())
        if (newToken.isNotBlank()) token = newToken
        if (newUserId.isNotBlank()) userId = newUserId
        if (changed && (isConnected || isConnecting)) {
            disconnect()
            connect()
        }
    }

    @Synchronized
    fun connect() {
        if (isConnected || isConnecting) {
            return
        }
        if (userId.isBlank() && token.isBlank()) {
            Log.w(TAG, "Skipping WebSocket connect: missing user credentials")
            return
        }

        manualDisconnect = false
        isConnecting = true
        Log.d(TAG, "Connecting to WebSocket: $baseUrl")

        try {
            stompClient = Stomp.over(
                Stomp.ConnectionProvider.OKHTTP,
                baseUrl
            ).apply {
                val headers = mutableListOf<StompHeader>()
                if (token.isNotBlank()) {
                    headers.add(StompHeader("Authorization", "Bearer $token"))
                }
                if (userId.isNotBlank()) {
                    headers.add(StompHeader("User-Id", userId))
                }

                withClientHeartbeat(HEARTBEAT_INTERVAL_MS.toInt())
                withServerHeartbeat(HEARTBEAT_INTERVAL_MS.toInt())

                lifecycle()
                    .subscribeOn(Schedulers.io())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe(
                        { event -> handleLifecycleEvent(event) },
                        { error -> handleConnectionError(error) }
                    )
                    .also { compositeDisposable.add(it) }

                connect(headers)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error creating STOMP client", e)
            isConnecting = false
            notifyConnectionError(e)
        }
    }

    private fun subscribeToMessages() {
        stompClient?.let { client ->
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
                    { error -> Log.e(TAG, "Error in message subscription", error) }
                )
                .also { compositeDisposable.add(it) }
        }
    }

    private fun subscribeToTypingEvents() {
        stompClient?.let { client ->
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
                    { error -> Log.e(TAG, "Error in typing subscription", error) }
                )
                .also { compositeDisposable.add(it) }
        }
    }

    private fun subscribeToOnlineStatus() {
        stompClient?.let { client ->
            client.topic("/topic/status")
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { message ->
                        try {
                            val dto = gson.fromJson(message.payload, OnlineStatusEventDto::class.java)
                            val ts = parseIsoLocalDateTime(dto.timestamp)
                            onlineStatusListeners.forEach {
                                it.onOnlineStatusChanged(dto.userId, dto.online, ts)
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error parsing online status event", e)
                        }
                    },
                    { error -> Log.e(TAG, "Error in online status subscription", error) }
                )
                .also { compositeDisposable.add(it) }
        }
    }

    private fun subscribeToErrors() {
        stompClient?.let { client ->
            client.topic("/user/queue/errors")
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { message -> Log.w(TAG, "WebSocket error received: ${message.payload}") },
                    { error -> Log.e(TAG, "Error in error subscription", error) }
                )
                .also { compositeDisposable.add(it) }
        }
    }

    private fun subscribeToFriendRequestAccepted() {
        stompClient?.let { client ->
            client.topic("/user/queue/friend-request-accepted")
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { message ->
                        try {
                            val notification = gson.fromJson(
                                message.payload,
                                FriendRequestAcceptedNotification::class.java
                            )
                            Log.d(TAG, "Friend request accepted notification: ${notification.requestId}")
                            notifyFriendRequestAccepted(notification.requestId, notification.receiverId)
                        } catch (e: Exception) {
                            Log.e(TAG, "Error parsing friend request accepted notification", e)
                        }
                    },
                    { error -> Log.e(TAG, "Error in friend request accepted subscription", error) }
                )
                .also { compositeDisposable.add(it) }
        }
    }

    fun sendMessage(receiverId: String, content: String, tempId: String? = null): Boolean {
        if (!isConnected) {
            Log.w(TAG, "Cannot send message: not connected")
            return false
        }

        return try {
            val messageDto = SendMessageDto(receiverId, content, tempId)
            val json = gson.toJson(messageDto)

            stompClient?.send("/app/chat.send", json)
                ?.subscribeOn(Schedulers.io())
                ?.observeOn(AndroidSchedulers.mainThread())
                ?.subscribe(
                    { Log.d(TAG, "Message frame sent successfully") },
                    { error -> Log.e(TAG, "Error sending message frame", error) }
                )
                ?.also { compositeDisposable.add(it) }

            true
        } catch (e: Exception) {
            Log.e(TAG, "Exception sending message", e)
            false
        }
    }

    fun sendTypingEvent(receiverId: String, isTyping: Boolean) {
        if (!isConnected) return

        val currentTime = System.currentTimeMillis()
        if (currentTime - lastTypingEventTime < TYPING_THROTTLE_MS) {
            typingEventDisposable?.dispose()
            typingEventDisposable = Observable.timer(
                TYPING_THROTTLE_MS - (currentTime - lastTypingEventTime),
                TimeUnit.MILLISECONDS
            )
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe { sendTypingEventImmediate(receiverId, isTyping) }
                .also { compositeDisposable.add(it) }
            return
        }

        sendTypingEventImmediate(receiverId, isTyping)
    }

    private fun sendTypingEventImmediate(receiverId: String, isTyping: Boolean) {
        try {
            val typingDto = TypingIndicatorPayload(receiverId, isTyping)
            val json = gson.toJson(typingDto)

            stompClient?.send("/app/chat.typing", json)
                ?.subscribeOn(Schedulers.io())
                ?.observeOn(AndroidSchedulers.mainThread())
                ?.subscribe(
                    { lastTypingEventTime = System.currentTimeMillis() },
                    { error -> Log.e(TAG, "Error sending typing event", error) }
                )
                ?.also { compositeDisposable.add(it) }
        } catch (e: Exception) {
            Log.e(TAG, "Exception sending typing event", e)
        }
    }

    private fun startHeartbeatLoop() {
        heartbeatDisposable?.dispose()
        heartbeatDisposable = Observable.interval(
            HEARTBEAT_INTERVAL_MS,
            HEARTBEAT_INTERVAL_MS,
            TimeUnit.MILLISECONDS
        )
            .subscribeOn(Schedulers.io())
            .subscribe(
                { sendHeartbeat() },
                { error -> Log.e(TAG, "Error in heartbeat loop", error) }
            )
            .also { compositeDisposable.add(it) }
    }

    private fun sendHeartbeat() {
        if (!isConnected) return

        stompClient?.send("/app/heartbeat", "{}")
            ?.subscribeOn(Schedulers.io())
            ?.subscribe(
                { Log.v(TAG, "Heartbeat sent") },
                { error -> Log.e(TAG, "Error sending heartbeat", error) }
            )
            ?.also { compositeDisposable.add(it) }
    }

    @Synchronized
    fun disconnect() {
        Log.d(TAG, "Disconnecting from WebSocket")
        manualDisconnect = true
        isConnected = false
        isConnecting = false
        reconnectAttempts = 0

        heartbeatDisposable?.dispose()
        heartbeatDisposable = null
        reconnectDisposable?.dispose()
        reconnectDisposable = null

        stompClient?.disconnect()
        compositeDisposable.clear()

        notifyDisconnected()
    }

    private fun handleLifecycleEvent(event: LifecycleEvent) {
        when (event.type) {
            LifecycleEvent.Type.OPENED -> {
                Log.i(TAG, "WebSocket connection opened")
                isConnected = true
                isConnecting = false
                reconnectAttempts = 0

                subscribeToMessages()
                subscribeToTypingEvents()
                subscribeToOnlineStatus()
                subscribeToErrors()
                subscribeToFriendRequestAccepted()
                startHeartbeatLoop()

                notifyConnected()
            }

            LifecycleEvent.Type.CLOSED -> {
                Log.i(TAG, "WebSocket connection closed (manual=$manualDisconnect)")
                isConnected = false
                isConnecting = false
                heartbeatDisposable?.dispose()
                heartbeatDisposable = null

                notifyDisconnected()

                if (!manualDisconnect) {
                    scheduleReconnect()
                }
            }

            LifecycleEvent.Type.ERROR -> {
                Log.e(TAG, "WebSocket error: ${event.message}", event.exception)
                isConnecting = false
                event.exception?.let { notifyConnectionError(it) }
                if (!isConnected && !manualDisconnect) {
                    scheduleReconnect()
                }
            }

            LifecycleEvent.Type.FAILED_SERVER_HEARTBEAT -> {
                Log.w(TAG, "Server heartbeat failed")
            }
        }
    }

    private fun handleConnectionError(error: Throwable) {
        Log.e(TAG, "Connection error", error)
        isConnecting = false
        isConnected = false
        heartbeatDisposable?.dispose()
        heartbeatDisposable = null

        notifyConnectionError(error)
        if (!manualDisconnect) {
            scheduleReconnect()
        }
    }

    private fun scheduleReconnect() {
        if (manualDisconnect) return
        reconnectDisposable?.dispose()
        val delay = calculateReconnectDelay()

        Log.d(TAG, "Scheduling reconnect in ${delay}ms (attempt ${reconnectAttempts + 1})")
        reconnectDisposable = Observable.timer(delay, TimeUnit.MILLISECONDS)
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe {
                if (!manualDisconnect) {
                    reconnectAttempts++
                    connect()
                }
            }
            .also { compositeDisposable.add(it) }
    }

    private fun calculateReconnectDelay(): Long {
        val shift = reconnectAttempts.coerceAtMost(4) // 1s, 2s, 4s, 8s, 16s (Req 11.3)
        val delay = INITIAL_RETRY_DELAY_MS * (1L shl shift)
        return delay.coerceIn(INITIAL_RETRY_DELAY_MS, MAX_RETRY_DELAY_MS)
    }

    fun addMessageListener(listener: MessageListener) {
        messageListeners.addIfAbsent(listener)
    }

    fun removeMessageListener(listener: MessageListener) {
        messageListeners.remove(listener)
    }

    fun addTypingListener(listener: TypingListener) {
        typingListeners.addIfAbsent(listener)
    }

    fun removeTypingListener(listener: TypingListener) {
        typingListeners.remove(listener)
    }

    fun addConnectionListener(listener: ConnectionListener) {
        connectionListeners.addIfAbsent(listener)
    }

    fun removeConnectionListener(listener: ConnectionListener) {
        connectionListeners.remove(listener)
    }

    fun addOnlineStatusListener(listener: OnlineStatusListener) {
        onlineStatusListeners.addIfAbsent(listener)
    }

    fun removeOnlineStatusListener(listener: OnlineStatusListener) {
        onlineStatusListeners.remove(listener)
    }

    fun addFriendRequestAcceptedListener(listener: FriendRequestAcceptedListener) {
        friendRequestAcceptedListeners.addIfAbsent(listener)
    }

    fun removeFriendRequestAcceptedListener(listener: FriendRequestAcceptedListener) {
        friendRequestAcceptedListeners.remove(listener)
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

    private fun notifyFriendRequestAccepted(requestId: String, receiverId: String) {
        friendRequestAcceptedListeners.forEach { it.onFriendRequestAccepted(requestId, receiverId) }
    }

    fun isConnected(): Boolean = isConnected
    fun isConnecting(): Boolean = isConnecting
    fun getReconnectAttempts(): Int = reconnectAttempts
}

interface MessageListener {
    fun onMessageReceived(message: ChatMessage)
}

interface TypingListener {
    fun onTypingEvent(event: TypingEvent)
}

interface ConnectionListener {
    fun onConnected()
    fun onDisconnected()
    fun onError(error: Throwable)
}

interface OnlineStatusListener {
    fun onOnlineStatusChanged(userId: String, isOnline: Boolean, lastSeen: LocalDateTime?)
}

interface FriendRequestAcceptedListener {
    fun onFriendRequestAccepted(requestId: String, receiverId: String)
}

private data class TypingIndicatorPayload(
    val receiverId: String,
    val typing: Boolean
)

private data class TypingEventDto(
    val senderId: String,
    val receiverId: String,
    val typing: Boolean,
    val timestamp: String?
) {
    fun toModel(): TypingEvent {
        return TypingEvent(
            userId = senderId,
            receiverId = receiverId,
            isTyping = typing,
            timestamp = parseIsoLocalDateTime(timestamp) ?: LocalDateTime.now()
        )
    }
}

private data class OnlineStatusEventDto(
    val userId: String,
    val online: Boolean,
    val timestamp: String?
)
