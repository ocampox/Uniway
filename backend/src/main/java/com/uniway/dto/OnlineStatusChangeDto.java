package com.uniway.dto;

import java.time.LocalDateTime;

/**
 * DTO for broadcasting user online status changes.
 */
public class OnlineStatusChangeDto {
    
    private String userId;
    private boolean online;
    private LocalDateTime timestamp;
    
    public OnlineStatusChangeDto() {
    }
    
    public OnlineStatusChangeDto(String userId, boolean online, LocalDateTime timestamp) {
        this.userId = userId;
        this.online = online;
        this.timestamp = timestamp;
    }
    
    public String getUserId() {
        return userId;
    }
    
    public void setUserId(String userId) {
        this.userId = userId;
    }
    
    public boolean isOnline() {
        return online;
    }
    
    public void setOnline(boolean online) {
        this.online = online;
    }
    
    public LocalDateTime getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
}
