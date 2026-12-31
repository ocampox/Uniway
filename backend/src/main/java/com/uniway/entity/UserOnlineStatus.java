package com.uniway.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Entidad UserOnlineStatus - Representa el estado en línea de los usuarios
 * 
 * Esta clase mapea la tabla 'user_online_status' en la base de datos y mantiene
 * información sobre si un usuario está actualmente en línea y cuándo fue su última
 * conexión. Se utiliza principalmente para el sistema de chat para mostrar
 * indicadores de presencia a los amigos del usuario.
 * 
 * Relaciones:
 * - OneToOne con User (un usuario tiene un único registro de estado en línea)
 */
@Entity
@Table(name = "user_online_status")
public class UserOnlineStatus {
    
    // ==================== CAMPOS PRINCIPALES ====================
    
    /** Identificador único del usuario (clave primaria y foránea a users.id) */
    @Id
    @Column(name = "user_id", length = 36)
    private String userId;
    
    /** Indica si el usuario está actualmente en línea (con conexión WebSocket activa) */
    @Column(name = "is_online", nullable = false)
    private Boolean isOnline = false;
    
    /** Fecha y hora de la última vez que el usuario estuvo en línea */
    @Column(name = "last_seen", nullable = false)
    private LocalDateTime lastSeen;
    
    /** Preferencia de privacidad para ocultar el estado en línea (Req 12.6) */
    @Column(name = "hide_online_status", nullable = false)
    private Boolean hideOnlineStatus = false;
    
    // ==================== RELACIONES CON OTRAS ENTIDADES ====================
    
    /** Relación 1:1 de solo lectura con User (permite persistir usando únicamente userId sin @MapsId NPE) */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", insertable = false, updatable = false)
    private User user;
    
    // ==================== CONSTRUCTORES ====================
    
    /** Constructor por defecto requerido por JPA */
    public UserOnlineStatus() {
        this.lastSeen = LocalDateTime.now();
    }
    
    /** 
     * Constructor con campos principales para crear un estado de usuario
     * @param userId Identificador del usuario
     * @param isOnline Estado inicial de conexión
     */
    public UserOnlineStatus(String userId, Boolean isOnline) {
        this.userId = userId;
        this.isOnline = isOnline;
        this.lastSeen = LocalDateTime.now();
    }
    
    /** 
     * Constructor completo con User
     * @param user Usuario al que pertenece este estado
     * @param isOnline Estado inicial de conexión
     */
    public UserOnlineStatus(User user, Boolean isOnline) {
        this.user = user;
        this.userId = user.getId();
        this.isOnline = isOnline;
        this.lastSeen = LocalDateTime.now();
    }
    
    // ==================== GETTERS Y SETTERS ====================
    
    /** Obtiene el ID del usuario */
    public String getUserId() { 
        return userId; 
    }
    
    /** Establece el ID del usuario */
    public void setUserId(String userId) { 
        this.userId = userId; 
    }
    
    /** Obtiene el estado en línea del usuario */
    public Boolean getIsOnline() { 
        return isOnline; 
    }
    
    /** 
     * Establece el estado en línea del usuario
     * También actualiza lastSeen al momento actual
     */
    public void setIsOnline(Boolean isOnline) { 
        this.isOnline = isOnline;
        this.lastSeen = LocalDateTime.now();
    }
    
    /** Obtiene la última vez que el usuario estuvo en línea */
    public LocalDateTime getLastSeen() { 
        return lastSeen; 
    }
    
    /** Establece la última vez que el usuario estuvo en línea */
    public void setLastSeen(LocalDateTime lastSeen) { 
        this.lastSeen = lastSeen; 
    }
    
    public Boolean getHideOnlineStatus() {
        return hideOnlineStatus;
    }
    
    public void setHideOnlineStatus(Boolean hideOnlineStatus) {
        this.hideOnlineStatus = hideOnlineStatus != null ? hideOnlineStatus : false;
    }
    
    /** Obtiene la entidad User asociada */
    public User getUser() { 
        return user; 
    }
    
    /** Establece la entidad User asociada */
    public void setUser(User user) { 
        this.user = user;
        if (user != null) {
            this.userId = user.getId();
        }
    }
    
    // ==================== MÉTODOS DE UTILIDAD ====================
    
    /**
     * Marca al usuario como conectado y actualiza el timestamp
     */
    public void markOnline() {
        this.isOnline = true;
        this.lastSeen = LocalDateTime.now();
    }
    
    /**
     * Marca al usuario como desconectado y actualiza el timestamp
     */
    public void markOffline() {
        this.isOnline = false;
        this.lastSeen = LocalDateTime.now();
    }
    
    /**
     * Actualiza el timestamp de última conexión sin cambiar el estado
     */
    public void updateLastSeen() {
        this.lastSeen = LocalDateTime.now();
    }
}
