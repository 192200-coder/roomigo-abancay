# Lo que solo puede hacer el dueño de las cuentas

Acciones en paneles externos que no se pueden automatizar desde el repositorio. Todo es **gratis**; las reglas
de abajo evitan cualquier cobro. Actualizado el 5 de diciembre de 2026.

## Reglas para no pagar nunca

1. **No registrar tarjeta ni método de pago** en Render, Vercel, Supabase, GitHub ni Google Cloud.
   - **Render** es el único que podría cobrar en un plan gratis (exceso de ancho de banda o de minutos de
     construcción), y **solo si hay un método de pago**. Sin tarjeta, en vez de cobrar suspende el servicio hasta
     el mes siguiente.
   - Vercel Hobby y Supabase Free no venden uso adicional: al pasar un límite, la función se detiene.
2. **No cambiar de plan** (nada de «Upgrade», «Pro», «Starter» ni pruebas gratuitas que pidan tarjeta).
3. **No crear la base PostgreSQL de Render**: la gratis se borra a los 30 días. La base es Supabase.
4. **Google Cloud:** no activar la facturación. El acceso con Google (OAuth) y la clave de PageSpeed no la necesitan.
5. **Mercado Pago:** usar solo credenciales de **prueba** (cuenta vendedora de prueba). Los pagos de prueba no
   mueven dinero real.
6. **Un solo servicio web gratis en Render.** Las 750 horas gratis al mes alcanzan para uno encendido todo el mes
   (744 h). Con dos, se agotarían y Render los suspendería (sin cobrar, pero quedarían apagados).
7. **El repositorio debe seguir público** mientras exista el flujo «Mantener despierto el backend»: GitHub Actions
   es gratis sin límite en repositorios públicos. Si algún día pasa a privado, desactiva ese flujo (pestaña
   **Actions** → el flujo → **⋯ → Disable workflow**).

## Para hacer primero (orden sugerido)

1. [ ] **Search Console** (el cupo de «Solicitar indexación» se renueva cada día):
   - El 30/11, «Probar URL publicada» del inicio salió **«La página se puede indexar»**, con los inmuebles en la
     captura y la canónica declarada. Ya no falta nada en el sitio; solo pedir la indexación y esperar.
   - **Inspección de URLs** → `https://roomigo-abancay-4u1s.vercel.app/` → **Solicitar indexación**. Si queda cupo,
     repite con `/buscar` y `/inmueble/5`. Si dice «inténtalo más tarde», espera unas horas, no un día entero.
   - **Sitemaps:** si aún no lo hiciste, vuelve a enviar `sitemap.xml` (no lo borres: misma dirección, 32 URLs). Si
     sigue la fila `/` enviada por error, bórrala (clic en la fila → **⋮** → **Eliminar sitemap**).
   - Google puede tardar desde días hasta un par de semanas en indexar un sitio nuevo en `vercel.app`.
2. [ ] **Avisar a Roi** (y al resto del equipo):
   - Que haga `git switch main && git pull` antes de seguir, y que **lea el [aviso del 5/12](aviso-companero-5dic.md)**
     (qué cambió hasta el PR #39, `npm ci`, migración V11, 12 cuidados nuevos) y
     [`CONTRIBUTING.md`](../CONTRIBUTING.md): ramas + pull request, nunca `git push --force` a `main`.
   - Que **cambie el secreto JWT** de su backend: la clave fija de su rama es pública.
3. [ ] **Decidir si se protege `main`** en GitHub (**Settings → Branches → Add rule** → `main` → *Require a pull
   request before merging* y dejar desmarcado *Allow force pushes*). El 30/11 se decidió esperar. Mientras tanto, el
   check «Verificar reglas de producción» avisa por correo si un push rompe algo, pero **no lo impide**.
4. [ ] **GA4:** marcar `generate_lead` y `sign_up` como eventos clave y vincular Search Console (abajo).

## Estado y pendientes por servicio

### GitHub (repositorio) — ✅ público, con el sitio en el campo «Website» (30/11)
- ✅ Flujo `.github/workflows/pruebas.yml` (1/12): en cada pull request y en cada push a `main` corre las pruebas del
  backend (`mvnw test`, H2 en memoria) y del frontend (`ng build` + `ng test`). En rojo = no fusionar. Al proteger
  `main`, marcar *Require status checks to pass* con «Backend (Spring Boot)», «Frontend (Angular)» y «reglas».
- ✅ Flujo `.github/workflows/verificar-reglas.yml`: en cada push y pull request revisa las reglas de
  `CONTRIBUTING.md` (backend de Vercel, robots, sitemap, GA4, migraciones aplicadas, secretos). En rojo = no fusionar.
- ✅ Flujo `.github/workflows/mantener-despierto.yml`: cada 10 min consulta `/health` y una publicación
  (`/api/v1/rooms?page=0&size=1`), así Render no se duerme y Supabase no se pausa. Costo 0 (repo público).
- [ ] Si GitHub lo desactiva tras 60 días sin actividad en el repo: **Actions** → el flujo → **Enable workflow**.
- [ ] Para probarlo a mano: **Actions** → «Mantener despierto el backend» → **Run workflow**.

### Ping principal: cron-job.org — ✅ activo desde el 30/11
- ✅ Cronjob «Roomigo»: `https://roomigo-api.onrender.com/health` cada **10 minutos** (responde 200 en ~1 s).
  GitHub Actions solo lanzaba su ping cada 5–10 h: el que de verdad mantiene despierto el backend es este.
- Junto con GitHub no gasta más horas de Render: el servicio cuenta horas por estar encendido, no por visitas
  (744 de 750 al mes). Por eso vale **solo con un servicio web** (regla 6).

### Supabase (base de datos) — ✅ creado, con los datos demo cargados el 27/11 (26 publicaciones, cuentas `@roomix.test` / `Demo12345!`)
- [ ] Si alguna vez aparece pausado (7 días sin uso; el ping debería evitarlo): en su panel, **Restore project**.
- [ ] Opcional: **Project Settings → Data API** → desactivar la API pública (RoomiGo no la usa; la migración V10
  ya bloquea las tablas).

### Render (backend) — ✅ publicado en `https://roomigo-api.onrender.com`
- ✅ `APP_CORS_ALLOWED_ORIGINS` acepta `https://roomigo-abancay-4u1s.vercel.app` (comprobado el 28/11).
- [ ] Revisar en **Environment** que `MP_BACK_URL_BASE` = `https://roomigo-abancay-4u1s.vercel.app` (es adonde
  vuelve el usuario después de pagar).
- [ ] Pagos: `MP_WEBHOOK_URL` = `https://roomigo-api.onrender.com/api/v1/payments/mercadopago/webhook`
  (y `MP_ACCESS_TOKEN` / `MP_WEBHOOK_SECRET` si se dejaron vacíos).
- [ ] Opcional, correo de recuperación de contraseña: Render gratuito **bloquea SMTP**, así que conviene **Brevo**
  (gratis, 300 correos/día, sin tarjeta): crear cuenta, verificar un remitente y poner en Render
  `BREVO_API_KEY` y `BREVO_SENDER_EMAIL`. Sin esto, el código solo aparece en los **Logs** de Render.

### Vercel (frontend) — ✅ publicado en `https://roomigo-abancay-4u1s.vercel.app`
- ✅ El proyecto duplicado `roomigo-abancay` quedó pausado el 28/11. El que se usa es **`roomigo-abancay-4u1s`**:
  no pausarlo ni borrarlo. Cuando todo esté estable, el duplicado se puede borrar (Settings → **Delete Project**).
- Los despliegues **Preview** de otras ramas no tocan el sitio publicado: solo `main` llega a producción.

### Google Cloud Console (acceso con Google) — ✅ cliente creado
- [ ] Comprobar que `https://roomigo-abancay-4u1s.vercel.app` está en **Orígenes de JavaScript autorizados** del
  cliente web (prueba: en el sitio publicado, «Continuar con Google» debe abrir la ventana sin error
  `origin_mismatch`).
- [ ] **Quién puede entrar con Google:** mientras la app esté en modo *Prueba*, solo los **usuarios de prueba**
  de la lista (*Google Auth Platform → Público*). Para la presentación, agrega los Gmail del docente y del equipo,
  o pulsa **Publicar aplicación** (con los permisos básicos de nombre, correo y foto no exige verificación de
  Google y sigue siendo gratis).

### Mercado Pago (pagos de prueba)
- [ ] En **Tus integraciones → tu aplicación → Webhooks**: URL
  `https://roomigo-api.onrender.com/api/v1/payments/mercadopago/webhook`, evento **Pagos**.
- [ ] Más adelante: crear una aplicación propia de RoomiGo (separada de la de práctica).

### Google: calidad, SEO y visitas — guía en [`analitica-google.md`](analitica-google.md)
- [x] **PageSpeed Insights:** medido antes y después el 28/11 (`docs/auditoria/pagespeed-comparacion.md`); capturas
  finales tomadas.
- [x] **Search Console:** verificado y `sitemap.xml` enviado el 28/11. El inicio quedó «Rastreada: actualmente sin
  indexar». **Causa encontrada y corregida el 30/11** (`b1f3ab8`): `robots.txt` bloqueaba `/api/`, así que Google
  veía las fichas vacías y con canónica `/buscar`; además faltaban enlaces `<a href>`. La prueba en tiempo real ya
  da «La página se puede indexar». Pendiente: punto 1 de «Para hacer primero».
- [ ] Opcional: dar acceso de solo lectura al docente en Search Console → **Ajustes → Usuarios y permisos →
  Añadir usuario** (permiso **Restringido**).
- [x] **Google Analytics 4:** activo con `G-BFCD3G3GD4` y comprobado el 28/11.
- [ ] En GA4: **Administrar → Eventos** → marcar `generate_lead` y `sign_up` como **eventos clave** cuando
  aparezcan (24–48 h después de usarlos), y quitar la estrella a `close_convert_lead` / `qualify_lead` (opcional).
- [ ] En GA4: **Administrar → Vínculos de productos → Search Console** → elegir la propiedad de RoomiGo.
- [ ] Tag Manager (`GTM-PP8ZDBK6`) no se usa: se puede dejar o borrar, no afecta.
- [ ] Opcional: tablero en **Looker Studio** con GA4 + Search Console para la presentación.

## Próxima sesión (trabajo de código)

> **Empezar aquí (cierre del 9/12):** `main` incluye #60 (opiniones), #61 («Concluir» del propietario) y el modal
> de acceso de Roi adaptado. No quedan pendientes de código urgentes. Lo que sigue depende del dueño: la lista
> «Para hacer primero» de arriba (Search Console, aviso a Roi, proteger `main`, GA4), medir PageSpeed y probar en
> producción calificar y concluir con una reserva pagada real.

### 1. Opiniones y calificaciones — revisado y decidido el 9/12 (rama `feat/opiniones-revision`)

Decisiones del dueño (9/12):
- Se califica una reserva **Concluida**, o **Confirmada cuya fecha de inicio ya llegó** (hora de Lima). Antes de mudarse, no.
- Las tarjetas del inicio y de `/buscar` muestran «★ 4.5 (3)» o «Nuevo». **Sin** `AggregateRating` (beneficio SEO incierto).
- El propietario **no** responde opiniones por ahora.
- En público el autor sale como nombre + inicial del apellido («Flor Q.»); el admin sigue viendo el nombre completo.

Corregido en la misma rama:
- «Calificar» solo aparece cuando se puede (`canReview` en `GET /bookings/my-bookings`). Si ya calificó, se ve «★★★★☆ Ya calificaste esta estadía», o «El administrador retiró tu opinión».
- Antes de la fecha de inicio: «Podrás calificar desde el inicio de tu estadía (dd/mm/aaaa)».
- El comentario es obligatorio y admite hasta 1000 caracteres, también en el backend. El modal muestra un contador.
- Las reservas Canceladas y Concluidas ya no se muestran como «Rechazada» (paneles del inquilino y del propietario).
- Ya estaba bien: retirar una opinión recalcula el promedio de la ficha.

Hecho después (9/12, rama `feat/concluir-reserva`): el propietario tiene el botón **«Concluir»** en «Solicitudes», con
confirmación en línea. Aparece si la reserva está aprobada, el pago está acreditado y la estadía ya empezó (`canComplete`).
Al concluir, el cuarto alquilado vuelve a estar disponible y el inquilino recibe el aviso `BOOKING_COMPLETED`, que lo
invita a calificar o le agradece si ya lo hizo.

### Archivado por el dueño: correo de recuperación de contraseña (Brevo)

El dueño lo dejó para más adelante (8/12): no proponerlo hasta que lo pida. El flujo `forgot` existe, pero en
producción el correo no sale porque falta configurar `BREVO_API_KEY` y `BREVO_SENDER_EMAIL` en Render. Cuando se
retome:
- Probar de punta a punta que llega el correo.
- Hacer más visible «¿Olvidaste tu contraseña?» (también en `/ingresar`).
- Revisar el caso de las cuentas creadas con Google y el texto que se muestra si el envío falla.

### Resuelto el 8/12 (como referencia)

- #54: borde azul completo en la cabecera del informe PDF.
- #55: el admin ya no ve el aviso de «Inquilino» al pulsar «Publicar inmueble»; va a su panel.
- #56: enlace «Ver publicación completa» en el modal, que lleva a `/inmueble/:id`.
- #57: «Mis publicaciones» cuenta publicaciones (`Room`), no direcciones.
- #58: las direcciones sin publicaciones se pueden reutilizar («Publicar aquí») o quitar («Quitar dirección»).
  El backend responde 409 si la dirección aún tiene publicaciones, porque `Property.rooms` va en cascada.

### Pendientes de código, por prioridad

1. **Medir PageSpeed tras el PR #39** desde la web (pagespeed.web.dev; la API de PSI falla a rachas con
   `net::ERR_CONNECTION_FAILED` hacia `*.vercel.app`). Anotar la mediana de 3 y el `benchmarkIndex` en la tabla
   «Seguimiento» del [plan](plan-rendimiento-movil.md). Referencia antes del #39: inicio 97.
2. **Pospuesto por decisión del dueño — cuenta real de Mercado Pago.** En Render, `MP_ACCESS_TOKEN` y
   `MP_WEBHOOK_SECRET` de la aplicación real; reiniciar y comprobar que *Admin → Pasarela de pagos* diga «Cuenta
   real». No hace falta tocar código. Ver la regla 5 de arriba: hasta entonces, solo credenciales de prueba.
3. Opcional, riesgo medio — **JS sin usar (~68 KiB)** en el trozo principal: casi todo es `App` (`app.ts`, ~2000
   líneas), que concentra la lógica de paneles y modales. Bajarlo exige repartir esa lógica en servicios o
   componentes diferidos; no compensa mientras el inicio siga en 97.
4. ~~Adaptar el rediseño del modal de acceso de Roi~~: hecho el 9/12 (rama `feat/modal-acceso-roi`). `<dialog>`
   nativo (hoja inferior en el celular), campos con ícono, tarjetas de rol, prefijo +51 y guía de contraseña. Se
   conservó el inicio de sesión dentro del modal; no entraron el código por correo, Supabase ni la lista cerrada de
   dominios, y el teléfono sigue siendo opcional. De paso: un login o registro fallido dejaba el botón en
   «Conectando…» sin mostrar el error (faltaba `markForCheck`, la app no usa zone.js), y los avisos ahora son un
   `popover` para verse encima del diálogo.
5. Opcional: verificación de correo **opcional** como `V15__…` (V13 es «conservar pagos al eliminar» y V14 «gestión de usuarios y bitácora»), enviando el código con Brevo (ya integrado).

### Decidido o archivado (no retomar sin que el equipo lo pida)

- **Prerender de `/buscar` y las fichas (opción B)** y **SSR en cada visita (opción C)**: archivadas el 5/12.
- **Hidratación incremental:** probada y descartada (rama `perf/hidratacion-incremental`, sin fusionar).
- **Recomprimir las fotos estáticas del sitio:** probado el 5/12 con `sharp`: −2 % sin perder calidad, −10 % con
  pérdida visible. Ya están bien comprimidas; lo que marca Lighthouse en «entrega de imágenes» es sobre todo la
  densidad de pantalla del celular que simula (1,75×), no peso de más.
- **CSS crítico en línea (`inlineCritical`)**: sigue apagado porque carga el resto con un `onload` en línea que la
  CSP bloquea.

### Hecho el 5/12 (PR #39: mejoras de PageSpeed)

- **Caché de un año para las fotos estáticas:** el `srcset` pide las WebP con `?v=<huella>` (la arma
  `scripts/optimizar-imagenes.mjs` en `imagenes-responsivas.generated.ts`) y `vercel.json` responde `immutable` a
  `/images/*.webp` con `?v`. Sin `?v` siguen los 7 días. Los SVG de `/figma` (menos de 1 kB cada uno) se quedan en
  7 días.
- **Menos CSS que frena el primer pintado:** `leaflet.css` salió de la hoja global (42 → 31 kB; 6,9 kB comprimida) y
  llega con el mapa (`LeafletStylesComponent`).
- **Precarga de la portada quitada de `index.html`:** el inicio prerenderizado ya trae la `<img>` con
  `fetchpriority="high"`; su hash salió de la CSP.
- **Fotos subidas poco comprimidas:** si una foto ya es más angosta que el ancho pedido, la API la recodifica a JPEG
  cuando así pesa al menos un 10 % menos. Si no baja (fotos con mucho detalle, como la del inmueble 29: 158 kB, y
  recomprimida 166 kB), se sirve la original.

### Historial

Estado al cierre del 5/12: `main` = `origin/main`, desplegado en Vercel y Render, pruebas en verde y check de reglas en
verde. CI comprueba además que la fuente de íconos recortada esté al día (`node scripts/recortar-iconos.mjs --check`).

Estado al cierre del 4/12: `main` = `origin/main`, desplegado en Vercel y Render, pruebas en verde (backend 80,
frontend 18) y check de reglas en verde. CI guarda en caché la distribución de Maven y, si Maven Central responde
429, usa el Maven de la imagen de GitHub.

Estado al cierre del 30/11: `main` = `origin/main`, desplegado en Vercel y Render, pruebas en verde (backend 68,
frontend 9) y check de reglas en verde.

1. ✅ **Integraciones de `develop-Roger`** (28/11 y 30/11, tras el force-push): ver
   [`integracion-develop-roger.md`](integracion-develop-roger.md). Entró el mapa con GPS, la navegación y los paneles
   móviles, y Brevo; quedó fuera lo que rompía producción.
2. ✅ **Indexación:** Google ya renderiza las fichas (`robots.txt`, reintentos, estado «Cargando», enlaces reales,
   sitemap de 32 URLs). Reglas para no romperlo: [`CONTRIBUTING.md`](../CONTRIBUTING.md).
3. ✅ (3/12, falta el estado «Indexada» cuando llegue) Actualizar la tabla de la actividad 2 (`docs/auditoria/informe-laboratorio.md`) con lo que muestre Search
   Console (capturas del 30/11: prueba en tiempo real «se puede indexar»; luego, el estado «Indexada» cuando llegue).
4. ✅ **Peso del frontend (30/11):** la carga inicial bajó de 1,37 MB a 977 kB (transferencia 250 → 201 kB), dentro
   del presupuesto de 1 MB. Los paneles, la cuenta, favoritos e ingreso se descargan al entrar (`@defer` en
   `app.html`) y los modales cuando el navegador queda libre. El catálogo recibe `App` por el token
   `core/app-ref.ts`: si un componente que usa `App` en su plantilla también lo importan vistas diferidas, debe
   hacer lo mismo, o la app arranca en blanco (NG0919). Medido de nuevo el 3/12: inicio en móvil 82 → 90
   ([`pagespeed-3dic.md`](auditoria/pagespeed-3dic.md)).
5. ✅ **Sesión en cookie `HttpOnly` (30/11):** `roomigo_session` (`Secure`, `SameSite=Lax`, `Path=/api`) la emiten el
   ingreso, el registro, Google y el cambio de contraseña; `POST /api/v1/auth/logout` la borra. Con la cookie, las
   escrituras exigen `X-Requested-With` (CSRF). El `Bearer` sigue valiendo para Swagger y `scripts/datos-demo.mjs`.
   Al desplegar, las sesiones abiertas se cierran una vez (guardaban el token en `localStorage`). Regla 10 de
   [`CONTRIBUTING.md`](../CONTRIBUTING.md).
