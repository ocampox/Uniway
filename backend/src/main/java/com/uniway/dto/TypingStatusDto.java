package com.uniway.dto;

import java.time.LocalDateTime;

/**
 * DTO for typing status broadcasts sent to recipients.
 */
public class TypingStatusDto {
    
    private String senderId;
    private String receiverId;
    private boolean typing;
    private LocalDateTime timestamp;
    
    public TypingStatusDto() {
    }
    
    public TypingStatusDto(String senderId, String receiverId, boolean typing, LocalDateTime timestamp) {
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.typing = typing;
        this.timestamp = timestamp;
    }
    
    public String getSenderId() {
        return senderId;
    }
    
    public void setSenderId(String senderId) {
        this.senderId = senderId;
    }
    
    public String getReceiverId() {
        return receiverId;
    }
    
    public void setReceiverId(String receiverId) {
        this.receiverId = receiverId;
    }
    
    public boolean isTyping() {
        return typing;
    }
    
    public void setTyping(boolean typing) {
        this.typing = typing;
    }
    
    public LocalDateTime getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
}
