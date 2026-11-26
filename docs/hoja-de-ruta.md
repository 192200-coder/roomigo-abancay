# Hoja de ruta

Estado al 26 de noviembre de 2026. Qué está hecho, qué sigue y en qué orden.

## ✅ Completado

| Fase | Resultado |
|---|---|
| 1. Cimientos | Flyway (V1–V4; hoy V1–V7), PostgreSQL en Docker, `api/.env`, Swagger corregido |
| 2. Reserva por meses | Fecha de inicio + N meses (1–12); total = renta × meses + depósito |
| 3. Mercado Pago | Checkout Pro real: pago inicial (1.er mes + depósito) y tarifa de publicación; webhook firmado; verificado en sandbox |
| 4. Notificaciones | Avisos por eventos y campana en el navbar; se corrigió el aviso de error repetido (`/rooms/my-rooms` no existía) |
| Documentación | `docs/` técnico + entregables en Word/PDF (informe y manual de usuario) |
| Publicación | Repo propio, scripts `iniciar.ps1` / `detener.ps1` y datos demo (`scripts/datos-demo.mjs`) |
| 5. Casas, venta y segmentación | Tipos por público (Cuarto · Minidepartamento · Departamento · Casa entera), alquiler o venta, pedidos de visita en lugar de reserva, filtros e insignias (V5–V7) |
| Fotos obligatorias | Fachada + habitación + baño validadas en backend y frontend (máx. 8, comprimidas en el navegador), galería en la ficha |
| Perfil y recuperación de contraseña | Página `/cuenta` con datos en el servidor (`/users/me`), revisión antes de guardar y contraseña para cambiar el teléfono; recuperación por código desde el backend (V8); al cambiar la contraseña se cierran las demás sesiones (observación 1 y Fase 6.1) |
| 6. Seguridad | CORS con orígenes exactos por entorno, CSP estricta en la API, Swagger y Vercel (`script-src` sin `unsafe-inline`), `X-Forwarded-For` solo detrás de un proxy de confianza |
| Fotos al editar | El formulario «Editar» carga la galería: cambiar categorías, elegir la portada, quitar y agregar fotos; acceso con Google oculto mientras esté desactivado |
| Rutas reales | Cada vista con su dirección (`/buscar`, `/inmueble/:id`, `/inquilino/reservas`…): Atrás / Adelante, recarga y enlaces compartibles; «Mi vivienda y reservas» con vista propia y «Mis reservas» lleva a ella (observaciones 2, 3 y 4) |

## 📝 Observaciones de la revisión del 20 de noviembre

Anotadas por el equipo al probar la Fase 5 con `kevin.tito@roomix.test`. Todas quedaron resueltas el 26 de
noviembre: la 1 con la página de cuenta y las demás con las rutas reales.

| # | Observación | Causa probable | Estado |
|---|---|---|---|
| 1 | La edición del perfil se siente demasiado expuesta. | El modal «Mi perfil» cambia nombre, apellido y teléfono sin pedir confirmación, y solo los guarda en el navegador (`AuthService.updateUserData` → `localStorage`): no existe un endpoint en el backend. Hay que crear `PUT /users/me` y una pantalla de cuenta propia, y pedir la contraseña para cambios sensibles. | ✅ Resuelta: `/cuenta` y `PUT /users/me` |
| 2 | Los botones Atrás / Adelante del navegador no funcionan: no retrocede, y al avanzar la página no cambia. | La app no usa el router de Angular (`app.routes.ts` está vacío): las vistas cambian con señales (`activeTab`) sin actualizar el historial ni la URL. Se soluciona con rutas reales (`/buscar`, `/inmueble/:id`, `/panel/...`), lo que además permite compartir enlaces de una publicación. | ✅ Resuelta |
| 3 | En el panel de inquilino, «Mi vivienda y reservas» no lleva a ningún lado. | Ese botón hace lo mismo que «Resumen» (`tenantFilter = 'ALL'`) y no tiene estado activo: no existe una vista propia de reservas. | ✅ Resuelta: `/inquilino/reservas` |
| 4 | Dudas con el botón «Mis reservas» de la barra superior. | Lleva al panel completo del inquilino (`activeTab = 'my-bookings'`), no a sus reservas. Hay que alinear el nombre con el destino o, mejor, resolverlo junto con el punto 2 (rutas por sección). | ✅ Resuelta: lleva a «Mi vivienda y reservas» |

## ⏭️ Pendiente de seguridad

La Fase 6 quedó hecha el 26 de noviembre. Queda:

1. Configurar SMTP en producción (`SPRING_MAIL_USERNAME` / `SPRING_MAIL_PASSWORD`): sin él, el código de
   recuperación solo aparece en el log del servidor.
2. Opcional: token en cookie `HttpOnly` en lugar de `localStorage` (cambio grande en backend y frontend).

## 🚀 Despliegue desde este repositorio

Vercel y Render siguen conectados a los repositorios anteriores. Para desplegar desde aquí:

1. **Respaldar Supabase** antes del primer despliegue: Flyway registrará la línea base y aplicará V2–V7.
2. **Render:** nuevo servicio Docker apuntando a este repo, *Root Directory* `api`, health check `/health`
   y las variables de `api/.env.example` (con un `APP_JWT_SECRET` nuevo). Además:
   `APP_CORS_ALLOWED_ORIGINS=https://<dominio-de-vercel>` (sin él, el backend rechaza las peticiones del
   frontend: Vercel reenvía el `Origin` del sitio), `APP_TRUST_FORWARDED_FOR=true` y las credenciales SMTP.
3. **Vercel:** importar este repo con *Root Directory* `frontend`; revisar en `frontend/vercel.json` que la URL de
   Render sea la correcta.
4. **Mercado Pago:** crear una aplicación propia de RoomiGo (separada de la de práctica) y configurar su webhook de
   producción.

## 🧹 Deuda técnica menor

- Las fotos se guardan en base64 dentro de la base (`room_images.image_url`): conviene moverlas a un
  almacenamiento de archivos (Supabase Storage o similar) antes de producción.
- La operación (alquiler/venta) no se cambia al editar: hay que crear otra publicación.
- El acceso con Google está oculto (`frontend/src/app/core/features.ts`) porque el backend lo tiene desactivado.
  Para activarlo: configurar OAuth y SMTP, habilitarlo en `AuthServiceImpl`, volver a cargar el script de Google
  Identity en `index.html` y agregar `accounts.google.com` a la CSP de `vercel.json`.
- `mock-data.ts` y algunos *fallbacks* del frontend todavía ocultan errores del backend (ya no al editar una
  publicación: `updateRoom` muestra el error real).
- En el panel del propietario, «Resumen» y «Mis inmuebles» muestran la misma vista (`/propietario`): el mismo caso
  que tenía «Mi vivienda y reservas» en el del inquilino.
- `app.ts` concentra demasiada lógica (≈2 600 líneas): dividir por funcionalidad.
- Vulnerabilidades de `npm audit` que requieren evaluar la actualización mayor de Angular CLI.
- El correo del administrador por defecto (`APP_ADMIN_INITIAL_EMAIL`) es personal; conviene uno genérico.
