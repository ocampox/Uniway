# Requirements Document

## Introduction

### Purpose
Este documento define los requisitos para el sistema de chat y amigos de UniWay. La funcionalidad permitirá a los estudiantes conectarse, agregar amigos y comunicarse en tiempo real dentro de la aplicación, fomentando una mejor interacción entre la comunidad estudiantil.

### Scope
El sistema incluye:
- Gestión de amigos (enviar, aceptar, rechazar solicitudes)
- Búsqueda de usuarios por nombre o programa
- Chat en tiempo real 1 a 1 entre amigos
- Notificaciones de nuevos mensajes y solicitudes
- Historial de conversaciones
- Indicadores de estado (en línea, escribiendo, mensaje leído)

**Fuera del alcance de esta versión:**
- Chat grupal
- Llamadas de voz/video
- Compartir archivos multimedia
- Encriptación end-to-end
- Mensajes que se autodestruyen

### Context
UniWay es una aplicación de foro estudiantil donde los usuarios actualmente pueden:
- Publicar en el foro
- Comentar publicaciones
- Dar likes/dislikes
- Recomendar profesores

Esta funcionalidad extiende la interacción social permitiendo comunicación directa y privada entre estudiantes.

---

## Glossary

**Usuario**: Persona registrada en la aplicación UniWay con rol de estudiante o administrador.

**Amigo**: Usuario que ha aceptado una solicitud de amistad mutua, habilitando la comunicación por chat.

**Solicitud de Amistad**: Petición enviada por un usuario a otro para establecer una relación de amistad en la aplicación.

**Conversación**: Intercambio de mensajes entre dos amigos en el sistema de chat.

**Mensaje**: Contenido de texto enviado de un usuario a otro dentro de una conversación.

**Chat**: Sistema de mensajería instantánea que permite la comunicación en tiempo real.

**Estado en Línea**: Indicador que muestra si un usuario está activamente usando la aplicación.

**Estado "Escribiendo"**: Indicador temporal que muestra cuando un usuario está componiendo un mensaje.

**Mensaje No Leído**: Mensaje que ha sido entregado pero no ha sido visualizado por el destinatario.

**WebSocket**: Protocolo de comunicación bidireccional para la entrega de mensajes en tiempo real.

**Notificación**: Alerta visual o de sistema que informa al usuario de eventos importantes.

---

## Requirements

### Requirement 1: Envío de Solicitud de Amistad

**User Story:**  
Como estudiante, quiero enviar solicitudes de amistad a otros usuarios para poder chatear con ellos posteriormente.

#### Acceptance Criteria

1.1 WHEN un usuario toca el nombre del autor de una publicación en el foro, THEN THE sistema SHALL mostrar un diálogo con la opción "Agregar como amigo".

1.2 WHEN un usuario busca a otro usuario por nombre, THEN THE sistema SHALL mostrar una lista de usuarios coincidentes con un botón "Agregar" junto a cada uno.

1.3 WHEN un usuario confirma enviar una solicitud de amistad, THEN THE sistema SHALL crear una solicitud con estado PENDING y notificar al destinatario.

1.4 IF el usuario ya es amigo del destinatario, THEN THE sistema SHALL mostrar en su lugar la opción "Enviar mensaje" y deshabilitar "Agregar como amigo".

1.5 IF ya existe una solicitud pendiente entre los usuarios, THEN THE sistema SHALL mostrar "Solicitud pendiente" y deshabilitar el botón de agregar.

1.6 THE sistema SHALL prevenir que un usuario se envíe una solicitud de amistad a sí mismo.

1.7 WHEN una solicitud es enviada exitosamente, THEN THE sistema SHALL mostrar un mensaje de confirmación "Solicitud enviada a [nombre]".

---

### Requirement 2: Gestión de Solicitudes de Amistad

**User Story:**  
Como estudiante, quiero ver y responder a las solicitudes de amistad que recibo para controlar con quién me conecto.

#### Acceptance Criteria

2.1 THE sistema SHALL mostrar un badge con el número de solicitudes pendientes en el menú de navegación.

2.2 WHEN un usuario accede a la sección "Solicitudes de Amistad", THEN THE sistema SHALL mostrar una lista de solicitudes pendientes ordenadas por fecha (más recientes primero).

2.3 WHEN un usuario toca "Aceptar" en una solicitud, THEN THE sistema SHALL crear una relación de amistad bidireccional, eliminar la solicitud, y notificar al remitente.

2.4 WHEN un usuario toca "Rechazar" en una solicitud, THEN THE sistema SHALL eliminar la solicitud sin crear amistad y notificar al remitente.

2.5 WHEN un usuario toca "Ignorar" en una solicitud, THEN THE sistema SHALL ocultar la solicitud de la lista pero mantenerla como PENDING en el sistema.

2.6 THE sistema SHALL mostrar el nombre completo, foto de perfil, programa académico y fecha de envío en cada solicitud.

2.7 WHEN una solicitud es más antigua que 30 días, THEN THE sistema SHALL marcarla como expirada automáticamente.

---

### Requirement 3: Lista de Amigos

**User Story:**  
Como estudiante, quiero ver una lista de todos mis amigos para acceder rápidamente a nuestras conversaciones o gestionar mis conexiones.

#### Acceptance Criteria

3.1 WHEN un usuario accede a la sección "Amigos", THEN THE sistema SHALL mostrar todos sus amigos en orden alfabético.

3.2 THE sistema SHALL mostrar el nombre, foto de perfil, programa académico y estado en línea de cada amigo.

3.3 WHEN un usuario toca un amigo de la lista, THEN THE sistema SHALL mostrar opciones: "Enviar mensaje", "Ver perfil", "Eliminar amigo".

3.4 WHEN un usuario confirma "Eliminar amigo", THEN THE sistema SHALL eliminar la relación de amistad y cerrar todas las conversaciones activas con ese usuario.

3.5 THE sistema SHALL permitir buscar amigos por nombre mediante un campo de búsqueda en la parte superior de la lista.

3.6 WHEN la lista de amigos está vacía, THEN THE sistema SHALL mostrar un mensaje "Aún no tienes amigos. Busca personas para agregar".

3.7 THE sistema SHALL mostrar el número total de amigos en el encabezado de la lista.

---

### Requirement 4: Búsqueda de Usuarios

**User Story:**  
Como estudiante, quiero buscar a otros estudiantes por nombre o programa para encontrar y agregar personas específicas.

#### Acceptance Criteria

4.1 THE sistema SHALL proporcionar una barra de búsqueda en la pantalla "Buscar Usuarios".

4.2 WHEN un usuario escribe al menos 3 caracteres, THEN THE sistema SHALL buscar usuarios cuyo nombre completo o email contengan la cadena ingresada (case-insensitive).

4.3 THE sistema SHALL aplicar un debounce de 500ms antes de ejecutar la búsqueda para optimizar las peticiones.

4.4 THE sistema SHALL mostrar resultados con: foto de perfil, nombre completo, programa académico, y estado de relación (amigo, solicitud pendiente, o ninguno).

4.5 THE sistema SHALL permitir filtrar resultados por programa académico mediante un dropdown.

4.6 WHEN no hay resultados, THEN THE sistema SHALL mostrar "No se encontraron usuarios con ese nombre".

4.7 THE sistema SHALL excluir al usuario actual de los resultados de búsqueda.

4.8 THE sistema SHALL limitar los resultados a 50 usuarios por búsqueda.

---

### Requirement 5: Inicio de Conversación

**User Story:**  
Como estudiante, quiero iniciar una conversación con un amigo para comunicarme de forma privada.

#### Acceptance Criteria

5.1 WHEN un usuario toca "Enviar mensaje" a un amigo, THEN THE sistema SHALL abrir la pantalla de conversación con ese amigo.

5.2 IF no existe una conversación previa, THEN THE sistema SHALL crear una nueva conversación vacía.

5.3 IF existe una conversación previa, THEN THE sistema SHALL cargar los últimos 50 mensajes de la conversación.

5.4 THE sistema SHALL mostrar el nombre y foto de perfil del amigo en el encabezado de la conversación.

5.5 THE sistema SHALL mostrar el estado en línea del amigo en el encabezado.

5.6 THE sistema SHALL enfocar automáticamente el campo de entrada de texto al abrir la conversación.

5.7 THE sistema SHALL prevenir iniciar conversaciones con usuarios que no son amigos.

---

### Requirement 6: Envío y Recepción de Mensajes

**User Story:**  
Como estudiante, quiero enviar y recibir mensajes de texto en tiempo real para mantener conversaciones fluidas.

#### Acceptance Criteria

6.1 WHEN un usuario escribe un mensaje y toca el botón "Enviar", THEN THE sistema SHALL enviar el mensaje vía WebSocket al destinatario en tiempo real.

6.2 THE sistema SHALL validar que el mensaje no esté vacío y tenga máximo 1000 caracteres.

6.3 WHEN un mensaje es enviado, THEN THE sistema SHALL mostrarlo inmediatamente en la conversación del remitente con estado "Enviando".

6.4 WHEN el mensaje es confirmado por el servidor, THEN THE sistema SHALL actualizar el estado a "Enviado" (checkmark simple).

6.5 WHEN el destinatario recibe el mensaje, THEN THE sistema SHALL mostrarlo automáticamente en su conversación sin recargar.

6.6 WHEN el destinatario lee el mensaje, THEN THE sistema SHALL actualizar el estado a "Leído" (checkmark doble) en la conversación del remitente.

6.7 IF el envío falla, THEN THE sistema SHALL marcar el mensaje con estado "Error" y proporcionar opción de reenvío.

6.8 THE sistema SHALL mostrar la hora de envío en cada mensaje.

6.9 THE sistema SHALL agrupar mensajes consecutivos del mismo usuario sin repetir foto de perfil.

6.10 THE sistema SHALL aplicar rate limiting de máximo 10 mensajes por minuto por usuario.

---

### Requirement 7: Lista de Conversaciones

**User Story:**  
Como estudiante, quiero ver una lista de todas mis conversaciones activas para acceder rápidamente a chats recientes.

#### Acceptance Criteria

7.1 WHEN un usuario accede a la sección "Chats", THEN THE sistema SHALL mostrar todas sus conversaciones ordenadas por fecha del último mensaje (más recientes primero).

7.2 THE sistema SHALL mostrar en cada conversación: foto de perfil del amigo, nombre, último mensaje (truncado a 50 caracteres), hora del último mensaje, y badge con cantidad de mensajes no leídos.

7.3 WHEN un usuario toca una conversación, THEN THE sistema SHALL abrir la pantalla de conversación completa.

7.4 THE sistema SHALL marcar las conversaciones con mensajes no leídos en negrita.

7.5 THE sistema SHALL actualizar la lista en tiempo real cuando se recibe un nuevo mensaje.

7.6 WHEN la lista está vacía, THEN THE sistema SHALL mostrar "No tienes conversaciones. Envía un mensaje a un amigo para comenzar".

7.7 THE sistema SHALL permitir deslizar una conversación para archivarla o eliminarla.

7.8 WHEN un usuario elimina una conversación, THEN THE sistema SHALL eliminar todos los mensajes de esa conversación solo para ese usuario.

---

### Requirement 8: Indicador de Estado "Escribiendo"

**User Story:**  
Como estudiante, quiero ver cuando mi amigo está escribiendo un mensaje para saber que está activo en la conversación.

#### Acceptance Criteria

8.1 WHEN un usuario está escribiendo en el campo de texto, THEN THE sistema SHALL enviar un evento "escribiendo" vía WebSocket al destinatario.

8.2 WHEN el destinatario recibe el evento "escribiendo", THEN THE sistema SHALL mostrar "Escribiendo..." debajo del nombre del amigo en el encabezado.

8.3 THE sistema SHALL ocultar el indicador "Escribiendo..." después de 3 segundos de inactividad.

8.4 WHEN el usuario borra todo el texto, THEN THE sistema SHALL enviar un evento "dejó de escribir" para ocultar el indicador.

8.5 THE sistema SHALL aplicar throttling de 1 segundo entre eventos "escribiendo" para reducir tráfico de red.

---

### Requirement 9: Notificaciones de Chat

**User Story:**  
Como estudiante, quiero recibir notificaciones cuando recibo nuevos mensajes para no perder comunicaciones importantes.

#### Acceptance Criteria

9.1 WHEN un usuario recibe un mensaje mientras la app está en primer plano pero no en la conversación activa, THEN THE sistema SHALL mostrar una notificación in-app en la parte superior.

9.2 WHEN un usuario recibe un mensaje mientras la app está en segundo plano, THEN THE sistema SHALL mostrar una notificación push del sistema operativo.

9.3 THE sistema SHALL incluir en la notificación: nombre del remitente, contenido del mensaje (truncado a 100 caracteres), y foto de perfil.

9.4 WHEN un usuario toca una notificación, THEN THE sistema SHALL abrir la conversación correspondiente.

9.5 THE sistema SHALL agrupar múltiples mensajes del mismo remitente en una sola notificación.

9.6 THE sistema SHALL mostrar un badge con el número total de mensajes no leídos en el ícono de la app.

9.7 THE sistema SHALL permitir al usuario desactivar notificaciones de chat en la configuración de la app.

---

### Requirement 10: Historial y Paginación de Mensajes

**User Story:**  
Como estudiante, quiero poder ver el historial completo de mis conversaciones para revisar mensajes anteriores.

#### Acceptance Criteria

10.1 WHEN un usuario abre una conversación, THEN THE sistema SHALL cargar y mostrar los últimos 50 mensajes.

10.2 WHEN un usuario hace scroll hacia arriba hasta el primer mensaje visible, THEN THE sistema SHALL cargar automáticamente los 50 mensajes anteriores.

10.3 THE sistema SHALL mostrar un indicador de carga mientras se obtienen mensajes históricos.

10.4 WHEN no hay más mensajes que cargar, THEN THE sistema SHALL mostrar "Inicio de la conversación" en la parte superior.

10.5 THE sistema SHALL mantener la posición de scroll al cargar mensajes anteriores.

10.6 THE sistema SHALL cachear localmente los últimos 200 mensajes de cada conversación para acceso offline.

---

### Requirement 11: Conexión en Tiempo Real

**User Story:**  
Como estudiante, quiero que los mensajes se entreguen instantáneamente para tener conversaciones fluidas como en otras apps de mensajería.

#### Acceptance Criteria

11.1 THE sistema SHALL establecer una conexión WebSocket al iniciar sesión en la aplicación.

11.2 THE sistema SHALL mantener la conexión WebSocket activa mientras la app esté en primer plano.

11.3 WHEN la conexión WebSocket se pierde, THEN THE sistema SHALL intentar reconectar automáticamente con backoff exponencial (1s, 2s, 4s, 8s, 16s).

11.4 WHEN la conexión se restablece, THEN THE sistema SHALL sincronizar mensajes perdidos durante la desconexión.

11.5 THE sistema SHALL mostrar un indicador visual "Conectando..." en la parte superior cuando la conexión esté caída.

11.6 THE sistema SHALL enviar un heartbeat cada 30 segundos para mantener la conexión activa.

11.7 WHEN la app pasa a segundo plano, THEN THE sistema SHALL cerrar la conexión WebSocket para ahorrar batería.

---

### Requirement 12: Estado en Línea

**User Story:**  
Como estudiante, quiero ver si mis amigos están en línea para saber si puedo esperar una respuesta rápida.

#### Acceptance Criteria

12.1 THE sistema SHALL mostrar un indicador verde junto al nombre de los amigos que están en línea.

12.2 THE sistema SHALL considerar a un usuario "en línea" cuando tiene la app abierta y una conexión WebSocket activa.

12.3 WHEN un usuario cierra la app o pierde conexión, THEN THE sistema SHALL actualizar su estado a "desconectado" y mostrar "Última vez: [tiempo relativo]".

12.4 THE sistema SHALL actualizar los estados en línea de los amigos en tiempo real.

12.5 THE sistema SHALL mostrar "en línea", "hace 5 minutos", "hace 1 hora", "ayer", o "hace X días" según corresponda.

12.6 THE sistema SHALL permitir al usuario ocultar su estado en línea desde la configuración de privacidad.

---

### Requirement 13: Seguridad y Privacidad

**User Story:**  
Como estudiante, quiero que mis conversaciones sean privadas y seguras para sentirme cómodo comunicándome.

#### Acceptance Criteria

13.1 THE sistema SHALL validar en el backend que solo usuarios que son amigos puedan enviarse mensajes entre sí.

13.2 THE sistema SHALL rechazar cualquier intento de enviar mensajes a usuarios que no son amigos con código HTTP 403.

13.3 THE sistema SHALL sanitizar el contenido de los mensajes en el backend para prevenir inyección de scripts.

13.4 THE sistema SHALL almacenar los mensajes en la base de datos con relación exclusiva a los participantes.

13.5 THE sistema SHALL prevenir que un usuario acceda a mensajes de conversaciones en las que no participa.

13.6 THE sistema SHALL implementar autenticación JWT en la conexión WebSocket.

13.7 THE sistema SHALL cerrar automáticamente la sesión de WebSocket cuando el token JWT expire.

---

### Requirement 14: Interfaz de Usuario

**User Story:**  
Como estudiante, quiero una interfaz intuitiva y atractiva para el chat que sea fácil de usar y consistente con el resto de la app.

#### Acceptance Criteria

14.1 THE sistema SHALL seguir el sistema de diseño Material 3 establecido en la app.

14.2 THE sistema SHALL diferenciar visualmente los mensajes enviados (alineados a la derecha, color primario) de los recibidos (alineados a la izquierda, color gris claro).

14.3 THE sistema SHALL mostrar timestamps de forma agrupada (mostrar hora solo en el primer mensaje de cada grupo de 5 minutos).

14.4 THE sistema SHALL proporcionar animaciones suaves al enviar/recibir mensajes.

14.5 THE sistema SHALL hacer auto-scroll al final de la conversación cuando se envía o recibe un nuevo mensaje.

14.6 THE sistema SHALL mostrar un botón flotante "Ir al final" cuando el usuario está viendo mensajes antiguos y recibe uno nuevo.

14.7 THE sistema SHALL usar el teclado del sistema y expandir el campo de texto hasta 4 líneas antes de agregar scroll interno.

---

### Requirement 15: Rendimiento

**User Story:**  
Como estudiante, quiero que el chat sea rápido y no consuma excesivos recursos de mi dispositivo.

#### Acceptance Criteria

15.1 THE sistema SHALL cargar la lista de conversaciones en menos de 1 segundo.

15.2 THE sistema SHALL abrir una conversación individual en menos de 500ms.

15.3 THE sistema SHALL entregar mensajes con latencia menor a 500ms cuando ambos usuarios están en línea.

15.4 THE sistema SHALL implementar RecyclerView con ViewHolder pattern para listas de conversaciones y mensajes.

15.5 THE sistema SHALL usar paginación para cargar mensajes históricos en lugar de cargar todo el historial.

15.6 THE sistema SHALL cachear imágenes de perfil localmente para evitar descargas repetidas.

15.7 THE sistema SHALL limitar el uso de memoria a máximo 50MB adicionales por las funcionalidades de chat.

---

## Summary

Este documento define 15 requisitos principales con 136 criterios de aceptación específicos para el sistema de chat y amigos de UniWay. La implementación de estos requisitos permitirá a los estudiantes:

- Conectarse con otros estudiantes mediante solicitudes de amistad
- Buscar y descubrir otros usuarios de la comunidad
- Comunicarse en tiempo real mediante chat privado
- Gestionar sus relaciones y conversaciones
- Recibir notificaciones de actividad importante

El sistema está diseñado para ser escalable, seguro y proporcionar una experiencia de usuario fluida y moderna, alineada con los estándares actuales de aplicaciones de mensajería.
