# Lo que solo puede hacer el dueño de las cuentas

Acciones en paneles externos que no se pueden automatizar desde el repositorio. Todo es **gratis**; las reglas
de abajo evitan cualquier cobro. Actualizado el 27 de noviembre de 2026.

## Reglas para no pagar nunca

1. **No registrar tarjeta ni método de pago** en Render, Vercel, Supabase ni Google Cloud.
   - **Render** es el único que podría cobrar en un plan gratis (exceso de ancho de banda o de minutos de
     construcción), y **solo si hay un método de pago**. Sin tarjeta, en vez de cobrar suspende el servicio hasta
     el mes siguiente.
   - Vercel Hobby y Supabase Free no venden uso adicional: al pasar un límite, la función se detiene.
2. **No cambiar de plan** (nada de «Upgrade», «Pro», «Starter» ni pruebas gratuitas que pidan tarjeta).
3. **No crear la base PostgreSQL de Render**: la gratis se borra a los 30 días. La base es Supabase.
4. **Google Cloud:** no activar la facturación. El acceso con Google (OAuth) no la necesita.
5. **Mercado Pago:** usar solo credenciales de **prueba** (cuenta vendedora de prueba). Los pagos de prueba no
   mueven dinero real.
6. **Un solo servicio web gratis en Render.** Las 750 horas gratis al mes alcanzan para uno encendido todo el mes
   (744 h). Con dos, se agotarían y Render los suspendería (sin cobrar, pero quedarían apagados).

## Estado y pendientes por servicio

### Supabase (base de datos) — ✅ creado, con los datos demo cargados el 27/11 (26 publicaciones, cuentas `@roomix.test` / `Demo12345!`)
- [ ] Si pasan **7 días sin uso**, Supabase pausa el proyecto: en su panel, **Restore project**.
- [ ] Opcional: **Project Settings → Data API** → desactivar la API pública (RoomiGo no la usa; la migración V10
  ya bloquea las tablas).

### Render (backend) — ✅ publicado en `https://roomigo-api.onrender.com`
- [ ] Cuando el frontend tenga dominio: en **Environment**, `APP_CORS_ALLOWED_ORIGINS` =
  `https://<dominio>.vercel.app,http://localhost:4200` y `MP_BACK_URL_BASE` = `https://<dominio>.vercel.app`.
- [ ] Pagos: `MP_WEBHOOK_URL` = `https://roomigo-api.onrender.com/api/v1/payments/mercadopago/webhook`
  (y `MP_ACCESS_TOKEN` / `MP_WEBHOOK_SECRET` si se dejaron vacíos).
- [ ] Opcional, correo de recuperación de contraseña: `SPRING_MAIL_USERNAME` (una cuenta Gmail) y
  `SPRING_MAIL_PASSWORD` (una **contraseña de aplicación**: Cuenta de Google → Seguridad → Verificación en dos
  pasos → Contraseñas de aplicaciones). Sin esto, el código solo aparece en los **Logs** de Render.

### Vercel (frontend) — ⏳ por crear
- [ ] Seguir [`despliegue-vercel.md`](despliegue-vercel.md): cuenta Hobby con GitHub, importar el repo con
  *Root Directory* `frontend`, sin variables.

### Google Cloud Console (acceso con Google) — ✅ cliente creado
- [ ] Agregar el dominio de Vercel en **Orígenes de JavaScript autorizados** del cliente web.
- [ ] **Quién puede entrar con Google:** mientras la app esté en modo *Prueba*, solo los **usuarios de prueba**
  de la lista (*Google Auth Platform → Público*). Para la presentación, agrega los Gmail del docente y del equipo,
  o pulsa **Publicar aplicación** (con los permisos básicos de nombre, correo y foto no exige verificación de
  Google y sigue siendo gratis).

### Mercado Pago (pagos de prueba)
- [ ] En **Tus integraciones → tu aplicación → Webhooks**: URL
  `https://roomigo-api.onrender.com/api/v1/payments/mercadopago/webhook`, evento **Pagos**.
- [ ] Más adelante: crear una aplicación propia de RoomiGo (separada de la de práctica).

### Google: calidad, SEO y visitas — guía en [`analitica-google.md`](analitica-google.md)
- [ ] **PageSpeed Insights:** medir el dominio publicado antes y después de subir las mejoras. Si la API responde
  429, crear una **clave de API** gratis (Google Cloud → «PageSpeed Insights API»; sin facturación).
- [ ] **Search Console:** propiedad «Prefijo de URL» con el dominio de Vercel, verificar con el **archivo HTML**,
  generar y enviar `sitemap.xml`, solicitar indexación de inicio, búsqueda y fichas.
- [ ] **Google Analytics 4:** crear la propiedad (zona Perú, moneda PEN), flujo web con el dominio y pasar el
  **ID de medición** `G-…` para `frontend/src/app/core/analytics.config.ts`; marcar `generate_lead` y `sign_up` como
  eventos clave; vincular Search Console.
- [ ] Opcional: tablero en **Looker Studio** con GA4 + Search Console para la presentación.

### Opcional: que el backend no se duerma
El plan gratis duerme el backend tras 15 minutos sin visitas y la primera visita tarda varios minutos. Para
evitarlo, un servicio gratuito de «ping»:
- [ ] Crear cuenta gratis en <https://cron-job.org> (no pide tarjeta) y un trabajo `GET
  https://roomigo-api.onrender.com/health` **cada 10 minutos**.
- Consume horas gratis de Render todo el mes (744 de 750), por eso vale **solo con un servicio web**
  (regla 6). Si no se usa, basta abrir `/health` unos minutos antes de cada demo.
