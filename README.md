<div align="center">

---

## ⚡ El proyecto en 30 segundos

| Dimensión             | Resumen                                                                                                                                                                                                                                                                                                                       |
| :--------------------- | :---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **El problema**  | Confirmar dónde está un equipo en terreno, validar una entrega o asistir a un usuario remoto suele implicar pasos manuales propensos a error (copiar coordenadas o enviar ubicaciones por mensajería informal).                                                                                                            |
| **La solución** | Un panel web con **Mapa dominante (Leaflet) + Panel lateral** que genera enlaces de un solo uso y **Links Maestros por País/Zona** con PIN cifrado, captura GPS de alta precisión, dirección legible, metadatos del dispositivo y un **Inspector de IP** (GeoIP + RDAP + PTR). |
| **Para quién**  | Equipos de soporte técnico, operaciones en terreno, logística o administradores que necesitan validar la ubicación y los datos de red de dispositivos propios o asistidos. |
| **Seguridad**    | Consentimiento explícito del navegador (`Geolocation API`), enlaces de un solo uso o Links Maestros con **PIN SHA-256 + salt** y bloqueo anti fuerza bruta, protección administrativa `APP_ADMIN_KEY` (`X-Admin-Key`), anti-SSRF en el Inspector de IP y SMTP `STARTTLS`. |
| **Alcance**      | Aplicación full-stack (Spring Boot + React + Leaflet) de **captura puntual con consentimiento** (no rastreo 24/7 en segundo plano), con fechas en UTC (`Instant`), perfil `prod`, geocodificación inversa, Inspector de IP y **18 pruebas automatizadas**. |

> [!IMPORTANT]
> **Modalidad de uso: captura puntual con consentimiento y panel protegido opcionalmente (`APP_ADMIN_KEY`).**
> En local funciona sin fricción si `APP_ADMIN_KEY` está vacía. Al exponer la app a internet (Cloudflare Tunnel, Render, Cloud Run), define `APP_ADMIN_KEY` en `.env` y `SPRING_PROFILES_ACTIVE=prod`: solo las rutas del receptor (`/compartir/{token}`, `/maestro/{token}` y sus endpoints de envío por token) quedan públicas, mientras que listar, crear, revocar, eliminar e inspeccionar IPs exigen `X-Admin-Key`.

---

## 🖼️ Capturas

> [!TIP]
> Las capturas de demostración con datos ficticios se almacenarán en `docs/screenshots/` siguiendo la numeración indicada abajo. Una vez generadas, basta con reemplazar cada celda por su imagen correspondiente.

<table>
  <tr>
    <td width="50%" align="center">
      <em>Pendiente: <code>docs/screenshots/01-panel-crear-enlace.png</code></em><br />
      <strong>Panel principal</strong>: formulario para generar enlaces y enviarlos por Gmail SMTP.
    </td>
    <td width="50%" align="center">
      <em>Pendiente: <code>docs/screenshots/02-lista-enlaces-estado.png</code></em><br />
      <strong>Seguimiento en vivo</strong>: listado de enlaces con estado (<code>PENDIENTE</code>, <code>COMPLETADO</code>, <code>EXPIRADO</code>) y auto-actualización.
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <em>Pendiente: <code>docs/screenshots/03-pagina-consentimiento.png</code></em><br />
      <strong>Página de consentimiento</strong>: vista transparente con botón <em>Compartir mi ubicación</em> antes de pedir permiso al navegador.
    </td>
    <td width="50%" align="center">
      <em>Pendiente: <code>docs/screenshots/04-ubicacion-capturada.png</code></em><br />
      <strong>Resultado y mapa</strong>: coordenadas capturadas, precisión estimada en metros y acceso directo a OpenStreetMap.
    </td>
  </tr>
</table>

---

## 🧩 Funcionalidades

### Para el usuario de negocio

|      | Funcionalidad                                | Qué permite hacer                                                                                                                                                                                               |
| :--: | :------------------------------------------- | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 🗺️ | **Mapa dominante + Panel lateral (Ley de Fitts)** | Mapa interactivo **Leaflet** a pantalla completa con **círculo de radio de precisión real en metros**, vista **"Ver todos (N)"**, barras ancladas sin superposición y secciones/dispositivos colapsables individualmente. |
| 🌍 | **Links Maestros por País y Zona (`/maestro/{token}`)** | Genera un enlace reutilizable para flotas móviles por país/zona con **PIN obligatorio (SHA-256)**, auto-llenado de datos del dispositivo y **calibración GPS multi-muestra (`watchPosition`)** para máxima precisión. |
| 🔍 | **Inspector de IP con cruce GPS vs. IP** | Haz clic en cualquier chip `🔍 IP ...` (o usa el botón `🔍`) para ver **GeoIP**, **RDAP oficial** (bloque CIDR, titular legal, registro regional, contacto de abuso), **DNS inverso (PTR)**, distancia GPS↔IP y resaltado `★ Dato clave`. |
| 📍 | **Dirección legible y datos del equipo** | Geocodificación inversa automática (Nominatim) + captura transparente de tipo de dispositivo, sistema operativo, navegador, resolución, zona horaria e IP real (`CF-Connecting-IP` / `X-Forwarded-For`). |
| 🔗 | **Enlaces temporales con ciclo de vida completo** | Crear con expiración (1 min–24 h), compartir por WhatsApp o correo **HTML profesional** con envío resiliente (si falla SMTP el enlace se conserva y permite **Reintentar**), **Revocar** y **Eliminar**. |
| 🛡️ | **Consentimiento transparente** | Tanto `compartir.html` como `maestro.html` muestran qué datos del equipo se reportarán y exigen acción manual y permiso nativo del navegador. |
| 📏 | **Cálculo de distancias y cercanía** | Consultar la distancia en kilómetros entre dos puntos o listar ubicaciones guardadas dentro de un radio determinado. |

### Para el perfil técnico

| | Funcionalidad | Detalle técnico |
| :-: | :--- | :--- |
| 🌐 | **API REST de enlaces (`/api/enlaces`)** | `POST`, `GET`, `GET /{token}`, `POST /{token}/ubicacion`, `PATCH /{token}/revocar`, `POST /{token}/reenviar-correo`, `DELETE /{token}` y vista `/compartir/{token}`. |
| 🌍 | **API REST de Links Maestros (`/api/maestros`)** | `POST`, `GET`, `GET /{token}`, `POST /{token}/registrar`, `PATCH /{token}/revocar`, `DELETE /{token}` y vista `/maestro/{token}`. PIN con hash `SHA-256` + salt y bloqueo anti fuerza bruta (5 fallos / 5 min). |
| 🔍 | **Inspector de IP seguro (`/api/ip?ip=...`)** | `IpInfoService` ejecuta **GeoIP (`ipinfo.io` / `ipwho.is`) + RDAP oficial (`rdap.org`) + PTR (`InetAddress`)** en paralelo (`CompletableFuture`) con caché de 15 min y bloqueo anti-SSRF de IPs privadas/hostnames. |
| 📍 | **Geocodificación inversa (`GeocodificacionInversaService`)** | Consulta Nominatim (OpenStreetMap) con timeout de 3s y fallback seguro (`null` si falla), desactivada en tests. |
| ✉️ | **Correo HTML resiliente (`CorreoService`)** | `MimeMessageHelper` (HTML + texto plano con `HtmlUtils.htmlEscape`) ejecutado fuera de la transacción JPA para no perder enlaces ante errores SMTP. |
| 🔐 | **Protección del panel (`AdminKeyFilter`)** | `OncePerRequestFilter` con comparación en tiempo constante (`MessageDigest.isEqual`) sobre `/api/enlaces`, `/api/maestros`, `/api/ip`, `PATCH`, `DELETE` y `/reenviar-correo`, manteniendo públicas solo las rutas del receptor. |
| 🕒 | **Fechas UTC consistentes (`Instant`)** | `EnlaceUbicacion`, `EnlaceMaestro` y sus DTOs usan `java.time.Instant` (ISO-8601 UTC), evitando desfases de zona horaria. |
| 🗄️ | **Persistencia JPA + perfiles `dev`/`prod`** | H2 persistente en local (`./data/geolocalizadordb`) y `application-prod.properties` que apaga `/h2-console`/`show-sql` y admite BD externa (PostgreSQL) vía variables de entorno. |
| ⚛️ | **Frontend React 19 + Vite + Leaflet** | Proxy en `vite.config.js` (`/api`, `/compartir`, `/maestro`), componentes modulares (`MapaInteractivo`, `MaestrosModal`, `InspectorIpModal`) y desbloqueo por `sessionStorage`. |

---

## 🛠️ Tecnología

| Capa                        | Tecnología                 | Versión real                        | Uso en el proyecto                                                                                                         |
| :-------------------------- | :-------------------------- | :----------------------------------- | :------------------------------------------------------------------------------------------------------------------------- |
| **Lenguaje backend**  | Java                        | `21`                               | Runtime y compilación (`<java.version>21</java.version>`).                                                              |
| **Framework backend** | Spring Boot                 | `3.4.5`                            | API REST (`web`), validación (`validation`), persistencia (`data-jpa`), correo (`mail`) y recarga (`devtools`). |
| **Base de datos**     | H2 Database                 | `2.3.232`                          | Almacenamiento local persistente en archivo (`./data/`) y base en memoria aislada para tests.                            |
| **Frontend**          | React + Vite + Leaflet      | `^19.1.0` / `^6.3.5` / `^1.9` | Panel Mapa dominante + Panel lateral, mapa interactivo con radio de precisión y modales de Links Maestros e Inspector IP. |
| **Pruebas**           | JUnit 5 + MockMvc + Mockito | Gestionado por Spring Boot `3.4.5` | **18 pruebas automatizadas** (unitarias + integración HTTP end-to-end). |
| **Integraciones**     | Gmail SMTP, OSM/Nominatim, RDAP, GeoIP | `smtp.gmail.com:587` / HTTPS | Correo HTML con `STARTTLS`, mapas Leaflet, geocodificación inversa, RDAP oficial y GeoIP (`ipinfo.io` / `ipwho.is`). |

### Competencias técnicas que demuestra

- **Arquitectura en capas y transacciones atómicas**: separación limpia entre controladores, DTOs inmutables (`record`), servicios y repositorios JPA; el alta de enlace + envío SMTP corre bajo `@Transactional`, haciendo rollback automático si Gmail falla para evitar enlaces huérfanos.
- **Seguridad defensiva aplicada**: validación estricta con Jakarta Bean Validation (`@Valid` y `@Validated` tanto en cuerpos JSON como en parámetros de query), prevención de XSS en `compartir.html` usando `textContent` y nodos DOM en lugar de `innerHTML`, y verificación de `window.isSecureContext`.
- **Usabilidad y accesibilidad (Ley de Fitts)**: áreas interactivas mínimas de `44×44 px` en botones, inputs y checkbox, separación segura entre acciones adyacentes y botones a ancho completo en pantallas móviles (`≤ 600 px`).
- **Ingeniería de pruebas determinista**: entorno de test aislado de `.env` (`src/test/resources/application.properties`), `JavaMailSender` simulado con `@MockitoBean` y verificación real de códigos HTTP, payloads JSON, expiración y rollback.

---

## 🗺️ Mapas del sistema

### 1. Arquitectura general

```mermaid
flowchart LR
    subgraph Usuario["👤 Usuarios"]
        Admin["Operador en navegador"]
        Equipo["Equipo remoto"]
    end

    subgraph Frontend["⚛️ Frontend"]
        React["Panel React (Vite :5173)"]
        Consent["Página compartir.html"]
    end

    subgraph Backend["☕ Backend Spring Boot (:8080)"]
        CtrlEnlace["EnlaceUbicacionController"]
        CtrlUbic["UbicacionController"]
        SvcEnlace["EnlaceUbicacionService"]
        SvcGeo["GeolocalizacionService"]
        SvcMail["CorreoService"]
    end

    subgraph Datos["🗄️ Datos y Servicios"]
        H2[("H2 Archivo local")]
        Gmail["Gmail SMTP :587"]
        OSM["OpenStreetMap"]
    end

    Admin --> React
    React -- "/api/enlaces" --> CtrlEnlace
    Equipo -- "/compartir/{token}" --> Consent
    Consent -- "GET/POST /api/enlaces" --> CtrlEnlace
    CtrlEnlace --> SvcEnlace
    CtrlUbic --> SvcGeo
    SvcEnlace --> H2
    SvcGeo --> H2
    SvcEnlace --> SvcMail
    SvcMail -- "STARTTLS" --> Gmail
    React -. "Ver en mapa" .-> OSM
```

### 2. Recorrido del usuario

```mermaid
flowchart TD
    Inicio(["👤 Operador abre el panel"]) --> Form["Completa referencia y expiración"]
    Form --> TieneCorreo{"¿Ingresó correo destino?"}
    TieneCorreo -- "Sí" --> EnviaMail["Crea enlace y envía Gmail SMTP"]
    TieneCorreo -- "No" --> SoloLink["Crea enlace y lo copia manualmente"]
    EnviaMail --> AbreEquipo["📱 Equipo abre /compartir/{token}"]
    SoloLink --> AbreEquipo
    AbreEquipo --> Valido{"¿Enlace pendiente y HTTPS/localhost?"}
    Valido -- "No" --> ErrorEstado["Muestra motivo (expirado, usado o falta HTTPS)"]
    Valido -- "Sí" --> ClickBtn["Presiona Compartir mi ubicación"]
    ClickBtn --> Permiso{"¿Acepta permiso del navegador?"}
    Permiso -- "No" --> Denegado["Muestra permiso denegado"]
    Permiso -- "Sí" --> Guarda["Guarda coordenadas y marca COMPLETADO"]
    Guarda --> Mapa(["🗺️ Operador ve coordenadas y abre mapa"])
```

### 3. Flujo crítico: creación, envío SMTP y captura (con errores)

```mermaid
sequenceDiagram
    actor Operador
    participant Panel as Panel React
    participant API as Spring Boot API
    participant SMTP as Gmail SMTP
    participant DB as H2 Database
    actor Equipo as Navegador Equipo

    Operador->>Panel: Clic en "Generar y enviar por correo"
    Panel->>API: POST /api/enlaces
    API->>SMTP: Enviar correo con /compartir/{token}
    alt Fallo de autenticación o red SMTP
        SMTP-->>API: MailException
        API-->>Panel: 502 Bad Gateway (rollback, sin enlace huérfano)
    else Envío exitoso
        SMTP-->>API: 250 OK
        API->>DB: Guardar EnlaceUbicacion (PENDIENTE)
        API-->>Panel: 201 Created (token, urlCompartir)
    end

    Equipo->>API: GET /compartir/{token}
    Equipo->>API: POST /api/enlaces/{token}/ubicacion
    alt Enlace expirado o ya usado
        API-->>Equipo: 400 Bad Request
    else Enlace válido
        API->>DB: Actualizar COMPLETADO + insertar en ubicaciones
        API-->>Equipo: 200 OK (urlMapa)
    end
```

### 4. Modelo de datos

```mermaid
erDiagram
    ENLACES_UBICACION {
        bigint id PK
        varchar token UK
        varchar etiqueta
        varchar estado
        varchar correo_destino
        boolean correo_enviado
        double latitud
        double longitud
        double precision_metros
        timestamp fecha_creacion
        timestamp fecha_expiracion
        timestamp fecha_captura
    }

    UBICACIONES {
        bigint id PK
        varchar nombre
        varchar descripcion
        double latitud
        double longitud
        varchar direccion
        timestamp fecha_registro
    }

    ENLACES_UBICACION ||..o| UBICACIONES : "al completarse registra copia"
```

---

## 📋 Requisitos previos

### Para usar la aplicación (usuario final)

| Elemento                                               | Qué necesitas                                                                                                                     |
| :----------------------------------------------------- | :--------------------------------------------------------------------------------------------------------------------------------- |
| **Navegador moderno**                            | Chrome, Edge, Firefox o Safari con soporte para Geolocation API.                                                                   |
| **Cuenta de Gmail (solo si envías correos)**    | Cuenta con verificación en 2 pasos activada y una **Contraseña de aplicación** de 16 caracteres.                          |
| **Conexión HTTPS (solo para equipos externos)** | Si abrirás el enlace desde un celular u otro computador, el enlace debe servirse por HTTPS (en `localhost` funciona sin HTTPS). |

### Para instalarla (perfil técnico)

| Requisito                           | Versión                   | Obligatorio | Para qué se necesita                                                            |
| :---------------------------------- | :------------------------- | :---------: | :------------------------------------------------------------------------------- |
| **JDK (Java)**                | `21` o superior          |     ✅     | Compilar y ejecutar el backend Spring Boot.                                      |
| **Apache Maven**              | `3.9+`                   |     ✅     | Gestionar dependencias, correr pruebas y levantar el backend.                    |
| **Node.js y npm**             | Node `20+` / npm `10+` |  Opcional  | Solo si deseas ejecutar el panel visual en React (`frontend/`).                |
| **Cloudflare Tunnel o ngrok** | Cualquiera                 |  Opcional  | Solo para exponer `localhost:8080` con HTTPS al probar desde otro dispositivo. |

> [!TIP]
> Nunca uses tu contraseña normal de Gmail en `MAIL_PASSWORD`. Google la rechaza por SMTP: genera una **Contraseña de aplicación** desde *Cuenta de Google → Seguridad → Verificación en 2 pasos → Contraseñas de aplicaciones*.

---

## 🚀 Instalación

### Paso 1 · Configurar variables de entorno

Crea un archivo `.env` en la raíz del proyecto (está ignorado en `.gitignore` y Spring Boot lo carga automáticamente mediante `spring.config.import=optional:file:.env[.properties]`):

| Variable                        |            Obligatoria            | Descripción                                                                                                                                                                                  | Valor por defecto                               |
| :------------------------------ | :--------------------------------: | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :---------------------------------------------- |
| `MAIL_USERNAME`               |    Solo para envío de correos    | Cuenta de Gmail remitente (`tu_correo@gmail.com`).                                                                                                                                          | *(vacío)*                                    |
| `MAIL_PASSWORD`               |    Solo para envío de correos    | Contraseña de aplicación de Google (16 caracteres).                                                                                                                                         | *(vacío)*                                    |
| `APP_BASE_URL`                |              Opcional              | URL base para `urlCompartir` (ej. `https://tu-dominio.com`). Si está vacía, se detecta automáticamente desde la petición (incluyendo encabezados `X-Forwarded-*` de proxies HTTPS). | Automática                                     |
| `APP_ADMIN_KEY`               | Opcional *(recomendada en prod)* | Clave para proteger las rutas administrativas (`/api/enlaces`, `/api/maestros`, `/api/ip`, `PATCH`/`DELETE`) mediante `X-Admin-Key`. | *(vacío)*                                    |
| `IPINFO_TOKEN`                |              Opcional              | Token gratuito o pago de `ipinfo.io` para mayor precisión GeoIP y detección avanzada de VPN/Proxy (si está vacío usa `ipwho.is`). | *(vacío)*                                    |
| `SPRING_PROFILES_ACTIVE`      |              Opcional              | Usa `prod` al desplegar para cargar `application-prod.properties` (desactiva `/h2-console` y `show-sql`).                                                                             | *(perfil por defecto)*                        |
| `APP_CORS_ORIGINS`            |              Opcional              | Orígenes permitidos por CORS separados por coma (ej. `https://mi-panel.vercel.app`).                                                                                                       | `http://localhost:5173,http://127.0.0.1:5173` |
| `VITE_API_URL` *(frontend)* |              Opcional              | URL del backend cuando el frontend React se despliega en otro dominio distinto al backend.                                                                                                    | *(vacío, mismo origen / proxy Vite)*         |

Ejemplo de `.env`:

```properties
MAIL_USERNAME=tu_correo@gmail.com
MAIL_PASSWORD=xxxxxxxxxxxxxxxx
APP_BASE_URL=http://localhost:8080
# APP_ADMIN_KEY=tu-clave-secreta
# IPINFO_TOKEN=tu-token-ipinfo
```

### Paso 2 · Ejecutar la aplicación

<details open>
<summary><strong>Opción A (recomendada): Desarrollo local (Backend + Frontend React)</strong></summary>

1. **Terminal 1 — Backend Spring Boot:**

   ```bash
   mvn spring-boot:run
   ```

   Backend disponible en `http://localhost:8080`.
2. **Terminal 2 — Frontend React:**

   ```bash
   cd frontend
   npm install
   npm run dev
   ```

   Panel visual disponible en **`http://localhost:5173`**.

</details>

<details>
<summary><strong>Opción B: Empaquetar artefactos de producción (JAR + bundle estático)</strong></summary>

1. **Generar y ejecutar el JAR en perfil de producción (`prod`):**

   ```bash
   mvn clean package
   SPRING_PROFILES_ACTIVE=prod java -jar target/geolocalizador-0.0.1-SNAPSHOT.jar
   ```
2. **Generar el bundle optimizado del frontend:**

   ```bash
   cd frontend
   npm install
   npm run build
   ```

   Los archivos estáticos quedan en `frontend/dist/`.

</details>

<details>
<summary><strong>Opción C: Probar desde otro equipo o celular con túnel HTTPS</strong></summary>

1. Expón el puerto `8080` con HTTPS (por ejemplo, con Cloudflare Tunnel):
   ```bash
   cloudflared tunnel --url http://localhost:8080
   ```
2. Copia la URL `https://...` generada en `APP_BASE_URL` dentro de tu `.env` y reinicia `mvn spring-boot:run`.

</details>

### Cómo funciona el acceso

- **Clave de panel opcional (`APP_ADMIN_KEY`)**: si no está definida, el panel funciona abierto en local; si la defines en `.env`, `AdminKeyFilter` protege `GET/POST /api/enlaces` y el frontend muestra automáticamente la tarjeta **Acceso al panel** para desbloquearlo (guardando la clave solo en `sessionStorage`). Las rutas públicas del receptor (`/compartir/{token}`) nunca piden clave.
- **Credenciales SMTP**: provienen exclusivamente de `MAIL_USERNAME` y `MAIL_PASSWORD` en `.env` (o variables de entorno del sistema). Para cambiar la clave, edita `.env` y reinicia el backend.
- **Si falta la configuración SMTP**: crear enlaces sin correo sigue funcionando normalmente; si intentas enviar un correo, el servidor responde `400 Bad Request` indicando qué variables faltan.
- **Consola H2**: disponible solo en desarrollo en `http://localhost:8080/h2-console` (JDBC URL `jdbc:h2:file:./data/geolocalizadordb`, usuario `sa`, contraseña vacía). En perfil `prod` queda desactivada automáticamente.

---

## 📖 Manual de uso

1. **Paso 1 · Abrir el panel**: entra a `http://localhost:5173` (si definiste `APP_ADMIN_KEY`, ingresa la clave en **Acceso al panel**).
2. **Paso 2 · Crear solicitud**: presiona **`＋ Nueva solicitud`** (arriba a la derecha o en la barra de secciones), escribe la referencia, elige la expiración y opcionalmente el correo destino.
3. **Paso 3 · Compartir el enlace**: cópialo, envíalo por **WhatsApp** o déjalo enviarse automáticamente por Gmail. El enlace aparece enseguida en la sección **Sin sincronizar**.
4. **Paso 4 · Consentimiento del equipo**: la persona abre `/compartir/{token}`, presiona **Compartir mi ubicación** y acepta el permiso del navegador.
5. **Paso 5 · Consultar en Sincronizados**: el panel se actualiza cada 10s (o con **↻ Actualizar**) y mueve automáticamente el equipo a **Sincronizados** con coordenadas, precisión, mapa integrado y enlaces a OpenStreetMap / Google Maps.

### Si ves este mensaje…

| Si ves este mensaje…                                                                                            | Qué hacer                                                                                                                                                   |
| :--------------------------------------------------------------------------------------------------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `SMTP de Gmail no configurado. Define las variables de entorno MAIL_USERNAME y MAIL_PASSWORD.`                 | Completa esas dos variables en `.env` y reinicia `mvn spring-boot:run` (Spring Boot no recarga `.env` en caliente).                                    |
| `Error al enviar correo por Gmail SMTP: ...`                                                                   | Verifica que `MAIL_PASSWORD` sea una **Contraseña de aplicación** de Google (sin errores de tipeo) y que la verificación en 2 pasos esté activa. |
| `No se pudo conectar con el backend en http://localhost:8080.`                                                 | Asegúrate de que `mvn spring-boot:run` esté ejecutándose sin errores en otra terminal.                                                                  |
| `Este enlace debe abrirse mediante HTTPS (o localhost) para que el navegador permita compartir la ubicación.` | Si abres el link desde otro dispositivo, usa un túnel HTTPS en `APP_BASE_URL` y genera un enlace nuevo.                                                   |
| `Permiso de ubicación denegado por el usuario.`                                                               | Habilita el permiso de ubicación para ese sitio en la barra de direcciones del navegador e intenta de nuevo.                                                |
| `Este enlace ha expirado.` / `Este enlace ya fue utilizado...`                                               | Los enlaces vencen y son de un solo uso; genera uno nuevo desde el panel.                                                                                    |

> [!TIP]
> El panel incluye la casilla **Auto-actualizar (10s)** activada por defecto y muestra directamente el motivo exacto de cada error devuelto por el servidor o por Gmail SMTP.

---

## 🔒 Seguridad

| Riesgo                                             | Cómo se mitiga (verificado en el código)                                                                                                                                                                                                                      |
| :------------------------------------------------- | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Rastreo sin consentimiento**               | La página `compartir.html` requiere acción manual en el botón y aprobación explícita del permiso nativo `navigator.geolocation`, bloqueando contextos no seguros (`!window.isSecureContext`).                                                        |
| **Reutilización o adivinación de enlaces** | Cada enlace usa un token `UUID` aleatorio único, expira automáticamente tras el tiempo configurado y se bloquea tras el primer uso (`Estado.COMPLETADO`).                                                                                                 |
| **Exposición de credenciales SMTP**         | `MAIL_USERNAME` y `MAIL_PASSWORD` se leen desde `.env` (excluido en `.gitignore`) y la conexión a Gmail exige `STARTTLS` (`mail.smtp.starttls.required=true`).                                                                                     |
| **Inyección SQL y datos malformados**       | Persistencia mediante Spring Data JPA / Hibernate con consultas parametrizadas y validación estricta de rangos geográficos (`-90..90`, `-180..180`), correos y campos requeridos.                                                                         |
| **Cross-Site Scripting (XSS)**               | `compartir.html` renderiza mensajes con `textContent` y crea enlaces con `document.createElement("a")` en lugar de `innerHTML`.                                                                                                                         |
| **Acceso no autorizado al panel**            | `AdminKeyFilter` protege `GET/POST /api/enlaces` con `X-Admin-Key` y comparación en tiempo constante (`MessageDigest.isEqual`) cuando `APP_ADMIN_KEY` está configurada, y `application-prod.properties` desactiva `/h2-console` y `show-sql`. |
| **Fuga de errores internos SMTP**            | `GlobalExceptionHandler` registra la traza SMTP solo en logs del servidor (`SLF4J`) y devuelve un mensaje genérico limpio al cliente.                                                                                                                      |
| **CORS abierto**                             | `CorsConfig` restringe `/api/**` únicamente a los orígenes declarados en `APP_CORS_ORIGINS` (por defecto `http://localhost:5173` y `http://127.0.0.1:5173`).                                                                                        |

### ¿Por qué HTTPS es obligatorio y la mejor opción?

Los navegadores modernos (Chrome, Safari, Firefox, Edge) exigen un **Contexto Seguro (`Secure Context`)** para habilitar la API de geolocalización (`navigator.geolocation`). Solo existen dos excepciones válidas: `http://localhost` (para desarrollo en tu propio equipo) o cualquier dominio/túnel sobre **HTTPS**.

- **Requisito técnico del navegador:** si abres el enlace por `http://` desde una IP de red local o un dominio sin TLS, el navegador bloquea la lectura del GPS/Wi-Fi. La página `compartir.html` valida `window.isSecureContext` y avisa al usuario de inmediato.
- **Privacidad de coordenadas en tránsito:** latitud y longitud son datos personales sensibles; HTTPS cifra toda la comunicación con TLS para que nadie en la misma red Wi-Fi (routers, ISP o ataques *man-in-the-middle*) pueda leer ni alterar las coordenadas ni el `token`.
- **Autenticidad del destino:** el certificado TLS garantiza al usuario que está entregando su ubicación a tu servidor real y no a una página suplantada.
- **Compatibilidad automática con proxies HTTPS:** el backend incluye `server.forward-headers-strategy=framework`, por lo que al desplegar detrás de Cloudflare Tunnel, Nginx, Caddy, Render o Cloud Run detecta automáticamente `https://tu-dominio.com` para generar enlaces válidos desde cualquier red.

---

## ✅ Calidad y pruebas

Ejecutar la suite completa del backend (**18 pruebas automatizadas**):

```bash
mvn test
```

Verificar la compilación del frontend React:

```bash
cd frontend && npm run build
```

*(El proyecto no incluye un linter configurado como ESLint o Checkstyle.)*

**Qué cubren las 18 pruebas** (aisladas del `.env` real usando `src/test/resources/application.properties`):

- `GeolocalizacionServiceTest` *(3 casos)*: precisión de Haversine entre hitos reales (mismo punto `0 km`, Santiago corto y Santiago–Valparaíso) y filtrado/ordenamiento radial.
- `UbicacionControllerIntegrationTest` *(3 casos)*: CRUD completo HTTP (`201`, `200`, `204`, `404`), rechazo `400` de coordenadas inválidas y validación de parámetros en `/cercanas` y `/distancia`.
- `EnlaceUbicacionIntegrationTest` *(8 casos)*: flujo end-to-end con correo HTML (`MimeMessage`), metadatos del equipo e `ipOrigen` (`CF-Connecting-IP`), bloqueo de reutilización (`400`), expiración automática (`EXPIRADO`), envío SMTP resiliente + `POST /reenviar-correo`, `PATCH /revocar`, `DELETE`, validación de entradas y CORS (`PATCH`).
- `EnlaceMaestroIntegrationTest` *(2 casos)*: creación de Link Maestro por país/zona sin exponer PIN, rechazo `403` ante PIN incorrecto, auto-llenado móvil + conteo de usos, revocación y eliminación.
- `IpInfoControllerIntegrationTest` *(2 casos)*: detección local de IPs privadas/loopback (`127.0.0.1`, `192.168.x`, `::1`) y bloqueo anti-SSRF (`400`) ante hostnames o URLs inválidas.

---

## 📁 Estructura del proyecto

```text
geolocalizador/
├── pom.xml                                # Dependencias y configuración Maven (Java 21, Spring Boot 3.4.5)
├── src/main/java/com/geolocalizador/
│   ├── config/                            # CorsConfig y AdminKeyFilter (protección por X-Admin-Key)
│   ├── controller/                        # Endpoints REST (/api/enlaces, /api/maestros, /api/ip, /api/ubicaciones) y vistas
│   ├── dto/                               # Records de entrada/salida con validaciones Jakarta y fechas UTC (Instant)
│   ├── exception/                         # Manejo centralizado de errores HTTP (400, 403, 404, 409, 502)
│   ├── model/                             # Entidades JPA (Ubicacion, EnlaceUbicacion y EnlaceMaestro)
│   ├── repository/                        # Repositorios Spring Data JPA
│   └── service/                           # Enlaces, Links Maestros (SHA-256), Correo HTML, Geocodificación, Inspector IP (RDAP/PTR) y Haversine
├── src/main/resources/
│   ├── application.properties             # Configuración base (H2 local, Gmail SMTP, .env, APP_ADMIN_KEY, IPINFO_TOKEN)
│   ├── application-prod.properties        # Perfil producción (apaga h2-console/show-sql y admite BD externa)
│   └── static/                            # Páginas públicas de consentimiento (compartir.html y maestro.html)
├── src/test/
│   ├── java/com/geolocalizador/           # 18 pruebas unitarias y de integración con MockMvc
│   └── resources/                         # Propiedades aisladas para pruebas (H2 en memoria, sin llamadas externas)
└── frontend/
    ├── public/img/                        # Favicon, logo y fondo de mapa 4K
    └── src/
        ├── App.jsx / styles.css           # Layout Mapa dominante + Panel lateral colapsable (Ley de Fitts)
        └── components/                    # MapaInteractivo (Leaflet), MaestrosModal e InspectorIpModal
```

---

## ❓ Preguntas frecuentes

<details>
<summary><strong>¿Esta aplicación modifica o borra archivos de mi equipo o mi cuenta de Gmail?</strong></summary>

No. Solo guarda registros en su base de datos local (`./data/geolocalizadordb`) y, únicamente cuando completas el campo **Correo destino**, envía un correo simple usando las credenciales SMTP configuradas en `.env`.

</details>

<details>
<summary><strong>¿Pueden usarla varias personas al mismo tiempo?</strong></summary>

No está diseñada como sistema multiusuario: no tiene cuentas, login ni permisos por rol. Puede usarse de forma individual o compartida dentro de una red interna de confianza, teniendo en cuenta que todos verían el mismo historial de enlaces.

</details>

<details>
<summary><strong>No arranca el backend o los cambios en <code>.env</code> no se aplican</strong></summary>

Verifica tener Java 21+ y Maven instalados (`mvn -version`). Si editaste `.env`, detén el servidor con `Ctrl + C` y vuelve a ejecutar `mvn spring-boot:run`, ya que Spring Boot solo lee `.env` al iniciar.

</details>

<details>
<summary><strong>Olvidé o rechaza la contraseña de Gmail (error 535)</strong></summary>

Gmail no permite usar la contraseña normal de tu cuenta vía SMTP. Genera una nueva **Contraseña de aplicación** en la configuración de seguridad de tu cuenta de Google, pégala en `MAIL_PASSWORD` dentro de `.env` y reinicia el backend.

</details>

<details>
<summary><strong>Abrí el enlace en mi celular y no carga o no pide ubicación</strong></summary>

Si el enlace dice `http://localhost:8080`, solo funcionará en el computador donde corre el servidor. Para abrirlo desde un celular necesitas exponer el puerto `8080` con HTTPS (por ejemplo con Cloudflare Tunnel), poner esa URL en `APP_BASE_URL` y reiniciar el backend.

</details>

---

## 🔭 Limitaciones conocidas y próximos pasos

| Hoy | Evolución propuesta |
| :--- | :--- |
| **Captura puntual con consentimiento** (foto del momento exacto, no rastreo 24/7 en segundo plano). | Añadir modo **"Compartir en vivo"** con WebSockets/SSE (mientras la pestaña siga abierta) o una app móvil nativa / MDM para rastreo continuo. |
| Acceso al panel con clave única (`APP_ADMIN_KEY`). | Incorporar cuentas multiusuario, roles y JWT/OAuth2 si lo usan varios operadores. |
| Actualización del panel por polling cada 10s. | Migrar a **Server-Sent Events (SSE)** para notificaciones instantáneas en el panel. |
| Enlaces compartidos por enlace/WhatsApp/correo HTML. | Agregar generador de **código QR** instantáneo y exportación de historial a **CSV**. |
| Sin contenedorización ni pipeline CI. | Añadir `Dockerfile`, `docker-compose.yml` (con PostgreSQL) y GitHub Actions para correr `mvn test` y `npm run build` en cada PR. |

---

<div align="center">
