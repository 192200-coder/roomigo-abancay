# Lo que solo puede hacer el dueño de las cuentas

Acciones en paneles externos que no se pueden automatizar desde el repositorio. Todo es **gratis**; las reglas
de abajo evitan cualquier cobro. Actualizado el 30 de noviembre de 2026.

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

1. [ ] **Search Console, el 1/12** (el cupo de «Solicitar indexación» se agotó el 30/11 y se renueva cada día):
   - El 30/11, «Probar URL publicada» del inicio salió **«La página se puede indexar»**, con los inmuebles en la
     captura y la canónica declarada. Ya no falta nada en el sitio; solo pedir la indexación y esperar.
   - **Inspección de URLs** → `https://roomigo-abancay-4u1s.vercel.app/` → **Solicitar indexación**. Si queda cupo,
     repite con `/buscar` y `/inmueble/5`. Si dice «inténtalo más tarde», espera unas horas, no un día entero.
   - **Sitemaps:** si aún no lo hiciste, vuelve a enviar `sitemap.xml` (no lo borres: misma dirección, 32 URLs). Si
     sigue la fila `/` enviada por error, bórrala (clic en la fila → **⋮** → **Eliminar sitemap**).
   - Google puede tardar desde días hasta un par de semanas en indexar un sitio nuevo en `vercel.app`.
2. [ ] **Avisar a Roi** (y al resto del equipo):
   - Que haga `git switch main && git pull` antes de seguir, y que **lea [`CONTRIBUTING.md`](../CONTRIBUTING.md)**:
     ramas + pull request, nunca `git push --force` a `main`.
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

> **Empezar aquí (5/12, tarde): fase 3, opción A en producción (PR #30)**: el inicio se prerenderiza; verificado
> en producción. Con la red y la CPU limitadas (Edge real) la portada aparece a ~3,9 s frente a ~6,2 s sin
> prerender. PSI dio inicio 97 con servidor rápido y 84–86 con lento, pero luego falló casi siempre
> (`FAILED_DOCUMENT_REQUEST`) en casi todas las corridas: **revisar el Firewall de Vercel y la inspección de URL de
> Search Console** (si Google no puede bajar la página, también se afecta la indexación). La hidratación incremental
> se probó y no mejoró (rama `perf/hidratacion-incremental`, sin fusionar). Lo que queda: medir en PSI o en un
> teléfono real antes de optimizar más, y decidir la opción B. Detalle en el [plan](plan-rendimiento-movil.md), «Comparación con la
> red y la CPU limitadas».
> PageSpeed móvil hoy: inicio 93, búsqueda 88, ficha 88 (tras el #26); agentes 100. La caché de la API en Vercel
> (PR #28) ya está en producción.
>
> **Prioridad (al cierre del 5/12):** el [plan de rendimiento en celulares](plan-rendimiento-movil.md). Las fases 1
> y 2 están hechas (PR #9–#20). Carga inicial 999,8 → 748 kB. PageSpeed móvil: inicio ~80 (varía entre 68 y 93 por el
> carrusel al azar), búsqueda ~87, ficha ~88. **Empezar por**, en este orden:
> 1. ~~**Carrusel del inicio**~~: hecho en el PR #22 (portada fija con precarga). El inicio volvió a 92, con LCP 3,1 s.
> 2. ~~**Descartar `estilos-diferidos.css`**~~: ya no hace falta, porque el inicio volvió a 90+ con la hoja diferida.
> 3. Hallazgos de PageSpeed del 5/12: hechos las imágenes del carrusel, el reflujo forzado y `width`/`height` (PR #26
>    y #27), y `llms.txt` y el manifiesto ARD (PR #23 y #24). Inicio 93, búsqueda 88, ficha 88. Quedan, según el plan
>    («Pendientes tras la parte 2»): caché de `/images` y `/figma`, 110–150 ms de CSS bloqueante y JS sin usar.
> 4. Fase 3: punto 9 (caché de la API en Vercel) hecho en el PR #28; punto 8 (prerender) ensayado, ver arriba.
>
> Al medir, anotar el `benchmarkIndex` de cada corrida (ver la tabla «Seguimiento» del plan).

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
5. Opcional: adaptar el **rediseño del modal de acceso** de Roi a nuestro flujo (sin OTP ni Supabase Auth).
6. Opcional: verificación de correo **opcional** como `V11__…`, enviando el código con Brevo (ya integrado).
7. Opcional: prerenderizar las páginas públicas para que el HTML inicial ya traiga contenido (hoy Google lo ve tras
   ejecutar JavaScript, que es suficiente para indexar).
8. ✅ **Sesión en cookie `HttpOnly` (30/11):** `roomigo_session` (`Secure`, `SameSite=Lax`, `Path=/api`) la emiten el
   ingreso, el registro, Google y el cambio de contraseña; `POST /api/v1/auth/logout` la borra. Con la cookie, las
   escrituras exigen `X-Requested-With` (CSRF). El `Bearer` sigue valiendo para Swagger y `scripts/datos-demo.mjs`.
   Al desplegar, las sesiones abiertas se cierran una vez (guardaban el token en `localStorage`). Regla 10 de
   [`CONTRIBUTING.md`](../CONTRIBUTING.md).
