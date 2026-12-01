# Despliegue del frontend en Vercel (plan Hobby, gratis)

Plan para publicar el frontend Angular. El backend ya está en Render (`https://roomigo-api.onrender.com`,
guía en [`despliegue-render.md`](despliegue-render.md)).

## Por qué Vercel Hobby

Comparamos las opciones gratuitas el 27 de noviembre de 2026 con sus condiciones oficiales:

| Opción | ¿Puede cobrar? | Proxy `/api` → Render | Veredicto |
|---|---|---|---|
| **Vercel Hobby** | No: «estás limitado a los topes de uso y no puedes comprar uso adicional»; al pasarte, la función se detiene hasta cumplir 30 días | Sí (`rewrites` en `vercel.json`) | **Elegida**: ya está configurada |
| Cloudflare Pages | Sin datos de cobro en el plan gratis | No: «no puedes hacer proxy a dominios externos» | Obliga a llamar al backend de otro dominio |
| Netlify Free | No se pudo confirmar qué pasa al agotar los créditos | Sí | Descartada por la duda |
| Render (sitio estático) | Puede cobrar ancho de banda **si hay tarjeta** | No documentado | Innecesario |

Con el proxy, el navegador llama a `/api/v1/...` en el mismo dominio del frontend y Vercel lo reenvía a Render:
no hay problemas de CORS en el navegador ni hace falta tocar la CSP (`connect-src 'self'`).

## Lo que ya está listo en el repositorio

- `frontend/vercel.json`: framework Angular, `npm run build`, salida `dist/frontend/browser`, `ignoreCommand`, proxy
  `/api/v1/*` → `https://roomigo-api.onrender.com/api/v1/*`, reescritura de rutas de la SPA a `index.html`
  y cabeceras de seguridad (CSP que ya permite Google Identity Services).
- `core/api-config.ts`: fuera de `localhost` el frontend usa `/api/v1` (el proxy).

## Guía paso a paso (la hace el dueño de la cuenta)

Tiempo: unos 20 minutos. Antes de empezar, abre `https://roomigo-api.onrender.com/health` para despertar el
backend (debe decir `UP`).

### Paso 1. Crear la cuenta de Vercel

1. Entra a <https://vercel.com/signup>.
2. En «Plan Type» elige **Hobby** («I'm working on personal projects») y escribe un nombre.
3. **Continue with GitHub** y entra con la cuenta `192200-coder`. Si GitHub pregunta, autoriza a Vercel.
4. Si en algún momento aparece «Upgrade», «Pro», «Start trial» o un formulario de tarjeta: **ciérralo**. Hobby
   no la necesita.

### Paso 2. Importar el proyecto

1. En el panel, **Add New… → Project**.
2. En «Import Git Repository», busca `roomigo-abancay` → **Import**. Si no aparece, pulsa **Adjust GitHub App
   Permissions** y da acceso a ese repositorio.
3. En la pantalla «Configure Project»:
   - **Project Name:** `roomigo-abancay` (de aquí sale el dominio: `roomigo-abancay.vercel.app`; si está
     ocupado, Vercel propone otro).
   - **Root Directory:** pulsa **Edit**, elige la carpeta **`frontend`** y **Continue**. Es el paso importante:
     sin esto Vercel intenta construir la raíz del repo y falla.
   - **Framework Preset:** debe decir **Angular** (lo toma de `vercel.json`).
   - **Build and Output Settings** y **Environment Variables:** no toques nada; no hace falta ninguna variable.
4. **Deploy**. La construcción tarda 1–3 minutos. Al terminar verás «Congratulations» con una vista previa.

### Paso 3. Anotar el dominio

En el proyecto → **Settings → Domains** (o la tarjeta del despliegue) copia el dominio de producción, por ejemplo
`https://roomigo-abancay.vercel.app`. Lo usas en los pasos 4 y 5 **tal cual, sin `/` al final**.

### Paso 4. Avisarle al backend (Render)

1. <https://dashboard.render.com> → servicio `roomigo-api` → **Environment**.
2. Edita estas dos variables:
   - `APP_CORS_ALLOWED_ORIGINS` = `https://roomigo-abancay.vercel.app,http://localhost:4200`
     (tu dominio + localhost separados por coma, sin espacios)
   - `MP_BACK_URL_BASE` = `https://roomigo-abancay.vercel.app`
3. **Save Changes**. Render vuelve a desplegar solo; espera a que en **Events** diga «Deploy live».

### Paso 5. Autorizar el dominio en Google

1. <https://console.cloud.google.com> → proyecto RoomiGo → **Google Auth Platform → Clientes** → tu cliente web.
2. En **Orígenes de JavaScript autorizados** → **Agregar URI** → `https://roomigo-abancay.vercel.app` → **Guardar**.
   No hace falta tocar «URI de redireccionamiento».
3. En **Público**: si la app sigue en *Prueba*, solo entran con Google los correos de la lista de usuarios de
   prueba. Para la presentación agrega los Gmail del docente y del equipo, o **Publicar aplicación** (gratis; con
   nombre, correo y foto no pide verificación).

El cambio en Google puede tardar de 5 minutos a unas horas en aplicarse.

### Paso 6. Comprobar

| Qué probar | Qué debe pasar |
|---|---|
| Abrir el dominio | Carga el inicio con las 26 publicaciones demo |
| Abrir directamente `https://<dominio>/buscar` y recargar (F5) | Sigue en la búsqueda (no da 404) |
| Iniciar sesión con `kevin.tito@roomix.test` / `Demo12345!` | Entra al panel de inquilino |
| «Acceder con Google» | Abre la ventana de Google y vuelve con la sesión iniciada |
| Configuración → Oscuro | Cambia el tema y se mantiene al recargar |

Si la primera carga muestra «No se pudieron cargar…», el backend estaba dormido: espera un minuto y recarga.

## Si algo falla

| Síntoma | Causa y solución |
|---|---|
| La construcción falla con «Could not find angular.json» o similar | **Root Directory** no es `frontend`: Settings → General → Root Directory → `frontend` → vuelve a desplegar |
| La página carga pero sin inmuebles, y la consola (F12) muestra errores 403 en `/api/v1` | Falta el dominio en `APP_CORS_ALLOWED_ORIGINS` de Render, o tiene `/` al final o un espacio |
| Errores 502/504 o `ROUTER_EXTERNAL_TARGET_ERROR` en `/api/v1` | El backend estaba despertando (Vercel espera 120 s). Abre `/health`, espera a que diga `UP` y recarga |
| Google dice «origin_mismatch» o el botón no aparece | El dominio no está en los orígenes autorizados (paso 5) o Google aún no lo aplicó |
| Google dice «Acceso bloqueado: la app no completó la verificación» | La cuenta no está en los usuarios de prueba: agrégala o publica la app (paso 5) |
| «The deployment was canceled because the Ignored Build Step command returned exit code 0» | No hubo cambios en `frontend/` desde el último despliegue publicado, así que no hacía falta construir. Para forzarlo: **Deployments → ⋯ → Redeploy** |
| Al recargar una ruta como `/buscar` sale 404 | Falta la reescritura a `index.html`: revisa que `vercel.json` esté en `frontend/` |

## Lo que hay que saber del plan gratis

- **El backend se duerme** tras 15 minutos sin visitas y despertarlo tarda de 1 a 4 minutos. El proxy de Vercel
  espera como máximo **120 segundos**: la primera petición tras un rato sin uso puede fallar; al recargar un
  minuto después ya responde. Para una presentación, abre `https://roomigo-api.onrender.com/health` unos minutos
  antes. Opcional para evitarlo del todo: un «ping» gratuito cada 10 minutos (ver
  [`pendientes-manuales.md`](pendientes-manuales.md)).
- Límites de Hobby que nos importan: 100 GB de transferencia y 100 despliegues por día; un proyecto académico
  queda muy lejos.
- Cada push a `main` que toque `frontend/` vuelve a desplegar el frontend. Los cambios solo en `api/` o `docs/`
  no gastan despliegues: `ignoreCommand` en `vercel.json` compara con el último despliegue publicado
  (`VERCEL_GIT_PREVIOUS_SHA`) y salta la construcción si `frontend/` no cambió. Sin despliegue previo, siempre construye.
