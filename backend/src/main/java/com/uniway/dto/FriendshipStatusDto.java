package com.uniway.dto;

/**
 * DTO for returning the friendship status between two users
 * Possible statuses: FRIEND, PENDING_SENT, PENDING_RECEIVED, NONE
 */
public class FriendshipStatusDto {
    
    private String status; // FRIEND, PENDING_SENT, PENDING_RECEIVED, NONE
    private String requestId; // Present only if status is PENDING_SENT or PENDING_RECEIVED
    private String userId; // The ID of the other user
    
    // Constructors
    public FriendshipStatusDto() {}
    
    public FriendshipStatusDto(String status) {
        this.status = status;
    }
    
    public FriendshipStatusDto(String status, String requestId) {
        this.status = status;
        this.requestId = requestId;
    }
    
    public FriendshipStatusDto(String status, String requestId, String userId) {
        this.status = status;
        this.requestId = requestId;
        this.userId = userId;
    }
    
    // Getters and Setters
    public String getStatus() {
        return status;
    }
    
    public void setStatus(String status) {
        this.status = status;
    }
    
    public String getRequestId() {
        return requestId;
    }
    
    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }
    
    public String getUserId() {
        return userId;
    }
    
    public void setUserId(String userId) {
        this.userId = userId;
    }
}
