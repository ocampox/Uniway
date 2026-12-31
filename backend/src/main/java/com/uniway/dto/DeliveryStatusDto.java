package com.uniway.dto;

import java.time.LocalDateTime;

/**
 * DTO for delivery status broadcasts sent to message senders.
 */
public class DeliveryStatusDto {
    
    private String messageId;
    private String recipientId;
    private String status; // DELIVERED, READ
    private LocalDateTime timestamp;
    
    public DeliveryStatusDto() {
    }
    
    public DeliveryStatusDto(String messageId, String recipientId, String status, LocalDateTime timestamp) {
        this.messageId = messageId;
        this.recipientId = recipientId;
        this.status = status;
        this.timestamp = timestamp;
    }
    
    public String getMessageId() {
        return messageId;
    }
    
    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }
    
    public String getRecipientId() {
        return recipientId;
    }
    
    public void setRecipientId(String recipientId) {
        this.recipientId = recipientId;
    }
    
    public String getStatus() {
        return status;
    }
    
    public void setStatus(String status) {
        this.status = status;
    }
    
    public LocalDateTime getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
}
