package com.uniway.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * Entidad FriendRequest - Representa las solicitudes de amistad entre usuarios
 * 
 * Esta clase mapea la tabla 'friend_requests' en la base de datos y gestiona
 * las solicitudes de amistad enviadas entre usuarios del sistema.
 * 
 * Flujo típico:
 * 1. Usuario A envía solicitud a Usuario B (estado PENDING)
 * 2. Usuario B puede:
 *    - Aceptar: cambia a ACCEPTED y se crea una relación Friendship
 *    - Rechazar: cambia a REJECTED
 *    - Ignorar: permanece PENDING
 * 
 * Estados posibles (RequestStatus):
 * - PENDING: Solicitud pendiente de respuesta
 * - ACCEPTED: Solicitud aceptada
 * - REJECTED: Solicitud rechazada
 * 
 * Validaciones:
 * - No se puede enviar solicitud a uno mismo
 * - Solo puede existir una solicitud activa entre dos usuarios
 * - Solo usuarios que son amigos pueden chatear
 * 
 * Mapeo a tabla:
 * - id: Identificador único UUID
 * - sender_id: ID del usuario que envía la solicitud
 * - receiver_id: ID del usuario que recibe la solicitud
 * - status: Estado actual de la solicitud
 * - created_at: Fecha de creación (auto-generada)
 * - updated_at: Fecha de última actualización (auto-generada)
 */
@Entity
@Table(
    name = "friend_requests",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "unique_request", 
            columnNames = {"sender_id", "receiver_id"}
        )
    },
    indexes = {
        @Index(name = "idx_receiver_status", columnList = "receiver_id, status"),
        @Index(name = "idx_sender", columnList = "sender_id")
    }
)
@EntityListeners(AuditingEntityListener.class)
public class FriendRequest {
    
    // ==================== CAMPOS PRINCIPALES ====================
    
    /** Identificador único de la solicitud (UUID de 36 caracteres) */
    @Id
    @NotBlank
    @Column(length = 36)
    private String id;
    
    /** ID del usuario que envía la solicitud de amistad */
    @NotBlank
    @Column(name = "sender_id", length = 36, nullable = false)
    private String senderId;
    
    /** ID del usuario que recibe la solicitud de amistad */
    @NotBlank
    @Column(name = "receiver_id", length = 36, nullable = false)
    private String receiverId;
    
    /** Estado actual de la solicitud (PENDING, ACCEPTED, REJECTED) */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RequestStatus status = RequestStatus.PENDING;
    
    /** Indica si el receptor ocultó/ignoró la solicitud en la bandeja manteniendo estado PENDING (Req 2.5) */
    @Column(name = "is_ignored", nullable = false)
    private Boolean isIgnored = false;
    
    // ==================== AUDITORÍA AUTOMÁTICA ====================
    
    /** Fecha y hora de creación de la solicitud (se establece automáticamente) */
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    /** Fecha y hora de última actualización (se actualiza automáticamente) */
    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = this.createdAt;
        }
        if (this.isIgnored == null) {
            this.isIgnored = false;
        }
    }
    
    // ==================== CONSTRUCTORES ====================
    
    /** Constructor sin argumentos requerido por JPA */
    public FriendRequest() {}
    
    /**
     * Constructor con parámetros principales
     * 
     * @param id Identificador único UUID
     * @param senderId ID del remitente
     * @param receiverId ID del destinatario
     */
    public FriendRequest(String id, String senderId, String receiverId) {
        this.id = id;
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.status = RequestStatus.PENDING;
    }
    
    /**
     * Constructor completo con estado
     * 
     * @param id Identificador único UUID
     * @param senderId ID del remitente
     * @param receiverId ID del destinatario
     * @param status Estado inicial de la solicitud
     */
    public FriendRequest(String id, String senderId, String receiverId, RequestStatus status) {
        this.id = id;
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.status = status;
    }
    
    // ==================== GETTERS Y SETTERS ====================
    
    public String getId() {
        return id;
    }
    
    public void setId(String id) {
        this.id = id;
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
    
    public RequestStatus getStatus() {
        return status;
    }
    
    public void setStatus(RequestStatus status) {
        this.status = status;
    }
    
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
    
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
    
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
    
    public Boolean getIsIgnored() {
        return isIgnored;
    }
    
    public void setIsIgnored(Boolean isIgnored) {
        this.isIgnored = isIgnored;
    }
    
    // ==================== MÉTODOS DE UTILIDAD ====================
    
    /**
     * Verifica si la solicitud está en estado pendiente
     * 
     * @return true si el estado es PENDING, false en caso contrario
     */
    public boolean isPending() {
        return this.status == RequestStatus.PENDING;
    }
    
    /**
     * Verifica si la solicitud fue aceptada
     * 
     * @return true si el estado es ACCEPTED, false en caso contrario
     */
    public boolean isAccepted() {
        return this.status == RequestStatus.ACCEPTED;
    }
    
    /**
     * Verifica si la solicitud fue rechazada
     * 
     * @return true si el estado es REJECTED, false en caso contrario
     */
    public boolean isRejected() {
        return this.status == RequestStatus.REJECTED;
    }
    
    /**
     * Acepta la solicitud de amistad cambiando su estado a ACCEPTED
     */
    public void accept() {
        this.status = RequestStatus.ACCEPTED;
    }
    
    /**
     * Rechaza la solicitud de amistad cambiando su estado a REJECTED
     */
    public void reject() {
        this.status = RequestStatus.REJECTED;
    }
    
    @Override
    public String toString() {
        return "FriendRequest{" +
                "id='" + id + '\'' +
                ", senderId='" + senderId + '\'' +
                ", receiverId='" + receiverId + '\'' +
                ", status=" + status +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                '}';
    }
}
