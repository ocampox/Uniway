# Security Test Plan
**Task 38: Security Testing**

## Overview
This document outlines comprehensive security testing scenarios for the Chat and Friends system to ensure data protection, authorization, and secure communication.

---

## Test 38.1: Unauthorized Chat Access Attempts

### Objective
Verify that users cannot access conversations, messages, or friend data that doesn't belong to them.

### Requirements
- 13.1: Authentication required for all endpoints
- 13.2: Authorization checks before data access
- 13.5: User can only access their own data

---

### Scenario 1: Access Another User's Conversation

#### Test Setup
- User A (ID: user_A) has conversation with User B
- User C (ID: user_C) is not friends with User A or B
- User C attempts to access User A's conversation

#### Test Steps

**1. Attempt to Access Conversation Endpoint**
```bash
# User C tries to access User A's conversation with User B
GET /api/chat/messages?friendId=user_B
Authorization: Bearer <user_C_token>

# Expected Response: 403 Forbidden
{
  "error": "Unauthorized",
  "message": "You do not have permission to access this conversation"
}
```

**Expected Results:**
- ✅ Request rejected with 403 status
- ✅ No message data returned
- ✅ Error message does not reveal conversation existence
- ✅ Audit log created for unauthorized attempt

**2. Attempt Direct Message ID Access**
```bash
# User C tries to access specific message ID from User A's conversation
GET /api/chat/messages/msg_12345
Authorization: Bearer <user_C_token>

# Expected Response: 403 Forbidden or 404 Not Found
```

**Expected Results:**
- ✅ Request rejected
- ✅ Message not returned
- ✅ No information leakage about message existence

**3. Attempt WebSocket Subscription to Another's Chat**
```javascript
// User C tries to subscribe to User A's conversation
stompClient.subscribe('/user/user_A/queue/messages', callback);

// Expected Result: Subscription rejected or no messages received
```

**Expected Results:**
- ✅ WebSocket subscription fails or returns no data
- ✅ User C cannot receive User A's messages
- ✅ No cross-user message leakage

---

### Scenario 2: Access Friend List of Another User

#### Test Steps

**1. Attempt to Access Another User's Friends**
```bash
# User C tries to get User A's friend list
GET /api/friends?userId=user_A
Authorization: Bearer <user_C_token>

# Expected Response: 403 Forbidden
{
  "error": "Unauthorized",
  "message": "You can only access your own friend list"
}
```

**Expected Results:**
- ✅ Request rejected
- ✅ No friend data returned
- ✅ User C only sees their own friends

**2. Attempt to Access Friend Requests of Another User**
```bash
# User C tries to view User A's pending friend requests
GET /api/friends/requests?userId=user_A
Authorization: Bearer <user_C_token>

# Expected Response: 403 Forbidden
```

**Expected Results:**
- ✅ Request rejected
- ✅ No request data leaked
- ✅ Privacy maintained

---

### Scenario 3: Manipulate Friend Requests

#### Test Steps

**1. Accept Friend Request Not Addressed to You**
```bash
# User C tries to accept a friend request sent to User A
POST /api/friends/requests/req_123/accept
Authorization: Bearer <user_C_token>

# Expected Response: 403 Forbidden
{
  "error": "Unauthorized",
  "message": "You cannot accept requests not addressed to you"
}
```

**Expected Results:**
- ✅ Request rejected
- ✅ Friendship not created
- ✅ Original request status unchanged

**2. Send Friend Request as Another User**
```bash
# User C tries to spoof sender ID in friend request
POST /api/friends/requests
Authorization: Bearer <user_C_token>
{
  "senderId": "user_A",  // Attempting to spoof
  "receiverId": "user_B"
}

# Expected Response: 403 Forbidden or sender ID overridden by server
```

**Expected Results:**
- ✅ Spoofed sender ID rejected
- ✅ Server uses authenticated user ID
- ✅ Cannot send requests on behalf of others

---

### Scenario 4: Token Validation

#### Test Steps

**1. Access with No Token**
```bash
GET /api/chat/messages?friendId=user_B
# No Authorization header

# Expected Response: 401 Unauthorized
{
  "error": "Unauthorized",
  "message": "Authentication required"
}
```

**Expected Results:**
- ✅ All requests require valid token
- ✅ 401 response for missing token
- ✅ No data returned

**2. Access with Invalid Token**
```bash
GET /api/chat/messages?friendId=user_B
Authorization: Bearer invalid_token_12345

# Expected Response: 401 Unauthorized
{
  "error": "Invalid token",
  "message": "Token validation failed"
}
```

**Expected Results:**
- ✅ Invalid token rejected
- ✅ No access granted
- ✅ Clear error message

**3. Access with Expired Token**
```bash
GET /api/chat/messages?friendId=user_B
Authorization: Bearer <expired_token>

# Expected Response: 401 Unauthorized
{
  "error": "Token expired",
  "message": "Please log in again"
}
```

**Expected Results:**
- ✅ Expired token rejected
- ✅ User prompted to re-authenticate
- ✅ No data access with expired token

---

## Test 38.2: XSS Prevention in Messages

### Objective
Verify that the system prevents Cross-Site Scripting (XSS) attacks through message content.

### Requirements
- 13.3: Input validation and sanitization
- 13.3: Output encoding
- 13.3: Protection against script injection

---

### Scenario 1: Script Tag Injection

#### Test Steps

**1. Send Message with Script Tag**
```kotlin
// User A sends malicious message
val maliciousMessage = "<script>alert('XSS')</script>"
repository.sendMessage(friendId, friendName, maliciousMessage)
```

**Expected Results:**
- ✅ Message stored with HTML entities encoded
- ✅ Displayed as plain text: `&lt;script&gt;alert('XSS')&lt;/script&gt;`
- ✅ Script not executed on recipient's device
- ✅ No JavaScript injection

**2. Send Message with Event Handlers**
```kotlin
val maliciousMessage = "<img src=x onerror='alert(1)'>"
repository.sendMessage(friendId, friendName, maliciousMessage)
```

**Expected Results:**
- ✅ HTML tags stripped or encoded
- ✅ Event handlers neutralized
- ✅ Displayed as safe text
- ✅ No code execution

---

### Scenario 2: SQL Injection Attempts

#### Test Steps

**1. Send Message with SQL Injection**
```kotlin
val sqlInjection = "'; DROP TABLE chat_messages; --"
repository.sendMessage(friendId, friendName, sqlInjection)
```

**Expected Results:**
- ✅ Message treated as literal string
- ✅ Parameterized queries prevent injection
- ✅ No database modification
- ✅ Message stored safely

**2. Search with SQL Injection**
```kotlin
val maliciousQuery = "John' OR '1'='1"
repository.searchUsers(maliciousQuery)
```

**Expected Results:**
- ✅ Query properly escaped
- ✅ No unauthorized data returned
- ✅ Search works as intended without injection

---

### Scenario 3: HTML Injection

#### Test Steps

**1. Send Message with Malicious HTML**
```kotlin
val htmlInjection = """
    <div style="position:fixed; top:0; left:0; width:100%; height:100%; background:red;">
    Hacked!
    </div>
""".trimIndent()
repository.sendMessage(friendId, friendName, htmlInjection)
```

**Expected Results:**
- ✅ HTML tags rendered as text
- ✅ No style or layout manipulation
- ✅ UI remains intact
- ✅ Message displayed safely

**2. Send Message with iFrame**
```kotlin
val iframeInjection = "<iframe src='https://evil.com'></iframe>"
repository.sendMessage(friendId, friendName, iframeInjection)
```

**Expected Results:**
- ✅ iframe tag stripped or encoded
- ✅ No external content loaded
- ✅ Displayed as text only

---

### Scenario 4: URL Injection

#### Test Steps

**1. Send Message with Malicious URL**
```kotlin
val urlInjection = "javascript:alert('XSS')"
repository.sendMessage(friendId, friendName, urlInjection)
```

**Expected Results:**
- ✅ JavaScript protocol URLs neutralized
- ✅ No code execution on click
- ✅ Safe URL handling

**2. Send Message with Data URI**
```kotlin
val dataUri = "data:text/html,<script>alert('XSS')</script>"
repository.sendMessage(friendId, friendName, dataUri)
```

**Expected Results:**
- ✅ Data URIs handled safely
- ✅ No script execution
- ✅ Content displayed as text

---

## Test 38.3: Rate Limiting Enforcement

### Objective
Verify that the system enforces rate limits to prevent spam and abuse.

### Requirements
- 6.10: Rate limiting on message sending
- 6.10: Rate limiting on friend requests
- 6.10: Protection against API abuse

---

### Scenario 1: Message Sending Rate Limit

#### Test Steps

**1. Send Messages Rapidly**
```kotlin
// Attempt to send 100 messages in 10 seconds
repeat(100) { i ->
    val result = repository.sendMessage(
        friendId = "friend_123",
        friendName = "Friend",
        content = "Message $i"
    )
    delay(100) // 100ms between messages
}
```

**Expected Results:**
- ✅ First N messages succeed (e.g., 10 per minute)
- ✅ Subsequent messages rejected with 429 Too Many Requests
- ✅ Error message indicates rate limit exceeded
- ✅ Retry-After header suggests wait time

**Response Example:**
```json
{
  "error": "Rate limit exceeded",
  "message": "You can send up to 10 messages per minute",
  "retryAfter": 42
}
```

**2. Test Rate Limit Reset**
```kotlin
// Send 10 messages (at limit)
repeat(10) { sendMessage(...) }

// Wait 60 seconds
delay(60000)

// Should be able to send again
val result = sendMessage(...)
// Expected: Success
```

**Expected Results:**
- ✅ Rate limit resets after time window
- ✅ User can send messages again
- ✅ Counter properly reset

---

### Scenario 2: Friend Request Rate Limit

#### Test Steps

**1. Send Multiple Friend Requests**
```kotlin
// Attempt to send 50 friend requests rapidly
repeat(50) { i ->
    val result = repository.sendFriendRequest("user_$i")
    delay(500)
}
```

**Expected Results:**
- ✅ First N requests succeed (e.g., 5 per hour)
- ✅ Excess requests rejected
- ✅ 429 response with clear message
- ✅ Prevents spam behavior

---

### Scenario 3: API Endpoint Rate Limiting

#### Test Steps

**1. Rapid API Calls**
```bash
# Attempt 1000 requests in 1 minute to any endpoint
for i in {1..1000}; do
  curl -X GET "https://api.uniway.com/api/friends" \
    -H "Authorization: Bearer $TOKEN" &
done
```

**Expected Results:**
- ✅ Global rate limit enforced (e.g., 60 requests/minute)
- ✅ Excess requests return 429
- ✅ Client throttled appropriately
- ✅ IP-based or user-based limiting

---

### Scenario 4: WebSocket Message Rate Limit

#### Test Steps

**1. Spam WebSocket Messages**
```javascript
// Attempt to send 100 WebSocket messages rapidly
for (let i = 0; i < 100; i++) {
  stompClient.send('/app/chat.sendMessage', {}, JSON.stringify(message));
}
```

**Expected Results:**
- ✅ WebSocket rate limit enforced
- ✅ Excess messages dropped or rejected
- ✅ Client disconnected if abuse detected
- ✅ Reconnection delay enforced

---

## Test 38.4: JWT Expiration Handling

### Objective
Verify that JWT tokens expire properly and that expired tokens are rejected.

### Requirements
- 13.6: JWT tokens have expiration time
- 13.7: Refresh token mechanism
- 13.7: Secure token storage

---

### Scenario 1: Token Expiration

#### Test Steps

**1. Use Token Before Expiration**
```bash
# Token expires in 1 hour, used after 30 minutes
GET /api/chat/messages?friendId=user_B
Authorization: Bearer <valid_token>

# Expected Response: 200 OK with data
```

**Expected Results:**
- ✅ Request succeeds
- ✅ Data returned normally
- ✅ Token still valid

**2. Use Token After Expiration**
```bash
# Token expired 10 minutes ago
GET /api/chat/messages?friendId=user_B
Authorization: Bearer <expired_token>

# Expected Response: 401 Unauthorized
{
  "error": "Token expired",
  "message": "Your session has expired. Please log in again.",
  "code": "TOKEN_EXPIRED"
}
```

**Expected Results:**
- ✅ Request rejected
- ✅ Clear expiration message
- ✅ User prompted to re-authenticate
- ✅ No data access with expired token

---

### Scenario 2: Token Refresh

#### Test Steps

**1. Refresh Token Before Expiration**
```bash
# Access token expires in 5 minutes
# Use refresh token to get new access token
POST /api/auth/refresh
{
  "refreshToken": "<refresh_token>"
}

# Expected Response: 200 OK
{
  "accessToken": "<new_access_token>",
  "expiresIn": 3600,
  "refreshToken": "<new_refresh_token>"
}
```

**Expected Results:**
- ✅ New access token issued
- ✅ New refresh token issued
- ✅ Old tokens invalidated
- ✅ Seamless user experience

**2. Use Expired Refresh Token**
```bash
# Refresh token expired
POST /api/auth/refresh
{
  "refreshToken": "<expired_refresh_token>"
}

# Expected Response: 401 Unauthorized
{
  "error": "Refresh token expired",
  "message": "Please log in again"
}
```

**Expected Results:**
- ✅ Expired refresh token rejected
- ✅ User must re-authenticate
- ✅ Full login required

---

### Scenario 3: Token Revocation

#### Test Steps

**1. Logout and Attempt to Use Token**
```bash
# User logs out
POST /api/auth/logout
Authorization: Bearer <token>

# Then tries to use the same token
GET /api/chat/messages?friendId=user_B
Authorization: Bearer <logged_out_token>

# Expected Response: 401 Unauthorized
```

**Expected Results:**
- ✅ Token revoked on logout
- ✅ Subsequent requests rejected
- ✅ Token blacklisted or invalidated

**2. Change Password and Token Invalidation**
```bash
# User changes password
POST /api/auth/change-password
{
  "oldPassword": "old123",
  "newPassword": "new456"
}

# All existing tokens should be invalidated
GET /api/chat/messages
Authorization: Bearer <old_token>

# Expected Response: 401 Unauthorized
```

**Expected Results:**
- ✅ Password change invalidates all tokens
- ✅ User must log in with new password
- ✅ Security maintained

---

### Scenario 4: Token Claims Validation

#### Test Steps

**1. Modify Token Claims**
```javascript
// Attacker attempts to modify JWT claims
// Original token: { userId: "user_C", ... }
// Modified to: { userId: "user_A", ... }

GET /api/chat/messages?friendId=user_B
Authorization: Bearer <modified_token>

# Expected Response: 401 Unauthorized
{
  "error": "Invalid token signature",
  "message": "Token has been tampered with"
}
```

**Expected Results:**
- ✅ Signature validation fails
- ✅ Modified token rejected
- ✅ No access granted
- ✅ Tamper detection works

**2. Use Token with Wrong Signature**
```bash
# Token signed with wrong key
GET /api/chat/messages
Authorization: Bearer <wrong_signature_token>

# Expected Response: 401 Unauthorized
```

**Expected Results:**
- ✅ Signature mismatch detected
- ✅ Token rejected
- ✅ Cryptographic validation works

---

## Security Testing Tools

### 1. OWASP ZAP (Zed Attack Proxy)
- Automated vulnerability scanning
- Active and passive scanning
- WebSocket security testing

**Setup:**
```bash
# Run ZAP against API
zap-cli quick-scan -s xss,sqli https://api.uniway.com
```

### 2. Burp Suite
- Manual security testing
- Request interception and modification
- JWT manipulation

### 3. Postman Security Tests
```javascript
// Postman test script for authorization
pm.test("Unauthorized access returns 403", function () {
    pm.response.to.have.status(403);
});

pm.test("No data leaked in error response", function () {
    var jsonData = pm.response.json();
    pm.expect(jsonData).to.not.have.property('data');
});
```

### 4. Android Security Testing
```bash
# Check for SQL injection vulnerabilities
adb shell content query --uri content://com.universidad.uniway.provider/messages

# Check for file access vulnerabilities
adb shell run-as com.universidad.uniway cat databases/chat.db
```

---

## Security Checklist

### Authentication & Authorization ✅
- [ ] All endpoints require authentication
- [ ] JWT tokens properly validated
- [ ] Token expiration enforced
- [ ] Refresh token mechanism secure
- [ ] User can only access their own data
- [ ] Friend relationships validated before data access

### Input Validation ✅
- [ ] All user input sanitized
- [ ] HTML/Script tags properly encoded
- [ ] SQL injection prevented (parameterized queries)
- [ ] XSS prevention in message display
- [ ] URL validation and sanitization

### Rate Limiting ✅
- [ ] Message sending rate limited
- [ ] Friend request rate limited
- [ ] API endpoint rate limiting
- [ ] WebSocket message rate limiting
- [ ] Clear error messages for rate limit violations

### Data Protection ✅
- [ ] Sensitive data encrypted at rest
- [ ] HTTPS enforced for all communication
- [ ] WebSocket connections use WSS (TLS)
- [ ] Passwords hashed with bcrypt
- [ ] No sensitive data in logs

### Session Management ✅
- [ ] Tokens have reasonable expiration (1 hour)
- [ ] Refresh tokens have longer expiration (7 days)
- [ ] Logout invalidates tokens
- [ ] Password change invalidates all sessions
- [ ] Tokens stored securely (EncryptedSharedPreferences)

---

## Test Execution Schedule

### Phase 1: Automated Scans (2 hours)
- Run OWASP ZAP scan
- Run SQL injection tests
- Run XSS vulnerability tests

### Phase 2: Manual Testing (3 hours)
- Test unauthorized access scenarios
- Test token expiration and refresh
- Test rate limiting
- Test input validation

### Phase 3: Penetration Testing (3 hours)
- Attempt to access other users' data
- Attempt to manipulate friend requests
- Attempt token forgery
- Attempt API abuse

### Total: 8 hours

---

## Expected Results Summary

### Pass Criteria
- ✅ Zero unauthorized access vulnerabilities
- ✅ All XSS attempts neutralized
- ✅ Rate limiting enforced consistently
- ✅ JWT validation working properly
- ✅ Input sanitization effective
- ✅ No data leakage in error responses

### Fail Criteria
- ❌ Any unauthorized data access
- ❌ Successful XSS or SQL injection
- ❌ Rate limiting bypass discovered
- ❌ Token validation bypass
- ❌ Sensitive data exposed

---

**Task 38 Status:** Security test plan documented and ready for execution  
**Estimated Execution Time:** 8 hours  
**Prerequisites:** Staging environment with test data  
**Security Level:** High - Critical for production deployment
