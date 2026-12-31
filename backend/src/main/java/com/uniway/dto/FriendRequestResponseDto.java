package com.uniway.dto;

import java.time.LocalDateTime;

/**
 * DTO for friend request response with detailed information
 * Includes sender and receiver display information
 */
public class FriendRequestResponseDto {
    
    private String id;
    private String senderId;
    private String senderName;
    private String senderEmail;
    private String senderProfileUrl;
    private String senderProfileImageUrl;
    private String senderProgram;
    private String receiverId;
    private String receiverName;
    private String receiverEmail;
    private String receiverProfileUrl;
    private String receiverProgram;
    private String status; // PENDING, ACCEPTED, REJECTED
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    
    // Constructors
    public FriendRequestResponseDto() {}
    
    public FriendRequestResponseDto(String id, String senderId, String senderName, 
                                    String receiverId, String receiverName, 
                                    String status, LocalDateTime createdAt) {
        this.id = id;
        this.senderId = senderId;
        this.senderName = senderName;
        this.receiverId = receiverId;
        this.receiverName = receiverName;
        this.status = status;
        this.createdAt = createdAt;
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
    
    public String getSenderEmail() {
        return senderEmail;
    }
    
    public void setSenderEmail(String senderEmail) {
        this.senderEmail = senderEmail;
    }
    
    public String getSenderProfileUrl() {
        return senderProfileUrl != null ? senderProfileUrl : senderProfileImageUrl;
    }
    
    public void setSenderProfileUrl(String senderProfileUrl) {
        this.senderProfileUrl = senderProfileUrl;
        this.senderProfileImageUrl = senderProfileUrl;
    }
    
    public String getSenderProfileImageUrl() {
        return senderProfileImageUrl != null ? senderProfileImageUrl : senderProfileUrl;
    }
    
    public void setSenderProfileImageUrl(String senderProfileImageUrl) {
        this.senderProfileImageUrl = senderProfileImageUrl;
        this.senderProfileUrl = senderProfileImageUrl;
    }
    
    public String getSenderProgram() {
        return senderProgram;
    }
    
    public void setSenderProgram(String senderProgram) {
        this.senderProgram = senderProgram;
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
    
    public String getReceiverEmail() {
        return receiverEmail;
    }
    
    public void setReceiverEmail(String receiverEmail) {
        this.receiverEmail = receiverEmail;
    }
    
    public String getReceiverProfileUrl() {
        return receiverProfileUrl;
    }
    
    public void setReceiverProfileUrl(String receiverProfileUrl) {
        this.receiverProfileUrl = receiverProfileUrl;
    }
    
    public String getReceiverProgram() {
        return receiverProgram;
    }
    
    public void setReceiverProgram(String receiverProgram) {
        this.receiverProgram = receiverProgram;
    }
    
    public String getStatus() {
        return status;
    }
    
    public void setStatus(String status) {
        this.status = status;
    }
    
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
    
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
    
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
