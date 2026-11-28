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

## Pasos (los hace el dueño de la cuenta)

1. Entra a <https://vercel.com/signup> con **GitHub** (cuenta `192200-coder`). Elige el plan **Hobby**.
   No agregues tarjeta ni pases a Pro.
2. **Add New → Project**, importa `roomigo-abancay` y, en **Root Directory**, elige `frontend`. Lo demás lo
   toma de `vercel.json`. No hacen falta variables de entorno. **Deploy**.
3. Copia el dominio que te asigna (p. ej. `https://roomigo-abancay.vercel.app`).
4. **Render** → servicio `roomigo-api` → **Environment**:
   - `APP_CORS_ALLOWED_ORIGINS` = `https://<tu-dominio>.vercel.app,http://localhost:4200`
   - `MP_BACK_URL_BASE` = `https://<tu-dominio>.vercel.app`
   Guarda (Render vuelve a desplegar solo).
5. **Google Cloud Console** → *Google Auth Platform* → **Clientes** → tu cliente web → **Orígenes de JavaScript
   autorizados** → agrega `https://<tu-dominio>.vercel.app`. Puede tardar unos minutos en aplicarse.
6. Prueba: abre el dominio, busca inmuebles, entra con correo y con Google.

## Lo que hay que saber del plan gratis

- **El backend se duerme** tras 15 minutos sin visitas y despertarlo tarda de 1 a 4 minutos. El proxy de Vercel
  espera como máximo **120 segundos**: la primera petición tras un rato sin uso puede fallar; al recargar un
  minuto después ya responde. Para una presentación, abre `https://roomigo-api.onrender.com/health` unos minutos
  antes. Opcional para evitarlo del todo: un «ping» gratuito cada 10 minutos (ver
  [`pendientes-manuales.md`](pendientes-manuales.md)).
- Límites de Hobby que nos importan: 100 GB de transferencia y 100 despliegues por día; un proyecto académico
  queda muy lejos.
- Cada push a `main` que toque `frontend/` vuelve a desplegar el frontend. Los cambios solo en `api/` o `docs/`
  no gastan despliegues: `ignoreCommand` en `vercel.json` salta la construcción si `frontend/` no cambió.
