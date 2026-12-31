package com.uniway.dto;

import java.time.LocalDateTime;

/**
 * DTO for conversation summary in the conversations list
 * Used in GET /chats/conversations endpoint
 * 
 * Validates: Requirements 7.1, 7.2
 */
public class ConversationDto {
    
    private String friendId;
    private String friendName;
    private String friendEmail;
    private String friendProfileUrl;
    private String friendProgram;
    private String lastMessage;
    private LocalDateTime lastMessageTime;
    private String lastMessageSenderId;
    private Integer unreadCount;
    private Boolean isOnline;
    private LocalDateTime lastSeen;
    
    // Constructors
    public ConversationDto() {}
    
    public ConversationDto(String friendId, String friendName, String lastMessage, 
                          LocalDateTime lastMessageTime, Integer unreadCount) {
        this.friendId = friendId;
        this.friendName = friendName;
        this.lastMessage = lastMessage;
        this.lastMessageTime = lastMessageTime;
        this.unreadCount = unreadCount;
        this.isOnline = false;
    }
    
    // Full constructor
    public ConversationDto(String friendId, String friendName, String friendProfileUrl,
                          String friendProgram, String lastMessage, LocalDateTime lastMessageTime,
                          Integer unreadCount, Boolean isOnline, LocalDateTime lastSeen) {
        this.friendId = friendId;
        this.friendName = friendName;
        this.friendProfileUrl = friendProfileUrl;
        this.friendProgram = friendProgram;
        this.lastMessage = lastMessage;
        this.lastMessageTime = lastMessageTime;
        this.unreadCount = unreadCount;
        this.isOnline = isOnline;
        this.lastSeen = lastSeen;
    }
    
    // Getters and Setters
    public String getFriendId() {
        return friendId;
    }
    
    public void setFriendId(String friendId) {
        this.friendId = friendId;
    }
    
    public String getFriendName() {
        return friendName;
    }
    
    public void setFriendName(String friendName) {
        this.friendName = friendName;
    }
    
    public String getFriendEmail() {
        return friendEmail;
    }
    
    public void setFriendEmail(String friendEmail) {
        this.friendEmail = friendEmail;
    }
    
    public String getFriendProfileUrl() {
        return friendProfileUrl;
    }
    
    public void setFriendProfileUrl(String friendProfileUrl) {
        this.friendProfileUrl = friendProfileUrl;
    }
    
    public String getFriendProgram() {
        return friendProgram;
    }
    
    public void setFriendProgram(String friendProgram) {
        this.friendProgram = friendProgram;
    }
    
    public String getLastMessage() {
        return lastMessage;
    }
    
    public void setLastMessage(String lastMessage) {
        this.lastMessage = lastMessage;
    }
    
    public LocalDateTime getLastMessageTime() {
        return lastMessageTime;
    }
    
    public void setLastMessageTime(LocalDateTime lastMessageTime) {
        this.lastMessageTime = lastMessageTime;
    }
    
    public String getLastMessageSenderId() {
        return lastMessageSenderId;
    }
    
    public void setLastMessageSenderId(String lastMessageSenderId) {
        this.lastMessageSenderId = lastMessageSenderId;
    }
    
    public Integer getUnreadCount() {
        return unreadCount;
    }
    
    public void setUnreadCount(Integer unreadCount) {
        this.unreadCount = unreadCount;
    }
    
    public Boolean getIsOnline() {
        return isOnline;
    }
    
    public void setIsOnline(Boolean isOnline) {
        this.isOnline = isOnline;
    }
    
    public LocalDateTime getLastSeen() {
        return lastSeen;
    }
    
    public void setLastSeen(LocalDateTime lastSeen) {
        this.lastSeen = lastSeen;
    }
}
