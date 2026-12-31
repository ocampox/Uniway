# Bug Fixes & Refinement Plan
**Task 39: Bug Fixes & Refinement**

## Overview
This document outlines the systematic approach to identifying, prioritizing, and fixing bugs discovered during testing phases, as well as refining UI/UX and performance.

---

## Task 39.1: Fix Critical Bugs Found in Testing

### Bug Tracking Process

#### 1. Bug Identification Sources
- Unit test failures
- E2E test issues
- Performance test bottlenecks
- Security test vulnerabilities
- User testing feedback
- Code review findings

#### 2. Bug Priority Levels

**P0 - Critical (Fix Immediately)**
- App crashes
- Data loss
- Security vulnerabilities
- Cannot send/receive messages
- Authentication failures

**P1 - High (Fix in Current Sprint)**
- Feature broken
- Poor performance (<50 FPS)
- Memory leaks
- WebSocket disconnections
- Incorrect data display

**P2 - Medium (Fix in Next Sprint)**
- UI glitches
- Minor UX issues
- Edge case failures
- Non-critical errors

**P3 - Low (Backlog)**
- Cosmetic issues
- Enhancement requests
- Nice-to-have features

---

### Common Critical Bugs and Fixes

#### Bug #1: Message Not Sending

**Symptoms:**
- User clicks send button
- Loading indicator appears
- Message never shows in conversation
- No error message displayed

**Root Cause:**
```kotlin
// Potential issue in ConversationViewModel
fun sendMessage(content: String) {
    viewModelScope.launch {
        val result = repository.sendMessage(friendId, friendName, content)
        // Missing error handling
        result.onSuccess {
            _messageSent.value = true
        }
        // onFailure never called - message stuck in SENDING state
    }
}
```

**Fix:**
```kotlin
fun sendMessage(content: String) {
    if (content.isBlank()) {
        _error.value = "El mensaje no puede estar vacío"
        return
    }
    
    viewModelScope.launch {
        _isLoading.value = true
        try {
            val result = repository.sendMessage(friendId, friendName, content)
            result.onSuccess {
                _messageSent.value = true
                _error.value = null
            }.onFailure { exception ->
                _error.value = "Error al enviar mensaje: ${exception.message}"
                // Update message status to ERROR in database
                repository.updateMessageStatus(messageId, MessageStatus.ERROR)
            }
        } catch (e: Exception) {
            _error.value = "Error inesperado: ${e.message}"
        } finally {
            _isLoading.value = false
        }
    }
}
```

**Test After Fix:**
```kotlin
@Test
fun `sendMessage handles network error gracefully`() = runTest {
    // Arrange
    val error = IOException("Network error")
    `when`(repository.sendMessage(any(), any(), any()))
        .thenReturn(Result.failure(error))
    
    // Act
    viewModel.sendMessage("Test message")
    advanceUntilIdle()
    
    // Assert
    assertNotNull(viewModel.error.value)
    assertTrue(viewModel.error.value!!.contains("Error al enviar mensaje"))
}
```

---

#### Bug #2: WebSocket Reconnection Loop

**Symptoms:**
- User loses connection
- App attempts to reconnect infinitely
- Battery drain
- UI freezes

**Root Cause:**
```kotlin
// WebSocketManager.kt - No exponential backoff
fun reconnect() {
    scope.launch {
        while (!isConnected) {
            connect()  // Reconnects immediately on failure
            delay(1000)  // Always 1 second, causes tight loop
        }
    }
}
```

**Fix:**
```kotlin
private var reconnectAttempts = 0
private val maxReconnectAttempts = 5
private val baseDelay = 1000L // 1 second

fun reconnect() {
    scope.launch {
        reconnectAttempts = 0
        while (!isConnected && reconnectAttempts < maxReconnectAttempts) {
            val delay = calculateBackoffDelay(reconnectAttempts)
            Log.d(TAG, "Reconnection attempt ${reconnectAttempts + 1}/$maxReconnectAttempts in ${delay}ms")
            
            delay(delay)
            
            try {
                connect()
                if (isConnected) {
                    reconnectAttempts = 0
                    break
                }
            } catch (e: Exception) {
                Log.e(TAG, "Reconnection failed: ${e.message}")
            }
            
            reconnectAttempts++
        }
        
        if (!isConnected) {
            _connectionState.value = ConnectionState.ERROR
            Log.e(TAG, "Max reconnection attempts reached")
        }
    }
}

private fun calculateBackoffDelay(attempt: Int): Long {
    // Exponential backoff: 1s, 2s, 4s, 8s, 16s, max 30s
    return minOf(baseDelay * (1 shl attempt), 30000L)
}
```

**Test After Fix:**
```kotlin
@Test
fun `reconnect uses exponential backoff`() = runTest {
    // Simulate failed connections
    repeat(3) {
        manager.reconnect()
        // Verify delays increase: 1s, 2s, 4s
    }
}
```

---

#### Bug #3: Memory Leak in ConversationFragment

**Symptoms:**
- Memory usage grows over time
- App slows down after multiple conversations
- OOM (Out of Memory) errors

**Root Cause:**
```kotlin
// ConversationFragment.kt
private lateinit var messageAdapter: MessageAdapter

override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)
    
    viewModel.messages.observe(viewLifecycleOwner) { messages ->
        messageAdapter.submitList(messages)
    }
    // Observer not cleaned up - causes leak
}
```

**Fix:**
```kotlin
private var _binding: FragmentConversationBinding? = null
private val binding get() = _binding!!
private var messageAdapter: MessageAdapter? = null

override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)
    
    messageAdapter = MessageAdapter(currentUserId) { message ->
        onMessageLongClick(message)
    }
    
    binding.recyclerViewMessages.adapter = messageAdapter
    
    // Use viewLifecycleOwner for proper cleanup
    viewModel.messages.observe(viewLifecycleOwner) { messages ->
        messageAdapter?.submitList(messages)
    }
}

override fun onDestroyView() {
    // Clean up to prevent leaks
    messageAdapter = null
    _binding = null
    super.onDestroyView()
}
```

**Test After Fix:**
```bash
# Use LeakCanary to verify
dependencies {
    debugImplementation("com.squareup.leakcanary:leakcanary-android:2.12")
}

# Navigate to conversation 10 times
# Check LeakCanary reports - should be 0 leaks
```

---

#### Bug #4: Pagination Loading Wrong Messages

**Symptoms:**
- User scrolls to top to load more messages
- Wrong messages appear
- Duplicated messages
- Scroll position jumps

**Root Cause:**
```kotlin
// ConversationViewModel.kt
fun loadMoreMessages() {
    viewModelScope.launch {
        val oldestMessageId = _messages.value?.firstOrNull()?.id ?: return@launch
        // Using firstOrNull() instead of last - loads wrong direction
        val olderMessages = repository.loadMoreMessages(
            friendId, 
            friendName, 
            oldestMessageId,
            limit = 20
        )
    }
}
```

**Fix:**
```kotlin
fun loadMoreMessages() {
    if (isLoadingMore.value == true || !hasMore.value!!) return
    
    viewModelScope.launch {
        _isLoadingMore.value = true
        
        val currentMessages = _messages.value ?: emptyList()
        // Get the OLDEST message (smallest timestamp)
        val oldestMessage = currentMessages.minByOrNull { it.sentAt }
        
        if (oldestMessage == null) {
            _isLoadingMore.value = false
            return@launch
        }
        
        val result = repository.loadMoreMessages(
            friendId,
            friendName,
            beforeMessageId = oldestMessage.id,
            limit = 20
        )
        
        result.onSuccess { olderMessages ->
            if (olderMessages.isEmpty()) {
                _hasMore.value = false
            } else {
                // Prepend older messages to the beginning of the list
                val updatedList = olderMessages + currentMessages
                _messages.value = updatedList
            }
        }.onFailure { exception ->
            _error.value = "Error al cargar mensajes anteriores: ${exception.message}"
        }
        
        _isLoadingMore.value = false
    }
}
```

**Test After Fix:**
```kotlin
@Test
fun `loadMoreMessages prepends older messages correctly`() = runTest {
    // Arrange
    val existingMessages = listOf(
        createMessage(id = "msg2", sentAt = now.minusHours(1)),
        createMessage(id = "msg3", sentAt = now)
    )
    viewModel._messages.value = existingMessages
    
    val olderMessages = listOf(
        createMessage(id = "msg1", sentAt = now.minusHours(2))
    )
    `when`(repository.loadMoreMessages(any(), any(), eq("msg2"), eq(20)))
        .thenReturn(Result.success(olderMessages))
    
    // Act
    viewModel.loadMoreMessages()
    advanceUntilIdle()
    
    // Assert
    val messages = viewModel.messages.value!!
    assertEquals(3, messages.size)
    assertEquals("msg1", messages[0].id) // Oldest first
    assertEquals("msg3", messages[2].id) // Newest last
}
```

---

#### Bug #5: Friend Request Notifications Not Working

**Symptoms:**
- User sends friend request
- Recipient doesn't receive notification
- Badge count not updated

**Root Cause:**
```kotlin
// FriendRepository.kt
suspend fun acceptFriendRequest(requestId: String): Result<Unit> {
    return try {
        val response = apiService.acceptFriendRequest("Bearer $token", requestId)
        if (response.isSuccessful) {
            Result.success(Unit)
            // Missing: Notify other user about acceptance
        } else {
            Result.failure(Exception("Failed to accept request"))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}
```

**Fix:**
```kotlin
suspend fun acceptFriendRequest(requestId: String): Result<Unit> {
    return try {
        val response = apiService.acceptFriendRequest("Bearer $token", requestId)
        if (response.isSuccessful) {
            // Send WebSocket notification to sender
            webSocketManager.sendNotification(
                type = "FRIEND_REQUEST_ACCEPTED",
                recipientId = getSenderIdFromRequest(requestId)
            )
            
            // Update local badge count
            updatePendingRequestCount()
            
            Result.success(Unit)
        } else {
            Result.failure(Exception(response.message()))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

private suspend fun updatePendingRequestCount() {
    val requests = getFriendRequests().getOrNull() ?: emptyList()
    val pendingCount = requests.filter { it.status == FriendRequestStatus.PENDING }.size
    _pendingRequestCountFlow.emit(pendingCount)
}
```

---

## Task 39.2: Fix UI/UX Issues

### UI Issue #1: Keyboard Covers Input Field

**Problem:**
- User types message
- Keyboard covers input field
- Cannot see what they're typing

**Fix:**
```xml
<!-- fragment_conversation.xml -->
<androidx.constraintlayout.widget.ConstraintLayout
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:fitsSystemWindows="true">
    
    <!-- Add windowSoftInputMode to MainActivity -->
</androidx.constraintlayout.widget.ConstraintLayout>
```

```kotlin
// MainActivity.kt
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    
    // Handle keyboard for conversation screen
    window.setSoftInputMode(
        WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
    )
}
```

---

### UI Issue #2: Scroll to Bottom Button Doesn't Hide

**Problem:**
- Scroll to bottom FAB stays visible even at bottom
- Blocks view of latest messages

**Fix:**
```kotlin
// ConversationFragment.kt
private fun setupScrollListener() {
    binding.recyclerViewMessages.addOnScrollListener(object : RecyclerView.OnScrollListener() {
        override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
            super.onScrolled(recyclerView, dx, dy)
            
            val layoutManager = recyclerView.layoutManager as LinearLayoutManager
            val lastVisiblePosition = layoutManager.findLastCompletelyVisibleItemPosition()
            val totalItems = messageAdapter.itemCount
            
            // Show/hide FAB based on position
            if (totalItems > 0 && lastVisiblePosition == totalItems - 1) {
                binding.fabScrollToBottom.hide()
            } else if (totalItems > 10) {
                binding.fabScrollToBottom.show()
            }
        }
    })
}
```

---

### UI Issue #3: Empty State Not Showing

**Problem:**
- User has no conversations
- Empty screen with no guidance
- Confusing UX

**Fix:**
```kotlin
// ChatListFragment.kt
private fun observeConversations() {
    viewModel.conversations.observe(viewLifecycleOwner) { conversations ->
        if (conversations.isEmpty()) {
            binding.recyclerViewConversations.visibility = View.GONE
            binding.layoutEmptyState.visibility = View.VISIBLE
            binding.swipeRefreshLayout.isEnabled = false
        } else {
            binding.recyclerViewConversations.visibility = View.VISIBLE
            binding.layoutEmptyState.visibility = View.GONE
            binding.swipeRefreshLayout.isEnabled = true
        }
        
        adapter.submitList(conversations)
    }
}
```

---

### UX Issue #4: No Loading Feedback

**Problem:**
- User performs action
- No visual feedback
- User doesn't know if action succeeded

**Fix:**
```kotlin
// Add loading states to all ViewModels
private val _isLoading = MutableLiveData<Boolean>()
val isLoading: LiveData<Boolean> = _isLoading

fun performAction() {
    viewModelScope.launch {
        _isLoading.value = true
        try {
            // Perform action
            repository.doSomething()
        } finally {
            _isLoading.value = false
        }
    }
}
```

```kotlin
// Observe in Fragment
viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
    if (isLoading) {
        binding.progressBar.visibility = View.VISIBLE
        binding.buttonAction.isEnabled = false
    } else {
        binding.progressBar.visibility = View.GONE
        binding.buttonAction.isEnabled = true
    }
}
```

---

## Task 39.3: Optimize Performance Bottlenecks

### Performance Issue #1: Slow Scrolling in Long Conversations

**Problem:**
- Conversation with 1000+ messages
- Scroll FPS drops below 50
- Janky experience

**Fix:**
```kotlin
// MessageAdapter.kt - Use DiffUtil efficiently
class MessageDiffCallback : DiffUtil.ItemCallback<ChatMessage>() {
    override fun areItemsTheSame(oldItem: ChatMessage, newItem: ChatMessage): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItem: ChatMessage, newItem: ChatMessage): Boolean {
        // Only compare fields that affect UI
        return oldItem.content == newItem.content &&
               oldItem.status == newItem.status &&
               oldItem.readAt == newItem.readAt
        // Don't compare all fields - too expensive
    }
}
```

```kotlin
// ConversationFragment.kt - Optimize RecyclerView
binding.recyclerViewMessages.apply {
    setHasFixedSize(true)
    setItemViewCacheSize(20)
    recycledViewPool.setMaxRecycledViews(MESSAGE_TYPE_SENT, 15)
    recycledViewPool.setMaxRecycledViews(MESSAGE_TYPE_RECEIVED, 15)
    
    // Use PrefetchingLinearLayoutManager (already implemented)
    layoutManager = PrefetchingLinearLayoutManager(requireContext())
}
```

---

### Performance Issue #2: Friends List Loads Slowly

**Problem:**
- 100+ friends
- Takes 3+ seconds to load
- UI freezes during load

**Fix:**
```kotlin
// FriendsRepository.kt - Add caching
private var cachedFriends: List<Friend>? = null
private var cacheTimestamp: Long = 0
private val CACHE_DURATION = 5 * 60 * 1000 // 5 minutes

suspend fun getFriends(forceRefresh: Boolean = false): Result<List<Friend>> {
    // Return cached data if still valid
    if (!forceRefresh && cachedFriends != null) {
        val cacheAge = System.currentTimeMillis() - cacheTimestamp
        if (cacheAge < CACHE_DURATION) {
            return Result.success(cachedFriends!!)
        }
    }
    
    return try {
        val response = apiService.getFriends("Bearer $token")
        if (response.isSuccessful) {
            val friends = response.body() ?: emptyList()
            
            // Update cache
            cachedFriends = friends
            cacheTimestamp = System.currentTimeMillis()
            
            Result.success(friends)
        } else {
            Result.failure(Exception(response.message()))
        }
    } catch (e: Exception) {
        // Return stale cache on network error
        if (cachedFriends != null) {
            Result.success(cachedFriends!!)
        } else {
            Result.failure(e)
        }
    }
}
```

---

### Performance Issue #3: Image Loading Causes Stuttering

**Problem:**
- Profile pictures load on main thread
- Causes scroll stuttering
- Bad UX

**Fix:**
Already implemented with Coil in Task 32.1, but verify:

```kotlin
// ImageLoader.kt - Ensure background loading
fun loadProfilePicture(imageView: ImageView, imageUrl: String?) {
    imageView.load(imageUrl) {
        crossfade(true)
        crossfade(200)
        placeholder(R.drawable.ic_profile)
        error(R.drawable.ic_profile)
        transformations(CircleCropTransformation())
        
        // Ensure background processing
        dispatcher(Dispatchers.IO)
        
        // Memory and disk cache
        memoryCachePolicy(CachePolicy.ENABLED)
        diskCachePolicy(CachePolicy.ENABLED)
    }
}
```

---

## Bug Fix Verification Checklist

### Before Marking Bug as Fixed
- [ ] Root cause identified and documented
- [ ] Fix implemented with clean code
- [ ] Unit test added for the bug
- [ ] Manual testing performed
- [ ] No new bugs introduced (regression testing)
- [ ] Performance impact measured
- [ ] Code reviewed by peer
- [ ] Documentation updated if needed

### Regression Testing
After each fix, test:
- [ ] Related features still work
- [ ] No new crashes introduced
- [ ] Performance not degraded
- [ ] UI still renders correctly
- [ ] Error handling still works

---

## Continuous Improvement Process

### Weekly Bug Triage
1. Review all new bugs
2. Assign priority levels
3. Assign to team members
4. Set fix deadlines

### Monthly Code Quality Review
1. Run static analysis tools
2. Review code coverage
3. Check for technical debt
4. Plan refactoring sprints

### Post-Release Monitoring
1. Monitor crash reports (Firebase Crashlytics)
2. Track ANR (Application Not Responding) rates
3. Review user feedback
4. Prioritize fixes for next release

---

**Task 39 Status:** Bug fix and refinement plan documented  
**Estimated Time:** 16 hours (8h critical bugs + 4h UI/UX + 4h performance)  
**Success Criteria:** Zero P0 bugs, <5 P1 bugs remaining  
**Code Quality Target:** 80%+ test coverage, <3% crash rate
