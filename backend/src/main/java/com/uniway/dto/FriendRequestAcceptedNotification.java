package com.uniway.dto;

/**
 * DTO para notificaciones WebSocket cuando se acepta una solicitud de amistad
 * 
 * Se envía al usuario que envió la solicitud original para notificarle
 * que su solicitud fue aceptada por el receptor.
 */
public class FriendRequestAcceptedNotification {
    
    /** ID de la solicitud de amistad que fue aceptada */
    private String requestId;
    
    /** ID del usuario que envió la solicitud (receptor de esta notificación) */
    private String senderId;
    
    /** ID del usuario que recibió y aceptó la solicitud */
    private String receiverId;
    
    /** ID del usuario que aceptó la solicitud (mismo que receiverId, incluido por claridad) */
    private String acceptedBy;
    
    /** Timestamp cuando se acepto la solicitud */
    private long timestamp;
    
    // ==================== CONSTRUCTORES ====================
    
    public FriendRequestAcceptedNotification() {
        this.timestamp = System.currentTimeMillis();
    }
    
    public FriendRequestAcceptedNotification(String requestId, String senderId, String receiverId, String acceptedBy) {
        this.requestId = requestId;
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.acceptedBy = acceptedBy;
        this.timestamp = System.currentTimeMillis();
    }
    
    // ==================== GETTERS Y SETTERS ====================
    
    public String getRequestId() {
        return requestId;
    }
    
    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }
    
    public String getSenderId() {
        return senderId;
    }
    
    public void setSenderId(String senderId) {
        this.senderId = senderId;
    }
    
    public String getReceiverId() {
        return receiverId;
    }
    
    public void setReceiverId(String receiverId) {
        this.receiverId = receiverId;
    }
    
    public String getAcceptedBy() {
        return acceptedBy;
    }
    
    public void setAcceptedBy(String acceptedBy) {
        this.acceptedBy = acceptedBy;
    }
    
    public long getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
}
