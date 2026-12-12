# Reporte de Mejoras Estructurales — Backend AnchorMind Pro

## 1. Control de Versiones (Rama y Commits)

Todos los cambios se realizaron de forma aislada sobre una rama paralela creada desde `fix/cors-production`, **sin modificar ni hacer push/merge hacia `fix/cors-production` ni `main`**.

- **Rama base:** `fix/cors-production` (`00a7f01`)
- **Rama de trabajo:** `fix/produccion-con-agente`
- **Verificación de compilación:**
  - `./gradlew compileJava compileTestJava --no-daemon` → **BUILD SUCCESSFUL**
  - `./gradlew bootJar --no-daemon -x test` → **BUILD SUCCESSFUL** (genera un único JAR ejecutable `backend-0.0.1-SNAPSHOT.jar`, compatible con el `Dockerfile`).
  - *Nota sobre `./gradlew test`:* El único test existente (`AnchorMindProApplicationTests.contextLoads()`) levanta el contexto completo de Spring Boot contra PostgreSQL y Auth0, por lo que requiere las variables de entorno de conexión activas para ejecutarse.

### Commits realizados en `fix/produccion-con-agente`

| Orden | Commit | Descripción |
| :---: | :---: | :--- |
| 1 | `5680064` | `fix(backend): resolve facade bugs, isolate seed runners, and clean build/gitignore` |
| 2 | `d3e675f` | `feat(security): harden RBAC, anti-IDOR JWT checks, BCrypt, validation, and global error handling` |
| 3 | `64a5f9e` | `refactor(backend): decouple AI call from transaction, harden Gemini client, fix soft-delete/N+1, remove dead BaseController` |
| 4 | *(este commit)* | `docs(backend): add REPORTE_MEJORAS_AGENTE.md with audit summary and deploy checklist` |

---

## 2. Tabla Comparativa: Problemas Detectados vs. Soluciones Implementadas

### Fase A — Bugs Activos, Limpieza y Perfiles

| Problema Detectado | Solución Implementada | Archivo / Clase |
| :--- | :--- | :--- |
| `GET /api/v1/clinics/{id}` devolvía `null` por un typo en el método (`finById` en vez de `findById`) y la fachada no implementaba `ClinicFacade` ni limpiaba `ClinicMapper` sin uso. | Se implementó `ClinicFacade`, se renombró a `@Override public ClinicDTO findById(Long id)`, se eliminó la inyección inútil de `ClinicMapper` y `ClinicController` pasó a depender de la interfaz `ClinicFacade`. | `ClinicFacadeImpl.java`<br>`ClinicController.java` |
| `DELETE /api/v1/users/{id}` respondía `204 No Content` sin ejecutar ninguna baja porque `UserFacadeImpl` heredaba el método vacío de `BaseFacadeImpl`. | Se sobrescribió `@Override public void delete(Long id)` delegando a `service.delete(id)` (baja lógica `active = false`). | `UserFacadeImpl.java` |
| Contraseña real de PostgreSQL como valor por defecto en `application.properties`, URL comentada y nombre de propiedad de Gemini inconsistente (`gemini.api.key` vs `GEMINI_API_KEY`). | Se reescribió `application.properties` en UTF-8 limpio sin contraseñas hardcodeadas (`spring.datasource.password=${DB_PASSWORD}`, `spring.datasource.url=${SPRING_DATASOURCE_URL}`) y se alineó `AIService` a `@Value("${gemini.api.key}")`. *(Nota: `application.properties` está ignorado por `.gitignore`, por lo que el cambio queda aplicado en local y documentado para Render).* | `application.properties`<br>`AIService.java` |
| Archivo temporal `V1__Initial_Schema.sql~` seguía rastreado en Git. | Se removió del índice de Git con `git rm --cached` y se agregó `*~` a `backend/.gitignore` (verificado con `git check-ignore`). | `backend/.gitignore`<br>`V1__Initial_Schema.sql~` |
| Dependencia `org.postgresql:postgresql` duplicada y riesgo de fallo en `Dockerfile` si Gradle generaba `*-plain.jar` junto al fat JAR. | Se eliminó la línea duplicada y se agregó `tasks.named('jar') { enabled = false }` para emitir únicamente el JAR ejecutable de Spring Boot. | `build.gradle` |
| Los inicializadores de datos de prueba (`testUser1..3` y clínicas de ejemplo) se ejecutaban en todos los entornos, incluida producción. | Se restringió su ejecución a desarrollo local mediante `@Profile({"dev", "local"})`. | `UserTestRunner.java`<br>`ClinicTestRunner.java` |

---

### Fase B — Seguridad, Autorización y Validación

| Problema Detectado | Solución Implementada | Archivo / Clase |
| :--- | :--- | :--- |
| Namespace de roles de Auth0 hardcodeado con el ejemplo `"https://my-app.example.com/roles"` y propiedad de audiencia en singular (`jwt.audience`, ignorada por Spring Boot). | Se parametrizó el claim de roles mediante `@Value("${auth0.roles.claim:https://anchormind.io/roles}")` y se corrigió la propiedad a `spring.security.oauth2.resourceserver.jwt.audiences=${AUTH0_AUDIENCE}`. | `SecurityConfig.java`<br>`application.properties` |
| Inconsistencia entre el enum `Role` (`PATIENT`, `PROFESSIONAL`, `CLINIC_ADMIN`) y los endpoints que requerían `ROLE_ADMIN`. | Se añadió `ADMIN` al enum `Role` manteniendo compatibilidad total con la columna `VARCHAR(50)` en PostgreSQL. | `Role.java` |
| Endpoints sin `@PreAuthorize` (`UserController`, `ClinicController.getByName`) y vulnerabilidades IDOR (un usuario podía leer/crear registros de otro paciente o editar otra clínica manipulando `username` o `clinicId`). | Se creó `SecurityAuthorizationService` para contrastar el JWT (`@AuthenticationPrincipal Jwt` + `Authentication`) con el usuario y clínica activos en BD. Se protegieron todos los endpoints de `UserController`, `ClinicController` y `AnxietyRecordController` con `@PreAuthorize` y validación de pertenencia/clínica. | `SecurityAuthorizationService.java`<br>`UserController.java`<br>`ClinicController.java`<br>`AnxietyRecordController.java`<br>`UserRepository.java` |
| Regresión de contraseñas en texto plano: `UserMapper` copiaba `dto.password()` sin cifrar y `/api/v1/users/create` (público) permitía autoproclamarse roles elevados. | Se declaró el bean `BCryptPasswordEncoder` en `SecurityConfig`, se quitó la copia en crudo de `UserMapper`, se aplicó `passwordEncoder.encode(...)` en `UserServiceImpl` y se bloqueó la creación de roles distintos a `PATIENT` si quien llama no es `ADMIN` (o `CLINIC_ADMIN` para `PROFESSIONAL`). | `SecurityConfig.java`<br>`UserMapper.java`<br>`UserServiceImpl.java` |
| Falta de validaciones de entrada en DTOs de usuario y clínica. | Se agregaron anotaciones Jakarta Validation (`@NotBlank`, `@Size`, `@Email`, `@NotNull`, `@Positive`) y `@Valid` en los endpoints `POST` y `PUT`. | `UserCreateDTO.java`<br>`ClinicDTO.java`<br>`UserController.java`<br>`ClinicController.java` |

---

### Fase C — Manejo de Errores, IA y Persistencia

| Problema Detectado | Solución Implementada | Archivo / Clase |
| :--- | :--- | :--- |
| Respuestas de error inconsistentes (`try/catch` devolviendo strings JSON manuales en `UserController` y `ClinicController`), `403`/`400` absorbidos como `500` en `GlobalExceptionHandler` sin logging, y clases muertas `BaseController*`. | Se eliminaron los `try/catch` de los controladores y las clases muertas `BaseController` y `BaseControllerImpl`. En `GlobalExceptionHandler` se agregaron handlers para `AuthorizationDeniedException`/`AccessDeniedException` (`403`), `MethodArgumentNotValidException` (`400` con mapa `fieldErrors`), `AIServiceException` (`503`) y logging estructurado de errores `500`. | `GlobalExceptionHandler.java`<br>`ErrorResponse.java`<br>`AIServiceException.java`<br>`UserController.java`<br>`ClinicController.java` |
| Llamada HTTP bloqueante a Gemini dentro de `@Transactional` (reteniendo conexiones de PostgreSQL varios segundos), sin timeouts, sin modo JSON estricto, con riesgo de `NullPointerException` y persistiendo registros vacíos si la IA fallaba. | Se configuraron timeouts de conexión/lectura/escritura en `WebClientConfig` y `.timeout(20s)` en `AIService`, se agregó `generationConfig.responseMimeType = "application/json"`, validación estricta de nulos/rango (`anxietyLevel` 1..10) y `AIServiceException` para evitar guardar registros corruptos. Se movió la orquestación a `AnxietyRecordFacadeImpl` para que la llamada a Gemini ocurra **fuera** de `@Transactional`. | `WebClientConfig.java`<br>`AIService.java`<br>`AnxietyRecordFacadeImpl.java`<br>`AnxietyRecordService.java`<br>`AnxietyRecordServiceImpl.java` |
| Soft delete incompleto (consultas devolviendo registros o clínicas inactivas) y problema N+1 al mapear relaciones `LAZY` (`user` y `clinic`). | Se incorporó `findByIdAndActiveTrue` en `ClinicRepository`/`ClinicServiceImpl`, filtro `ar.active = true` en todas las consultas de `AnxietyRecordRepository` y `JOIN FETCH ar.user u LEFT JOIN FETCH u.clinic` (más `LEFT JOIN FETCH u.clinic` en `UserRepository`), eliminando las consultas N+1 y respetando el borrado lógico. | `ClinicRepository.java`<br>`ClinicServiceImpl.java`<br>`AnxietyRecordRepository.java`<br>`AnxietyRecordServiceImpl.java`<br>`UserRepository.java` |

---

## 3. Impacto de las Mejoras (Explicación Sencilla)

### Seguridad
- **Aislamiento multi-clínica real (Anti-IDOR):** Antes bastaba con cambiar el `username` o el `clinicId` en la URL para ver o alterar datos de otro paciente u otra clínica. Ahora el backend verifica la identidad del token JWT emitido por Auth0 contra la base de datos antes de responder.
- **Protección contra escalada de privilegios y contraseñas seguras:** Ninguna contraseña vuelve a guardarse en texto plano (ahora siempre pasan por BCrypt) y nadie desde el endpoint público de registro puede asignarse el rol `ADMIN` o `CLINIC_ADMIN`.
- **Validación estricta de JWT y entradas:** Al corregir `audiences` (en plural) Spring valida que el token fue emitido específicamente para esta API, y `@Valid` frena datos malformados antes de tocar la base de datos.

### Estabilidad
- **Dos endpoints rotos ahora funcionan:** Consultar una clínica por ID (`GET /api/v1/clinics/{id}`) ya devuelve los datos reales en lugar de `null`, y dar de baja un usuario (`DELETE /api/v1/users/{id}`) efectivamente marca `active = false`.
- **Cero registros corruptos cuando falla Gemini:** Si la API de IA se cae, tarda demasiado o devuelve texto inesperado, el backend responde prolijamente `503 Service Unavailable` en vez de guardar un registro lleno de valores `null`.
- **Contratos de error predecibles:** El frontend recibe siempre la misma estructura `ErrorResponse` con códigos HTTP semánticos (`400`, `403`, `404`, `503`, `500`) y detalle de campos inválidos (`fieldErrors`).
- **Producción limpia:** Los runners de datos ficticios ya no ensucian la base de datos productiva en cada reinicio.

### Rendimiento
- **Pool de conexiones PostgreSQL protegido:** Al sacar la llamada HTTP a Gemini fuera de `@Transactional`, las conexiones a la base de datos solo se ocupan durante milisegundos (para validar y guardar) en vez de quedar bloqueadas esperando a la IA.
- **Eliminación de consultas N+1:** Al traer `AnxietyRecord`, `User` y `Clinic` en una sola consulta SQL con `JOIN FETCH`, listar historiales deja de disparar decenas de queries adicionales por petición.

---

## 4. Checklist Antes de Hacer Merge a Producción (Render / Auth0 / Git)

Antes de fusionar `fix/produccion-con-agente` hacia tu rama productiva, verifica estos puntos manuales:

### Base de Datos y Secretos
- [ ] **Rotar la contraseña anterior de PostgreSQL** en Render (la que figuraba como fallback en `application.properties` antes de esta limpieza) y actualizar `DB_PASSWORD` en Render.
- [ ] Verificar en Render que estén definidas estas variables de entorno:
  - `SPRING_DATASOURCE_URL` (ejemplo: `jdbc:postgresql://<host>:5432/<db>?sslmode=require`)
  - `DB_USER`
  - `DB_PASSWORD`
  - `GEMINI_API_KEY` (clave real de Google Gemini; si queda vacía o como `placeholder_key`, `AIService` devolverá `503` por seguridad)
  - `CORS_ALLOWED_ORIGINS` (lista separada por comas con las URLs exactas del frontend, ej. `https://anchormind-frontend.vercel.app`)
- [ ] **Atención a `application.properties` en despliegues Docker/Render:** El archivo `backend/src/main/resources/application.properties` está ignorado en el `.gitignore` de la raíz del repositorio (`ProyectoFinal/.gitignore`). Verifica cómo lo estás proveyendo en Render (por ejemplo vía Secret File o variables de entorno de Spring Boot). Si Render usa variables de entorno nativas de Spring, recuerda configurar `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_AUDIENCES` (plural) si no empaquetas `application.properties`.

### Auth0 (Muy Importante para Roles y Anti-IDOR)
- [ ] Verificar `AUTH0_ISSUER_URI` (debe terminar en `/`, ej. `https://tu-tenant.us.auth0.com/`).
- [ ] Verificar `AUTH0_AUDIENCE` (identificador exacto de tu API en Auth0; ahora Spring valida el claim `aud` activamente gracias a `jwt.audiences`).
- [ ] **Verificar el claim de roles (`AUTH0_ROLES_CLAIM`):**
  - El valor por defecto ahora es `https://anchormind.io/roles`.
  - Si tu Auth0 Post-Login Action todavía inserta los roles bajo `https://my-app.example.com/roles`, define la variable `AUTH0_ROLES_CLAIM=https://my-app.example.com/roles` en Render **o** actualiza tu Action en Auth0 a `https://anchormind.io/roles`.
- [ ] **Verificar claims de identidad para el control Anti-IDOR (`SecurityAuthorizationService`):**
  - Para que un usuario autenticado con rol `PATIENT`, `PROFESSIONAL` o `CLINIC_ADMIN` sea reconocido contra su registro en la tabla `users`, el Access Token JWT de Auth0 debe incluir al menos uno de estos claims coincidiendo con su `username` o `email` en PostgreSQL:
    - Claim personalizado `https://anchormind.io/username` (configurable vía `AUTH0_USERNAME_CLAIM`) o `preferred_username` / `nickname` / `sub`
    - Claim personalizado `https://anchormind.io/email` (configurable vía `AUTH0_EMAIL_CLAIM`) o `email`
    - *(Opcional)* Claim personalizado `https://anchormind.io/clinic_id` (configurable vía `AUTH0_CLINIC_ID_CLAIM`)
  - **Recomendación en Auth0 Action (Post-Login):** Añadir al Access Token `event.user.email` (y/o el `username` registrado en BD) en un claim con tu namespace (`https://anchormind.io/email`), ya que por defecto los Access Tokens de Auth0 solo traen `sub` y no incluyen `email`.

### Desarrollo Local y Git
- [ ] Cuando quieras correr los datos de prueba (`UserTestRunner` y `ClinicTestRunner`) en tu PC, arranca el backend con el perfil activo: `SPRING_PROFILES_ACTIVE=dev` (o `local`).
- [ ] *(Opcional, fuera de la carpeta `backend/`)* En el archivo `.gitignore` de la raíz (`ProyectoFinal/.gitignore`), la última línea quedó pegada como `!**/src/test/**/build/*~`; conviene separar `*~` en una línea propia cuando edites la raíz del repo.
