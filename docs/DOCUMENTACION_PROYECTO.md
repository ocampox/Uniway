# Documentación Integral del Proyecto — UniWay

**Plataforma Móvil Estudiantil para la Institución Universitaria Pascual Bravo**  
**Versión:** 3.0.0  
**Autores:** Alejandro Ocampo y Juan David Pérez  

---

## Tabla de Contenido

1. [Visión General y Alcance](#1-visión-general-y-alcance)
2. [Arquitectura del Sistema](#2-arquitectura-del-sistema)
3. [Modelo de Datos y Almacenamiento](#3-modelo-de-datos-y-almacenamiento)
4. [Especificación de Requisitos](#4-especificación-de-requisitos)
5. [Catálogo de API REST y Canales WebSocket](#5-catálogo-de-api-rest-y-canales-websocket)
6. [Seguridad, Privacidad y Control de Acceso](#6-seguridad-privacidad-y-control-de-acceso)
7. [Requisitos e Instalación del Entorno de Desarrollo](#7-requisitos-e-instalación-del-entorno-de-desarrollo)
8. [Estrategia de Pruebas y Aseguramiento de Calidad](#8-estrategia-de-pruebas-y-aseguramiento-de-calidad)
9. [Recursos, Costos y Plan para Entorno de Producción](#9-recursos-costos-y-plan-para-entorno-de-producción)
10. [Estructura Actual del Repositorio](#10-estructura-actual-del-repositorio)

---

## 1. Visión General y Alcance

### 1.1 Propósito
**UniWay** es una plataforma social y académica nativa para Android respaldada por un backend en Spring Boot y MySQL, diseñada para centralizar la comunicación y colaboración de la comunidad de la **Institución Universitaria Pascual Bravo**. Restringe el registro exclusivamente a correos institucionales (`@pascualbravo.edu.co`) verificados por código OTP.

### 1.2 Módulos Funcionales Incluidos
- **Autenticación y Perfil Institucional:** Registro con verificación por correo electrónico, inicio de sesión con JWT, recuperación de contraseña, gestión de roles (`STUDENT`, `ADMINISTRATION`) y perfil con carnet estudiantil digital.
- **Foro Estudiantil y Moderación:** Publicaciones categorizadas (`GENERAL`, `NEWS`, `ALERT`, `ANNOUNCEMENT`) con niveles de prioridad (`NORMAL`, `HIGH`, `URGENT`), reacciones *toggle* (`LIKE` / `DISLIKE`), comentarios anidados y moderación administrativa.
- **Recomendaciones de Profesores:** Reseñas académicas con calificación de 1 a 5 estrellas, filtrado por asignatura, reacciones de utilidad y estadísticas por estudiante.
- **Red de Amigos y Búsqueda de Usuarios:** Búsqueda con *debounce* por nombre o correo, filtro por programa académico, envío/aceptación/rechazo/ignorado de solicitudes de amistad (desde la búsqueda o tocando directamente al autor de una publicación en el foro) e indicadores de presencia en línea.
- **Chat 1 a 1 en Tiempo Real:** Mensajería privada exclusiva entre amigos mediante **WebSocket + STOMP**, respaldo automático por HTTP REST, caché local **Room** para lectura *offline*, estados de entrega/lectura, indicador *"Escribiendo..."*, paginación histórica y eliminación unilateral de conversaciones.

### 1.3 Alcance Excluido en la Versión Actual (Roadmap Futuro)
- Chats grupales y canales masivos.
- Envío de archivos adjuntos multimedia, notas de voz o llamadas de audio/video.
- Notificaciones *push* del sistema operativo con la aplicación cerrada (mediante FCM).
- Cifrado de extremo a extremo (E2EE) con claves en dispositivo.

---

## 2. Arquitectura del Sistema

### 2.1 Vista de Alto Nivel
El sistema implementa una arquitectura cliente-servidor híbrida (**REST + WebSocket STOMP**) con enfoque *Local-First* en el módulo de mensajería móvil.

```mermaid
flowchart TB
    subgraph Android["Cliente Móvil Android (Kotlin / MVVM)"]
        UI["Capa UI (Activities, Fragments, Dialogs, ViewBinding)"]
        VM["Capa ViewModel (LiveData + viewModelScope)"]
        REPO["Capa Repositorios (ChatRepository, FriendRepository, UserSearchRepository, ApiRepository)"]
        ROOM[("Room SQLite (Caché Local de Conversaciones y Mensajes)")]
        RETROFIT["Retrofit 2 + OkHttp 4 (Cliente HTTP REST)"]
        STOMP["WebSocketManager (StompProtocolAndroid + RxJava2)"]
    end

    subgraph Backend["Servidor Backend (Java 17 / Spring Boot 3.2)"]
        SEC["Seguridad (JwtAuthenticationFilter, AuthHeaderResolver, WebSocketAuthInterceptor)"]
        REST_CTRL["Controladores REST (Auth, Verification, User, Post, Comment, Teacher, Friend, Chat)"]
        WS_CTRL["Broker & Controlador STOMP (ChatWebSocketController /ws)"]
        SVC["Capa de Servicios (Lógica de Negocio, Rate Limiting, Presencia)"]
        JPA["Capa de Persistencia (Spring Data JPA / Hibernate)"]
    end

    subgraph Datos["Infraestructura Externa"]
        MYSQL[("MySQL 8.0 (uniway_db)")]
        SMTP["Servidor SMTP (Envío de códigos OTP)"]
    end

    UI --> VM
    VM --> REPO
    REPO <--> ROOM
    REPO --> RETROFIT
    REPO <--> STOMP
    RETROFIT -->|"HTTP/JSON + Bearer JWT"| SEC
    STOMP <-->|"WS/STOMP + Bearer JWT"| SEC
    SEC --> REST_CTRL
    SEC --> WS_CTRL
    REST_CTRL --> SVC
    WS_CTRL --> SVC
    SVC --> JPA
    SVC -->|"JavaMailSender"| SMTP
    JPA <--> MYSQL
```

### 2.2 Arquitectura del Cliente Android
La aplicación móvil sigue el patrón **MVVM (Model-View-ViewModel)** con separación estricta de responsabilidades:

| Capa / Paquete | Componentes Clave | Responsabilidad |
|---|---|---|
| **Aplicación y Config** (`com.universidad.uniway`, `config/`) | `UniWayApplication`, `AppConfig`, `SplashActivity`, `AuthActivity`, `MainActivity` | Inicialización global, manejador seguro de errores RxJava, centralización de URLs/timeouts y contenedores de navegación. |
| **Navegación** (`res/navigation/`) | `mobile_navigation.xml`, `bottom_nav_graph.xml` | Dos grafos desacoplados: `AuthActivity` gestiona login/registro/recuperación y `MainActivity` aloja las 5 secciones inferiores (Foro, Chats, Amigos, Profesores, Perfil) más conversación y búsqueda. |
| **UI y Presentación** (`ui/`) | `ForumFragment`, `ChatListFragment`, `ConversationFragment`, `FriendsFragment`, `UserSearchFragment`, `UserActionDialog`, `AddFriendDialog`, `ProfileFragment`, `AllRecommendationsFragment` | Renderizado con `ViewBinding` y `MaterialComponents`, listas optimizadas con `ListAdapter` + `DiffUtil` + `PrefetchingLinearLayoutManager`, y retroalimentación háptica (`HapticFeedbackHelper`). |
| **Estado** (`ui/*ViewModel`) | `ForumViewModel`, `ChatListViewModel`, `ConversationViewModel`, `FriendsViewModel`, `UserSearchViewModel` | Exposición reactiva vía `LiveData`, conversión de `Flow` de Room a UI, *debounce* de búsqueda (500 ms) y control de estados de carga/error. |
| **Repositorios** (`data/repository/`, `network/`) | `ChatRepository` (Singleton por sesión), `FriendRepository`, `UserSearchRepository`, `ApiRepository` | Orquestación entre API REST, eventos entrantes STOMP y persistencia local en Room sin bucles de re-emisión. |
| **Persistencia Local** (`data/local/`) | `AppDatabase`, `ChatDao`, `ConversationEntity`, `ChatMessageEntity`, `TokenManager` | Caché SQLite para lectura inmediata de chats/mensajes y `SharedPreferences` para sesión JWT. |
| **Red y Tiempo Real** (`network/`) | `ApiClient`, `ApiService`, `WebSocketManager`, `ImageLoader` (Coil) | Peticiones HTTP con timeouts de 30 s, cliente STOMP con *heartbeat* cada 30 s y reconexión exponencial (1 s → 16 s), y caché en disco/memoria de avatares. |

### 2.3 Arquitectura del Backend Spring Boot
Construido sobre **Spring Boot 3.2.0** y **Java 17**, organizado en arquitectura multicapa:

- **Configuración (`com.uniway.config`):**
  - `SecurityConfig` y `JwtAuthenticationFilter`: Autenticación HTTP *stateless* mediante tokens JWT firmados con HMAC-SHA256 (`JwtService`) y codificación de contraseñas con `BCryptPasswordEncoder`.
  - `WebSocketConfig`, `WebSocketAuthInterceptor` y `WebSocketEventListener`: Endpoint STOMP en `/ws` (nativo y SockJS), validación de identidad tanto en el *handshake* HTTP como en el frame STOMP `CONNECT`, y actualización automática de presencia al conectar/desconectar.
  - `CorsConfig` y `AuthHeaderResolver`: Resolución unificada del usuario autenticado.
- **Controladores (`com.uniway.controller`):** 8 controladores REST + 1 controlador de mensajería STOMP (`ChatWebSocketController`).
- **Servicios (`com.uniway.service`):**
  - `AuthService`, `UserService`, `EmailService`: Registro en dos pasos con código OTP de 6 dígitos, recuperación de clave y búsqueda filtrada de estudiantes.
  - `PostService`, `CommentService`, `TeacherRecommendationService`: Reglas de publicación, conteo transaccional de reacciones y permisos por rol/autoría.
  - `FriendService`: Máquina de estados de solicitudes (`PENDING`, `ACCEPTED`, `REJECTED`, ocultamiento por *ignore* y expiración a los 30 días) y creación normalizada de amistades bidireccionales.
  - `ChatService` y `OnlineStatusService`: Verificación obligatoria de amistad previa al envío, *rate limiting* en ventana deslizante (**máximo 10 mensajes/minuto por remitente**), borrado unilateral por participante y difusión de estado en línea.

### 2.4 Flujo en Tiempo Real de Envío y Reconciliación de Mensajes

```mermaid
sequenceDiagram
    autonumber
    actor A as Estudiante A (Android)
    participant RepoA as ChatRepository / Room (A)
    participant WS as Spring STOMP Broker (/ws)
    participant Svc as ChatService + FriendService
    participant DB as MySQL (uniway_db)
    actor B as Estudiante B (Android)

    A->>RepoA: sendMessage(friendId, texto)
    RepoA->>RepoA: Inserta mensaje optimista (id = tempId, status = SENDING)
    alt WebSocket conectado
        RepoA->>WS: SEND /app/chat.send {receiverId, content, tempId}
        WS->>Svc: Valida amistad + Rate Limit (<= 10 msg/min) + Sanitiza
        Svc->>DB: INSERT INTO chat_messages (UUID definitivo)
        WS-->>RepoA: /user/queue/messages (id real + tempId, SENT)
        RepoA->>RepoA: Reemplaza registro tempId por mensaje confirmado
        WS-->>B: /user/queue/messages (entrega instantánea)
    else WebSocket desconectado (Fallback REST)
        RepoA->>Svc: POST /chats/send {receiverId, content, tempId}
        Svc->>DB: INSERT INTO chat_messages
        Svc-->>RepoA: 201 Created (ChatMessageDto)
        RepoA->>RepoA: Reconcilia tempId -> SENT en Room
    end
    B->>Svc: PUT /chats/mark-read/{friendId}
    Svc->>DB: UPDATE chat_messages SET is_read = true, read_at = NOW()
```

---

## 3. Modelo de Datos y Almacenamiento

### 3.1 Esquema Relacional en MySQL (`uniway_db`)

```mermaid
erDiagram
    USERS ||--o{ POSTS : "publica"
    USERS ||--o{ COMMENTS : "comenta"
    USERS ||--o{ REACTIONS : "reacciona"
    USERS ||--o{ STUDENT_TEACHERS : "recomienda"
    USERS ||--o{ TEACHER_RECOMMENDATION_REACTIONS : "valora"
    USERS ||--o{ FRIEND_REQUESTS : "envia / recibe"
    USERS ||--o{ FRIENDSHIPS : "mantiene"
    USERS ||--o{ CHAT_MESSAGES : "envia / recibe"
    USERS ||--o| USER_ONLINE_STATUS : "estado"

    POSTS ||--o{ COMMENTS : "contiene"
    POSTS ||--o{ REACTIONS : "acumula"
    STUDENT_TEACHERS ||--o{ TEACHER_RECOMMENDATION_REACTIONS : "acumula"

    USERS {
        varchar(36) id PK
        varchar(100) email UK
        varchar(255) password_hash
        varchar(100) full_name
        enum role "STUDENT | ADMINISTRATION"
        varchar(20) student_id
        varchar(100) program
        varchar(500) profile_image_url
        boolean is_active
        boolean email_verified
    }
    FRIEND_REQUESTS {
        varchar(36) id PK
        varchar(36) sender_id FK
        varchar(36) receiver_id FK
        enum status "PENDING | ACCEPTED | REJECTED"
        boolean is_ignored
        timestamp created_at
    }
    FRIENDSHIPS {
        varchar(36) id PK
        varchar(36) user_id_1 FK
        varchar(36) user_id_2 FK
        timestamp created_at
    }
    CHAT_MESSAGES {
        varchar(36) id PK
        varchar(36) sender_id FK
        varchar(36) receiver_id FK
        text content
        boolean is_read
        timestamp sent_at
        timestamp delivered_at
        timestamp read_at
        boolean deleted_by_sender
        boolean deleted_by_receiver
    }
    USER_ONLINE_STATUS {
        varchar(36) user_id PK_FK
        boolean is_online
        boolean is_visible
        timestamp last_seen
        timestamp last_heartbeat
    }
```

#### Tablas y Objetos de Base de Datos
1. **`users`:** Usuarios registrados, rol institucional, programa académico y estado de verificación.
2. **`verification_codes`:** Códigos OTP temporales (expiración de 10 minutos) para alta de cuenta y restablecimiento de contraseña.
3. **`posts`, `comments`, `reactions`:** Núcleo del foro con restricción `UNIQUE (user_id, post_id)` en reacciones para garantizar un único voto por usuario.
4. **`student_teachers`, `teacher_recommendation_reactions`:** Recomendaciones de docentes con `rating` (1–5 estrellas), asignatura, semestre y votos de utilidad.
5. **`friend_requests`:** Solicitudes con índice compuesto `(receiver_id, status)` y soporte de ocultamiento (`is_ignored`) sin alterar el estado `PENDING`.
6. **`friendships`:** Pares ordenados lexicográficamente (`user_id_1 < user_id_2`) con clave única `UNIQUE (user_id_1, user_id_2)` que impide duplicados simétricos y auto-amistad (`CHECK (user_id_1 != user_id_2)`).
7. **`chat_messages`:** Mensajes con soporte de lectura (`is_read`, `read_at`), entrega (`delivered_at`) y borrado unilateral independiente (`deleted_by_sender`, `deleted_by_receiver`).
8. **`user_online_status`:** Seguimiento de conexión activa, último *heartbeat* y preferencia de visibilidad.
9. **Vistas, Triggers y Rutinas:** 5 vistas optimizadas (`post_with_author`, `teacher_recommendations_with_reactions`, `friendships_with_details`, `pending_friend_requests_with_details`, `conversation_summaries`), 6 triggers, 2 funciones y 19 procedimientos almacenados unificados en `database/uniway_db.sql`.

### 3.2 Caché Local en Android (Room `AppDatabase`)
- **Base de datos:** `uniway_database` (versión 1).
- **Tablas locales:**
  - `conversations`: Resumen por `friend_id`, último mensaje, contador `unread_count`, bandera `is_online`, `last_seen` e indicador transitorio `is_typing`.
  - `chat_messages`: Mensajes indexados por `(sender_id, receiver_id, sent_at)`, `temp_id` para reconciliación optimista y estado (`SENDING`, `SENT`, `DELIVERED`, `READ`, `ERROR`).
- **Políticas de higiene de datos:**
  - Poda automática a los **200 mensajes más recientes** por conversación (`pruneConversationCache`).
  - Limpieza de mensajes con antigüedad superior a **30 días** (`cleanOldMessages`).
  - Purga completa (`clearAllTables()`) y cierre de instancias singleton al ejecutar `logout` para aislar sesiones entre distintos usuarios en un mismo dispositivo.

---

## 4. Especificación de Requisitos

### 4.1 Requisitos Funcionales (RF)

| Código | Módulo | Descripción |
|---|---|---|
| **RF-AUTH-01** | Autenticación | Permitir el registro únicamente con correos del dominio `@pascualbravo.edu.co`, validando la propiedad del correo con un código OTP de 6 dígitos válido por 10 minutos. |
| **RF-AUTH-02** | Autenticación | Autenticar credenciales emitiendo un token JWT con expiración de 24 h y opción de recordar sesión. |
| **RF-AUTH-03** | Autenticación | Permitir recuperación y cambio de contraseña mediante código enviado al correo institucional. |
| **RF-FORUM-01** | Foro | Crear, editar y eliminar publicaciones con tipo (`GENERAL`, `NEWS`, `ALERT`, `ANNOUNCEMENT`) y prioridad; restringir noticias/alertas fijadas al rol `ADMINISTRATION`. |
| **RF-FORUM-02** | Foro | Soportar reacciones *toggle* (`LIKE`/`DISLIKE`) y comentarios con edición/eliminación restringida al autor o administrador. |
| **RF-FORUM-03** | Foro → Social | Al tocar el nombre o avatar de otro autor en el foro, desplegar `UserActionDialog` con el estado de relación actual y acciones contextuales (*Enviar solicitud*, *Aceptar/Rechazar*, *Enviar mensaje*, *Eliminar amigo*). |
| **RF-TEACH-01** | Profesores | Publicar, filtrar por materia, reaccionar y eliminar recomendaciones de profesores con calificación de 1 a 5 estrellas. |
| **RF-FRIEND-01** | Amigos | Enviar, aceptar, rechazar e ignorar solicitudes de amistad, impidiendo auto-solicitudes y duplicados, y expirando solicitudes pendientes tras 30 días. |
| **RF-FRIEND-02** | Amigos | Listar amigos ordenados alfabéticamente con contador total, buscador local instantáneo, estado en línea / última conexión y badge de solicitudes pendientes. |
| **RF-FRIEND-03** | Búsqueda | Buscar usuarios por nombre o correo a partir de 3 caracteres con *debounce* de 500 ms, filtro por programa académico y límite de 50 resultados excluyendo al propio usuario. |
| **RF-CHAT-01** | Chat | Permitir mensajería 1 a 1 de hasta 1000 caracteres exclusivamente entre usuarios con relación de amistad activa. |
| **RF-CHAT-02** | Chat | Entregar mensajes en tiempo real por STOMP con actualización optimista, confirmación de envío/lectura, opción de reintento ante error y respaldo por REST. |
| **RF-CHAT-03** | Chat | Difundir eventos *"Escribiendo..."* con *throttling* de 1 s y ocultamiento automático tras 3 s de inactividad. |
| **RF-CHAT-04** | Chat | Cargar historial paginado de 50 en 50 mensajes mediante *infinite scroll* superior conservando la posición de lectura, y permitir eliminación unilateral con *swipe*. |

### 4.2 Requisitos No Funcionales (RNF)

| Categoría | Especificación Técnica Implementada |
|---|---|
| **Rendimiento** | Latencia de entrega en línea < 500 ms; apertura de conversación desde caché Room < 500 ms; `RecyclerView` con `DiffUtil`, IDs estables, `RecycledViewPool` y precarga (`PrefetchingLinearLayoutManager`); caché de imágenes de 50 MB en disco y 25 % de memoria disponible con Coil. |
| **Disponibilidad y Resiliencia** | Reconexión automática de WebSocket con *backoff* exponencial (`1s`, `2s`, `4s`, `8s`, `16s`), *heartbeat* cada 30 s, banner visual de estado de conexión y sincronización automática al reconectar. |
| **Seguridad** | Contraseñas con BCrypt; tokens JWT HS256; validación en servidor de amistad antes de aceptar mensajes o eventos de escritura (HTTP `403` / error STOMP `FRIENDSHIP_REQUIRED`); sanitización contra XSS y *rate limit* de 10 mensajes/minuto. |
| **Compatibilidad Móvil** | Android 7.0 Nougat (`minSdk = 24`) hasta Android 16 (`targetSdk = 36`, `compileSdk = 36`) con *desugaring* de `java.time`. |

---

## 5. Catálogo de API REST y Canales WebSocket

### 5.1 Endpoints REST Principales

#### Autenticación, Verificación y Usuarios (`/auth`, `/verification`, `/users`)
| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/auth/register` | Inicia registro y envía código OTP al correo institucional |
| `POST` | `/auth/complete-registration` | Verifica código OTP, crea el usuario y devuelve JWT |
| `POST` | `/auth/login` | Inicia sesión y devuelve `{ token, user }` |
| `POST` | `/auth/forgot-password` | Envía código OTP de recuperación de contraseña |
| `POST` | `/auth/reset-password` | Restablece contraseña validando el código OTP |
| `POST` | `/verification/send-code` / `verify-code` / `resend-code` | Gestión directa de códigos de verificación |
| `GET` | `/users/profile` / `PUT /users/profile` | Consulta y actualización del perfil autenticado |
| `GET` | `/users/search?query={texto}&program={prog}` | Búsqueda de usuarios (mín. 3 caracteres) con estado de amistad |
| `GET` | `/users/{userId}/profile` | Perfil público con estado de relación y amigos en común |

#### Foro, Comentarios y Profesores (`/posts`, `/comments`, `/teacher-recommendations`)
| Método | Ruta | Descripción |
|---|---|---|
| `GET` | `/posts` / `GET /posts/{id}` | Listado general y detalle de publicaciones |
| `POST` | `/posts` / `PUT /posts/{id}` / `DELETE /posts/{id}` | Creación, edición y eliminación de publicaciones |
| `POST` | `/posts/{id}/like` / `POST /posts/{id}/dislike` | Reacción *toggle* sobre una publicación |
| `GET` | `/comments/post/{postId}` | Comentarios asociados a una publicación |
| `POST` | `/comments` / `PUT /comments/{id}` / `DELETE /comments/{id}` | CRUD de comentarios con control de autoría/rol |
| `GET` | `/teacher-recommendations` | Listado de recomendaciones (filtrable por `subject` y `userId`) |
| `GET` | `/teacher-recommendations/user/{userId}` | Recomendaciones creadas por un estudiante |
| `GET` | `/teacher-recommendations/subjects` / `stats/{userId}` | Materias disponibles y métricas por usuario |
| `POST` | `/teacher-recommendations/with-rating` | Crea recomendación con calificación de 1 a 5 estrellas |
| `POST` | `/teacher-recommendations/{id}/like` / `dislike` | Valoración *toggle* de una recomendación |
| `DELETE` | `/teacher-recommendations/{id}` | Elimina recomendación (autor o administrador) |

#### Amigos y Solicitudes (`/friends`)
| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/friends/request` | Envía solicitud de amistad (`{ "receiverId": "..." }`) |
| `GET` | `/friends/requests` / `GET /friends/requests/count` | Lista y conteo de solicitudes recibidas pendientes |
| `POST` | `/friends/accept/{requestId}` | Acepta solicitud y crea amistad bidireccional |
| `POST` | `/friends/reject/{requestId}` | Rechaza solicitud pendiente |
| `POST` | `/friends/ignore/{requestId}` | Oculta solicitud manteniéndola en estado `PENDING` |
| `GET` | `/friends` / `GET /friends/count` | Lista detallada de amigos (con presencia y no leídos) y total |
| `DELETE` | `/friends/{friendId}` | Elimina relación de amistad |
| `GET` | `/friends/status/{userId}` / `GET /friends/check/{userId}` | Consulta el estado de relación (`FRIEND`, `PENDING_SENT`, `PENDING_RECEIVED`, `NONE`) |

#### Chat y Conversaciones (`/chats`)
| Método | Ruta | Descripción |
|---|---|---|
| `GET` | `/chats/conversations` | Resumen de conversaciones activas ordenadas por último mensaje |
| `GET` | `/chats/{friendId}/messages?page=0&size=50` | Historial paginado de mensajes con un amigo |
| `POST` | `/chats/send` | Envío de mensaje por REST (respaldo cuando el WebSocket reconecta) |
| `PUT` | `/chats/mark-read/{friendId}` | Marca como leídos todos los mensajes recibidos de ese amigo |
| `GET` | `/chats/unread-count` / `GET /chats/{friendId}/unread-count` | Conteo global y por conversación de mensajes sin leer |
| `DELETE` | `/chats/conversations/{friendId}` | Eliminación unilateral (soft-delete por participante) |

### 5.2 Canales WebSocket STOMP (`/ws`)

| Dirección | Destino STOMP | Payload / Uso |
|---|---|---|
| Cliente → Servidor | `/app/chat.send` | `{ receiverId, content, tempId }` — Envío de mensaje en tiempo real |
| Cliente → Servidor | `/app/chat.typing` | `{ receiverId, typing }` — Evento de inicio/fin de escritura |
| Cliente → Servidor | `/app/chat.delivered` | `{ messageId }` — Confirmación de recepción en dispositivo |
| Cliente → Servidor | `/app/heartbeat` | `{}` cada 30 s — Mantiene estado `is_online = true` |
| Servidor → Cliente | `/user/queue/messages` | `ChatMessageDto` — Recepción instantánea y confirmación al emisor |
| Servidor → Cliente | `/user/queue/typing` | `TypingStatusDto` — Notificación de amigo escribiendo |
| Servidor → Cliente | `/user/queue/errors` | `ErrorResponseDto` (`FRIENDSHIP_REQUIRED`, `RATE_LIMITED`, etc.) |
| Servidor → Todos | `/topic/status` | `OnlineStatusChangeDto` — Cambios de conexión/desconexión |
| Servidor → Suscriptor | `/topic/delivery/{messageId}` | `DeliveryStatusDto` — Confirmación de entrega de mensaje |

---

## 6. Seguridad, Privacidad y Control de Acceso

1. **Autenticación Institucional:** Validación estricta de dominio `@pascualbravo.edu.co`, verificación OTP previa a la activación y hash `BCrypt` para almacenamiento de credenciales.
2. **Autorización en Mensajería:** Tanto `ChatController` como `ChatWebSocketController` verifican `friendService.areFriends(senderId, receiverId)` en cada operación. Si no existe amistad, las peticiones HTTP responden `403 Forbidden` y los frames STOMP emiten `FRIENDSHIP_REQUIRED` a `/user/queue/errors`.
3. **Protección contra Abuso y XSS:** Sanitización del contenido textual en `ChatService`, límite de 1000 caracteres por mensaje y limitador de tasa en memoria de **10 mensajes por minuto por usuario**.
4. **Privacidad de Conversaciones:** Consultas parametrizadas JPA vinculadas exclusivamente al par `(currentUserId, friendId)` y borrado unilateral (`deleted_by_sender` / `deleted_by_receiver`) que preserva el historial del otro interlocutor.
5. **Evidencia de Pruebas Basadas en Riesgos (RBT):** En el directorio `Tests de seguridad/` se incluyen el script automatizado `security_test.sh`, los resultados de ejecución y el informe técnico `Informe_Ejecucion_RBT_UniWay.md`.

---

## 7. Requisitos e Instalación del Entorno de Desarrollo

### 7.1 Requisitos de Software y Hardware
- **JDK:** Java 17 o superior (para compilar y ejecutar Spring Boot 3.2; el módulo Android compila con compatibilidad JVM 11 y AGP 8.13).
- **Maven:** 3.8+ (para el módulo `backend/`).
- **Base de Datos:** MySQL 8.0+ o MariaDB 10.4+ (p. ej. MySQL Server local o XAMPP).
- **IDE Móvil:** Android Studio Ladybug / Meerkat o superior con Android SDK 36 y emulador API 24+.
- **Hardware sugerido para desarrollo:** Procesador de 4+ núcleos, 16 GB de RAM (mínimo 8 GB si se usa dispositivo físico en lugar de emulador) y 10 GB de disco libre.

### 7.2 Puesta en Marcha Paso a Paso

1. **Base de Datos MySQL:**
   ```sql
   CREATE DATABASE IF NOT EXISTS uniway_db
     CHARACTER SET utf8mb4
     COLLATE utf8mb4_general_ci;
   ```
   Importar el script unificado `database/uniway_db.sql`, que crea la base de datos completa (incluyendo foro, recomendaciones, amistades, solicitudes, chat y presencia):
   ```bash
   mysql -u root -p < database/uniway_db.sql
   ```

2. **Variables de Entorno y Arranque del Backend:**
   `backend/src/main/resources/application.yml` soporta configuración mediante variables de entorno:
   - `SPRING_DATASOURCE_URL` (por defecto `jdbc:mysql://localhost:3306/uniway_db`)
   - `SPRING_DATASOURCE_USERNAME` (por defecto `root`)
   - `SPRING_DATASOURCE_PASSWORD` (por defecto vacío)
   - `JWT_SECRET` (clave de al menos 32 bytes para HMAC-SHA256)
   - `MAIL_USERNAME` y `MAIL_PASSWORD` (credenciales SMTP / contraseña de aplicación)

   ```bash
   cd backend
   mvn clean spring-boot:run
   ```
   Documentación interactiva OpenAPI disponible en `http://localhost:8080/swagger-ui.html`.

3. **Configuración de Red y Compilación de la App Android:**
   La configuración de conexión está centralizada en `app/src/main/java/com/universidad/uniway/config/AppConfig.kt`:
   - **Emulador Android (`DEVELOPMENT` por defecto):** `HOST = "10.0.2.2"` y `PORT = 8080` (mapea al `localhost` del equipo anfitrión tanto para `http://` como para `ws://`).
   - **Dispositivo físico en la misma red Wi-Fi:** cambiar `Development.HOST` a la IP LAN del equipo anfitrión (p. ej. `192.168.1.50`) y habilitar el puerto TCP `8080` en el firewall local.

   ```bash
   # Compilar e instalar en emulador o dispositivo conectado
   ./gradlew :app:installDebug
   ```

---

## 8. Estrategia de Pruebas y Aseguramiento de Calidad

- **Backend (`backend/src/test/java/com/uniway/`):**
  - Pruebas unitarias de dominio y servicios: `FriendshipTest`, `ChatServiceTest`, `FriendServiceTest`.
  - Pruebas de repositorios JPA con H2 en memoria: `ChatMessageRepositoryTest`.
  - Pruebas de integración WebSocket STOMP en tiempo real: `WebSocketConnectionTest`, `WebSocketMessageDeliveryTest`, `WebSocketTypingEventTest`.
  - Ejecución: `cd backend && mvn test`.
- **Android (`app/src/test/java/com/universidad/uniway/`):**
  - Pruebas unitarias de modelos, repositorios, ViewModels y caché de imágenes (`ChatMessageTest`, `ConversationTest`, `ChatRepositoryTest`, `FriendRepositoryTest`, `UserSearchResultTest`, `ChatListViewModelTest`, `ConversationViewModelTest`, `FriendsViewModelTest`, `ImageLoaderTest`).
- **Seguridad y Documentación Académica:**
  - Pruebas de seguridad RBT en `Tests de seguridad/`.
  - Plan e informe académico de pruebas en `Latex/`.

---

## 9. Recursos, Costos y Plan para Entorno de Producción

Llevar **UniWay** de un entorno local a un despliegue institucional en producción requiere dimensionar infraestructura en la nube, servicios externos y aplicar ajustes de *hardening* en el código.

### 9.1 Arquitectura Recomendada de Producción

```mermaid
flowchart LR
    APP["App Android Firmada (.aab en Google Play)"]
    CF["DNS + WAF + Balanceador TLS 1.3 (HTTPS / WSS)"]
    API1["Instancia Spring Boot #1 (Docker)"]
    API2["Instancia Spring Boot #2 (Docker)"]
    BROKER["Broker Externo STOMP / PubSub (RabbitMQ o Redis)"]
    RDS[("MySQL 8.0 Administrado + Backups Automáticos")]
    S3["Object Storage + CDN (Fotos de Perfil y Carnets)"]
    SES["Correo Transaccional (Amazon SES / SendGrid)"]
    FCM["Firebase Cloud Messaging (Notificaciones Push)"]

    APP -->|"HTTPS + WSS"| CF
    CF --> API1
    CF --> API2
    API1 <--> BROKER
    API2 <--> BROKER
    API1 --> RDS
    API2 --> RDS
    API1 --> S3
    API1 --> SES
    API1 --> FCM
```

### 9.2 Dimensionamiento de Recursos por Etapa

| Componente | Etapa 1: Piloto / Facultad (500 – 2,000 usuarios, ~150 simultáneos) | Etapa 2: Escala Institucional (5,000 – 15,000 usuarios, ~1,500 simultáneos) |
|---|---|---|
| **Servidor de Aplicaciones (Spring Boot)** | 1 contenedor / VM Linux: **2 vCPU, 4 GB RAM** (JVM `-Xmx2560m`) | Clúster autoescalable (2 a 4 nodos): **2–4 vCPU, 8 GB RAM** por nodo |
| **Broker de Mensajería Tiempo Real** | `SimpleBroker` en memoria (integrado en la instancia única) | **RabbitMQ** (con plugin `rabbitmq_stomp`, 2 vCPU / 4 GB RAM) o **Redis** administrado para sincronizar sesiones WebSocket entre réplicas |
| **Base de Datos MySQL 8.0** | Instancia administrada *Single-AZ*: **2 vCPU, 4 GB RAM, 50 GB SSD NVMe** + snapshots diarios | Instancia *Multi-AZ* con failover automático + 1 réplica de lectura: **4 vCPU, 16 GB RAM, 200 GB SSD** |
| **Balanceador, Dominio y Red** | Reverse proxy Nginx / ALB con certificado TLS (Let's Encrypt / ACM), soporte `Upgrade: websocket` y timeout idle >= 60 s | Application Load Balancer con WAF, protección DDoS (Cloudflare) y terminación TLS 1.3 |
| **Almacenamiento Multimedia** | Bucket S3 / Cloud Storage (**20–50 GB**) con CDN para avatares e imágenes de carnet | Bucket S3 / Cloud Storage (**250+ GB**) + CDN y compresión WebP |
| **Correo Transaccional (OTP)** | Proveedor SMTP dedicado (**Amazon SES / SendGrid / Postmark**) con dominio institucional verificado (`SPF`, `DKIM`, `DMARC`); *no usar Gmail personal por su límite de 500 envíos/día* | Amazon SES / SendGrid dedicado con IP o pool de alta reputación (50,000+ correos/mes) |
| **Distribución Móvil y Monitoreo** | Cuenta **Google Play Console**, Firebase Crashlytics, logs centralizados y Actuator interno | Google Play Console, Firebase Crashlytics + FCM Push, Prometheus + Grafana / CloudWatch + alertas PagerDuty/Slack |

### 9.3 Estimación Referencial de Costos de Producción (USD)

| Rubro | Piloto / MVP Económico (VPS / PaaS) | Producción Institucional Cloud (AWS / GCP / Azure) |
|---|---|---|
| Cómputo Backend + Red / Balanceador | \$20 – \$35 / mes | \$90 – \$180 / mes |
| Base de Datos MySQL Administrada + Backups | \$15 – \$30 / mes | \$110 – \$240 / mes |
| Broker RabbitMQ / Redis (alta disponibilidad WS) | \$0 (nodo único) – \$15 / mes | \$45 – \$90 / mes |
| Almacenamiento S3 + CDN + Dominio DNS | \$5 – \$10 / mes | \$15 – \$35 / mes |
| Correo Transaccional (SES / SendGrid) | \$0 – \$5 / mes | \$15 – \$30 / mes |
| Monitoreo y Alertas (Sentry / CloudWatch) | \$0 (plan gratuito) | \$25 – \$50 / mes |
| **Total Operativo Mensual Estimado** | **\$40 – \$95 USD / mes** | **\$300 – \$625 USD / mes** |
| **Costo Único de Publicación** | **\$25 USD** (registro único en Google Play Console) | **\$25 USD** (registro único en Google Play Console) |

### 9.4 Equipo Humano Recomendado para Paso a Producción y Operación
- **1 Ingeniero Backend / DevOps (medio tiempo o dedicación en despliegue):** contenedorización Docker, CI/CD, migraciones Flyway, configuración TLS/WSS y monitoreo.
- **1 Desarrollador Android:** generación de *upload keystore*, configuración de `buildTypes.release` con R8/ProGuard, integración de Firebase Crashlytics/FCM y publicación en Google Play Console.
- **Soporte TI Universitario (puntual):** delegación de subdominio institucional (p. ej. `api.uniway.pascualbravo.edu.co`) y registros DNS (`SPF`/`DKIM`) para envío oficial de códigos de verificación.

### 9.5 Checklist Obligatorio de Hardening Antes de Salir a Producción

> [!IMPORTANT]
> Antes de exponer el servidor a Internet público se deben completar los siguientes cambios de configuración y seguridad:

1. **Cerrar el filtro de seguridad HTTP y eliminar respaldos de desarrollo en el Backend:**
   - En `SecurityConfig.java`, cambiar `.anyRequest().permitAll()` para exigir `.authenticated()` en todas las rutas excepto `/auth/**`, `/verification/**` y `/ws/**` (protegido por `WebSocketAuthInterceptor`).
   - Eliminar o deshabilitar por perfil (`@Profile("dev")`) los endpoints de desarrollo sin JWT (`/posts/dev`, `/posts/{id}/dev`, `/comments/dev`) y retirar el soporte del header de respaldo `User-Id` en `AuthHeaderResolver.java` y `WebSocketAuthInterceptor.java`, aceptando únicamente tokens JWT válidos.
   - Restringir `CorsConfig.java` y `setAllowedOriginPatterns` en `WebSocketConfig.java` a los orígenes oficiales en lugar de `*`.
2. **Gestión Segura de Secretos y Base de Datos:**
   - Retirar de `application.yml` cualquier valor por defecto sensible (`MAIL_PASSWORD`, `JWT_SECRET`, `spring.security.user.password`) e inyectarlos exclusivamente desde un gestor de secretos (AWS Secrets Manager / Secret Manager / variables de entorno del orquestador), usando un `JWT_SECRET` aleatorio de al menos 256 bits.
   - Cambiar `spring.jpa.hibernate.ddl-auto` de `update` a `validate`, gestionando cambios futuros de esquema con **Flyway** o **Liquibase** a partir de la línea base de `database/uniway_db.sql`, y desactivar `show-sql: true`.
   - Configurar el pool `HikariCP` (`maximum-pool-size`, `minimum-idle`, `connection-timeout`) acorde a las conexiones máximas de la instancia MySQL.
3. **Escalabilidad de Rate Limiting y Broker WebSocket:**
   - Si se despliega más de una réplica del backend, sustituir `enableSimpleBroker("/topic", "/queue")` por `enableStompBrokerRelay` conectado a RabbitMQ, y mover el limitador de tasa en memoria de `ChatService` a **Redis** (p. ej. Bucket4j + Redis).
4. **Endurecimiento del Cliente Android (`release`):**
   - En `AppConfig.kt`, establecer `CURRENT_ENVIRONMENT = "PRODUCTION"` apuntando al dominio real con `https://` y `wss://` (o inyectarlo vía `BuildConfig` por *build variant*).
   - En `AndroidManifest.xml`, cambiar `android:usesCleartextTraffic="false"` para bloquear tráfico sin cifrar.
   - En `ApiClient.kt`, condicionar `HttpLoggingInterceptor` a `Level.NONE` en compilaciones `release` para no exponer tokens JWT ni mensajes privados en `logcat`.
   - En `app/build.gradle.kts`, activar `isMinifyEnabled = true` e `isShrinkResources = true` en el bloque `release`, añadiendo reglas `-keep` en `proguard-rules.pro` para los DTOs de Retrofit/Gson (`com.universidad.uniway.network.**`) y entidades Room.

---

## 10. Estructura Actual del Repositorio

```text
UniWay/
├── app/                                # Aplicación nativa Android (Kotlin, MVVM, Room, STOMP)
│   ├── src/main/java/com/universidad/uniway/
│   │   ├── config/                     # AppConfig (URLs REST/WS, timeouts, límites de caché)
│   │   ├── data/                       # Modelos, entidades Room, ChatDao y repositorios
│   │   ├── network/                    # ApiClient, ApiService, DTOs, TokenManager, WebSocketManager
│   │   ├── ui/                         # Pantallas: login, register, forum, comments, chat,
│   │   │                               # friends, search, dialogs, teacher, addteacher, profile
│   │   ├── util/                       # ImageLoader (Coil), HapticFeedbackHelper, LayoutManager
│   │   ├── UniWayApplication.kt        # Inicialización global y control seguro de errores RxJava
│   │   ├── SplashActivity.kt           # Animación de arranque
│   │   ├── AuthActivity.kt             # Flujo de autenticación
│   │   └── MainActivity.kt             # Contenedor principal con BottomNavigationView
│   ├── src/main/res/                   # Layouts MaterialComponents, grafos de navegación y recursos
│   └── src/test/                       # Pruebas unitarias de repositorios, modelos y ViewModels
├── backend/                            # API REST y servidor WebSocket STOMP (Spring Boot 3.2 / Java 17)
│   ├── src/main/java/com/uniway/
│   │   ├── config/                     # Seguridad JWT, CORS y configuración STOMP WebSocket
│   │   ├── controller/                 # Controladores REST y ChatWebSocketController
│   │   ├── dto/                        # Objetos de transferencia REST y eventos en tiempo real
│   │   ├── entity/                     # Entidades JPA (User, Post, Friendship, ChatMessage, etc.)
│   │   ├── repository/                 # Repositorios Spring Data JPA
│   │   └── service/                    # Lógica de negocio, correo OTP, amistad, chat y presencia
│   ├── src/main/resources/             # Configuración application.yml
│   └── src/test/                       # Pruebas unitarias, JPA y WebSocket STOMP
├── database/                           # Script SQL unificado de la base de datos MySQL
│   └── uniway_db.sql                   # Esquema completo (tablas, vistas, triggers y rutinas)
├── docs/
│   └── DOCUMENTACION_PROYECTO.md       # Documentación integral del proyecto (este documento)
├── Latex/                              # Informe académico y plan formal de pruebas (PDF / TeX)
├── Tests de seguridad/                 # Scripts y resultados de pruebas de seguridad RBT
├── README.md                           # Guía rápida del repositorio
└── LICENSE                             # Licencia MIT
```
