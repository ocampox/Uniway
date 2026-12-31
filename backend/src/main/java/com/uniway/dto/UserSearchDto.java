package com.uniway.dto;

/**
 * DTO for user search results
 * Contains user information and friendship status for search functionality
 */
public class UserSearchDto {
    
    private String userId;
    private String username;
    private String email;
    private String program;
    private String profileUrl;
    private String friendshipStatus; // FRIEND, PENDING_SENT, PENDING_RECEIVED, NONE
    
    // Constructors
    public UserSearchDto() {}
    
    public UserSearchDto(String userId, String username, String email, String program, 
                        String profileUrl, String friendshipStatus) {
        this.userId = userId;
        this.username = username;
        this.email = email;
        this.program = program;
        this.profileUrl = profileUrl;
        this.friendshipStatus = friendshipStatus;
    }
    
    // Getters and Setters
    public String getUserId() {
        return userId;
    }
    
    public void setUserId(String userId) {
        this.userId = userId;
    }
    
    public String getUsername() {
        return username;
    }
    
    public void setUsername(String username) {
        this.username = username;
    }
    
    public String getEmail() {
        return email;
    }
    
    public void setEmail(String email) {
        this.email = email;
    }
    
    public String getProgram() {
        return program;
    }
    
    public void setProgram(String program) {
        this.program = program;
    }
    
    public String getProfileUrl() {
        return profileUrl;
    }
    
    public void setProfileUrl(String profileUrl) {
        this.profileUrl = profileUrl;
    }
    
    public String getFriendshipStatus() {
        return friendshipStatus;
    }
    
    public void setFriendshipStatus(String friendshipStatus) {
        this.friendshipStatus = friendshipStatus;
    }
}
