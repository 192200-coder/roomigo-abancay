# Pruebas

## Automatizadas (backend)

Ejecutar: `cd api && .\mvnw.cmd test`. Usan **H2 en memoria** (modo PostgreSQL) y no necesitan base de datos ni
credenciales; el cliente de Mercado Pago se reemplaza por un mock.

Resultado actual: **65 pruebas aprobadas, 0 fallidas** (2 omitidas: requieren PostgreSQL local y se activan con
`ROOMIX_TEST_LOCAL_POSTGRES=true`).

| Clase | Pruebas | Qué cubre |
|---|---|---|
| `ApiApplicationTests` | 1 | El contexto de Spring arranca con toda la configuración |
| `RoomixIntegrationTest` | 13 | Registro y login por rol, rechazo de registro como admin, propiedades, cuartos, búsqueda pública, reserva por meses (total exacto, fecha de fin, rechazo de 0 y 13 meses), aprobación, reseñas y lista de usuarios del admin (`GET /admin/users`: solo admin, sin contraseñas; 403 a inquilinos, 401 sin sesión) |
| `PaymentFlowIntegrationTest` | 12 | Permisos de pago, monto = primer mes + depósito, conciliación idempotente, intento rechazado tardío, monto distinto, acceso de terceros, firma del webhook (válida e inválida), temas ignorados, tarifa de publicación, `/rooms/my-rooms` |
| `ListingSaleAndPhotosIntegrationTest` | 9 | Fotos obligatorias (faltantes, máximo 8, formato, rutas locales sin `..`), galería solo en el detalle, edición sin fotos en publicaciones antiguas, venta (precio, cuarto no vendible, sin reserva), filtros por operación, flujo de visitas con avisos y teléfono revelado al confirmar, permisos para editar y borrar publicaciones ajenas |
| `NotificationFlowIntegrationTest` | 3 | Flujo completo solicitud → aprobación → pago → reseña con los avisos correctos, rechazo y moderación, aislamiento de notificaciones por usuario |
| `AccountIntegrationTest` | 11 | Cambio de modo inquilino ⇄ propietario con el mismo token (sin volverse admin ni cambiar a un admin), recuperación de contraseña (respuesta igual para correos desconocidos, código con hash y de un solo uso, 5 intentos, vencimiento, reenvío limitado, contraseña fuerte), sesiones anteriores cerradas al cambiarla, perfil en el servidor, teléfono con contraseña actual, validación de foto y teléfono |
| `SecurityHeadersIntegrationTest` | 3 | CORS: preflight aceptado solo para orígenes configurados (rechaza `*.vercel.app`, otros puertos de localhost y dominios ajenos); CSP estricta en la API y propia en Swagger UI |
| `GoogleAuthIntegrationTest` | 7 | Acceso con Google (verificador simulado): configuración para el navegador, primera vez pide el rol sin crear la cuenta, alta con el rol elegido y sesión válida, vínculo con una cuenta existente sin cambiarle el rol, rechazo de admin, correo sin verificar, cuenta suspendida, token inválido y Google desactivado; los endpoints `/auth/social/*` ya no existen |
| `GoogleIdTokenVerifierTest` | 4 | Verificación del ID token con tokens firmados por una clave de prueba: perfil leído, emisor con y sin `https://`, rechazo de otra audiencia, otro emisor, token vencido, firma ajena y texto que no es JWT |
| `CorsConfigTest` | 2 | Lectura de `APP_CORS_ALLOWED_ORIGINS` y rechazo de comodines u orígenes mal escritos |
| `LocalPostgresRegistrationTest` | 2 (omitidas) | Registro contra PostgreSQL real con rollback |

## Validaciones en navegador

Con Edge en modo headless (protocolo DevTools) sobre `http://localhost:4200`, en 1440 px y 390 px:

- **Reserva por meses:** un solo calendario, inicio mínimo = mañana, stepper y atajos 1/3/6/12, totales correctos,
  sin desbordes ni errores de consola, y una reserva real guardada con `months=3`.
- **Pagos:** botón *Pagar* en reservas aprobadas, *Pagar publicación* en Mis inmuebles, comprobante en estados
  acreditado/pendiente/rechazado y vuelta cancelada de Mercado Pago.
- **Notificaciones:** contador, panel, navegación a la sección, marcar todas como leídas, Escape y vista móvil.
- **Fase 5 (venta, segmentación y fotos)** — Playwright con Edge, 1366 px y 375 px, contra la base local migrada
  a V7: título del login en blanco; catálogo filtrado por *Venta* (solo tarjetas «En venta»); ficha con galería
  categorizada y «Agendar visita»; pedido de visita del inquilino → confirmación con nota por la propietaria
  (WhatsApp y teléfono visibles); formulario de publicar en alquiler y en venta; carga real de 4 fotos
  (comprimidas a 80–320 KB) con `POST /rooms` 201 y galería guardada con sus categorías. Sin errores de consola
  ni desbordes horizontales.
- **Rutas e historial (26 de noviembre)** — Playwright con Edge, 1366 px y 375 px, sesión de
  `kevin.tito@roomix.test` (26/26 comprobaciones): inicio → catálogo → ficha con su dirección `/inmueble/:id`;
  Atrás y Adelante recorren las tres vistas; enlace directo y recarga de la ficha; publicación inexistente →
  `/buscar` con aviso; dirección desconocida → `/`; panel sin sesión → `/` sin entrada extra en el historial;
  «Mis reservas» → `/inquilino/reservas` con «Mi vivienda y reservas» activo y sin métricas; Resumen con
  métricas y como máximo 3 reservas; visitas y filtros por estado con dirección propia; Atrás dentro del panel;
  recarga conservando la sección. Sin errores de consola ni desbordes en 375 px.
- **Mi cuenta y recuperación (26 de noviembre)** — Playwright con Edge contra la base local migrada a V8
  (34/34 comprobaciones): chip de usuario → `/cuenta` con datos del servidor; revisión antes → después y guardado
  real del nombre (persiste al recargar); el teléfono pide la contraseña actual (sin ella y con una incorrecta se
  rechaza sin cerrar la sesión) y se guarda normalizado; foto comprimida (< 400 KB) visible en el navbar; cambio
  de contraseña con token anterior rechazado; `/cuenta` sin sesión pide iniciar sesión; «Olvidé mi contraseña»
  con mensaje genérico, código solo en el log del servidor, código incorrecto rechazado y restablecimiento real.
  375 px sin desbordes. Los datos demo quedan como estaban.
- **Fotos al editar (26 de noviembre)** — Playwright con la cuenta de un propietario demo (17/17, tres corridas):
  la galería se carga en «Editar»; quitar el baño muestra el aviso y bloquea el guardado; la foto nueva toma la
  categoría que falta; «Usar de portada» la mueve al inicio; se guarda en el servidor con la portada como imagen
  del catálogo; guardar sin tocar las fotos las conserva; el backend rechaza fotos incompletas (400) y el error ya
  no se muestra como éxito; 375 px sin desbordes. Las fotos demo se restauran. Sin botón de Google ni su script.
- **CSP del frontend (26 de noviembre)** — build de producción servido con las mismas cabeceras que
  `frontend/vercel.json` y `/api` reenviado al backend (15/15): íconos y fuentes de sus CDN, catálogo, ficha,
  mapa de Google, login por el proxy, panel, cuenta y acceso **sin violaciones de CSP** ni errores de consola;
  Swagger UI se dibuja con su política. Rutas repetidas sobre `ng serve` (CORS desde `localhost:4200`): 26/26.
- **Integración de `develop-Roger` (28 de noviembre)** — Playwright con Edge, 1366 px y 375 px, contra la base
  local (19/19, 0 errores de consola): registro vacío con un error bajo cada campo, que se borra al escribir;
  teléfono vacío aceptado (opcional); clic fuera del modal no lo cierra; menú de perfil del navbar con «Mi perfil»,
  «Configuraciones» y «Cerrar sesión» (Escape lo cierra); `/admin/usuarios` lista las 19 cuentas; sin desbordes.

## Integración real con Mercado Pago (sandbox)

A través del túnel público (ngrok → `ng serve` → backend):

- Preferencia creada en Mercado Pago con 750 PEN, `external_reference`, `back_urls`, `auto_return=approved` y
  `notification_url` correctos.
- Webhook alcanzable desde internet: firma inválida → 401; sin firma → consulta a Mercado Pago.
- **Pago de punta a punta aprobado** con una cuenta compradora de prueba (verificado por el equipo).

## Frontend

- `npm run build`: compilación de producción sin errores.
- `npm test` (Vitest + jsdom): 5 pruebas (`api-config`, y `jwtExpired` del interceptor, que solo cierra la sesión
  ante un 401 si el token venció). **Ojo:** Vitest no encuentra los archivos si la ruta del proyecto tiene
  paréntesis (p. ej. `api (2)`); en ese caso correrlo desde una copia o un enlace (`mklink /J`) sin paréntesis.
- `npm run check:components`: todos los archivos de componentes por debajo de 300 líneas.
