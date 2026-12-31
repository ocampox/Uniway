package com.uniway.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO for sending a chat message
 * Used in WebSocket /app/chat.send endpoint
 * 
 * Validates: Requirements 6.1, 6.2
 */
public class SendMessageDto {
    
    @NotBlank(message = "Receiver ID is required")
    private String receiverId;
    
    @NotBlank(message = "Message content cannot be empty")
    @Size(max = 1000, message = "Message cannot exceed 1000 characters")
    private String content;
    
    /** ID temporal generado por el cliente para reconciliar mensajes optimistas sin duplicados */
    private String tempId;
    
    // Constructors
    public SendMessageDto() {}
    
    public SendMessageDto(String receiverId, String content) {
        this.receiverId = receiverId;
        this.content = content;
    }
    
    public SendMessageDto(String receiverId, String content, String tempId) {
        this.receiverId = receiverId;
        this.content = content;
        this.tempId = tempId;
    }
    
    // Getters and Setters
    public String getReceiverId() {
        return receiverId;
    }
    
    public void setReceiverId(String receiverId) {
        this.receiverId = receiverId;
    }
    
    public String getContent() {
        return content;
    }
    
    public void setContent(String content) {
        this.content = content;
    }
    
    public String getTempId() {
        return tempId;
    }
    
    public void setTempId(String tempId) {
        this.tempId = tempId;
    }
}
