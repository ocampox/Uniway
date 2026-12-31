package com.uniway.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * DTO for typing indicator events via WebSocket
 * Used in /app/chat.typing endpoint and /user/queue/typing subscription
 * 
 * Validates: Requirements 8.1, 8.2
 */
public class TypingIndicatorDto {
    
    @NotBlank(message = "User ID is required")
    private String userId;
    
    private Boolean isTyping;
    
    // Constructors
    public TypingIndicatorDto() {}
    
    public TypingIndicatorDto(String userId, Boolean isTyping) {
        this.userId = userId;
        this.isTyping = isTyping;
    }
    
    // Getters and Setters
    public String getUserId() {
        return userId;
    }
    
    public void setUserId(String userId) {
        this.userId = userId;
    }
    
    public Boolean getIsTyping() {
        return isTyping;
    }
    
    public void setIsTyping(Boolean isTyping) {
        this.isTyping = isTyping;
    }
}
