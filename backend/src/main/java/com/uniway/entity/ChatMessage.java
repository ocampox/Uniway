package com.uniway.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * Entidad ChatMessage - Representa los mensajes del chat privado entre usuarios
 * 
 * Esta clase mapea la tabla 'chat_messages' en la base de datos y contiene toda la información
 * de los mensajes enviados entre amigos en el sistema de chat.
 * 
 * Características:
 * - Comunicación 1 a 1 entre usuarios que son amigos
 * - Soporte para estados de entrega y lectura (read receipts)
 * - Soft delete para permitir que usuarios eliminen mensajes solo para ellos
 * - Timestamps para rastrear envío, entrega y lectura
 * 
 * Relaciones:
 * - ManyToOne con User (remitente del mensaje)
 * - ManyToOne con User (destinatario del mensaje)
 */
@Entity
@Table(name = "chat_messages", indexes = {
    @Index(name = "idx_conversation", columnList = "sender_id,receiver_id,sent_at"),
    @Index(name = "idx_unread", columnList = "receiver_id,read_at")
})
public class ChatMessage {
    
    // ==================== CAMPOS PRINCIPALES ====================
    
    /** Identificador único del mensaje (UUID de 36 caracteres) */
    @Id
    @Column(length = 36)
    private String id;
    
    /** ID del usuario que envía el mensaje */
    @Column(name = "sender_id", nullable = false, length = 36)
    private String senderId;
    
    /** ID del usuario que recibe el mensaje */
    @Column(name = "receiver_id", nullable = false, length = 36)
    private String receiverId;
    
    /** Contenido del mensaje (máximo 1000 caracteres según requisito 6.2) */
    @NotBlank
    @Size(max = 1000)
    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;
    
    // ==================== TIMESTAMPS ====================
    
    /** Fecha y hora cuando se envió el mensaje (auto-inicializada en @PrePersist si es nula) */
    @Column(name = "sent_at", nullable = false, updatable = false)
    private LocalDateTime sentAt;
    
    /** Fecha y hora cuando el mensaje fue entregado al destinatario */
    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;
    
    /** Fecha y hora cuando el mensaje fue leído por el destinatario */
    @Column(name = "read_at")
    private LocalDateTime readAt;
    
    // ==================== ESTADO ====================
    
    /** Indica si el mensaje ha sido eliminado globalmente (soft delete) */
    @Column(name = "is_deleted", nullable = false)
    private Boolean isDeleted = false;
    
    /** Indica si el remitente eliminó la conversación para sí mismo (Req 7.8) */
    @Column(name = "deleted_by_sender", nullable = false)
    private Boolean deletedBySender = false;
    
    /** Indica si el destinatario eliminó la conversación para sí mismo (Req 7.8) */
    @Column(name = "deleted_by_receiver", nullable = false)
    private Boolean deletedByReceiver = false;
    
    @PrePersist
    protected void onCreate() {
        if (this.sentAt == null) {
            this.sentAt = LocalDateTime.now();
        }
        if (this.isDeleted == null) {
            this.isDeleted = false;
        }
        if (this.deletedBySender == null) {
            this.deletedBySender = false;
        }
        if (this.deletedByReceiver == null) {
            this.deletedByReceiver = false;
        }
    }
    
    // ==================== CONSTRUCTORES ====================
    
    /** Constructor por defecto requerido por JPA */
    public ChatMessage() {}
    
    /** 
     * Constructor con campos principales para crear un mensaje
     * @param id Identificador único del mensaje
     * @param senderId ID del usuario remitente
     * @param receiverId ID del usuario destinatario
     * @param content Contenido del mensaje
     */
    public ChatMessage(String id, String senderId, String receiverId, String content) {
        this.id = id;
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.content = content;
        this.sentAt = LocalDateTime.now();
        this.isDeleted = false;
    }
    
    // ==================== GETTERS Y SETTERS ====================
    
    /** Obtiene el ID único del mensaje */
    public String getId() { return id; }
    /** Establece el ID único del mensaje */
    public void setId(String id) { this.id = id; }
    
    public String getSenderId() { return senderId; }
    public void setSenderId(String senderId) { this.senderId = senderId; }
    
    public String getReceiverId() { return receiverId; }
    public void setReceiverId(String receiverId) { this.receiverId = receiverId; }
    
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    
    public LocalDateTime getSentAt() { return sentAt; }
    public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }
    
    public LocalDateTime getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(LocalDateTime deliveredAt) { this.deliveredAt = deliveredAt; }
    
    public LocalDateTime getReadAt() { return readAt; }
    public void setReadAt(LocalDateTime readAt) { this.readAt = readAt; }
    
    public Boolean getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Boolean isDeleted) { this.isDeleted = isDeleted; }
    
    public Boolean getDeletedBySender() { return deletedBySender; }
    public void setDeletedBySender(Boolean deletedBySender) { this.deletedBySender = deletedBySender; }
    
    public Boolean getDeletedByReceiver() { return deletedByReceiver; }
    public void setDeletedByReceiver(Boolean deletedByReceiver) { this.deletedByReceiver = deletedByReceiver; }
    
    public boolean isDeletedForUser(String userId) {
        if (Boolean.TRUE.equals(isDeleted)) return true;
        if (userId != null && userId.equals(senderId) && Boolean.TRUE.equals(deletedBySender)) return true;
        return userId != null && userId.equals(receiverId) && Boolean.TRUE.equals(deletedByReceiver);
    }
    
    // ==================== MÉTODOS DE UTILIDAD ====================
    
    /**
     * Verifica si el mensaje ha sido leído
     * @return true si readAt no es nulo
     */
    public boolean isRead() {
        return readAt != null;
    }
    
    /**
     * Verifica si el mensaje ha sido entregado
     * @return true si deliveredAt no es nulo
     */
    public boolean isDelivered() {
        return deliveredAt != null;
    }
    
    /**
     * Marca el mensaje como entregado con la fecha y hora actual
     */
    public void markAsDelivered() {
        if (this.deliveredAt == null) {
            this.deliveredAt = LocalDateTime.now();
        }
    }
    
    /**
     * Marca el mensaje como leído con la fecha y hora actual
     * También marca como entregado si aún no lo estaba
     */
    public void markAsRead() {
        if (this.readAt == null) {
            this.readAt = LocalDateTime.now();
            if (this.deliveredAt == null) {
                this.deliveredAt = LocalDateTime.now();
            }
        }
    }
}
