package com.uniway.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * DTO for sending a friend request
 * Used in POST /friends/request endpoint
 */
public class SendFriendRequestDto {
    
    @NotBlank(message = "Receiver ID is required")
    private String receiverId;
    
    // Constructors
    public SendFriendRequestDto() {}
    
    public SendFriendRequestDto(String receiverId) {
        this.receiverId = receiverId;
    }
    
    // Getters and Setters
    public String getReceiverId() {
        return receiverId;
    }
    
    public void setReceiverId(String receiverId) {
        this.receiverId = receiverId;
    }
}
