package com.uniway.dto;

import java.time.LocalDateTime;

/**
 * DTO for chat message with complete details
 * Used in responses for retrieving messages and real-time delivery
 * 
 * Validates: Requirements 6.1, 6.2, 7.2
 */
public class ChatMessageDto {
    
    private String id;
    private String senderId;
    private String senderName;
    private String senderProfileUrl;
    private String receiverId;
    private String receiverName;
    private String receiverProfileUrl;
    private String content;
    private LocalDateTime sentAt;
    private LocalDateTime deliveredAt;
    private LocalDateTime readAt;
    private Boolean isRead;
    private String tempId;
    
    // Constructors
    public ChatMessageDto() {}
    
    public ChatMessageDto(String id, String senderId, String receiverId, String content, 
                          LocalDateTime sentAt) {
        this.id = id;
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.content = content;
        this.sentAt = sentAt;
        this.isRead = false;
    }
    
    // Full constructor
    public ChatMessageDto(String id, String senderId, String senderName, String senderProfileUrl,
                          String receiverId, String receiverName, String receiverProfileUrl,
                          String content, LocalDateTime sentAt, LocalDateTime deliveredAt, 
                          LocalDateTime readAt, Boolean isRead) {
        this.id = id;
        this.senderId = senderId;
        this.senderName = senderName;
        this.senderProfileUrl = senderProfileUrl;
        this.receiverId = receiverId;
        this.receiverName = receiverName;
        this.receiverProfileUrl = receiverProfileUrl;
        this.content = content;
        this.sentAt = sentAt;
        this.deliveredAt = deliveredAt;
        this.readAt = readAt;
        this.isRead = isRead;
    }
    
    // Getters and Setters
    public String getId() {
        return id;
    }
    
    public void setId(String id) {
        this.id = id;
    }
    
    public String getSenderId() {
        return senderId;
    }
    
    public void setSenderId(String senderId) {
        this.senderId = senderId;
    }
    
    public String getSenderName() {
        return senderName;
    }
    
    public void setSenderName(String senderName) {
        this.senderName = senderName;
    }
    
    public String getSenderProfileUrl() {
        return senderProfileUrl;
    }
    
    public void setSenderProfileUrl(String senderProfileUrl) {
        this.senderProfileUrl = senderProfileUrl;
    }
    
    public String getReceiverId() {
        return receiverId;
    }
    
    public void setReceiverId(String receiverId) {
        this.receiverId = receiverId;
    }
    
    public String getReceiverName() {
        return receiverName;
    }
    
    public void setReceiverName(String receiverName) {
        this.receiverName = receiverName;
    }
    
    public String getReceiverProfileUrl() {
        return receiverProfileUrl;
    }
    
    public void setReceiverProfileUrl(String receiverProfileUrl) {
        this.receiverProfileUrl = receiverProfileUrl;
    }
    
    public String getContent() {
        return content;
    }
    
    public void setContent(String content) {
        this.content = content;
    }
    
    public LocalDateTime getSentAt() {
        return sentAt;
    }
    
    public void setSentAt(LocalDateTime sentAt) {
        this.sentAt = sentAt;
    }
    
    public LocalDateTime getDeliveredAt() {
        return deliveredAt;
    }
    
    public void setDeliveredAt(LocalDateTime deliveredAt) {
        this.deliveredAt = deliveredAt;
    }
    
    public LocalDateTime getReadAt() {
        return readAt;
    }
    
    public void setReadAt(LocalDateTime readAt) {
        this.readAt = readAt;
    }
    
    public Boolean getIsRead() {
        return isRead;
    }
    
    public void setIsRead(Boolean isRead) {
        this.isRead = isRead;
    }
    
    public String getTempId() {
        return tempId;
    }
    
    public void setTempId(String tempId) {
        this.tempId = tempId;
    }
}
