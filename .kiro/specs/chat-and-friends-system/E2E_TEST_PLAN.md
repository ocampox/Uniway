# End-to-End Test Plan
**Task 36: End-to-End Testing**

## Overview
This document outlines the end-to-end testing scenarios for the Chat and Friends system. These tests verify the complete user flows from start to finish.

---

## Test 36.1: Complete Friend Request to Chat Flow

### Objective
Verify that a user can send a friend request, the recipient can accept it, and both users can then chat with each other.

### Prerequisites
- Two test accounts: User A and User B
- Both users logged in
- No existing friendship between them

### Test Steps

#### 1. Send Friend Request (User A)
1. User A opens the app
2. Navigate to "Buscar Usuarios" (User Search)
3. Search for User B by name or program
4. Verify User B appears in search results
5. Click on User B's profile card
6. Click "Enviar Solicitud" button
7. Verify success message appears
8. Verify button changes to "Solicitud Enviada"

**Expected Results:**
- Friend request is sent successfully
- User A sees "Solicitud Enviada" status
- Request is saved in backend

#### 2. Receive and Accept Friend Request (User B)
1. User B receives notification (if implemented)
2. Navigate to "Amigos" tab
3. Click on "Solicitudes" tab
4. Verify User A's request appears in list with:
   - User A's name
   - User A's program
   - Profile picture (if available)
   - Timestamp (e.g., "Hace 2 min")
5. Click "Aceptar" button
6. Verify confirmation prompt appears
7. Confirm acceptance
8. Verify success message appears
9. Verify request disappears from "Solicitudes" tab
10. Verify User A appears in "Amigos" tab

**Expected Results:**
- User B sees the friend request
- Accept action succeeds
- Request removed from pending list
- User A added to friends list
- Badge count decreases by 1

#### 3. Verify Friendship (User A)
1. User A refreshes or navigates to "Amigos" tab
2. Verify User B appears in friends list
3. Verify User B's online status is shown

**Expected Results:**
- Friendship is mutual
- Both users see each other in friends list

#### 4. Start Conversation (User A)
1. User A clicks on User B in friends list
2. Verify navigation to conversation screen
3. Verify conversation header shows User B's name
4. Verify empty conversation state or welcome message
5. Type message: "¡Hola! ¿Cómo estás?"
6. Click send button
7. Verify message appears in conversation
8. Verify message shows "Enviando..." → "✓" status

**Expected Results:**
- Navigation succeeds
- Message is sent successfully
- Message appears with correct timestamp
- Status indicator updates

#### 5. Receive and Reply (User B)
1. User B receives notification (if implemented)
2. Navigate to "Chats" tab
3. Verify conversation with User A appears
4. Verify unread badge shows "1"
5. Click on conversation
6. Verify User A's message appears
7. Verify unread badge clears
8. Type reply: "¡Hola! Muy bien, ¿y tú?"
9. Send message
10. Verify message appears

**Expected Results:**
- Real-time message delivery
- Unread count updates correctly
- Reply sent successfully

#### 6. Continue Conversation (User A)
1. User A sees incoming message in real-time
2. Verify no delay in message appearance
3. Verify message marked as "read" (✓✓ blue)
4. Continue conversation with 2-3 more messages each

**Expected Results:**
- Bidirectional communication works
- Read receipts function correctly
- Messages ordered chronologically

### Success Criteria
- ✅ Friend request flow completes without errors
- ✅ Real-time messaging works in both directions
- ✅ Read receipts and status indicators update correctly
- ✅ No messages lost or duplicated
- ✅ Latency under 2 seconds for message delivery

### Failure Scenarios to Test
- Send friend request to non-existent user
- Accept already accepted request
- Send message to deleted friend
- Handle network interruption during send

---

## Test 36.2: Real-Time Message Delivery

### Objective
Verify that messages are delivered in real-time between users with minimal latency.

### Prerequisites
- Two users already friends (User A and User B)
- Both users online
- Active WebSocket connections

### Test Steps

#### 1. Basic Real-Time Delivery
1. User A opens conversation with User B
2. User B opens conversation with User A
3. User A types and sends: "Test message 1"
4. Start timer
5. Verify User B receives message
6. Stop timer
7. Record delivery latency

**Expected Results:**
- Message appears on User B's screen within 2 seconds
- Message order preserved
- No duplicate messages

#### 2. Rapid Message Exchange
1. User A sends 5 messages rapidly (1 second apart)
2. Verify all messages delivered to User B
3. Verify messages appear in correct order
4. User B replies to each message
5. Verify all replies delivered to User A

**Expected Results:**
- All messages delivered
- Order maintained
- No race conditions

#### 3. Typing Indicator
1. User A starts typing
2. Verify User B sees "Escribiendo..." indicator within 1 second
3. User A stops typing for 3 seconds
4. Verify indicator disappears on User B's screen
5. User A resumes typing
6. Verify indicator reappears

**Expected Results:**
- Typing indicator appears/disappears correctly
- Delay maximum 1 second
- Indicator stops after 3 seconds of inactivity

#### 4. Delivery Status Updates
1. User A sends message
2. Verify message shows "✓" (sent) immediately
3. Verify message shows "✓✓" (delivered) when User B online
4. User B reads message (opens conversation)
5. Verify User A sees "✓✓" in blue (read)

**Expected Results:**
- Status transitions: Sending → Sent → Delivered → Read
- Each transition within 2 seconds
- Status persists across app restarts

#### 5. Multiple Active Conversations
1. User A has conversations with User B, C, D open
2. User B sends message to User A
3. User C sends message to User A
4. Verify both messages delivered correctly
5. Verify User A sees unread badges on each conversation

**Expected Results:**
- Messages routed to correct conversations
- No cross-contamination
- Unread counts accurate

### Performance Benchmarks
- **Message Delivery Latency:** < 2 seconds (95th percentile)
- **Typing Indicator Latency:** < 1 second
- **Status Update Latency:** < 2 seconds
- **WebSocket Reconnection Time:** < 5 seconds

### Test with Network Conditions
- **Good Network (WiFi):** < 500ms latency
- **4G Network:** < 1500ms latency
- **3G Network:** < 3000ms latency
- **Poor Network:** Message queued for delivery

---

## Test 36.3: WebSocket Reconnection Scenarios

### Objective
Verify that the app handles WebSocket disconnections gracefully and reconnects automatically.

### Test Steps

#### 1. Network Interruption During Idle
1. User A connected and idle in conversation
2. Disable device network (Airplane mode)
3. Wait 10 seconds
4. Re-enable network
5. Verify app reconnects automatically
6. Verify connection status indicator shows "Conectando..." then "Conectado"
7. User B sends message
8. Verify User A receives message after reconnection

**Expected Results:**
- Auto-reconnection within 5 seconds
- Connection status updates shown
- Pending messages delivered
- No data loss

#### 2. Network Interruption During Send
1. User A types message
2. User A clicks send
3. Immediately disable network
4. Verify message shows "Enviando..." status
5. Re-enable network after 5 seconds
6. Verify message automatically retries
7. Verify message delivered successfully

**Expected Results:**
- Message queued locally
- Automatic retry on reconnection
- Status updates correctly
- User notified if permanent failure

#### 3. App Backgrounded and Resumed
1. User A in active conversation
2. User A backgrounds app (home button)
3. Wait 30 seconds
4. User B sends 3 messages
5. User A resumes app
6. Verify messages loaded automatically
7. Verify unread count correct

**Expected Results:**
- WebSocket reconnects on resume
- Messages synchronized
- No manual refresh needed

#### 4. Server Restart Scenario
1. User A connected
2. Backend WebSocket server restarts
3. Verify app detects disconnection
4. Verify app shows "Reconectando..." indicator
5. Verify app reconnects when server available
6. Verify message history intact

**Expected Results:**
- Graceful handling of server disconnect
- Automatic reconnection attempts
- Exponential backoff (1s, 2s, 4s, 8s, max 30s)
- User can manually retry

#### 5. Multiple Reconnection Attempts
1. User A connected
2. Disable network
3. Wait for 3 reconnection attempts
4. Verify backoff delay increases
5. Verify "Error de conexión" shown after max attempts
6. Verify "Reintentar" button available
7. User clicks "Reintentar"
8. Enable network
9. Verify successful reconnection

**Expected Results:**
- Max 5 automatic retry attempts
- Exponential backoff applied
- Manual retry option available
- Clear error messages

### Connection States to Verify
- ✅ **CONNECTED:** Green indicator, full functionality
- ⏳ **CONNECTING:** Yellow indicator, "Conectando..."
- ⚠️ **DISCONNECTED:** Orange indicator, "Desconectado - Reintentando..."
- ❌ **ERROR:** Red indicator, "Error de conexión", retry button

---

## Test 36.4: Notification Delivery

### Objective
Verify that push notifications and in-app notifications are delivered correctly.

### Prerequisites
- Notifications enabled in app settings
- Push notification permissions granted
- Backend notification service running

### Test Steps

#### 1. In-App Notification for New Message
1. User A in "Amigos" tab
2. User B sends message to User A
3. Verify in-app notification banner appears
4. Verify notification shows:
   - User B's name
   - Message preview
   - Profile picture
5. Click notification
6. Verify navigation to conversation with User B

**Expected Results:**
- Notification appears within 2 seconds
- Correct content displayed
- Navigation works correctly

#### 2. Push Notification (App Backgrounded)
1. User A backgrounds app
2. User B sends message: "¿Estás libre mañana?"
3. Verify push notification appears on lock screen
4. Verify notification includes:
   - App icon
   - User B's name
   - Message content
5. Tap notification
6. Verify app opens to conversation with User B

**Expected Results:**
- Push notification delivered
- Content matches message
- Deep link works correctly

#### 3. Push Notification (App Killed)
1. User A force-stops app
2. User B sends message
3. Verify push notification delivered
4. Tap notification
5. Verify app launches to login (if needed) then conversation

**Expected Results:**
- Notification delivered even when app killed
- App launches correctly
- Message visible in conversation

#### 4. Friend Request Notification
1. User C sends friend request to User A
2. Verify notification appears (in-app or push)
3. Verify notification shows:
   - "Nueva solicitud de amistad"
   - User C's name
4. Tap notification
5. Verify navigation to friend requests tab

**Expected Results:**
- Friend request notification delivered
- Navigation to correct screen
- Request visible in list

#### 5. Notification Grouping (Multiple Messages)
1. User B sends 5 messages rapidly
2. Verify notifications grouped
3. Verify summary: "5 mensajes nuevos de User B"
4. Tap grouped notification
5. Verify opens to conversation with all messages

**Expected Results:**
- Notifications grouped by sender
- Summary notification shows count
- All messages visible when opened

#### 6. Badge Count
1. User A receives 3 unread messages
2. Verify app icon badge shows "3"
3. User A opens one conversation (1 message)
4. Verify badge updates to "2"
5. Mark all as read
6. Verify badge disappears

**Expected Results:**
- Badge count reflects total unread messages
- Updates in real-time
- Clears when all read

### Notification Scenarios
- ✅ New message from friend
- ✅ Friend request received
- ✅ Friend request accepted
- ✅ Multiple messages (grouped)
- ✅ Message while in conversation (suppressed)
- ✅ Message from muted conversation (optional feature)

---

## Test Execution Notes

### Test Environment
- **Devices:** 2+ Android devices (minSdk 24+)
- **Network:** WiFi and mobile data
- **Backend:** Staging environment
- **Test Data:** Clean test accounts

### Test Execution Checklist
- [ ] Test accounts created and verified
- [ ] App installed on test devices
- [ ] Backend services running
- [ ] Network monitoring tools ready
- [ ] Screen recording enabled
- [ ] Latency measurement tools ready

### Success Criteria for All Tests
- ✅ All test steps execute without crashes
- ✅ No data loss or corruption
- ✅ Performance benchmarks met
- ✅ Error handling works correctly
- ✅ User experience is smooth

### Bug Severity Levels
- **Critical:** App crash, data loss, security issue
- **High:** Feature broken, poor performance
- **Medium:** UI glitch, minor UX issue
- **Low:** Cosmetic issue, edge case

---

## Automated E2E Test Script (Optional)

For Task 36, we can use Espresso UI tests with MockWebServer to simulate the full flow. However, true E2E testing requires real backend integration and is best done manually or with tools like Appium.

### Recommended Tools
- **Manual Testing:** Best for initial validation
- **Espresso:** UI automation for Android
- **MockWebServer:** Simulate backend responses
- **Charles Proxy:** Monitor network traffic
- **Firebase Test Lab:** Test on real devices

---

**Task 36 Status:** Test plan documented and ready for execution
**Estimated Execution Time:** 6-8 hours
**Prerequisites:** Tasks 1-35 complete, app fully functional
