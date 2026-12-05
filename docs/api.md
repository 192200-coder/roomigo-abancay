# API REST de RoomiGo

> Generado a partir de los controladores (`api/src/main/java/com/roomix/api/controller`) y de
> `SecurityConfig`. Documentación interactiva: **`/swagger-ui.html`** (OpenAPI en `/api-docs`).

- **Base:** `/api/v1` · formato JSON · fechas ISO-8601.
- **Autenticación:** `Authorization: Bearer <JWT>` (se obtiene en `POST /api/v1/auth/login`). El token dura 24 h.
- **Roles:** `TENANT` (inquilino), `OWNER` (propietario), `ADMIN` (administrador).
- **Respuesta estándar:** `{ "success": true, "message": "...", "data": ..., "timestamp": "..." }`.
  Los errores devuelven `{ "success": false, "message": "...", "errors": [...] }` con 400, 401, 403, 404, 409, 502 o 503.

Total: **42 endpoints**.

## Autenticación

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| `POST` | `/api/v1/auth/login` | Público | Inicio de sesión |
| `POST` | `/api/v1/auth/register` | Público | Registro de usuario |
| `GET` | `/api/v1/auth/google/config` | Público | Si el acceso con Google está activo y el Client ID para el botón (`enabled`, `clientId`) |
| `POST` | `/api/v1/auth/google` | Público | Iniciar sesión con Google: recibe el ID token (`credential`) y, solo la primera vez, el `role` (`ROLE_TENANT` u `ROLE_OWNER`). Sin rol y sin cuenta responde `roleRequired: true` con nombre, correo y foto |
| `POST` | `/api/v1/auth/password/forgot` | Público | Enviar un código de 6 dígitos para restablecer la contraseña (misma respuesta exista o no la cuenta) |
| `POST` | `/api/v1/auth/password/reset` | Público | Restablecer la contraseña con el código (`email`, `code`, `newPassword`) |

## Mi cuenta

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| `GET` | `/api/v1/users/me` | Autenticado | Ver mi perfil |
| `PUT` | `/api/v1/users/me` | Autenticado | Actualizar nombre, apellido, teléfono y foto; cambiar el teléfono exige `currentPassword` |
| `PUT` | `/api/v1/users/me/role` | Autenticado | Cambiar entre inquilino y propietario (`role`: `ROLE_TENANT` o `ROLE_OWNER`). No aplica a administradores ni permite volverse administrador; el token actual sigue valiendo |
| `PUT` | `/api/v1/users/me/password` | Autenticado | Cambiar la contraseña (`currentPassword`, `newPassword`); devuelve un token nuevo |

## Habitaciones (publicaciones)

Una publicación es un cuarto, minidepartamento, departamento o casa entera (`roomType`: `ROOM`, `MINI_APARTMENT`,
`APARTMENT`, `HOUSE`) en alquiler o en venta (`operation`: `RENT`, `SALE`).

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| `GET` | `/api/v1/rooms` | Público | Listar publicaciones disponibles con filtros y paginación |
| `POST` | `/api/v1/rooms` | OWNER / ADMIN | Crear publicación (exige fotos de fachada, habitación y baño) |
| `DELETE` | `/api/v1/rooms/{id}` | Dueño de la publicación / ADMIN | Eliminar publicación |
| `GET` | `/api/v1/rooms/{id}` | Público | Detalle, con la galería de fotos y sus categorías |
| `PUT` | `/api/v1/rooms/{id}` | Dueño de la publicación / ADMIN | Actualizar publicación (sin `photos` conserva las actuales) |
| `PATCH` | `/api/v1/rooms/{id}/status` | OWNER / ADMIN | Cambiar estado de la habitación |
| `GET` | `/api/v1/rooms/my-rooms` | OWNER / ADMIN | Habitaciones del propietario autenticado |
| `GET` | `/api/v1/rooms/search` | Público | Búsqueda filtrada y paginada de publicaciones disponibles |

**Filtros de búsqueda:** `city`, `operation`, `roomType`, `minBedrooms`, `minPrice`, `maxPrice` (renta mensual;
con `operation=SALE` se comparan con el precio de venta), `privateBathroom`, `offersWifi`, `acceptsPets`, `minRating`.

**Reglas al publicar:**

- Alquiler: `pricePerMonth` > 0 y `depositPrice` ≥ 0. Venta: `salePrice` > 0 (la renta y el depósito se descartan).
- Un `ROOM` (cuarto) solo se publica en alquiler.
- `photos`: de 3 a 8 fotos `{ url, category }` con al menos `FACADE`, `ROOM` y `BATHROOM`. `url` debe ser
  `data:image/…`, `http(s)://…` o una imagen del propio sitio (`/images/…`); máximo ~2 MB por foto.
- Las publicaciones en venta no se reservan: `POST /bookings` devuelve 400 y se usa `/visit-requests`.

## Visitas (publicaciones en venta)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| `POST` | `/api/v1/visit-requests` | Autenticado | Pedir una visita (`roomId`, `preferredDate`, `preferredTime?`, `contactPhone?`, `message?`) |
| `GET` | `/api/v1/visit-requests/mine` | Autenticado | Mis pedidos de visita (el teléfono del propietario solo aparece si la visita está confirmada) |
| `GET` | `/api/v1/visit-requests/owner` | OWNER / ADMIN | Pedidos recibidos en mis publicaciones |
| `PATCH` | `/api/v1/visit-requests/{id}/status` | Propietario o interesado | `{ status, note? }`: el propietario confirma (`CONFIRMED`) o declina (`DECLINED`); cualquiera de los dos cancela (`CANCELLED`) |

Un interesado solo puede tener un pedido abierto por publicación (409 si repite) y no puede pedir visita a su
propia publicación.

## Propiedades

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| `POST` | `/api/v1/properties` | OWNER / ADMIN | Crear propiedad |
| `DELETE` | `/api/v1/properties/{id}` | OWNER / ADMIN | Eliminar propiedad |
| `GET` | `/api/v1/properties/{id}` | Público | Obtener propiedad por ID |
| `GET` | `/api/v1/properties/my-properties` | OWNER / ADMIN | Listar mis propiedades |

## Reservas

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| `POST` | `/api/v1/bookings` | TENANT / ADMIN | Solicitar reserva |
| `GET` | `/api/v1/bookings/{id}` | Autenticado | Obtener detalle de reserva |
| `PATCH` | `/api/v1/bookings/{id}/status` | OWNER / ADMIN | Aprobar o rechazar reserva |
| `GET` | `/api/v1/bookings/my-bookings` | TENANT / ADMIN | Listar mis reservas (Inquilino) |
| `GET` | `/api/v1/bookings/owner-requests` | OWNER / ADMIN | Listar solicitudes recibidas (Propietario) |

## Pagos (Mercado Pago)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| `POST` | `/api/v1/payments/checkout/bookings/{reservationId}` | Autenticado | Iniciar el pago de una reserva aprobada (primer mes + depósito) |
| `POST` | `/api/v1/payments/checkout/rooms/{roomId}/publication` | Autenticado | Iniciar el pago de la tarifa de publicación de un cuarto |
| `GET` | `/api/v1/payments/mercadopago/confirm` | Autenticado | Confirmar un pago al volver de Checkout Pro |
| `POST` | `/api/v1/payments/mercadopago/webhook` | Público | Webhook de notificaciones de Mercado Pago |

## Reseñas

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| `POST` | `/api/v1/reviews` | TENANT / ADMIN | Crear reseña |
| `GET` | `/api/v1/reviews/room/{roomId}` | Público | Obtener reseñas de una habitación |

## Notificaciones

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| `GET` | `/api/v1/notifications` | Autenticado | Listar mis notificaciones (más recientes primero) |
| `PATCH` | `/api/v1/notifications/{id}/read` | Autenticado | Marcar una notificación como leída |
| `PATCH` | `/api/v1/notifications/read-all` | Autenticado | Marcar todas mis notificaciones como leídas |
| `GET` | `/api/v1/notifications/unread-count` | Autenticado | Cantidad de notificaciones sin leer |

## Administración

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| `GET` | `/api/v1/admin/payments/gateway` | ADMIN | Estado de la pasarela de pagos (Mercado Pago): cuenta, medios, URLs y cobros por reembolsar |
| `GET` | `/api/v1/admin/rooms` | ADMIN | Obtener todas las habitaciones (para gestión de administrador) |
| `DELETE` | `/api/v1/admin/rooms/{id}` | ADMIN | Eliminar anuncio de habitación permanentemente (Administrador) |
| `PUT` | `/api/v1/admin/rooms/{id}` | ADMIN | Actualizar anuncio de habitación (Administrador) |
| `PATCH` | `/api/v1/admin/rooms/{id}/approve` | ADMIN | Aprobar anuncio de habitación y habilitarlo al público (409 si la tarifa de publicación no está pagada) |
| `PATCH` | `/api/v1/admin/rooms/{id}/location` | ADMIN | Actualizar manualmente la ubicación de una habitación (Administrador) |
| `PATCH` | `/api/v1/admin/rooms/{id}/reject` | ADMIN | Rechazar anuncio de habitación |
| `GET` | `/api/v1/admin/rooms/pending` | ADMIN | Obtener anuncios de habitaciones pendientes de aprobación |
| `GET` | `/api/v1/admin/stats` | ADMIN | Métricas y estadísticas de la plataforma Roomix Abancay |

## Sistema

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| `GET` | `/` | Público | Root API Endpoint |
| `GET` | `/health` | Público | Health Check Endpoint |

## Notas de seguridad

- El webhook de Mercado Pago es público, pero valida la firma `x-signature` (HMAC-SHA256 con `MP_WEBHOOK_SECRET`)
  y **nunca confía en el cuerpo recibido**: siempre consulta el pago a la API de Mercado Pago.
- Los endpoints de pago verifican que el usuario sea el dueño de la reserva o del cuarto (403 en caso contrario).
- Cada usuario solo puede leer y marcar sus propias notificaciones (404 si la notificación es de otro).
- `RateLimitingFilter` limita peticiones por IP y `LoginAttemptService` bloquea intentos de fuerza bruta en el login.
  `/auth/password/forgot` tiene un límite más estricto (6 por minuto).
- Acceso con Google: el backend verifica el ID token con las claves públicas de Google (firma RS256, emisor
  `accounts.google.com`, audiencia = `GOOGLE_CLIENT_ID`, vigencia) y exige `email_verified`. Vincula la cuenta por
  correo; rechaza cuentas suspendidas o inactivas y no permite crear administradores. Sin `GOOGLE_CLIENT_ID`,
  `POST /auth/google` responde 400 y el botón no aparece.
- Recuperación de contraseña: el código se guarda con hash (BCrypt), vence a los 15 minutos, admite 5 intentos y se
  envía como máximo uno por minuto a cada usuario. Sin SMTP configurado, el código solo aparece en el log del
  servidor (desarrollo); nunca se devuelve en la respuesta.
- CORS: solo los orígenes de `APP_CORS_ALLOWED_ORIGINS` (exactos). Un origen no permitido recibe 403.
- Las respuestas llevan `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'; …` (Swagger UI usa
  una política propia).
- Cambiar o restablecer la contraseña invalida los tokens emitidos antes (`users.password_changed_at`): se cierran
  las sesiones abiertas en otros dispositivos.
