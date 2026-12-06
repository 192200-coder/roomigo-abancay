# Cómo trabajar en RoomiGo sin romper producción

RoomiGo está publicado y Google lo está indexando. Cada push a `main` se despliega solo:

- **Vercel** publica el frontend en <https://roomigo-abancay-4u1s.vercel.app>.
- **Render** publica el backend en <https://roomigo-api.onrender.com>, sobre la base de **Supabase**.

Por eso `main` tiene que estar siempre en un estado que funcione. Estas reglas existen porque el 30/11/2026 un
`git push --force` a `main` borró 14 commits publicados. Durante horas el sitio mostró 0 inmuebles, desaparecieron
Google Analytics, el sitemap y el archivo de verificación de Search Console, y volvió una clave JWT pública. La
historia completa está en [`docs/integracion-develop-roger.md`](docs/integracion-develop-roger.md).

## Flujo de trabajo con Git

1. **Empieza siempre desde `main` actualizado.**

   ```bash
   git switch main
   git pull
   git switch -c tu-nombre/lo-que-haces      # p. ej. roi/mapa-en-ficha
   ```

2. **Haz commits pequeños en tu rama y súbela:** `git push -u origin tu-nombre/lo-que-haces`.
3. **Abre un pull request hacia `main`.** El check «Verificar reglas de producción» debe salir en verde. Pide a
   otro integrante que lo revise antes de fusionar.
4. **Si tu rama se quedó atrás**, trae `main` a tu rama con `git merge origin/main` (o `git rebase origin/main`
   *solo en tu rama*) y resuelve los conflictos ahí, nunca en `main`.

### Lo que no se hace nunca

| ❌ Prohibido | Por qué | ✅ En su lugar |
|---|---|---|
| `git push --force` o `--force-with-lease` a `main` | Reemplaza la historia del remoto por la tuya y **borra en silencio** el trabajo que otros ya publicaron. Vercel y Render despliegan al instante lo que quede. | Fusiona `main` en tu rama y abre un PR. |
| Subir tu rama encima de `main` (`git push origin mi-rama:main`) | Equivale a lo anterior si tu rama no contiene `main`. | Pull request. |
| `git reset --hard` + push para «deshacer» algo de `main` | Necesita *force* y borra commits ajenos. | `git revert <commit>` crea un commit que deshace el cambio sin borrar historia. |
| Resolver un rechazo de push (`! [rejected] … (fetch first)`) con `--force` | El rechazo significa que **otro subió algo** que tú no tienes. | `git pull` (o `git fetch` + `git merge origin/main`), revisa y vuelve a subir. |

> `--force` solo es aceptable en **tu propia rama**, cuando nadie más trabaja en ella.

## Lo que no se debe romper (y por qué)

El check [`scripts/verificar-reglas.mjs`](scripts/verificar-reglas.mjs) revisa las reglas 1 a 6 en cada push y en
cada pull request. Puedes correrlo en tu equipo con `node scripts/verificar-reglas.mjs`.

| # | Regla | Si se rompe… |
|---|---|---|
| 1 | `frontend/public/robots.txt` **no bloquea `/api/`** y declara el sitemap. | Google renderiza la SPA pidiendo datos a `/api/`. Bloqueada, ve cada ficha vacía, la toma por duplicado de `/buscar` y **no la indexa**. Las respuestas de la API ya llevan `X-Robots-Tag: noindex` (en `vercel.json`), así que permitirla no indexa el JSON. |
| 2 | `frontend/vercel.json` reenvía `/api/` a **`https://roomigo-api.onrender.com`**, y su CSP permite Google Analytics y el hash del script en línea de `src/index.html`. Su rewrite general va a `/index.csr.html`: el `index.html` compilado es el inicio prerenderizado. | Otro backend tiene otra base: el sitio queda **sin inmuebles**, sin cuentas demo y sin sesiones. Sin GA en la CSP, el navegador bloquea Analytics. Si el script en línea cambia y su hash no, el navegador lo bloquea y vuelve el destello claro al recargar en oscuro (el verificador da el hash nuevo). |
| 3 | Siguen existiendo `render.yaml`, `.github/workflows/mantener-despierto.yml`, `robots.txt`, `sitemap.xml`, `google04ec2b921cdda66a.html`, `analytics.config.ts` (con `G-BFCD3G3GD4`), `seo.service.ts`, `scripts/datos-demo.mjs` y `scripts/generar-sitemap.mjs`. | Se pierde el despliegue de Render, el ping que evita que el backend se duerma, la verificación de Search Console (habría que volver a verificar), la medición de visitas o los datos de demostración. |
| 4 | **Las migraciones aplicadas (V1–V12) no se editan, ni se borran, ni se repite su número.** La siguiente es **`V13__…`**. Tampoco se apaga la validación de Flyway (`SPRING_FLYWAY_VALIDATE_ON_MIGRATE` queda en `"true"` en `render.yaml`). | Flyway compara cada migración con lo que ya corrió en Supabase: si una cambió o hay dos `V10`, **el backend no arranca**. Apagar la validación no lo arregla: arranca con un esquema distinto al del código y el error aparece después, en datos. Si una base **de pruebas** tiene otra historia (p. ej. otra `V10`), se vacía y Flyway la recrea desde V1. |
| 5 | **Ningún secreto en el repositorio:** `app.jwt.secret=${APP_JWT_SECRET}`; las claves van en `api/.env` (ignorado) o en las variables de Render. | El repo es público: con una clave JWT fija cualquiera puede firmar un token de administrador. Si una clave llegó a subirse, **hay que cambiarla**; borrarla del archivo no basta. |
| 6 | `sitemap.xml` lista el inicio y las fichas con el dominio publicado. | Google descubre las fichas por el sitemap. Al agregar o quitar publicaciones: `node scripts/generar-sitemap.mjs https://roomigo-abancay-4u1s.vercel.app` y súbelo. |
| 7 | Las direcciones `/`, `/buscar` e `/inmueble/:id` no cambian, y cada una declara su propia canónica (`SeoService`). Las tarjetas y el menú usan `<a href>`. | Google ya conoce esas URLs; cambiarlas o declarar otra canónica le hace descartar las páginas. Sin `<a href>` no encuentra las fichas. |
| 8 | El acceso sigue el flujo de producción: Google Identity Services contra nuestro backend (`POST /api/v1/auth/google`), registro sin código obligatorio, teléfono opcional y cualquier dominio de correo. | El Supabase Auth de otro proyecto, el OTP sin correo configurado o la restricción de dominios **impiden registrarse** (también a las cuentas demo `@roomix.test`). Si se quiere cambiar, se acuerda antes y se hace opcional. |
| 9 | Archivos en **UTF-8**. | Guardados con otra codificación, las tildes se dañan («tÃ­tulo» en vez de «título»). |
| 10 | La sesión del navegador vive en la **cookie HttpOnly `roomigo_session`**: el token no se guarda en `localStorage` y las llamadas al backend usan `HttpClient` (el `authInterceptor` agrega `withCredentials` y `X-Requested-With`), no `fetch` directo. | Un token en `localStorage` lo puede robar cualquier script inyectado. Sin `withCredentials` no viaja la cookie y, sin `X-Requested-With`, el backend trata las escrituras como anónimas (**401**). El `Bearer` sigue valiendo para Swagger y los scripts. |
| 11 | **El inicio (`/`) se prerenderiza al compilar:** lo que se pinta en él no usa `window`, `document` ni `localStorage` sin `EN_NAVEGADOR` / `leerLocal()` (`core/almacen.ts`) y no pide la API en el servidor. | `ng build` **termina bien igual** y solo escribe `ERROR … is not defined` en el log, pero el HTML sale a medias (el 5/12 la portada salió sin foto). El paso «Inicio prerenderizado completo» del CI (`frontend/scripts/verificar-prerender.mjs`) lo detecta. |

## Antes de abrir el pull request

El flujo [`pruebas.yml`](.github/workflows/pruebas.yml) corre lo mismo en cada pull request (unos 3–4 minutos).
Si sale en rojo, no se fusiona. En tu equipo:

- Backend: `cd api && ./mvnw test`.
- Frontend: `cd frontend && npx ng build` (sin líneas «ERROR» en el log), `node scripts/verificar-prerender.mjs` y
  `npx ng test --watch=false`.
- Reglas: `node scripts/verificar-reglas.mjs`.
- Cambios visuales: pruébalos en el navegador en escritorio y móvil, en tema claro y oscuro (ver `AGENTS.md`).

## Si alguien hizo force-push a `main` por error

1. **No hagas `git pull` en tu `main` local**: tu copia es el respaldo de lo que se borró.
2. Avisa al equipo. Quien tenga el `main` más completo fusiona el remoto en él (`git fetch` +
   `git merge origin/main`), resuelve los conflictos y sube con un push normal. Como la fusión contiene el commit
   remoto, **no hace falta otro force-push**.
3. Comprueba el sitio publicado: inmuebles en el inicio, `/robots.txt`, `/sitemap.xml` y el check en verde.
