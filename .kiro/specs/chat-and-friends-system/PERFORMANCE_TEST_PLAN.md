# Performance Test Plan
**Task 37: Performance Testing**

## Overview
This document outlines performance testing scenarios to ensure the Chat and Friends system performs well under realistic load conditions.

---

## Test 37.1: Test App with 100+ Friends

### Objective
Verify that the app remains responsive and performant when a user has 100+ friends in their list.

### Prerequisites
- Test account with 100+ friend connections
- Friends have varying online/offline status
- Some friends have recent messages, some don't

### Test Setup

#### Data Generation Script
```kotlin
// Generate 100 test friends with varied data
fun generateTestFriends(count: Int = 100): List<Friend> {
    val programs = listOf("Ingeniería", "Medicina", "Derecho", "Arquitectura", "Psicología")
    val names = listOf("Juan", "María", "Carlos", "Ana", "Luis", "Sofia", "Pedro", "Laura")
    
    return (1..count).map { i ->
        Friend(
            userId = "test_user_$i",
            fullName = "${names.random()} ${names.random()}",
            email = "user$i@test.com",
            profileImageUrl = if (i % 3 == 0) "https://picsum.photos/200?random=$i" else null,
            program = programs.random(),
            isOnline = i % 5 == 0, // 20% online
            lastSeen = if (i % 5 != 0) LocalDateTime.now().minusHours((i % 24).toLong()) else null,
            friendshipStatus = FriendshipStatus.FRIENDS,
            createdAt = LocalDateTime.now().minusDays((i % 30).toLong())
        )
    }
}
```

### Performance Metrics to Measure

#### 1. Friends List Load Time
**Test:**
1. Clear app cache
2. Open app and log in
3. Navigate to "Amigos" tab
4. Start timer
5. Wait for friends list to fully load
6. Stop timer when last item rendered

**Benchmarks:**
- **Target:** < 1 second for initial render
- **Maximum Acceptable:** < 2 seconds
- **Measure:** Time from tab click to full list display

**Expected Results:**
- ✅ List appears within 1 second
- ✅ Smooth scrolling (60 FPS)
- ✅ Images load progressively
- ✅ No UI freezing

#### 2. Search Performance with Large Dataset
**Test:**
1. Friends list loaded (100+ items)
2. Type search query: "Mar"
3. Measure response time
4. Verify filtered results appear

**Benchmarks:**
- **Target:** < 200ms response time
- **Maximum Acceptable:** < 500ms
- **Measure:** Time from keypress to list update

**Expected Results:**
- ✅ Instant filtering (< 200ms)
- ✅ No lag during typing
- ✅ Correct results displayed

#### 3. Scroll Performance (Frame Rate)
**Test:**
1. Friends list fully loaded
2. Perform fast scroll from top to bottom
3. Measure FPS using Android Profiler
4. Repeat scroll 10 times

**Benchmarks:**
- **Target:** 60 FPS sustained
- **Minimum Acceptable:** 50 FPS average
- **Maximum Frame Drop:** < 5%

**Expected Results:**
- ✅ Smooth scrolling maintained
- ✅ No jank or stuttering
- ✅ Images load without blocking

#### 4. Memory Usage
**Test:**
1. Monitor memory usage with Android Profiler
2. Load friends list (100 items)
3. Scroll through entire list 3 times
4. Navigate away and return
5. Record peak and average memory usage

**Benchmarks:**
- **Peak Memory:** < 150 MB
- **Average Memory:** < 100 MB
- **Memory Leaks:** None detected

**Expected Results:**
- ✅ Memory usage stable
- ✅ No memory leaks
- ✅ Garbage collection efficient

#### 5. Profile Picture Loading
**Test:**
1. Friends list with 100 items (50% with images)
2. Scroll through list rapidly
3. Measure image load time
4. Check cache hit rate

**Benchmarks:**
- **First Load:** < 2 seconds per image
- **Cached Load:** < 100ms
- **Cache Hit Rate:** > 90% on second scroll

**Expected Results:**
- ✅ Images load progressively
- ✅ Placeholders shown while loading
- ✅ Coil cache working efficiently

#### 6. Online Status Updates
**Test:**
1. 100 friends loaded
2. Simulate 20 friends changing online status
3. Measure UI update latency
4. Verify no UI blocking

**Benchmarks:**
- **Update Latency:** < 1 second
- **UI Responsiveness:** Maintained

**Expected Results:**
- ✅ Status indicators update in real-time
- ✅ No list refresh, only affected items update
- ✅ DiffUtil efficiently updates RecyclerView

---

## Test 37.2: Test Conversation with 1000+ Messages

### Objective
Verify that message loading, rendering, and scrolling remain performant with large conversation history.

### Test Setup

#### Data Generation Script
```kotlin
// Generate 1000 test messages
fun generateTestMessages(count: Int = 1000): List<ChatMessage> {
    val contents = listOf(
        "Hola", "¿Cómo estás?", "Todo bien", "Nos vemos",
        "¿A qué hora?", "A las 3pm", "Perfecto", "Gracias"
    )
    
    return (1..count).map { i ->
        ChatMessage(
            id = "msg_$i",
            senderId = if (i % 2 == 0) "current_user" else "friend",
            senderName = if (i % 2 == 0) "Me" else "Friend",
            senderProfileUrl = null,
            receiverId = if (i % 2 == 0) "friend" else "current_user",
            receiverName = if (i % 2 == 0) "Friend" else "Me",
            receiverProfileUrl = null,
            content = "${contents.random()} ${i}",
            sentAt = LocalDateTime.now().minusHours((count - i).toLong()),
            deliveredAt = LocalDateTime.now().minusHours((count - i).toLong()),
            readAt = if (i < count - 10) LocalDateTime.now().minusHours((count - i - 1).toLong()) else null,
            status = if (i < count - 10) MessageStatus.READ else MessageStatus.DELIVERED,
            isSentByMe = i % 2 == 0,
            tempId = null
        )
    }
}
```

### Performance Metrics

#### 1. Initial Load Time (Most Recent Messages)
**Test:**
1. Open conversation with 1000+ messages
2. Measure time to display most recent 50 messages
3. Verify UI responsiveness

**Benchmarks:**
- **Target:** < 1 second
- **Maximum Acceptable:** < 2 seconds
- **Measure:** Time from open to messages visible

**Expected Results:**
- ✅ Latest messages load instantly
- ✅ Pagination lazy-loads older messages
- ✅ No loading spinner for initial batch

#### 2. Scroll Performance in Long Conversation
**Test:**
1. Conversation open with 1000 messages loaded
2. Scroll from bottom to top rapidly
3. Measure FPS and jank events
4. Monitor memory usage

**Benchmarks:**
- **FPS:** > 55 FPS sustained
- **Jank Events:** < 5% of frames
- **Memory:** < 200 MB

**Expected Results:**
- ✅ Smooth scrolling maintained
- ✅ Messages render as scrolled into view
- ✅ RecyclerView recycling efficient

#### 3. Pagination (Load More Messages)
**Test:**
1. Scroll to top of conversation
2. Trigger "load more messages"
3. Measure load time for next 20 messages
4. Verify scroll position maintained

**Benchmarks:**
- **Load Time:** < 1 second
- **UI Freeze:** None
- **Position Preservation:** Exact

**Expected Results:**
- ✅ Older messages load quickly
- ✅ Scroll position preserved
- ✅ Loading indicator shown
- ✅ Smooth integration into list

#### 4. Send Message in Large Conversation
**Test:**
1. 1000 messages already loaded
2. Send new message
3. Measure time to append to list
4. Verify auto-scroll to bottom

**Benchmarks:**
- **Append Time:** < 100ms
- **Auto-scroll:** < 200ms
- **UI Responsiveness:** Maintained

**Expected Results:**
- ✅ Message appears instantly
- ✅ Smooth scroll to bottom
- ✅ No lag or stutter

#### 5. Search in Conversation (Future Feature)
**Test:**
1. Search for specific text in 1000 messages
2. Measure search response time
3. Verify results highlighted

**Benchmarks:**
- **Search Time:** < 2 seconds
- **Results Display:** < 500ms

**Expected Results:**
- ✅ Fast full-text search
- ✅ Results paginated if many matches
- ✅ Jump to result smooth

#### 6. Database Query Performance
**Test:**
1. Use Android Profiler to monitor database queries
2. Load conversation
3. Measure query execution time
4. Verify indices are used

**Benchmarks:**
- **Query Time:** < 100ms for 50 messages
- **Index Usage:** Confirmed in query plan

**SQL Query to Test:**
```sql
-- Measure this query performance
SELECT * FROM chat_messages 
WHERE (sender_id = ? AND receiver_id = ?) OR (sender_id = ? AND receiver_id = ?)
  AND is_deleted = 0
ORDER BY sent_at DESC
LIMIT 50
```

**Expected Results:**
- ✅ Indices on (sender_id, receiver_id, sent_at) used
- ✅ Query time < 100ms
- ✅ No table scans

---

## Test 37.3: Measure Message Delivery Latency

### Objective
Measure and optimize end-to-end message delivery latency under various network conditions.

### Test Environment
- **Devices:** 2 test devices on same network
- **Network Simulator:** Use Android DevTools network throttling
- **Monitoring:** Charles Proxy or Wireshark

### Test Scenarios

#### 1. Ideal Conditions (WiFi, Low Latency)
**Setup:**
- Both devices on WiFi
- Server in same region
- No network throttling

**Test:**
1. User A sends message
2. Record timestamp (T1)
3. User B receives message
4. Record timestamp (T2)
5. Calculate latency: T2 - T1
6. Repeat 100 times
7. Calculate statistics

**Benchmarks:**
- **P50 (Median):** < 200ms
- **P95:** < 500ms
- **P99:** < 1000ms
- **Maximum:** < 2000ms

#### 2. Good 4G Network (50ms latency)
**Setup:**
- Throttle network to 4G speeds
- 50ms RTT
- 10 Mbps download, 5 Mbps upload

**Benchmarks:**
- **P50:** < 400ms
- **P95:** < 1000ms
- **P99:** < 1500ms

#### 3. Poor 3G Network (200ms latency)
**Setup:**
- Throttle network to 3G speeds
- 200ms RTT
- 1.5 Mbps download, 384 Kbps upload

**Benchmarks:**
- **P50:** < 1000ms
- **P95:** < 2000ms
- **P99:** < 3000ms

#### 4. Latency Breakdown Analysis
**Measure each component:**
1. **UI Input to Local Save:** < 50ms
2. **Local Save to WebSocket Send:** < 100ms
3. **Network Transfer:** Varies by connection
4. **Server Processing:** < 100ms
5. **Server to Recipient WebSocket:** < 50ms
6. **Recipient WebSocket to UI Display:** < 100ms

**Total Target:** < 2000ms end-to-end (95th percentile)

### Monitoring Tools

#### Android Profiler
```kotlin
// Add performance tracking
class PerformanceTracker {
    fun trackMessageSend(messageId: String) {
        val startTime = System.currentTimeMillis()
        
        // ... send message logic ...
        
        val endTime = System.currentTimeMillis()
        Log.d("Performance", "Message $messageId sent in ${endTime - startTime}ms")
    }
}
```

#### Network Monitoring
- Use Charles Proxy to capture WebSocket frames
- Measure frame sizes
- Monitor connection overhead

### Expected Results
- ✅ Median latency < 500ms on good network
- ✅ 95th percentile < 2000ms on average network
- ✅ No messages lost under any condition
- ✅ Graceful degradation on poor network

---

## Test 37.4: Test Memory Usage Under Load

### Objective
Ensure the app doesn't leak memory and performs efficiently under sustained usage.

### Test Setup
- **Tool:** Android Studio Profiler
- **Duration:** 30 minutes of active usage
- **Scenario:** Realistic usage patterns

### Test Scenarios

#### 1. Memory Baseline
**Test:**
1. Fresh app launch
2. Login
3. Idle on home screen for 1 minute
4. Record baseline memory usage

**Benchmark:** < 50 MB baseline

#### 2. Friends List Memory Usage
**Test:**
1. Load friends list (100 friends)
2. Record memory after load
3. Scroll through entire list 3 times
4. Navigate away
5. Return to friends list
6. Record memory again

**Benchmarks:**
- **After Load:** < 100 MB
- **During Scroll:** < 120 MB
- **After Return:** ≈ Initial load (no leak)

**Expected Results:**
- ✅ Memory stable
- ✅ No continuous growth
- ✅ GC collects unused objects

#### 3. Chat List Memory Usage
**Test:**
1. Load chat list (20 conversations)
2. Each conversation has preview
3. Some conversations have unread badges
4. Record memory usage

**Benchmarks:**
- **After Load:** < 80 MB
- **With Images:** < 120 MB

#### 4. Active Conversation Memory Usage
**Test:**
1. Open conversation with 1000 messages
2. Load initial 50 messages
3. Record memory: M1
4. Scroll to load 200 more messages
5. Record memory: M2
6. Scroll to load 200 more messages
7. Record memory: M3
8. Verify: M3 ≈ M2 (recycling works)

**Benchmarks:**
- **Initial Load:** < 100 MB
- **After 250 Messages:** < 150 MB
- **After 450 Messages:** < 150 MB (should not grow)

**Expected Results:**
- ✅ RecyclerView recycling prevents linear growth
- ✅ Image cache bounded (Coil default: 20% available memory)
- ✅ Old messages garbage collected

#### 5. Memory Leak Detection
**Test:**
1. Perform 10 navigation cycles:
   - Home → Friends → Friend Requests → Back
   - Home → Chats → Conversation → Back
   - Home → User Search → Back
2. Trigger GC after each cycle
3. Dump heap after 10 cycles
4. Analyze with LeakCanary or Memory Profiler

**Check for:**
- Fragment leaks
- Context leaks
- Listener leaks
- Bitmap leaks

**Expected Results:**
- ✅ No leaked fragments
- ✅ No leaked contexts
- ✅ Listeners properly unregistered
- ✅ LiveData observers cleaned up

#### 6. Image Cache Memory Usage
**Test:**
1. Load 100 friends with 50 profile pictures
2. Record Coil cache size
3. Scroll through list multiple times
4. Verify cache doesn't grow unbounded

**Benchmarks:**
- **Cache Size:** < 20% of available memory (Coil default)
- **Cache Eviction:** LRU working correctly

**Expected Results:**
- ✅ Cache bounded
- ✅ Old images evicted
- ✅ No OOM errors

#### 7. Database Memory Usage
**Test:**
1. Query 1000 messages from database
2. Monitor memory during query
3. Verify cursor properly closed

**Benchmarks:**
- **Query Memory:** < 20 MB
- **Cursor Lifecycle:** Properly managed

### Memory Profiling Commands

```bash
# Dump heap for analysis
adb shell am dumpheap com.universidad.uniway /data/local/tmp/heap.hprof

# Pull heap dump
adb pull /data/local/tmp/heap.hprof

# Analyze with Android Studio
# File → Open → Select heap.hprof
```

### LeakCanary Integration (Optional)

```kotlin
// In build.gradle
debugImplementation("com.squareup.leakcanary:leakcanary-android:2.12")

// LeakCanary automatically detects leaks in debug builds
```

---

## Performance Testing Tools

### 1. Android Profiler
- **CPU Profiler:** Track method execution time
- **Memory Profiler:** Monitor allocations and leaks
- **Network Profiler:** Measure data transfer
- **Energy Profiler:** Battery usage

### 2. Systrace
```bash
# Capture 10-second trace
python systrace.py --time=10 -o trace.html sched freq idle am wm gfx view \
    binder_driver hal dalvik camera input res
```

### 3. Benchmarking Library
```kotlin
// Add Jetpack Benchmark library
androidTestImplementation("androidx.benchmark:benchmark-junit4:1.2.2")

// Write microbenchmarks
@RunWith(AndroidJUnit4::class)
class MessageListBenchmark {
    @get:Rule
    val benchmarkRule = BenchmarkRule()
    
    @Test
    fun benchmarkMessageListScroll() {
        benchmarkRule.measureRepeated {
            // Benchmark code
        }
    }
}
```

### 4. Firebase Performance Monitoring
```kotlin
// Add custom traces
val trace = Firebase.performance.newTrace("load_friends_list")
trace.start()
// ... load friends ...
trace.stop()
```

---

## Performance Benchmarks Summary

| Metric | Target | Maximum | Critical |
|--------|--------|---------|----------|
| App Launch Time | < 2s | < 3s | > 5s |
| Friends List Load (100) | < 1s | < 2s | > 3s |
| Conversation Load (50 msgs) | < 1s | < 2s | > 3s |
| Message Send Latency | < 500ms | < 2s | > 5s |
| Scroll FPS | 60 | 55 | < 50 |
| Memory Usage (Idle) | < 80 MB | < 120 MB | > 200 MB |
| Memory Usage (Active) | < 150 MB | < 200 MB | > 300 MB |
| Search Response Time | < 200ms | < 500ms | > 1s |

---

## Test Execution Checklist

### Before Testing
- [ ] Install latest app build
- [ ] Clear app data and cache
- [ ] Enable Developer Options
- [ ] Enable "Profile GPU Rendering"
- [ ] Install Android Profiler
- [ ] Prepare test data (100 friends, 1000 messages)
- [ ] Charge device to 100%

### During Testing
- [ ] Record all measurements
- [ ] Take screenshots of profiler
- [ ] Note any UI glitches
- [ ] Log frame drops
- [ ] Monitor battery drain

### After Testing
- [ ] Generate performance report
- [ ] Compare against benchmarks
- [ ] File bugs for failures
- [ ] Prioritize optimizations

---

## Performance Optimization Recommendations

### If Friends List is Slow
1. Add pagination (load 20 at a time)
2. Use AsyncListDiffer for better DiffUtil performance
3. Reduce item complexity (remove heavy operations from ViewHolder)
4. Lazy-load profile pictures

### If Conversation is Slow
1. Increase RecyclerView cache size
2. Optimize message ViewHolder
3. Batch database operations
4. Use stable IDs (already implemented)

### If Memory Usage is High
1. Reduce image cache size
2. Implement pagination more aggressively
3. Clear old data from database
4. Fix memory leaks (use LeakCanary)

### If Network is Slow
1. Optimize payload sizes
2. Implement request batching
3. Add local caching
4. Use WebSocket compression

---

**Task 37 Status:** Performance test plan documented
**Estimated Execution Time:** 8-10 hours
**Tools Required:** Android Profiler, Systrace, Charles Proxy
**Success Criteria:** All benchmarks met, no memory leaks, smooth UX
