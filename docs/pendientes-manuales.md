# Lo que solo puede hacer el dueño de las cuentas

Acciones en paneles externos que no se pueden automatizar desde el repositorio. Todo es **gratis**; las reglas
de abajo evitan cualquier cobro. Actualizado el 28 de noviembre de 2026.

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

1. [ ] **Comprobar que el backend ya no se duerme** (desde el 28/11 lo despierta GitHub cada 10 min, ver abajo):
   en GitHub → pestaña **Actions** → «Mantener despierto el backend», las ejecuciones deben salir en verde.
2. [ ] **Respaldo recomendado:** crear el ping en cron-job.org (abajo). GitHub a veces retrasa las ejecuciones
   programadas; con los dos, el backend no se duerme nunca.
3. [ ] **Search Console, al día siguiente** (el cupo de solicitudes se renueva cada día):
   - **Inspección de URLs** → `https://roomigo-abancay-4u1s.vercel.app/` → **Probar URL publicada** → revisa en
     «Ver página probada → Captura de pantalla» que se vean las publicaciones → **Solicitar indexación**.
   - Repite con `https://roomigo-abancay-4u1s.vercel.app/buscar`.
   - **No hace falta** inspeccionar ni pedir indexación de `sitemap.xml`: el sitemap se gestiona solo desde
     **Indexación → Sitemaps**, y gastar el cupo en él no sirve.
   - En **Sitemaps**, borrar la fila `/` enviada por error (clic en la fila → **⋮** arriba a la derecha →
     **Eliminar sitemap**).
   - Si `sitemap.xml` sigue en «No se ha podido obtener» el **1/12**, eliminarlo y volver a enviar `sitemap.xml`.
4. [ ] **GA4:** marcar `generate_lead` y `sign_up` como eventos clave y vincular Search Console (abajo).

## Estado y pendientes por servicio

### GitHub (repositorio) — ✅ público
- ✅ Flujo `.github/workflows/mantener-despierto.yml`: cada 10 min consulta `/health` y una publicación
  (`/api/v1/rooms?page=0&size=1`), así Render no se duerme y Supabase no se pausa. Costo 0 (repo público).
- [ ] Si GitHub lo desactiva tras 60 días sin actividad en el repo: **Actions** → el flujo → **Enable workflow**.
- [ ] Para probarlo a mano: **Actions** → «Mantener despierto el backend» → **Run workflow**.

### Respaldo del ping: cron-job.org (opcional, recomendado)
- [ ] Crear cuenta gratis en <https://cron-job.org> (no pide tarjeta) → **Create cronjob**:
  URL `https://roomigo-api.onrender.com/health`, cada **10 minutos**, guardar.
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
- [ ] Opcional, correo de recuperación de contraseña: `SPRING_MAIL_USERNAME` (una cuenta Gmail) y
  `SPRING_MAIL_PASSWORD` (una **contraseña de aplicación**: Cuenta de Google → Seguridad → Verificación en dos
  pasos → Contraseñas de aplicaciones). Sin esto, el código solo aparece en los **Logs** de Render.

### Vercel (frontend) — ✅ publicado en `https://roomigo-abancay-4u1s.vercel.app`
- ✅ El proyecto duplicado `roomigo-abancay` quedó pausado el 28/11. El que se usa es **`roomigo-abancay-4u1s`**:
  no pausarlo ni borrarlo. Cuando todo esté estable, el duplicado se puede borrar (Settings → **Delete Project**).
- Los despliegues **Preview** de la rama `develop-Roger` (compañero) no tocan el sitio publicado; se revisan en la
  próxima sesión (abajo).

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
  indexar» (Google lo visitó cuando el backend podía estar dormido). Pendientes del día siguiente: punto 3 de
  «Para hacer primero».
- [ ] Opcional: dar acceso de solo lectura al docente en Search Console → **Ajustes → Usuarios y permisos →
  Añadir usuario** (permiso **Restringido**).
- [x] **Google Analytics 4:** activo con `G-BFCD3G3GD4` y comprobado el 28/11.
- [ ] En GA4: **Administrar → Eventos** → marcar `generate_lead` y `sign_up` como **eventos clave** cuando
  aparezcan (24–48 h después de usarlos), y quitar la estrella a `close_convert_lead` / `qualify_lead` (opcional).
- [ ] En GA4: **Administrar → Vínculos de productos → Search Console** → elegir la propiedad de RoomiGo.
- [ ] Tag Manager (`GTM-PP8ZDBK6`) no se usa: se puede dejar o borrar, no afecta.
- [ ] Opcional: tablero en **Looker Studio** con GA4 + Search Console para la presentación.

## Próxima sesión (trabajo de código)

1. ✅ **Rama `develop-Roger` integrada el 28/11** en `feat/integrar-develop-roger` (sin subir hasta que el dueño lo
   apruebe): entró lo útil (usuarios en el admin, menú de perfil, modal de acceso, errores por campo, sin datos
   falsos) y quedó fuera lo que rompía producción (clave JWT fija, OTP obligatorio sin SMTP, `V10` repetida,
   Supabase Auth de otro proyecto). Detalle y pasos para Roi: [`integracion-develop-roger.md`](integracion-develop-roger.md).
   - [ ] **Avisar a Roi** que cambie el secreto JWT de su backend (su clave fija quedó publicada en la rama).
2. **Que Google vea contenido aunque el backend tarde:** prerenderizar las páginas públicas (inicio, `/buscar`,
   fichas) o mostrar un primer contenido fijo. Mejora la indexación («Rastreada: actualmente sin indexar») y el LCP
   en móvil.
3. ✅ FCP del inicio en móvil revisado el 28/11 con 5 corridas de PageSpeed: mediana **0,91 s** (rendimiento 87,
   LCP 3,9 s, CLS 0); solo 1 de 5 dio 2,4 s. El 2,3 s del «después» fue ruido de una corrida, no un empeoramiento.
4. Actualizar la tabla de la actividad 2 (`docs/auditoria/informe-laboratorio.md`) con lo que muestre Search
   Console para entonces.
