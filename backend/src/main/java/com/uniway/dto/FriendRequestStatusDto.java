package com.uniway.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * DTO for accepting or rejecting a friend request
 * Used in POST /friends/accept/{requestId} and POST /friends/reject/{requestId}
 */
public class FriendRequestStatusDto {
    
    @NotBlank(message = "Request ID is required")
    private String requestId;
    
    // Constructors
    public FriendRequestStatusDto() {}
    
    public FriendRequestStatusDto(String requestId) {
        this.requestId = requestId;
    }
    
    // Getters and Setters
    public String getRequestId() {
        return requestId;
    }
    
    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }
}
