# Problemas y necesidades a resolver — Gestión Universitaria CUCII

> Backlog de trabajo al **2026-12-22**.
> Complementa [`HITOS_PENDIENTES.md`](HITOS_PENDIENTES.md), que conserva el
> detalle de los hitos HB–HL. Este documento concentra los problemas detectados
> en la revisión completa del proyecto (seguridad, auditoría, calidad,
> observabilidad y funcionalidad) para irlos resolviendo uno por uno.
>
> Convenciones: `server/AGENTS.md` y `view/AGENTS.md`.
> Código en inglés; texto visible al usuario en español.
> Estado inicial de todos los puntos: **Pendiente**.

---

## Resumen de prioridades

| Prioridad | IDs | Tema |
|-----------|-----|------|
| **P0 — Antes de datos reales** | SEG-1, SEG-2, SEG-3, SEG-4, SEG-5, AUD-1, HE/HB | Seguridad, integridad, auditoría, migraciones y despliegue |
| **P1 — Antes de escalar la operación** | AUD-2, TEST-1, TEST-2, TEST-3, OBS-1, OBS-2, SEG-6, HD, HG | Pruebas, CI, observabilidad, endurecimiento, CSV y roles |
| **P2 — Evolución funcional** | FUNC-1, FUNC-2, FUNC-3, HH, HI, HJ, HL, OBS-3, OBS-4 | Catálogos, UX, ciclos, kardex, Drive, operación continua |

---

## 1. Seguridad e integridad (P0/P1)

- [x] **SEG-1 — Usuarios archivados/inactivos pueden seguir autenticándose**
  - **Prioridad:** P0.
  - **Estado:** Resuelto (2026-12-22). `UsuarioDetailsService` marca `disabled(!usuario.isActive())`; `JwtAuthenticationFilter` solo autentica si `userDetails.isEnabled()`; `/auth/me` revalida `isActive` (401); `DisabledException` mapeada a 401 con mensaje claro. Pruebas: `UsuarioDetailsServiceTest`, `AuthServiceTest`, `JwtAuthenticationFilterTest`.
  - **Problema:** `UsuarioDetailsService.loadUserByUsername` construye el `UserDetails` sin marcar `disabled(!usuario.isActive())`. El `JwtAuthenticationFilter` valida firma, email y expiración del token, pero no verifica que el usuario siga activo; `/auth/me` tampoco lo comprueba.
  - **Impacto:** un usuario dado de baja/archivado puede seguir iniciando sesión y usando la API con su token vigente.
  - **Dónde:** `server/src/main/java/mx/cucii/school/platform/service/UsuarioDetailsService.java`, `.../security/JwtAuthenticationFilter.java`, `.../service/AuthService.java`.
  - **Resolver:** marcar `disabled(!usuario.isActive())` en `UserDetails`; rechazar la autenticación y los tokens de usuarios inactivos (401); cubrir login, token existente y `/auth/me` con pruebas.

- [x] **SEG-2 — `registradoPor` se confía del cliente**
  - **Prioridad:** P0.
  - **Estado:** Resuelto (2026-12-22). `CalificacionRequest` ya no incluye `registradoPor`; nuevo `AuthenticatedUserService` resuelve el usuario del `SecurityContext`; `create` asigna el actor autenticado y `update` conserva al registrador original; `DisabledException`/`AuthenticationCredentialsNotFoundException` → 401. Frontend deja de enviar el campo (`grades.service.ts`, `upload.ts`, `browse.ts`). Pruebas de suplantación en `CalificacionServiceTest` y `AuthenticatedUserServiceTest`.
  - **Problema:** `POST/PUT /calificaciones` aceptan `registradoPor` en el body; el service solo verifica que el usuario exista, pero no que corresponda al usuario autenticado. La UI envía el id desde la sesión.
  - **Impacto:** un docente o admin podría suplantar a otro usuario en el campo `registrado_por`.
  - **Dónde:** `CalificacionController`, `CalificacionService`, `CalificacionRequest`, `view/src/app/core/services/grades.service.ts`, `view/src/app/features/browse/browse.ts`, `view/src/app/features/upload/upload.ts`.
  - **Resolver:** obtener el usuario autenticado desde el `SecurityContext` y asignar `registradoPor` en el backend; dejar de confiar en el valor del body (ignorarlo o eliminarlo del request); conservar la columna nullable para casos históricos/sistema. Agregar pruebas de suplantación.

- [x] **SEG-3 — Swagger/OpenAPI queda público en producción**
  - **Prioridad:** P0.
  - **Estado:** Resuelto (2026-12-22). Doble capa: `application-prod.properties` deshabilita `springdoc.api-docs.enabled` y `springdoc.swagger-ui.enabled`; `SecurityConfig` deniega `/swagger-ui/**` y `/v3/**` (401) cuando springdoc está apagado, aunque alguien re-habilite las propiedades. Disponible solo en desarrollo. Pruebas con perfil prod real (`SwaggerOpenApiProdTest`), dev (`SwaggerOpenApiDevTest`) y capa de seguridad (`SwaggerOpenApiDisabledSecurityTest`).
  - **Problema:** `SecurityConfig` permite `/swagger-ui/**` y `/v3/**` con `permitAll()` y `springdoc` está habilitado por defecto también con perfil `prod`.
  - **Impacto:** superficie de exposición innecesaria de la API en producción.
  - **Dónde:** `SecurityConfig.java`, `application-prod.properties`, `application.properties`.
  - **Resolver:** deshabilitar `springdoc` en `prod` (`springdoc.api-docs.enabled=false`, `springdoc.swagger-ui.enabled=false`) o restringirlo; verificar que en producción no sea accesible y mantenerlo disponible en desarrollo.

- [x] **SEG-4 — Validaciones de backend incompletas y errores 500 evitables**
  - **Prioridad:** P0.
  - **Estado:** Resuelto (2026-12-22). `UsuarioService`: nombre/apellido/email/rol obligatorios, formato de email, contraseña obligatoria al crear, rol y plantel existentes, email normalizado. `AlumnoService`: correo institucional obligatorio y con formato, CURP normalizado a mayúsculas, regex alineada con el frontend (`students.ts`). `CalificacionService`: materia debe pertenecer al plan del grupo (create/update) y PUT rechaza combinación duplicada con 400. `ProfesorGrupoService`: usuario debe tener rol docente y materia del plan del grupo. `GlobalExceptionHandler`: `DataIntegrityViolationException` → 409, JSON malformado → 400, logs con la excepción real antes del 500. Pruebas: `UsuarioServiceTest`, `AlumnoServiceTest`, `ProfesorGrupoServiceTest`, `CalificacionServiceTest`, `GlobalExceptionHandlerTest` (50 tests en total).
  - **Problemas detectados:**
    - `UsuarioService`: no valida email/nombre/apellido obligatorios, formato de email, contraseña obligatoria al crear, existencia de `rolId`/`plantelId` ni campos nulos; puede terminar en error de BD/500.
    - `AlumnoService`: no valida obligatoriedad/formato de `correoInstitucional` en backend (solo el frontend); normalizar CURP a mayúsculas si se acepta en minúsculas; alinear regex frontend/backend.
    - `CalificacionService`: un `PUT` que cambie `alumnoId`/`grupoId`/`materiaId` a una combinación ya existente puede violar el `UNIQUE` y devolver 500; no valida que la materia pertenezca al plan de estudios del grupo.
    - `ProfesorGrupoService`: no valida que el usuario tenga rol docente ni que la materia pertenezca al plan del grupo.
    - `GlobalExceptionHandler`: el `@ExceptionHandler(Exception.class)` absorbe errores de validación de JSON, constraints o duplicados y responde 500 genérico; además no registra logs.
  - **Dónde:** services de `usuario`, `alumno`, `calificacion`, `profesor-grupo`; `GlobalExceptionHandler.java`; DTOs de request.
  - **Resolver:** validaciones explícitas con mensajes en español y HTTP 400; mapear `DataIntegrityViolationException` a 409/400 cuando aplique; registrar la excepción real en logs antes de responder 500; agregar pruebas por caso.

- [x] **SEG-5 — Endpoint de hard-delete de usuarios riesgoso**
  - **Prioridad:** P0/P1.
  - **Estado:** Resuelto (2026-12-22). Decisión: conservar la eliminación definitiva solo para admin y para usuarios creados por error; el soft-delete (archivar) es el caso administrativo habitual y pasa a ser el comportamiento por defecto de `DELETE /usuarios/{id}` (hard-delete exige `?deactivate=false`). El hard-delete valida dependencias con `countAllByUsuario` (activas y archivadas; FK `ON DELETE RESTRICT`) y responde **409** con mensaje claro en lugar de 500; la UI muestra "Archivar" y "Eliminar definitivamente" con confirmación. La gestión administrativa del hard-delete se realiza en persona con el solicitante (sin bitácora adicional). Pruebas: `UsuarioServiceTest`, `UsuarioHardDeleteSecurityTest` (docente 403, anónimo 401), `GlobalExceptionHandlerTest`.
  - **Problema:** `DELETE /usuarios/{id}?deactivate=false` existe aunque la UI solo archiva (`deactivate=true`). Si el usuario tiene referencias con `ON DELETE RESTRICT` (p. ej. `profesores_grupos`), la operación falla con 500; además un hard-delete pierde trazabilidad y setea `registrado_por` a null por `ON DELETE SET NULL`.
  - **Dónde:** `UsuarioController`, `UsuarioService`, `UsuarioJdbcRepository`, `SecurityConfig`.
  - **Resolver:** decidir si se elimina el endpoint o se restringe, bloquearlo con validación de dependencias y mensaje claro, o convertirlo en operación administrativa explícita con auditoría.

- [ ] **SEG-6 — Endurecimiento de autenticación y cabeceras**
  - **Prioridad:** P1.
  - **Puntos a evaluar:** rate limiting/intentos fallidos en `/auth/login`, política de contraseñas, expiración/revocación de tokens (hoy 24 h sin logout server-side), cookie `auth_token` accesible desde JS, cabeceras CSP para el frontend y revisión de CORS.
  - **Dónde:** `SecurityConfig`, `AuthService`, `JwtService`, `deploy/Caddyfile`, frontend.
  - **Resolver:** definir política y llevar los cambios que se aprueben por este mismo backlog antes de abrir la beta a usuarios reales.

---

## 2. Auditoría e historial (P0/P1)

- [ ] **AUD-1 — Historial de cambios de calificaciones**
  - **Prioridad:** P0.
  - **Problema:** `calificaciones.registrado_por` solo guarda el último actor y se sobrescribe en cada `PUT`; no existe historial de quién creó, editó, eliminó o reactivó una calificación, ni valores anteriores/nuevos.
  - **Dónde:** esquema BD, `CalificacionService`, repositorios, UI de detalle si se quiere mostrar historial.
  - **Resolver:** diseñar tabla/bitácora inmutable de auditoría de calificaciones (acción, actor, timestamp, `calificacion_id`, valores antes/después, motivo opcional) registrada en la misma transacción que la operación; cubrir create/update/delete/reactivación.

- [ ] **AUD-2 — Auditoría de cambios administrativos**
  - **Prioridad:** P1.
  - **Problema:** no hay trazabilidad de altas/bajas/ediciones/restauraciones de alumnos, usuarios, grupos, planes, materias, planteles, asignaciones, ni de accesos relevantes.
  - **Dónde:** servicios de CRUD y esquema BD.
  - **Resolver:** extender el mecanismo de auditoría de AUD-1 o crear un registro general de eventos administrativos con actor, entidad, acción y datos relevantes.

- [ ] **AUD-3 — Trazabilidad ante hard-delete y `ON DELETE SET NULL`**
  - **Prioridad:** P1.
  - **Problema:** al borrar un usuario, `registrado_por` pasa a null y se pierde quién registró la calificación; el hard-delete de usuarios no deja rastro.
  - **Dónde:** `database/db_structure.sql`, `UsuarioService`, auditoría.
  - **Resolver:** preferir archivo lógico con bitácora; si se permite hard-delete, guardar snapshot del actor en auditoría o evitar set null en registros históricos.

---

## 3. Pruebas y calidad (P1)

- [ ] **TEST-1 — Pruebas de backend**
  - **Prioridad:** P1.
  - **Problema:** solo existe `PlatformApplicationTests.contextLoads`; no hay pruebas de services, controllers, seguridad, validaciones ni repositorios.
  - **Dónde:** `server/src/test/java/...`.
  - **Resolver:** pruebas unitarias de lógica de negocio y validaciones, pruebas de controllers con MockMvc/seguridad por rol y pruebas de integración para las operaciones críticas (calificaciones, inscripción, archivado/restauración, restauraciones en cascada).

- [ ] **TEST-2 — Pruebas de frontend**
  - **Prioridad:** P1.
  - **Problema:** `view/src/app/app.spec.ts` está desactualizado (espera el texto `Hello, calificaciones`) y no hay pruebas de componentes ni e2e.
  - **Dónde:** `view/src/app/**/*.spec.ts`, configuración Karma/alternativa.
  - **Resolver:** corregir `app.spec.ts`, agregar pruebas de componentes/servicios críticos y flujos e2e (login, CRUDs, asignación alumno-grupo, captura/edición/eliminación de calificaciones).

- [ ] **TEST-3 — CI/CD**
  - **Prioridad:** P1.
  - **Problema:** no hay workflows de CI; un cambio puede romper build/tests sin detectarse.
  - **Dónde:** raíz del repo (p. ej. `.github/workflows/`).
  - **Resolver:** workflow que ejecute `./mvnw test` y build/test de Angular (con servicio PostgreSQL o tests aislados según se decida), y más adelante despliegue automatizado cuando exista VPS.

---

## 4. Observabilidad y operación (P1/P2)

- [ ] **OBS-1 — Logs y manejo de errores observables**
  - **Prioridad:** P1.
  - **Problema:** `GlobalExceptionHandler` no registra las excepciones; no hay logs estructurados ni correlación de requests.
  - **Dónde:** backend (handler, configuración de logging).
  - **Resolver:** logger con nivel/trace id, no exponer detalles internos al cliente pero sí registrarlos; definir formato de logs para producción.

- [ ] **OBS-2 — Salud, readiness y métricas**
  - **Prioridad:** P1.
  - **Problema:** solo `/actuator/health` público; no hay readiness que verifique BD, métricas ni alertas.
  - **Dónde:** `application-prod.properties`, `docker-compose.prod.yaml`, `SecurityConfig`.
  - **Resolver:** health groups/readiness, métricas protegidas, alertas básicas (API caída, disco, fallos de backup).

- [ ] **OBS-3 — Monitoreo de backups**
  - **Prioridad:** P2.
  - **Problema:** `scripts/backup.sh` genera y valida el dump, pero no notifica si falla ni hay verificación periódica de restore.
  - **Dónde:** `scripts/backup.sh`, cron/documentación de operación.
  - **Resolver:** alerta ante fallo, bitácora de ejecuciones y prueba de restore documentada (se complementa con HE).

- [ ] **OBS-4 — Migraciones versionadas y restore probado (hito HE)**
  - **Prioridad:** P0/P1 (ya planificado como HE).
  - **Problema:** el esquema solo se aplica con volumen vacío; cambios incrementales son manuales y no hay copia externa ni restore probado.
  - **Dónde:** `database/`, `docs/DEPLOY.md`, `docs/HITOS_PENDIENTES.md` (HE).
  - **Resolver:** mecanismo de migraciones versionado + backup externo + procedimiento de restore validado.

---

## 5. Funcionalidad necesaria no cubierta del todo (P2)

- [ ] **FUNC-1 — Catálogo de estatus de alumnos administrable**
  - **Prioridad:** P2.
  - **Problema:** `estatus_alumnos` existe en BD y es un catálogo, pero no hay endpoints/CRUD ni UI; los 4 estatus están hardcodeados en `students.ts`/`students.html` y `STATUS_MAP`.
  - **Resolver:** exponer catálogo paginado y/o CRUD admin, o al menos endpoint de lectura para que el frontend no duplique etiquetas/ids; validar que no se archive un estatus en uso.

- [ ] **FUNC-2 — Alumnos en múltiples grupos/planes en `/browse`**
  - **Prioridad:** P2.
  - **Problema:** al seleccionar un alumno, `Browse.selectStudent()` toma `groups[0]` para inferir `planEstudioId`; si el alumno está en varios grupos/planes, las materias mostradas pueden ser incorrectas o incompletas, y `grades.find` cruza por `materiaId` sin contexto de grupo.
  - **Dónde:** `view/src/app/features/browse/browse.ts` y servicios relacionados.
  - **Resolver:** definir si un alumno puede pertenecer a varios planes a la vez; si sí, mostrar selector de grupo/plan o agrupar calificaciones por grupo; si no, reforzarlo en backend/BD.

- [ ] **FUNC-3 — Gestión de contraseñas de usuario**
  - **Prioridad:** P2.
  - **Problema:** solo el admin puede cambiar la contraseña desde edición de usuario; no hay cambio de contraseña propio ni recuperación/restablecimiento por correo.
  - **Resolver:** endpoint/UI de cambio de contraseña autenticado (solicitando contraseña actual), y definir flujo administrativo o de recuperación según necesidad de CUCII.

- [ ] **FUNC-4 — Carga CSV de alumnos y calificaciones (hito HD)**
  - **Prioridad:** P0/P1 (ya planificado como HD).
  - **Problema:** `/upload` solo permite captura manual; falta batch de alumnos y calificaciones con validación/reporte de errores y previsualización.
  - **Dónde:** backend (`POST /calificaciones/batch`, `POST /alumnos/batch`), frontend `/upload`, `GradesService`.
  - **Resolver:** según alcance de `docs/HITOS_PENDIENTES.md` (HD).

---

## 6. Hitos ya planificados (referencia)

Estos puntos ya están detallados en [`HITOS_PENDIENTES.md`](HITOS_PENDIENTES.md) y [`PLAN_BETA.md`](PLAN_BETA.md); se listan aquí para tener el panorama completo:

| ID | Hito | Estado | Resumen |
|----|------|--------|---------|
| **HB** | Despliegue real en VPS + Cloudflare Pages | Pendiente (P0) | VPS, DNS `api`, deploy, smoke test; `main` sigue detrás de `develop`. |
| **HE** | Continuidad de datos | Pendiente (P0) | Migraciones versionadas, backup externo y restore probado (ver OBS-4). |
| **HD** | Carga masiva CSV | Pendiente (P0) | Batch de alumnos y calificaciones + UI de importación (ver FUNC-4). |
| **HF** | Endurecimiento, observabilidad y CI/CD | Pendiente (P1) | Se cruza con SEG-6, OBS-1, OBS-2 y TEST-3. |
| **HG** | Matriz de roles y alcance | Pendiente (P1) | Restringir docente a sus grupos/materias; habilitar rector, servicios escolares y coordinador. |
| **HH** | Ciclos escolares e historial | Pendiente (P2) | Periodos académicos e historial de calificaciones por ciclo. |
| **HI** | Kardex/boleta y exportación | Pendiente (P2) | Exportación PDF/CSV y boleta/kardex. |
| **HJ** | Google Drive + iconos | Pendiente (P2) | Documentación de alumnos en Drive y sistema de iconos (`PLAN_DRIVE_DOCUMENTACION.md`). |
| **HK** | Pruebas backend/frontend/e2e | Pendiente (P1) | Se cruza con TEST-1 y TEST-2. |
| **HL** | Cierre de beta | Pendiente (P1) | Documentación final y tag `v0.1.0-beta`. |

---

## Orden recomendado de ataque

1. **SEG-1, SEG-2, SEG-3, SEG-4, SEG-5** — cerrar brechas de seguridad y validación antes de exponer datos reales.
2. **HE + HB** — migraciones/backup/restore y despliegue real, incluyendo merge de `develop → main`.
3. **AUD-1 (+ AUD-2/AUD-3)** — trazabilidad de calificaciones y cambios administrativos.
4. **HD** — carga CSV para la primera captura real.
5. **TEST-1/TEST-2/TEST-3 + OBS-1/OBS-2** — red de seguridad y visibilidad operativa.
6. **HG → HH → HI → HJ → HL** — evolución funcional y cierre de beta.
