package com.uniway.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * Entidad Friendship - Representa relaciones de amistad bidireccionales entre usuarios
 * 
 * Esta clase mapea la tabla 'friendships' en la base de datos y almacena las relaciones
 * de amistad entre usuarios del sistema. Las amistades son necesarias para habilitar
 * el chat privado entre estudiantes.
 * 
 * IMPORTANTE - Normalización de IDs:
 * Para evitar duplicados, siempre se mantiene userId1 < userId2 alfabéticamente.
 * Esto previene tener tanto (A,B) como (B,A) en la base de datos.
 * 
 * Ejemplo de inserción correcta:
 *   userId1 = LEAST(userIdA, userIdB)
 *   userId2 = GREATEST(userIdA, userIdB)
 * 
 * Restricciones:
 * - No puede haber amistad duplicada (controlada por UNIQUE constraint en DB)
 * - userId1 y userId2 deben ser diferentes (controlada por CHECK constraint en DB)
 * - Ambos usuarios deben existir en la tabla users
 * 
 * Relaciones:
 * - ManyToOne con User (usuario 1)
 * - ManyToOne con User (usuario 2)
 * 
 * Requirements: 1.3, 3.1
 */
@Entity
@Table(name = "friendships",
    uniqueConstraints = @UniqueConstraint(
        columnNames = {"user_id_1", "user_id_2"},
        name = "uk_friendship_user_pair"
    )
)
@EntityListeners(AuditingEntityListener.class) // Habilita auditoría automática (createdAt)
public class Friendship {
    
    // ==================== CAMPOS PRINCIPALES ====================
    
    /** Identificador único de la relación de amistad (UUID de 36 caracteres) */
    @Id
    @Column(length = 36, nullable = false)
    @NotBlank
    private String id;
    
    /**
     * ID del primer usuario en la relación de amistad
     * IMPORTANTE: Debe ser menor que userId2 alfabéticamente para mantener normalización
     */
    @Column(name = "user_id_1", length = 36, nullable = false)
    @NotBlank
    private String userId1;
    
    /**
     * ID del segundo usuario en la relación de amistad
     * IMPORTANTE: Debe ser mayor que userId1 alfabéticamente para mantener normalización
     */
    @Column(name = "user_id_2", length = 36, nullable = false)
    @NotBlank
    private String userId2;
    
    // ==================== AUDITORÍA AUTOMÁTICA ====================
    
    /** 
     * Fecha y hora cuando se aceptó la solicitud de amistad y se creó la relación
     * Se establece automáticamente al crear el registro
     */
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    // ==================== RELACIONES CON OTRAS ENTIDADES ====================
    
    /**
     * Referencia al primer usuario de la relación
     * Carga LAZY para optimizar rendimiento - solo se carga cuando se accede explícitamente
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id_1", referencedColumnName = "id", insertable = false, updatable = false)
    private User user1;
    
    /**
     * Referencia al segundo usuario de la relación
     * Carga LAZY para optimizar rendimiento - solo se carga cuando se accede explícitamente
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id_2", referencedColumnName = "id", insertable = false, updatable = false)
    private User user2;
    
    // ==================== CONSTRUCTORES ====================
    
    /** Constructor por defecto requerido por JPA */
    public Friendship() {}
    
    /**
     * Constructor con campos principales para crear una amistad
     * IMPORTANTE: Los IDs deben estar ya normalizados (userId1 < userId2)
     * 
     * @param id Identificador único de la amistad (UUID)
     * @param userId1 ID del primer usuario (debe ser menor que userId2)
     * @param userId2 ID del segundo usuario (debe ser mayor que userId1)
     */
    public Friendship(String id, String userId1, String userId2) {
        this.id = id;
        this.userId1 = userId1;
        this.userId2 = userId2;
    }
    
    /**
     * Constructor estático que crea una amistad con normalización automática de IDs
     * Este método garantiza que userId1 siempre será menor que userId2
     * 
     * @param id Identificador único de la amistad (UUID)
     * @param userIdA ID del primer usuario (en cualquier orden)
     * @param userIdB ID del segundo usuario (en cualquier orden)
     * @return Nueva instancia de Friendship con IDs normalizados
     */
    public static Friendship createNormalized(String id, String userIdA, String userIdB) {
        // Normalizar el orden de los IDs usando comparación alfabética
        if (userIdA.compareTo(userIdB) < 0) {
            return new Friendship(id, userIdA, userIdB);
        } else {
            return new Friendship(id, userIdB, userIdA);
        }
    }
    
    // ==================== MÉTODOS DE UTILIDAD ====================
    
    /**
     * Verifica si un usuario específico participa en esta relación de amistad
     * 
     * @param userId ID del usuario a verificar
     * @return true si el usuario es parte de esta amistad, false en caso contrario
     */
    public boolean involvesUser(String userId) {
        return this.userId1.equals(userId) || this.userId2.equals(userId);
    }
    
    /**
     * Obtiene el ID del otro usuario en la relación de amistad
     * 
     * @param userId ID de uno de los usuarios
     * @return ID del otro usuario, o null si el userId proporcionado no participa en esta amistad
     */
    public String getOtherUserId(String userId) {
        if (this.userId1.equals(userId)) {
            return this.userId2;
        } else if (this.userId2.equals(userId)) {
            return this.userId1;
        }
        return null;
    }
    
    /**
     * Verifica si los IDs están correctamente normalizados (userId1 < userId2)
     * 
     * @return true si está normalizado correctamente, false en caso contrario
     */
    public boolean isNormalized() {
        return this.userId1.compareTo(this.userId2) < 0;
    }
    
    // ==================== GETTERS Y SETTERS ====================
    
    /** Obtiene el ID único de la relación de amistad */
    public String getId() { 
        return id; 
    }
    
    /** Establece el ID único de la relación de amistad */
    public void setId(String id) { 
        this.id = id; 
    }
    
    /**
     * Obtiene el ID del primer usuario
     * NOTA: Este debe ser menor que userId2 alfabéticamente
     */
    public String getUserId1() { 
        return userId1; 
    }
    
    /**
     * Establece el ID del primer usuario
     * ADVERTENCIA: Asegúrese de mantener la normalización (userId1 < userId2)
     */
    public void setUserId1(String userId1) { 
        this.userId1 = userId1; 
    }
    
    /**
     * Obtiene el ID del segundo usuario
     * NOTA: Este debe ser mayor que userId1 alfabéticamente
     */
    public String getUserId2() { 
        return userId2; 
    }
    
    /**
     * Establece el ID del segundo usuario
     * ADVERTENCIA: Asegúrese de mantener la normalización (userId1 < userId2)
     */
    public void setUserId2(String userId2) { 
        this.userId2 = userId2; 
    }
    
    /** Obtiene la fecha y hora cuando se creó la amistad */
    public LocalDateTime getCreatedAt() { 
        return createdAt; 
    }
    
    /** 
     * Establece la fecha y hora de creación
     * NOTA: Normalmente no se llama directamente, se establece automáticamente por @CreatedDate
     */
    public void setCreatedAt(LocalDateTime createdAt) { 
        this.createdAt = createdAt; 
    }
    
    /** Obtiene la entidad User del primer usuario (carga LAZY) */
    public User getUser1() { 
        return user1; 
    }
    
    /** Establece la entidad User del primer usuario */
    public void setUser1(User user1) { 
        this.user1 = user1; 
    }
    
    /** Obtiene la entidad User del segundo usuario (carga LAZY) */
    public User getUser2() { 
        return user2; 
    }
    
    /** Establece la entidad User del segundo usuario */
    public void setUser2(User user2) { 
        this.user2 = user2; 
    }
    
    // ==================== MÉTODOS DE OBJECT ====================
    
    @Override
    public String toString() {
        return "Friendship{" +
                "id='" + id + '\'' +
                ", userId1='" + userId1 + '\'' +
                ", userId2='" + userId2 + '\'' +
                ", createdAt=" + createdAt +
                '}';
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        
        Friendship that = (Friendship) o;
        return id != null && id.equals(that.id);
    }
    
    @Override
    public int hashCode() {
        return id != null ? id.hashCode() : 0;
    }
}
