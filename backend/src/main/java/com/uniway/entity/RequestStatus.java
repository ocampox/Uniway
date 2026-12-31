package com.uniway.entity;

/**
 * Enum RequestStatus - Estados posibles de una solicitud de amistad
 * 
 * Esta enumeración define los tres estados en que puede encontrarse
 * una solicitud de amistad en el sistema:
 * - PENDING: La solicitud está pendiente de respuesta por parte del receptor
 * - ACCEPTED: La solicitud fue aceptada y se creó una relación de amistad
 * - REJECTED: La solicitud fue rechazada por el receptor
 * 
 * Usado en la entidad FriendRequest para rastrear el estado de solicitudes.
 */
public enum RequestStatus {
    /** La solicitud está pendiente de respuesta */
    PENDING,
    
    /** La solicitud fue aceptada - se crea relación de amistad */
    ACCEPTED,
    
    /** La solicitud fue rechazada */
    REJECTED,
    
    /** La solicitud expiró automáticamente tras 30 días sin respuesta (Req 2.7) */
    EXPIRED
}
