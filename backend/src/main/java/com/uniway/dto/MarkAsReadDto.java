package com.uniway.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/**
 * DTO for marking messages as read
 * Used in PUT /chats/mark-read endpoint
 * 
 * Can mark specific messages by IDs or all messages in a conversation
 * 
 * Validates: Requirements 6.6
 */
public class MarkAsReadDto {
    
    // Option 1: Mark specific messages by their IDs
    private List<String> messageIds;
    
    // Option 2: Mark all messages in a conversation with a friend
    private String conversationWithUserId;
    
    // Constructors
    public MarkAsReadDto() {}
    
    public MarkAsReadDto(List<String> messageIds) {
        this.messageIds = messageIds;
    }
    
    public MarkAsReadDto(String conversationWithUserId) {
        this.conversationWithUserId = conversationWithUserId;
    }
    
    // Getters and Setters
    public List<String> getMessageIds() {
        return messageIds;
    }
    
    public void setMessageIds(List<String> messageIds) {
        this.messageIds = messageIds;
    }
    
    public String getConversationWithUserId() {
        return conversationWithUserId;
    }
    
    public void setConversationWithUserId(String conversationWithUserId) {
        this.conversationWithUserId = conversationWithUserId;
    }
    
    /**
     * Validates that at least one marking strategy is provided
     */
    public boolean isValid() {
        return (messageIds != null && !messageIds.isEmpty()) || 
               (conversationWithUserId != null && !conversationWithUserId.isEmpty());
    }
}
