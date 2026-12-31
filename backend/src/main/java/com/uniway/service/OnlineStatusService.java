package com.uniway.service;

import com.uniway.dto.OnlineStatusChangeDto;
import com.uniway.entity.UserOnlineStatus;
import com.uniway.repository.UserOnlineStatusRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Service for managing user online status and presence.
 * Uses in-memory tracking with periodic database sync and heartbeat mechanism.
 */
@Service
public class OnlineStatusService {
    
    private static final Logger logger = LoggerFactory.getLogger(OnlineStatusService.class);
    private static final int HEARTBEAT_INTERVAL_SECONDS = 30;
    private static final int TIMEOUT_THRESHOLD_SECONDS = 60; // 2x heartbeat
    
    private final UserOnlineStatusRepository onlineStatusRepository;
    private final SimpMessagingTemplate messagingTemplate;
    
    // In-memory tracking: userId -> last heartbeat timestamp
    private final Map<String, LocalDateTime> onlineUsers = new ConcurrentHashMap<>();
    
    // Track WebSocket session IDs: userId -> sessionId
    private final Map<String, String> userSessions = new ConcurrentHashMap<>();
    
    public OnlineStatusService(UserOnlineStatusRepository onlineStatusRepository,
                              SimpMessagingTemplate messagingTemplate) {
        this.onlineStatusRepository = onlineStatusRepository;
        this.messagingTemplate = messagingTemplate;
    }
    
    /**
     * Mark user as connected when they establish WebSocket connection.
     * Updates both in-memory tracker and database.
     */
    @Transactional
    public void userConnected(String userId, String sessionId) {
        logger.info("User {} connected with session {}", userId, sessionId);
        
        LocalDateTime now = LocalDateTime.now();
        onlineUsers.put(userId, now);
        userSessions.put(userId, sessionId);
        
        // Update or create database record
        UserOnlineStatus status = onlineStatusRepository.findByUserId(userId)
            .orElseGet(() -> {
                UserOnlineStatus newStatus = new UserOnlineStatus();
                newStatus.setUserId(userId);
                return newStatus;
            });
        
        status.setIsOnline(true);
        status.setLastSeen(now);
        onlineStatusRepository.save(status);
        
        if (!Boolean.TRUE.equals(status.getHideOnlineStatus())) {
            broadcastStatusChange(userId, true, now);
        }
    }
    
    /**
     * Mark user as disconnected when WebSocket connection closes.
     * Updates both in-memory tracker and database with last seen timestamp.
     */
    @Transactional
    public void userDisconnected(String userId) {
        logger.info("User {} disconnected", userId);
        
        LocalDateTime now = LocalDateTime.now();
        onlineUsers.remove(userId);
        userSessions.remove(userId);
        
        // Update database with offline status and last seen
        UserOnlineStatus status = onlineStatusRepository.findByUserId(userId)
            .orElseGet(() -> {
                UserOnlineStatus newStatus = new UserOnlineStatus();
                newStatus.setUserId(userId);
                return newStatus;
            });
        
        status.setIsOnline(false);
        status.setLastSeen(now);
        onlineStatusRepository.save(status);
        
        if (!Boolean.TRUE.equals(status.getHideOnlineStatus())) {
            broadcastStatusChange(userId, false, now);
        }
    }
    
    /**
     * Update user's last activity timestamp (heartbeat).
     * Called periodically by connected clients to maintain online status.
     */
    public void updateHeartbeat(String userId) {
        if (onlineUsers.containsKey(userId)) {
            onlineUsers.put(userId, LocalDateTime.now());
            logger.debug("Heartbeat updated for user {}", userId);
        } else {
            logger.warn("Received heartbeat for disconnected user {}", userId);
        }
    }
    
    /**
     * Check if a user is currently online based on in-memory tracking.
     */
    public boolean isUserOnline(String userId) {
        return onlineUsers.containsKey(userId);
    }
    
    /**
     * Get the last seen timestamp for a user.
     * Returns current time if user is online, otherwise returns database value.
     */
    public LocalDateTime getLastSeen(String userId) {
        if (isUserOnline(userId)) {
            return onlineUsers.get(userId);
        }
        
        return onlineStatusRepository.findByUserId(userId)
            .map(UserOnlineStatus::getLastSeen)
            .orElse(null);
    }
    
    /**
     * Get online status for a list of users (useful for friend lists).
     */
    public Map<String, Boolean> getOnlineStatusForUsers(List<String> userIds) {
        return userIds.stream()
            .collect(Collectors.toMap(
                userId -> userId,
                this::isUserOnline
            ));
    }
    
    /**
     * Scheduled task to check for stale connections.
     * Runs every 30 seconds to detect users who haven't sent heartbeat.
     */
    @Scheduled(fixedRate = HEARTBEAT_INTERVAL_SECONDS * 1000)
    public void checkForStaleConnections() {
        LocalDateTime threshold = LocalDateTime.now().minusSeconds(TIMEOUT_THRESHOLD_SECONDS);
        
        List<String> staleUsers = onlineUsers.entrySet().stream()
            .filter(entry -> entry.getValue().isBefore(threshold))
            .map(Map.Entry::getKey)
            .collect(Collectors.toList());
        
        if (!staleUsers.isEmpty()) {
            logger.info("Detected {} stale connections", staleUsers.size());
            staleUsers.forEach(this::userDisconnected);
        }
    }
    
    /**
     * Scheduled task to sync in-memory state to database.
     * Runs every 5 minutes to persist current online status.
     */
    @Scheduled(fixedRate = 300000) // 5 minutes
    @Transactional
    public void syncToDatabase() {
        logger.debug("Syncing online status to database");
        
        onlineUsers.forEach((userId, lastSeen) -> {
            UserOnlineStatus status = onlineStatusRepository.findByUserId(userId)
                .orElseGet(() -> {
                    UserOnlineStatus newStatus = new UserOnlineStatus();
                    newStatus.setUserId(userId);
                    return newStatus;
                });
            
            status.setIsOnline(true);
            status.setLastSeen(lastSeen);
            onlineStatusRepository.save(status);
        });
    }
    
    /**
     * Broadcast status change to all connected users via WebSocket.
     */
    private void broadcastStatusChange(String userId, boolean online, LocalDateTime timestamp) {
        OnlineStatusChangeDto statusChange = new OnlineStatusChangeDto(userId, online, timestamp);
        
        messagingTemplate.convertAndSend("/topic/status", statusChange);
        logger.debug("Broadcasted status change for user {}: {}", userId, online);
    }
    
    /**
     * Get the WebSocket session ID for a user.
     */
    public String getSessionId(String userId) {
        return userSessions.get(userId);
    }
    
    /**
     * Get all currently online users.
     */
    public List<String> getOnlineUserIds() {
        return List.copyOf(onlineUsers.keySet());
    }
    
    /**
     * Get count of online users.
     */
    public int getOnlineUserCount() {
        return onlineUsers.size();
    }
}
