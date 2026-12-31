package com.uniway.dto;

import jakarta.validation.constraints.NotNull;

/**
 * DTO for message delivery confirmations sent by clients.
 */
public class MessageDeliveryDto {
    
    @NotNull(message = "El ID del mensaje es requerido")
    private String messageId;
    
    public MessageDeliveryDto() {
    }
    
    public MessageDeliveryDto(String messageId) {
        this.messageId = messageId;
    }
    
    public String getMessageId() {
        return messageId;
    }
    
    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }
}
