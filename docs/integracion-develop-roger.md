# Integración de la rama `develop-Roger` (28 de noviembre de 2026)

La rama `develop-Roger` (13 commits, hasta `9d770b8`) se fusionó en `feat/integrar-develop-roger`. No entró
completa: se trajo lo que funciona con el backend y el Supabase que están publicados, y se dejó fuera lo que los
habría roto. Esta nota explica qué pasó con cada parte, para seguir trabajando sobre la misma base.

## Lo que entró

| Cambio | Dónde |
|---|---|
| Sección **Usuarios** en el panel de administración (lista, búsqueda y filtro por rol) | `GET /api/v1/admin/users`, `admin-users.component.*`, `/admin/usuarios` |
| **Menú de perfil** en el navbar (Mi perfil, Configuraciones, Cerrar sesión) | `navbar.component.*` |
| **Modal de acceso** renovado: etiquetas sin íconos, marca de rol elegido y **errores bajo cada campo** del registro | `auth-modal.*`, `auth-register.*`, `app.ts` |
| Los modales **ya no se cierran** al hacer clic fuera (no se pierde lo escrito) | plantillas de `ui/modals` |
| **Avisos (toasts)** más sobrios y con tokens de modo oscuro | `app.css` |
| Sin aviso de error cuando no hay pedidos de visita | `app.ts` |
| **Sin `mock-data.ts`**: el frontend ya no inventa datos cuando falla la API | `roomix-api.service.ts` |
| **Interceptor HTTP** que adjunta el token | `core/auth.interceptor.ts` |
| Pruebas del frontend con **Vitest** | `angular.json`, `*.spec.ts` |
| Largo máximo de título (120) y descripción (2000) de publicaciones; sin acceso a `/h2-console`; `.gitignore` de llaves y certificados | backend |

Ajustes hechos al integrarlo:

- El interceptor solo cierra la sesión ante un 401 **si el token venció**. El backend también responde 401 a
  «no tienes permiso sobre esta reserva/publicación», y en ese caso no hay que sacar a la persona de su cuenta.
- El formulario de registro se rehízo sobre el de `main`: el de la rama tenía las tildes dañadas (`Ã³` en vez de
  `ó`) al guardarse con otra codificación. Los archivos deben guardarse en **UTF-8**.
- Se corrigieron las tildes de los mensajes de `RoomRequestDto`.

## Lo que no entró, y por qué

| Cambio | Motivo |
|---|---|
| `app.jwt.secret` fijo en `application.properties` | **Riesgo de seguridad.** El repositorio es público: con esa clave cualquiera puede firmar un token de administrador. El secreto va solo en la variable `APP_JWT_SECRET`. |
| Verificación de correo obligatoria (OTP) y migración `V10__verificacion_correo.sql` | En Render no hay SMTP configurado: el registro respondería 503 y nadie podría crear cuenta. Además su `V10` choca con la `V10__proteger_tablas_en_supabase.sql` ya aplicada en producción (el backend no arrancaría). |
| Acceso con Google mediante **Supabase Auth** (`supabase.client.ts`, `/auth/supabase`, `profiles.sql`) | Apunta a otro proyecto de Supabase (`abqlgdkulypnliyvregg`), no al de producción. El acceso con Google del backend publicado ya funciona con Google Identity Services. |
| Solo correos `@gmail.com`, `@hotmail.com` y `@outlook.com` | Bloquearía correos institucionales (`@unamba.edu.pe`) y las cuentas demo `@roomix.test`. |
| Teléfono obligatorio | Es opcional por decisión del equipo; si se da, se valida (9 dígitos). |
| Límite de 5 intentos de login por minuto | Demasiado estricto para la presentación y para cargar los datos demo; se mantiene el límite actual (20). |
| Borrado de `scripts/datos-demo.mjs` y de las fotos de `frontend/public/images/demo/` | Son los datos de demostración que usa el sitio publicado. |
| `frontend/vercel.json` y `api/render.yaml` de la rama | Apuntan a otro backend; los de producción están en `frontend/vercel.json` y `render.yaml` (raíz). |
| Cambios de puertos (`5433`) y Mailpit en `docker-compose.yml` / `iniciar.ps1` | Configuración local de un solo equipo. |

## Para seguir trabajando

1. **Cambiar el secreto JWT** de cualquier backend que haya usado la clave fija de la rama: ya es pública.
2. Crear las ramas nuevas desde `main` actualizado (`git switch main && git pull && git switch -c mi-rama`).
3. Migraciones nuevas: la siguiente es **`V11__…`**; nunca reutilizar un número ya aplicado.
4. Si se quiere la verificación por correo: configurar SMTP en Render primero, hacerla **opcional** (que el
   registro funcione sin SMTP) y subirla como `V11`.

---

# Segunda integración (30 de noviembre de 2026)

El 30/11 se subió `develop-Roger` a `main` con **force-push**, lo que borró del repositorio 14 commits ya
publicados (Blueprint de Render, GA4/SEO, sitemap, ping de GitHub Actions, migración V10 aplicada en producción,
datos demo y documentación). Se recuperaron fusionando esa versión sobre la anterior: **no hizo falta reescribir
el historial de nadie** y los 24 commits de la rama quedan dentro de `main`.

## Lo que entró

| Cambio | Dónde |
|---|---|
| **Ubicación exacta con mapa y GPS** al publicar y editar (Leaflet + OpenStreetMap); el API acepta y devuelve `latitude`/`longitude` | `ui/leaflet-map/*`, `PropertyCoordinates`, `RoomRequestDto`, `RoomResponseDto` |
| Navegación de escritorio y **drawer móvil por rol**, paneles móviles y sistema de interfaz | `navbar.*`, `mobile-nav-drawer.*`, `panel-mobile-navigation.*`, `interface-system.css`, `mobile-*.css` |
| Envío de correos por **Brevo (HTTPS)** cuando existe `BREVO_API_KEY` (Render gratuito bloquea SMTP); hoy solo lo usa la recuperación de contraseña | `EmailService` |
| El interceptor ya no adjunta la sesión anterior a `/api/v1/auth/*` | `auth.interceptor.ts` |
| Login de Google con una sola consulta (`@EntityGraph` del rol) | `UserRepository` |
| `color-scheme` y `theme-color` según el tema; Permissions-Policy permite `geolocation=(self)` para el GPS | `index.html`, `theme-init.js`, `vercel.json` |
| Ajustes visuales en paneles, modales y tarjetas | CSS de `views/*` y `ui/modals/*` |

## Lo que no entró, otra vez, y por qué

| Cambio | Motivo |
|---|---|
| `frontend/vercel.json` hacia `roomigo-backend-3kc2.onrender.com` | Es otro backend, con la base vacía: el sitio publicado mostraba 0 inmuebles. Se mantiene `roomigo-api.onrender.com`. |
| Acceso con Google por **Supabase Auth** (`supabase.client.ts`, `profiles.sql`, `SupabaseTokenVerifier`) | Proyecto Supabase de otra cuenta. Producción usa Google Identity Services contra nuestro backend. |
| Verificación por código (OTP), modal de acceso rediseñado alrededor del OTP y `V10__verificacion_correo.sql` | Su V10 choca con la V10 ya aplicada (el backend no arranca) y Render no tiene correo configurado. Se mantiene nuestro modal de acceso. |
| Solo correos Gmail/Hotmail/Outlook/.edu.pe y teléfono obligatorio | Bloquean las cuentas demo `@roomix.test`; el teléfono es opcional. |
| `application-prod.properties` y `api/render.yaml` | Producción se configura con `render.yaml` (raíz) y variables de entorno. |
| `app.jwt.secret` fijo | Sigue fuera: el secreto va solo en `APP_JWT_SECRET`. |

Se corrigieron además las tildes dañadas de `RoomRequestDto` («tÃ­tulo», «descripciÃ³n»).

## Para seguir trabajando

1. **Nunca usar `git push --force` sobre `main`.** Trabajar en una rama y abrir un *pull request*.
2. Antes de empezar: `git switch main && git pull`, y crear la rama desde ahí.
3. La próxima migración es **`V11__…`**. Si se quiere el OTP, que sea opcional (que el registro funcione sin
   correo configurado) y que use Brevo, que ya está integrado.

# Revisión del 3 y 4 de diciembre de 2026

Entre el 3/12 (tarde) y el 4/12 (madrugada) llegaron a `main` el PR #5 (avisos rediseñados) y **17 commits subidos
directo**, sin pull request: reintento del Maven Wrapper en CI, fotos reales de Abancay, Tamburco y Patibamba, arreglos
del detalle en celular y el tema navideño. Todo compila, las pruebas y el check de reglas pasan, y el sitio publicado
no muestra errores en consola. Esta vez no hubo force-push.

## Lo que quedó tal cual

| Cambio | Dónde |
|---|---|
| Avisos (toasts) con título, botón de cerrar accesible, `role="status"`/`alert` y tokens de modo oscuro | `toast.component.html`, `app.css` |
| Reintento del Maven Wrapper en el workflow de pruebas | `.github/workflows/pruebas.yml` |
| Fotos reales de los barrios | `public/images/landing/*` |
| Botones del detalle que ya no se desbordan en celular; carrusel del inicio sin puntos ni barra en celular, flechas de 44 px | `room-detail-modal.component.css`, `app.css`, `landing-hero*` |
| Modal de detalle de 600 px con la foto completa (`object-fit: contain`) | `room-detail-modal.component.css` |
| Tema navideño: gorro en el logo, nieve en canvas, guirnalda, renos en el navbar, botón «Pausar animaciones», respeto de «reducir movimiento» | `christmas-*.ts`, `christmas-theme.css`, `seasonal-theme.ts` |

## Lo que se ajustó, y por qué

| Ajuste | Motivo |
|---|---|
| **Fotos de los barrios recomprimidas** a 960 px, JPEG progresivo y sin EXIF (1,3 MB → 427 kB); se borraron las `neighborhood-*.jpg` que ya no se usaban (PR #6) | En celular se descargan al abrir el inicio aunque tengan `loading="lazy"`. Patibamba venía a 4160 px. Los EXIF pueden llevar la ubicación GPS de quien tomó la foto. |
| **El tema navideño se activa solo** del 1 de diciembre al 6 de enero (`isChristmasSeason`, con prueba) | Con `christmas: true` fijo, en enero había que acordarse de cambiarlo y volver a publicar. Para probar, se puede seguir forzando con `true` o `false`. |
| **La pausa se recuerda** en `localStorage` (`roomigo-navidad-pausada`) y también detiene los renos en las demás páginas | Antes, al salir del inicio se quitaba la pausa y los renos volvían a moverse en páginas sin botón para detenerlos (WCAG 2.2.2). |
| **Renos:** tres pasadas (~1 min) y se quedan fuera de vista; en escritorio vuelan por la franja inferior del navbar; ocultos en celular y en los paneles | Cruzaban por encima del logo en celular y del menú («Inicio») en escritorio; en los paneles de trabajo distraen. |
| **Guirnalda oculta en celular** | Cruzaba el texto «Felices fiestas en Abancay, Perú». |
| Texto de Patibamba: «Cerca del Tecnológico, CIMAC y ESCOMAPE» | Venía en mayúsculas y sin tilde («Institutos TECNOLOGICO…»). |
| **Precio del detalle en celular** a todo el ancho, con «/ mes» en la misma línea | `app.css` alinea el encabezado al inicio con `!important` y el precio se pegaba a la garantía («S/ 380Garantía: S/ 200»). Ya pasaba antes de estos cambios. |
| **Filtros del catálogo en celular:** menús a 14 px y etiquetas a 12 px (16 px solo en Safari de iPhone) | `interface-system.css` fuerza 16 px en todo campo táctil para evitar el zoom de iPhone; junto a etiquetas de 9–10 px se veían enormes y se cortaban («Todas las zona…»). La regla global no se tocó. |

## Para seguir trabajando

1. **Todo cambio entra por pull request**, también los pequeños. El push directo a `main` se salta la revisión, y si
   dos personas tocan el mismo archivo a la vez, uno pisa al otro. Vercel publica cada commit de `main` al instante.
2. Antes de empezar: `git switch main && git pull`, y crear la rama desde ahí.
3. Para el tema de temporada: **no fijar `christmas: true`** en `seasonal-theme.ts`; la fecha ya lo activa sola.
4. Si una regla global con `!important` (como los 16 px táctiles) choca con un componente, corregirlo en el
   componente y dejar un comentario con el motivo, en vez de cambiar la regla para todo el sitio.
5. Sigue pendiente **cambiar el secreto JWT** de tu backend de prueba: la clave fija de tu rama es pública.
