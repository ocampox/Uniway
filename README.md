# UniWay — Plataforma Móvil Estudiantil

Aplicación nativa **Android (Kotlin)** con backend **Spring Boot 3.2** y **MySQL 8.0** para la comunidad de la **Institución Universitaria Pascual Bravo**. Integra foro estudiantil, recomendaciones calificadas de profesores, red de amigos con búsqueda académica y mensajería privada 1 a 1 en tiempo real vía **WebSocket (STOMP)** con caché local **Room**.

> 📖 **Documentación técnica completa:** Consulta [docs/DOCUMENTACION_PROYECTO.md](docs/DOCUMENTACION_PROYECTO.md) para ver la arquitectura detallada, diagramas de secuencia y entidad-relación, requisitos funcionales/no funcionales, catálogo completo de endpoints y el plan de recursos y costos para despliegue en producción.

---

## 🏗️ Arquitectura General

```text
App Android (Kotlin / MVVM / Room)  ◄──── HTTP REST + JWT ────►  API Spring Boot 3.2 (Java 17)
                                    ◄─── WebSocket (STOMP) ───►          │
                                                                         ▼
                                                                  MySQL 8.0 (uniway_db)
```

### Stack Tecnológico
- **Cliente Android:** Kotlin 2.0, Jetpack (`ViewModel`, `LiveData`, `Navigation`, `ViewBinding`), Room 2.6 (caché local SQLite), Retrofit 2.9 + OkHttp 4.12, `StompProtocolAndroid` + RxJava2, Coil 2.5 y Material Components (`minSdk 24`, `targetSdk 36`).
- **Backend:** Java 17, Spring Boot 3.2 (`Web`, `Data JPA`, `Security`, `Validation`, `WebSocket`, `Mail`), JWT (`jjwt 0.11.5`), SpringDoc OpenAPI / Swagger UI y Maven.
- **Base de Datos:** MySQL 8.0 / MariaDB 10.4+ con vistas, procedimientos almacenados y scripts de migración incremental.

---

## ✨ Funcionalidades Principales

### 🔐 Autenticación Institucional y Perfil
- Registro exclusivo para correos `@pascualbravo.edu.co` con verificación mediante código OTP por email.
- Inicio de sesión con **JWT**, opción de sesión persistente y recuperación de contraseña por correo.
- Roles diferenciados (`STUDENT` y `ADMINISTRATION`) y perfil con carnet estudiantil digital.

### 📝 Foro Estudiantil y Moderación
- Publicaciones por categoría (`GENERAL`, `NEWS`, `ALERT`, `ANNOUNCEMENT`) y nivel de prioridad (`NORMAL`, `HIGH`, `URGENT`).
- Reacciones *toggle* (`LIKE` / `DISLIKE`) con conteo persistente por usuario.
- Comentarios con creación, edición y eliminación controlada por autoría o rol administrativo.
- Interacción social directa: tocar el nombre o foto de cualquier autor abre una tarjeta contextual con su estado de amistad y acciones rápidas.

### 👨‍🏫 Recomendaciones de Profesores
- Reseñas de docentes con calificación de **1 a 5 estrellas**, asignatura y semestre.
- Filtro dinámico por materia, votos de utilidad (*like/dislike*) y estadísticas por estudiante.

### 🤝 Red de Amigos y Búsqueda de Usuarios
- Búsqueda por nombre o correo (con *debounce* de 500 ms) y filtro por programa académico.
- Envío, aceptación, rechazo e ignorado de solicitudes de amistad con badge de pendientes en tiempo real.
- Lista alfabética de amigos con buscador local e indicador de presencia (*En línea* / última vez visto).

### 💬 Chat 1 a 1 en Tiempo Real
- Mensajería privada exclusiva entre amigos mediante **WebSocket + STOMP** (`/ws`) y respaldo automático por REST.
- Caché local con **Room** para carga inmediata y consulta *offline* (últimos 200 mensajes por conversación).
- Estados de mensaje (*Enviando*, *Enviado*, *Entregado*, *Leído*, *Error* con reintento), indicador *"Escribiendo..."*, paginación histórica de 50 mensajes y eliminación unilateral mediante gesto *swipe*.
- Reconexión automática con *backoff* exponencial (`1s` a `16s`), *heartbeat* cada 30 s y *rate limiting* en servidor (10 mensajes/minuto).

---

## 🚀 Guía Rápida de Instalación (Desarrollo)

### Requisitos Previos
- **JDK 17+** y **Maven 3.8+**
- **MySQL 8.0+** (o XAMPP / MariaDB 10.4+)
- **Android Studio** (con Android SDK 36)

### 1. Configurar Base de Datos
1. Crear la base de datos `uniway_db` en MySQL (`utf8mb4_general_ci`).
2. Importar el esquema base [`database/uniway_db.sql`](database/uniway_db.sql).
3. *(Opcional si no usas `ddl-auto: update`)* Ejecutar [`database/migrations/000_unified_chat_and_friends_schema.sql`](database/migrations/000_unified_chat_and_friends_schema.sql).

### 2. Iniciar el Backend
Configura tus variables de entorno si difieren de los valores locales por defecto (`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `JWT_SECRET`, `MAIL_USERNAME`, `MAIL_PASSWORD`) en [`backend/src/main/resources/application.yml`](backend/src/main/resources/application.yml) y ejecuta:

```bash
cd backend
mvn spring-boot:run
```

- **API Base:** `http://localhost:8080`
- **WebSocket STOMP:** `ws://localhost:8080/ws`
- **Swagger UI:** `http://localhost:8080/swagger-ui.html`

### 3. Compilar y Ejecutar la App Android
1. Abre la carpeta raíz del proyecto en **Android Studio**.
2. Revisa la configuración de host en [`app/src/main/java/com/universidad/uniway/config/AppConfig.kt`](app/src/main/java/com/universidad/uniway/config/AppConfig.kt):
   - **Emulador Android (por defecto):** `HOST = "10.0.2.2"`, `PORT = 8080`.
   - **Dispositivo físico en la misma red local:** cambia `HOST` por la IP local de tu equipo (ej. `192.168.1.50`).
3. Ejecuta la app desde Android Studio o por consola:

```bash
./gradlew :app:installDebug
```

---

## 🧪 Pruebas

```bash
# Pruebas unitarias, JPA y WebSocket STOMP del backend
cd backend
mvn test

# Pruebas unitarias del cliente Android
./gradlew :app:testDebugUnitTest
```

Los artefactos adicionales de validación y calidad se encuentran en:
- [`Tests de seguridad/`](Tests%20de%20seguridad/) — Script e informe de pruebas de seguridad basadas en riesgos (RBT).
- [`Latex/`](Latex/) — Plan e informe académico de pruebas.

---

## 📂 Estructura del Proyecto

```text
UniWay/
├── app/                     # Cliente nativo Android (Kotlin, MVVM, Room, Retrofit, STOMP)
├── backend/                 # Servidor Spring Boot 3.2 (REST API, WebSocket STOMP, JWT, JPA)
├── database/                # Esquema base MySQL y migraciones de amigos/chat
├── docs/                    # Documentación integral y guía de producción
├── Latex/                   # Documentación académica y plan de pruebas
├── Tests de seguridad/      # Pruebas e informe de seguridad RBT
├── README.md                # Guía principal del repositorio
└── LICENSE                  # Licencia MIT
```

---

## 📄 Licencia y Autores

- **Autores:** Alejandro Ocampo y Juan David Pérez
- **Institución:** Institución Universitaria Pascual Bravo
- **Licencia:** Distribuido bajo la licencia [MIT](LICENSE).
