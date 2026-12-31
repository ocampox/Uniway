package com.uniway.dto;

import jakarta.validation.constraints.NotNull;

/**
 * DTO for typing indicator messages sent by clients.
 */
public class TypingIndicatorDto {
    
    @NotNull(message = "El ID del receptor es requerido")
    private String receiverId;
    
    @NotNull(message = "El estado de escritura es requerido")
    private boolean typing;
    
    public TypingIndicatorDto() {
    }
    
    public TypingIndicatorDto(String receiverId, boolean typing) {
        this.receiverId = receiverId;
        this.typing = typing;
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
}
