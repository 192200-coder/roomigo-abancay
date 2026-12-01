# Hoja de ruta

Estado al 26 de noviembre de 2026. Qué está hecho, qué sigue y en qué orden.

> Del 27 al 30 de noviembre: despliegue en Render y Vercel, Google Analytics y Search Console, integración de
> `develop-Roger` e indexación. El estado vigente y lo que sigue están en
> [`pendientes-manuales.md`](pendientes-manuales.md#próxima-sesión-trabajo-de-código).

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

## 🗓️ Plan para la siguiente sesión: revisión del 26 de noviembre

Observaciones del equipo al probar la versión con rutas, cuenta y seguridad. Junto a cada una, la causa encontrada
en el código y la propuesta.

| # | Observación | Causa | Propuesta | Estado |
|---|---|---|---|---|
| 1 | En Configuración, el tema cambia sin pasar por «Guardar preferencias»: ¿hace falta el botón? | El tema ya se aplica al instante (`setTheme`); el botón solo cierra el modal. Además, **el tema no se guarda**: al recargar vuelve a claro. | Acción inmediata y sin botón de guardar: cada opción se aplica y se recuerda sola (`localStorage`), con un aviso breve «Guardado». El pie pasa a «Listo» o desaparece. Agregar la opción «Según el sistema» (`prefers-color-scheme`). | ✅ Resuelta: se guarda solo, opción «Sistema», pie con «Listo» |
| 2 | El modo oscuro rompe el estilo de la interfaz. | Los CSS de los componentes usan **1 428 colores fijos** y solo 91 variables; las 147 reglas oscuras están en `app.css` y no alcanzan a 53 de los 54 archivos de componentes. | Tokens semánticos de color (`--surface`, `--surface-raised`, `--text-strong`, `--text-muted`, `--border`, `--accent`…) definidos para claro y oscuro en `styles.css`; migrar los componentes por tandas (barra y pie → inicio → catálogo y ficha → paneles → modales → cuenta) y quitar las reglas sueltas de `app.css`. Contraste AA y capturas de cada vista en ambos temas con Playwright. Es el punto más grande. | ✅ Resuelta: tokens `--ui-*` en toda la interfaz (≈1 900 colores migrados con un script), sin reglas sueltas; en claro las capturas coinciden píxel a píxel con las de antes |
| 3 | La opción de idioma aparece pero no funciona. | Es un texto fijo («Español (Perú)») sin lógica; no hay infraestructura de traducción y los textos están escritos directamente en ~43 plantillas, en `app.ts` y en los mensajes del backend. | **Decidir antes:** (a) quitar la opción mientras la app sea solo para Abancay, o (b) traducir con un diccionario en tiempo de ejecución (p. ej. Transloco): extraer textos por vista, idiomas es-PE / en (¿quechua?), recordar la elección y traducir también los mensajes del backend. (b) es casi tan grande como el modo oscuro. | ✅ Decidido (a): la opción se quitó; traducir queda para cuando la app salga de Abancay |
| 4 | Implementar el inicio de sesión con Google. | El flujo actual no usa Google: envía un código por correo y lo devuelve en la respuesta (`devCode`), y está desactivado en el backend. | Google Identity Services real: botón oficial → token de Google (ID token) → `POST /auth/google`, que verifica firma, emisor, audiencia (`GOOGLE_CLIENT_ID`) y `email_verified`; crea o vincula la cuenta por correo y emite el JWT de RoomiGo. La primera vez pide elegir inquilino o propietario. Retirar los endpoints `/auth/social/*`, volver a cargar el script de Google y agregar `accounts.google.com` a la CSP. Pruebas con tokens simulados. **Requiere** crear un *OAuth Client ID* (tipo web) en Google Cloud Console con los orígenes `http://localhost:4200` y el dominio de Vercel (no hace falta secreto). | ✅ Resuelta y probada con una cuenta real: botón oficial en `/ingresar` y en el modal, `POST /auth/google` e inquilino por defecto la primera vez. El modo (inquilino ⇄ propietario) se cambia en Configuración (`PUT /users/me/role`) |

Orden acordado: 1 → 3 (se quitó junto con el 1) → 4 → 2.
Decisiones tomadas: quitar el idioma por ahora; al entrar con Google por primera vez se elige inquilino o
propietario; el Client ID lo crea el equipo con la guía de pasos.

## ⏭️ Pendiente de seguridad

La Fase 6 quedó hecha el 26 de noviembre. Queda:

1. Configurar SMTP en producción (`SPRING_MAIL_USERNAME` / `SPRING_MAIL_PASSWORD`): sin él, el código de
   recuperación solo aparece en el log del servidor.
2. Opcional: token en cookie `HttpOnly` en lugar de `localStorage` (cambio grande en backend y frontend).

## 🚀 Despliegue desde este repositorio

El backend se publica en Render con una base **Supabase nueva y propia**: guía paso a paso en
[`despliegue-render.md`](despliegue-render.md) y configuración en [`render.yaml`](../render.yaml) (Blueprint).
Backend publicado el 27 de noviembre en `https://roomigo-api.onrender.com`. El despliegue anterior (Render y Vercel
del compañero) sigue apuntando a sus repositorios y no se toca. Lo que solo puede hacer el dueño de las cuentas,
con las reglas para no pagar nunca: [`pendientes-manuales.md`](pendientes-manuales.md).

Queda para después:

1. **Frontend:** Vercel Hobby, plan en [`despliegue-vercel.md`](despliegue-vercel.md) (`vercel.json` ya apunta a
   `roomigo-api.onrender.com`).
2. **Mercado Pago:** crear una aplicación propia de RoomiGo (separada de la de práctica) y configurar su webhook de
   producción.

## 📈 Calidad, SEO y analítica (laboratorio de PageSpeed y Search Console)

Hecho el 27/11: mejoras de rendimiento, accesibilidad y SEO medidas con Lighthouse
([`auditoria/lighthouse-local.md`](auditoria/lighthouse-local.md)) y Google Analytics 4 con consentimiento, listo para
activar. Guía de PageSpeed Insights, Search Console y GA4: [`analitica-google.md`](analitica-google.md).
Pendiente de diseño: LCP del inicio en móvil (la primera foto del carrusel llega de la API).

## 🧹 Deuda técnica menor

- Las fotos se guardan en base64 dentro de la base (`room_images.image_url`): conviene moverlas a un
  almacenamiento de archivos (Supabase Storage o similar) antes de producción.
- La operación (alquiler/venta) no se cambia al editar: hay que crear otra publicación.
- `mock-data.ts` y algunos *fallbacks* del frontend todavía ocultan errores del backend (ya no al editar una
  publicación: `updateRoom` muestra el error real).
- En el panel del propietario, «Resumen» y «Mis inmuebles» muestran la misma vista (`/propietario`): el mismo caso
  que tenía «Mi vivienda y reservas» en el del inquilino.
- `app.ts` concentra demasiada lógica (≈2 600 líneas): dividir por funcionalidad.
- Vulnerabilidades de `npm audit` que requieren evaluar la actualización mayor de Angular CLI.
- El correo del administrador por defecto (`APP_ADMIN_INITIAL_EMAIL`) es personal; conviene uno genérico.
