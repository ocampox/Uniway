package com.uniway.dto;

/**
 * DTO for user search results
 * Contains user information and friendship status for search functionality
 */
public class UserSearchDto {
    
    private String id;
    private String userId;
    private String fullName;
    private String username;
    private String email;
    private String program;
    private String profileImageUrl;
    private String profileUrl;
    private String friendshipStatus; // FRIEND, PENDING_SENT, PENDING_RECEIVED, NONE
    private Boolean isOnline = false;
    
    // Constructors
    public UserSearchDto() {}
    
    public UserSearchDto(String userId, String username, String email, String program, 
                        String profileUrl, String friendshipStatus) {
        this(userId, username, email, program, profileUrl, friendshipStatus, false);
    }
    
    public UserSearchDto(String userId, String fullName, String email, String program,
                        String profileImageUrl, String friendshipStatus, Boolean isOnline) {
        this.id = userId;
        this.userId = userId;
        this.fullName = fullName;
        this.username = fullName;
        this.email = email;
        this.program = program;
        this.profileImageUrl = profileImageUrl;
        this.profileUrl = profileImageUrl;
        this.friendshipStatus = friendshipStatus;
        this.isOnline = isOnline != null ? isOnline : false;
    }
    
    // Getters and Setters
    public String getId() {
        return id != null ? id : userId;
    }
    
    public void setId(String id) {
        this.id = id;
        this.userId = id;
    }
    
    public String getUserId() {
        return userId != null ? userId : id;
    }
    
    public void setUserId(String userId) {
        this.userId = userId;
        this.id = userId;
    }
    
    public String getFullName() {
        return fullName != null ? fullName : username;
    }
    
    public void setFullName(String fullName) {
        this.fullName = fullName;
        this.username = fullName;
    }
    
    public String getUsername() {
        return username != null ? username : fullName;
    }
    
    public void setUsername(String username) {
        this.username = username;
        this.fullName = username;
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
    
    public String getProfileImageUrl() {
        return profileImageUrl != null ? profileImageUrl : profileUrl;
    }
    
    public void setProfileImageUrl(String profileImageUrl) {
        this.profileImageUrl = profileImageUrl;
        this.profileUrl = profileImageUrl;
    }
    
    public String getProfileUrl() {
        return profileUrl != null ? profileUrl : profileImageUrl;
    }
    
    public void setProfileUrl(String profileUrl) {
        this.profileUrl = profileUrl;
        this.profileImageUrl = profileUrl;
    }
    
    public String getFriendshipStatus() {
        return friendshipStatus;
    }
    
    public void setFriendshipStatus(String friendshipStatus) {
        this.friendshipStatus = friendshipStatus;
    }
    
    public Boolean getIsOnline() {
        return isOnline;
    }
    
    public void setIsOnline(Boolean isOnline) {
        this.isOnline = isOnline;
    }
}
