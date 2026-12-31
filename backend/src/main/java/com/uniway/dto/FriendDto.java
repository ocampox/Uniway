package com.uniway.dto;

import java.time.LocalDateTime;

/**
 * DTO enriquecido para representar un amigo en la lista de amigos y respuestas de aceptación.
 * Requirements: 3.1, 3.2
 */
public class FriendDto {

    private String id;
    private String fullName;
    private String email;
    private String profileImageUrl;
    private String program;
    private LocalDateTime friendsSince;
    private Boolean isOnline;
    private LocalDateTime lastSeen;
    private Integer unreadCount;

    public FriendDto() {}

    public FriendDto(String id, String fullName, String email, String profileImageUrl,
                     String program, LocalDateTime friendsSince, Boolean isOnline,
                     LocalDateTime lastSeen, Integer unreadCount) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.profileImageUrl = profileImageUrl;
        this.program = program;
        this.friendsSince = friendsSince;
        this.isOnline = isOnline;
        this.lastSeen = lastSeen;
        this.unreadCount = unreadCount;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getProfileImageUrl() { return profileImageUrl; }
    public void setProfileImageUrl(String profileImageUrl) { this.profileImageUrl = profileImageUrl; }

    public String getProgram() { return program; }
    public void setProgram(String program) { this.program = program; }

    public LocalDateTime getFriendsSince() { return friendsSince; }
    public void setFriendsSince(LocalDateTime friendsSince) { this.friendsSince = friendsSince; }

    public Boolean getIsOnline() { return isOnline; }
    public void setIsOnline(Boolean isOnline) { this.isOnline = isOnline; }

    public LocalDateTime getLastSeen() { return lastSeen; }
    public void setLastSeen(LocalDateTime lastSeen) { this.lastSeen = lastSeen; }

    public Integer getUnreadCount() { return unreadCount; }
    public void setUnreadCount(Integer unreadCount) { this.unreadCount = unreadCount; }
}
