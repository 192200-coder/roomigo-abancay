# Plan para mejorar el rendimiento en celulares

Diagnóstico del 4 de diciembre de 2026 con la API de PageSpeed Insights (perfil móvil: Moto G Power, 4G lenta
simulada de ~1,6 Mbps, CPU ×4) sobre el sitio publicado. Escritorio ya está en 98–99; el problema es solo el móvil.

| Página | Rendimiento móvil (mediana 3/12) | LCP |
|---|---|---|
| Inicio | 90 (una corrida del 4/12 dio 74) | 3,6 s (5,9 s en esa corrida) |
| Búsqueda | 78 | 6,0 s |
| Ficha | 76 | 6,6 s |

## ¿Estamos en el límite de Angular?

**No.** Angular no es lo que frena: su ejecución suma 0,2–0,7 s de CPU, y el bloqueo del hilo principal (TBT) está entre
0 y 210 ms, dentro de lo bueno. Lo que hunde el puntaje en celular es **cuántos bytes hay que bajar antes de mostrar lo
principal** y que ese contenido **solo existe después** de que el JavaScript arranca y la API responde. Angular tiene
herramientas para las dos cosas (prerenderizado con hidratación, `NgOptimizedImage`, `@defer`) que aún no usamos.

## Qué encontró el diagnóstico (de mayor a menor impacto)

1. **Las fotos subidas desde la app viajan dentro del JSON en base64.** De los 447 kB que devuelve la búsqueda, **419 kB
   (94 %) son las fotos de solo 4 inmuebles** (ids 27–30); los 26 de demostración usan archivos y pesan poco. La ficha
   30 pesa 263 kB y manda la foto principal dos veces (`mainImageUrl` y `photos[0]`). Con la red de la prueba, 420 kB
   son unos **2 s de descarga** que no se pueden guardar en caché, ni pedir en tamaño pequeño, ni empezar antes de que
   llegue el JSON. Cada inmueble nuevo con fotos empeora todas las páginas.
2. **Toda página baja la lista completa de 50 inmuebles al arrancar** (`loadRooms()` en `app.ts`), incluso la ficha de
   uno solo, que además pide su propio detalle.
3. **El contenido principal depende de JS + API.** El LCP espera 1,0–1,4 s de «retraso de pintado» después de que
   todo llegó: primero arranca Angular, luego se pide la API, luego se pinta. Google no puede descubrir la foto
   principal en el HTML porque no está ahí.
4. **Fuente de íconos completa:** `fa-solid-900.woff2` pesa **156 kB** para unos 130 íconos que usa el sitio.
5. **Fotos sin tamaños para celular:** `fachada-2.jpg` (203 kB), `hero-room.jpg`, `room-*.jpg` se sirven a tamaño
   completo; PageSpeed estima 316 kB de ahorro solo en el inicio.
6. **Peticiones que bloquean el primer pintado:** `theme-init.js` (2 kB, pero es un viaje más de red) y
   `styles-*.css` (31 kB). `inlineCritical` está apagado en `angular.json` porque su truco (`onload=`) choca con la CSP.
7. **CSS sin usar:** ~40 kB del componente `App` (`app.css` tiene 12 000 líneas) y ~27 kB de los estilos globales.

De paso, la respuesta pública de la búsqueda incluye **`ownerEmail` y `paymentReference`** de cada propietario: no se
muestran en la página, pero cualquiera puede leerlos en la API. Se corrige en la fase 1.

## Plan

### Fase 1: datos más livianos (backend + frontend, ~1 sesión, el mayor salto)

1. **Servir las fotos por URL, no dentro del JSON.** Nuevo `GET /api/v1/rooms/{id}/photos/{n}` que lee la foto que
   ya está en la base, la devuelve como imagen con `Cache-Control: public, max-age=31536000, immutable` y una versión
   en la URL. Los DTO devuelven esa URL en vez del `data:`. No hace falta migrar datos ni un servicio nuevo (nada que
   pagar). La foto principal deja de repetirse.
2. **Listado público más corto:** quitar `ownerEmail`, `paymentReference`, `publicationFee*` y la descripción completa
   del resultado de búsqueda (la ficha sí los usa donde corresponda).
3. **Cada página pide solo lo que muestra:** la ficha no descarga la lista de 50; el inicio pide los que pinta.

Efecto esperado: la búsqueda pasa de ~447 kB a unos 30 kB y la ficha de 263 kB a unos 5 kB, y las fotos se descargan
en paralelo y quedan en caché. Es el cambio que más mueve el LCP de búsqueda y ficha.

**Estado (4/12, rama `perf/fotos-por-url`): hecha.** Diferencias con lo planeado:

- La URL es `/api/v1/rooms/{id}/photos/{main|n}?v=<huella>`. Con la huella actual responde con caché de un año
  (`immutable`) y ETag; sin ella, o con una vieja, devuelve la foto actual sin caché larga. Solo sirve JPEG, PNG,
  WebP y GIF (un SVG servido desde el propio dominio podría ejecutar código).
- Al editar, el formulario devuelve esas URLs cortas: el backend las cambia por la foto guardada antes de validar.
- La **descripción se queda** en el listado: el buscador del frontend filtra por ella y las 30 descripciones suman
  ~2 kB. `publicationFeeAmount` también se queda (la portada destacada del inicio lo usa). Salen del listado y de la
  ficha públicos `ownerEmail`, `paymentMethod` y `paymentReference`.
- Punto 3: el inicio sigue pidiendo un solo listado (la portada destacada elige entre todos y `/buscar` reutiliza la
  misma respuesta, que ahora pesa pocos kB). La ficha abierta por enlace ya no lo pide al arrancar: primero su
  publicación, y el listado cuando ya se muestra.

### Fase 2: lo que pesa en el navegador (frontend, ~1 sesión, riesgo bajo)

4. **Fuente de íconos recortada** a los íconos usados (156 kB → ~15–20 kB), generada con un script y con prueba que
   avise si se usa un ícono que no está.
   **Hecho (5/12, PR #18).** `frontend/scripts/recortar-iconos.mjs` (solo Node, sin dependencias) genera
   `src/iconos/`: el CSS con el núcleo y los íconos usados, y las tres fuentes WOFF2 con solo esos glifos (sólida
   154,5 → 12,9 kB). Corre en `prebuild`/`prestart`; CI comprueba con `--check` que esté al día, y falla si se usa
   un ícono que Font Awesome Free no tiene (así apareció `fa-shield-check`, de la versión Pro). CSS inicial
   102 → 42 kB.
5. **Fotos en WebP y varios anchos** (400/800/1200 px) generados una vez con un script; `srcset` + `sizes`, y
   `NgOptimizedImage` con `priority` en la foto principal del carrusel y de la ficha.
   **Hecho (4/12, PR #13–#15)** con un `srcset` simple, sin `NgOptimizedImage`:
   - `scripts/optimizar-imagenes.mjs` genera WebP de 480/800/1200 px de `public/images/{landing,demo}` y el índice
     `core/imagenes-responsivas.generated.ts`.
   - El pipe `srcset` las usa en el inicio, el catálogo, la ficha y favoritos.
   - Para las fotos subidas, la API entrega `&w=480|800`. Hoy ahorra poco porque las subidas miden 720 px o menos,
     pero cubre las futuras de hasta 1600 px.
   - De paso se corrigió el CLS del inicio (0,178 → 0, PR #12): la lista de beneficios del hero pasaba a dos filas al
     cargar Plus Jakarta Sans.
6. **`theme-init.js` en línea** dentro de `index.html`, permitido en la CSP con su hash (un viaje de red menos antes
   del primer pintado). Probar `autoCsp` de Angular para volver a activar el CSS crítico en línea.
   **Hecho (5/12, PR #18)** sin `autoCsp`: `scripts/verificar-reglas.mjs` falla si el script cambia y su hash no
   está en la CSP. `autoCsp` no sirve tal cual: su hash cambia en cada compilación y la CSP de `vercel.json` es fija.
7. **Repartir `app.css`** entre los componentes que de verdad usan cada regla, para que el primer CSS sea más chico.
   Es el paso más largo; conviene hacerlo por partes.
   **Hecho (5/12) en dos partes.** Las hojas de `App` (encapsulación `None`) viajaban dentro del JS inicial como texto:
   225 kB de los 873 kB del trozo principal.
   - PR #19: se borraron 150 kB de reglas cuyas clases no aparecen en ninguna plantilla ni TS.
   - PR #20: las reglas que solo pueden aplicarse dentro de modales y paneles pasan a `src/app/estilos-diferidos.css`,
     una hoja aparte (`"inject": false`) que `core/estilos-diferidos.ts` pide al arrancar con `media="print"` (sin
     frenar el pintado) y activa al cargar. Va justo después de la hoja global y antes de los estilos de `App`; las
     reglas que podrían cambiar de ganador por ese cambio de orden se quedan en `app.css`.
   - Se comprobó volcando el estilo calculado de cada elemento antes y después: páginas públicas, ingreso, cuenta,
     favoritos y los paneles de propietario e inquilino con sus subpestañas, a 412 y 1280 px; y las cinco secciones del panel de administración a 412 px (a 1280 px Edge sin interfaz se cuelga en ese panel).
   - Carga inicial 939,4 → 748 kB. Regla nueva: los estilos de un modal o panel van en su componente o en
     `estilos-diferidos.css`, no en `app.css`.

### Fase 3: que el HTML ya traiga el contenido (estructural, 2+ sesiones)

8. **Prerenderizar las páginas públicas** (`/`, `/buscar`, `/inmueble/:id`) con `@angular/ssr` al compilar, con
   hidratación: Google y el visitante reciben el HTML con la foto y el texto, y Angular toma el control después. Es el
   cambio que rompe el techo actual del LCP y además ayuda a la indexación. Requiere que `App` no toque `window` ni
   `localStorage` fuera del navegador; hoy `app.ts` (3 000 líneas) lo hace en muchos sitios, por eso va al final.
9. **Caché en el borde de Vercel** para las lecturas públicas de la API (`s-maxage` + `stale-while-revalidate`):
   menos dependencia de que Render responda rápido. Verificar antes cómo cachea Vercel un `rewrite` a otro dominio.

**Punto 9 hecho (PR #28, 5/12).** `GET /rooms/search`, `/rooms` y `/rooms/{id}` responden con
`Vercel-CDN-Cache-Control: max-age=60, stale-while-revalidate=300` (solo el CDN; Vercel no la reenvía) y
`Cache-Control: public, max-age=0, must-revalidate` para el navegador. Quien escribe algo salta la caché 6 min
(`core/cdn-cache.interceptor.ts`, `_v=<hora>`). En producción la segunda lectura sale `X-Vercel-Cache: HIT` y la
respuesta baja de 0,85 a 0,41 s (medido desde Perú). PageSpeed no lo refleja (simula la red): 87/86/88.

**Ensayo del punto 8 (5/12, rama `spike/prerender`, sin PR, no fusionar).** Resultado: viable.
- Angular 21.2.24 → 21.2.27 (parche) + `@angular/ssr` 21.2.32 + `@angular/platform-server` 21.2.27. npm no lo
  resolvía de golpe (versiones exactas entre los paquetes de Angular): se instaló con `--legacy-peer-deps` y `npm ls`
  quedó sin inválidos. Comprobar que `npm ci` de CI y de Vercel lo acepte.
- `angular.json`: `"server": "src/main.server.ts"`, `"outputMode": "static"` (sin servidor Node ni Express).
  `app.routes.server.ts`: `''` en `RenderMode.Prerender` y `'**'` en `RenderMode.Client`. Hubo que declarar la
  ruta `''` en `app.routes.ts`: el prerender no acepta solo `'**'`.
- Para prerenderizar bastaron **2 arreglos**: `AuthService` (lee `localStorage` al construirse) y 4 lecturas en
  campos de `App` (`core/almacen.ts`, `leerLocal()`).
- El HTML de `/` trae el título, el texto y la portada (`hero-room-800.webp`); pesa 144 kB (26 kB comprimido) por los
  estilos de componentes incrustados. La hidratación funcionó sin errores como visitante y con sesión (el encabezado
  pasa a «Kevin»).

> **Decisión del 5/12: las opciones B y C quedan archivadas** («veremos cómo va el desarrollo»). Con A el inicio
> llegó a 97 en PageSpeed móvil (100 en accesibilidad, recomendaciones y SEO; agentes 4/4) y Search Console confirma
> que se puede indexar. B dejaría los datos de `/buscar` y las fichas fijos hasta el siguiente despliegue; C (armar
> cada visita en funciones de Vercel) respondería más lento, con la función y el backend de Render despertando, y
> cambia el despliegue. Se retoman solo si el equipo lo decide.

**Opción elegida para la próxima sesión: A, prerenderizar solo `/`** (B: también `/buscar` y `/inmueble/:id` con
datos al compilar; C: SSR en cada visita con funciones de Vercel. Se decide B con números después de A). Pasos:
1. Partir de `spike/prerender` (o rehacerlo en una rama nueva desde `main` con los mismos cambios).
2. Quitar `withEventReplay()` de `app.config.ts`: inserta 2 scripts en línea que la CSP bloquea (alternativa:
   agregar sus hashes y que `scripts/verificar-reglas.mjs` los compruebe en el HTML compilado).
3. **Canónica:** al prerenderizar sale `http://ng-localhost/` en `<link rel="canonical">` y `og:url`. `SeoService`
   debe usar el dominio fijo del sitio (regla de indexación: canónicas estables). Revisar también el JSON-LD.
4. No pedir la API al prerenderizar y no pintar los cuartos de respaldo (hoy el HTML trae los de ejemplo del
   carrusel y del catálogo): en el servidor, solo la portada y espacios vacíos hasta que lleguen los datos.
5. `vercel.json`: el rewrite general debe ir a `/index.csr.html` (página sin prerenderizar) para que `/buscar`,
   `/inmueble/:id` y los paneles no reciban el HTML del inicio. Comprobar que `/` sirva el `index.html` prerenderizado.
6. Revisar el resto de usos de `window`, `document` y `localStorage` que corren al pintar (unos 130 en 13
   archivos; la mayoría solo en eventos) y el tema oscuro, el banner de cookies y los favoritos.
7. Verificar con `cdp.mjs`/`cajas.mjs` (LCP, fotos pedidas, CSP, tamaños), `ng test`, reglas, y medir PageSpeed.

**Opción A hecha (5/12, tarde; rama `perf/prerender-inicio`).** Pasos 1–7 resueltos así:
- Corrección al ensayo: la portada del HTML salía **sin `src` ni `srcset`**. `ChristmasEffectsComponent` usaba
  `window` al construirse y un `effect` de `App` leía `document.title`: el prerender solo escribía «ERROR» en el log
  y la compilación terminaba bien. La foto llegaba igual por la precarga de `index.html`.
- `core/almacen.ts` exporta `EN_NAVEGADOR`; con ella, la nieve no se anima en el servidor, Analytics no envía la
  página vista, el aviso de cookies no se pinta (aparece al hidratar; es fijo y no mueve la página) y `loadRooms()`
  no pide la API: deja `loadingRooms` en true, así el HTML trae la portada y el esqueleto del catálogo, sin cuartos
  de respaldo ni el aviso «Error al cargar habitaciones».
- `SeoService` usa `SITE_ORIGIN` (dominio fijo) para la canónica y `og:url`; `verificar-reglas.mjs` lo comprueba.
- Sin `withEventReplay()`: los 2 scripts en línea del HTML son los de siempre y sus hashes ya están en la CSP.
- `vercel.json`: rewrite general a `/index.csr.html` (2,8 kB, sin el inicio). `verificar-reglas.mjs` lo exige
  cuando `angular.json` tiene `outputMode: "static"`.
- Navidad: `app.config.server.ts` pone `theme-christmas` en el `<body>` del HTML. Sin la clase, los renos del menú
  se pintaban en flujo normal (239 px) y al hidratar todo subía: **CLS 0,79 en escritorio**. Ahora 0,002 a 1280 px
  y 0 a 768 y 412 px. El HTML usa la fecha de compilación; si el visitante está en otra temporada, la hidratación
  quita o agrega los bloques `*ngIf="christmas"` sin error.
- Lock: `npm install --package-lock-only` (sin `--legacy-peer-deps`) lo sincronizó; `npm ci` ya lo acepta.
- Control nuevo en CI: `frontend/scripts/verificar-prerender.mjs` (tras `ng build`) falla si la portada sale sin
  `srcset`, si el HTML trae el aviso de error o «Aún no hay inmuebles», si la canónica no es la del sitio o si hay un
  script en línea sin hash en la CSP.
- Verificado en local (servidor que aplica `vercel.json`, Edge sin interfaz por CDP): la portada del HTML se
  reutiliza al hidratar (no se vuelve a pintar), LCP = portada, sin errores de consola ni de CSP, como visitante y
  con sesión («Kevin» en el menú), tema oscuro desde el primer cuadro; `/buscar` y `/inmueble/30` reciben
  `index.csr.html` y funcionan como antes. `ng test` 26 OK. HTML del inicio: 145 kB (~26 kB comprimido).
- En producción (5/12, 12:00): `/` sirve el HTML prerenderizado (148 kB, `ng-server-context="ssg"`); `/buscar`,
  `/inmueble/30` e `/ingresar` sirven `index.csr.html` (2,8 kB); robots, sitemap, llms.txt y la API sin cambios; CSP
  igual. Edge contra producción: portada reutilizada al hidratar, el H1 ya pinta desde el HTML, sin errores.
- PageSpeed (tabla de seguimiento, `**`): con servidor rápido el inicio da **97, LCP 2,6 s**; con servidor lento
  84–86 y **FCP 2,0 s** (antes 0,9 s). PSI devolvió `FAILED_DOCUMENT_REQUEST` en casi todas las corridas siguientes
  (también en `/buscar`; Vercel responde 200 al agente de Lighthouse), así que la mediana no es firme: **volver a
  medir** (5 corridas del inicio, una por una).
- A revisar si el FCP lento se confirma: el `<head>` lleva 111 kB de estilos de componentes incrustados (los de `App`
  con `ViewEncapsulation.None`, que antes iban dentro del JS), y con la CPU limitada eso retrasa el primer pintado.
  Repartirlos para que el HTML solo traiga los del inicio.
- Después: decidir la opción B (prerender de `/buscar` y fichas) con números firmes.

**Comparación con la red y la CPU limitadas (5/12, tarde).** PSI siguió fallando (`FAILED_DOCUMENT_REQUEST` casi
siempre, también con corridas espaciadas cada 2 minutos y en `/buscar`), así que se midió en Edge real contra
producción, en 412 px, con 4G lento (150 ms de RTT, 1,6 Mbps), la CPU ×4 y sin caché, 4 corridas por versión.
`/index.csr.html` es el mismo inicio armado solo en el navegador:

| Inicio | FCP = LCP (portada) | CLS |
|---|---|---|
| Prerenderizado (`/`) | 3,6 / 3,7 / 4,0 / 4,3 s (mediana ~3,9 s) | 0–0,0003 |
| Sin prerender (`/index.csr.html`) | 6,0 / 6,1 / 6,2 / 6,3 s (mediana ~6,2 s) | 0 |

El prerender adelanta la portada **unos 2,3 s**. El FCP de 0,9 s que daba PSI antes era un efecto de su simulación:
en una carga real, sin prerender, no se pinta nada hasta que corre Angular.

Lo que queda en el camino (cascada de la carga lenta): el HTML llega a los 0,7 s, `styles.css` a los 0,8 s y la
portada a los 1,4 s, pero el primer pintado es a los 3,6–4,3 s. El cuello es el hilo principal. El paquete inicial
(720 kB, 197 kB comprimido) llega a los ~2,7 s y, si se ejecuta antes del primer cuadro, la hidratación lo retrasa.
En una corrida se pintó antes (FCP 2,3 s), así que la carrera existe. Los 108 kB de estilos incrustados están
repartidos entre los componentes (el mayor es el de `App`, 24 kB) y son los mismos que la versión sin prerender
inyecta desde el JS: recortarlos rinde poco. Opciones para la siguiente vuelta:
1. **Hidratación incremental** (`withIncrementalHydration()` + `@defer (hydrate on viewport)` en las secciones de
   abajo): menos trabajo al arrancar. Exige `withEventReplay()`, que agrega scripts en línea: sus hashes irían a la
   CSP (`verificar-prerender.mjs` ya avisa si falta alguno).
2. **Bajar el paquete inicial** (720 kB): mover a trozos diferidos lo que el inicio no usa al pintar.
3. Opción B (prerender de `/buscar` y fichas): da el mismo salto en esas páginas, pero sus datos quedarían fijos
   hasta el siguiente despliegue (habría que volver a compilar al publicar o usar ISR con funciones de Vercel).

**Opción 1 probada (5/12, tarde): hidratación incremental, sin mejora medible. No se fusionó.** Rama
`perf/hidratacion-incremental` (3e84afa, sin PR): catálogo, zonas y comunidad en `@defer (on immediate; hydrate on
viewport)`, `withIncrementalHydration()` y los 2 hashes nuevos de event replay en la CSP. Paquete inicial 720 → 708 kB.
Con 4G lento y CPU ×4 (servidor local con gzip, 5 corridas alternadas), el LCP quedó en 2,9–3,7 s antes y
3,2–3,7 s después (mediana ~3,1 y ~3,2 s), y la tarea larga de la hidratación siguió en ~1 s: lo caro es arrancar
`App` y el hero, no las secciones de abajo. No compensa mantener 2 hashes que cambian al actualizar Angular o al
usar un evento nuevo en las plantillas.

Lo que se aprendió del primer pintado (trazas `devtools.timeline` en Edge sin interfaz):
- **Sin JavaScript el primer pintado también llega a los 2,8–3,6 s.** El JS no lo frena, y la red tampoco: el HTML,
  el CSS y la portada llegan antes de 1,4 s, y bloquear fuentes o imágenes no lo adelanta.
- Lo que pesa son **dos cálculos de diseño (Layout) completos de 0,6–0,9 s** (CPU ×4) para ~500 elementos. El
  segundo lo provocan las fuentes de respaldo con `local('Arial')` de `src/fuentes.css`. Quitarlas deja un solo
  cálculo, pero con JS el LCP no mejoró (3,1–3,8 s) y apareció algo de CLS: se quedan.
- Solo con el menú y el hero, el primer diseño sigue costando ~0,4 s para 187 elementos. Ese costo probablemente
  sea de resolver fuentes con un perfil nuevo en Windows y no tiene por qué repetirse igual en un celular. Hace
  falta medirlo con PSI o un teléfono real antes de seguir optimizando.

**PSI**: `FAILED_DOCUMENT_REQUEST` en casi todas las corridas desde el despliegue del #30 (11 de 11 espaciadas cada
2 minutos; las pocas que pasaron dieron 96–97 en el inicio). Vercel responde 200 al agente de Lighthouse desde aquí.
**Revisar en Vercel** (Firewall: protección contra bots o «Attack Challenge Mode») y en Search Console (inspección
de URL en vivo), porque si Google no puede bajar la página también se afecta la indexación.

## Cómo se mide

- Mismo método que el 3/12: `docs/auditoria/pagespeed-3dic.md` (mediana de 3 corridas por página, URL con parámetro
  distinto para evitar resultados guardados, clave PSI en `api/.env.render`).
- Medir **antes y después de cada fase** y anotar el resultado aquí.
- **Meta:** 90 o más en móvil en las tres páginas y LCP de 2,5 s o menos. Con la fase 1 se espera bajar el LCP de
  búsqueda y ficha en unos 2 s; las fases 2 y 3 llevan el resto.
- Vigilar el presupuesto de 1 MB de carga inicial (hoy 997 kB): las fases 2 y 3 lo bajan, pero cualquier adorno nuevo
  debe ir diferido.

## Seguimiento

Mediana de 3 corridas de PageSpeed Insights móvil (método de `docs/auditoria/pagespeed-3dic.md`).

| Fecha | Momento | Inicio | Búsqueda | Ficha 30 |
|---|---|---|---|---|
| 4/12, 22:10 | Antes de la fase 1 | 67 · LCP 6,6 s · 2 171 kB (59/67/73) | 75 · LCP 6,1 s · 1 607 kB | 74 · LCP 6,6 s · 1 217 kB |
| 4/12, 22:30 | Después de la fase 1 (PR #9) | **79** · LCP **4,0 s** · 2 173 kB (70/79/79) | **82** · LCP **4,2 s** · 1 610 kB | **79** · LCP **5,0 s** · 858 kB |
| 4/12, 22:45 | CLS + fotos WebP (PR #12, #13) | **88** · LCP 3,8 s · CLS 0 (85/88/88) | **87** · LCP 3,9 s (92/79/87) | **82** · LCP 4,5 s (82/82/84) |
| 4/12, 23:10 | Fotos subidas con `&w=` (PR #14, #15) | 85 (88/81/85)* | 83 (99/83/83)* | 81 (82/81/79)* |
| 5/12, 00:00 | Íconos recortados y tema en línea (PR #18) | **90** · LCP 3,4 s · FCP 0,8 s (92/87/90) | **92** · LCP 3,3 s (92/92/94) | **88** · LCP 3,9 s (90/83/88) |
| 5/12, 01:30 | CSS sin uso y estilos diferidos (PR #19, #20) | 79–81 · LCP 4,9–5,6 s (13 corridas: 68–93) | 85–88 · LCP 3,8–4,4 s | 84–89 · LCP 3,7–4,0 s |
| 5/12, 10:10 | Portada fija en el carrusel y precarga (PR #22) | **92** · LCP **3,1 s** · FCP 0,9 s (89/92/92; bench 396/625/1123) | 82 · LCP 4,2 s (92/77/82; bench 464/355/427)* | 87 · LCP 4,1 s (86/89/87; bench 1320/1136/1090) |
| 5/12, 10:45 | Fotos del carrusel bajo demanda, sin reflujo (PR #26) | **93** · LCP 3,2 s · TBT 67 ms (95/92/93; bench 562/1187/411) | **88** · LCP 3,0 s (94/88/84; bench 894/303/1299) | **88** · LCP 4,0 s (86/88/90; bench 1164/1246/897) |
| 5/12, 11:00 | Caché de la API en el CDN de Vercel (PR #28) | 87 (89/87/82; bench 554/879/618)* | 86 (93/85/86; bench 599/574/745)* | 88 (89/83/88; bench 1144/353/1077) |
| 5/12, 12:00 | Prerender del inicio (PR #30) | 86–97 · LCP 2,6–3,6 s · CLS 0 (84/86/97/97; bench 367/443/627/1057)** | 85 · LCP 4,2 s (89/83/85; bench 979/659/922) | 87 · LCP 4,0 s (89/87/87; bench 761/828/1264) |

\*\* PSI falló (`FAILED_DOCUMENT_REQUEST`) en casi todas las corridas tras el despliegue; inicio con 4 corridas válidas, búsqueda y ficha con 3. Ver «Opción A hecha».

\* Corridas con servidores lentos de PageSpeed (`benchmarkIndex` bajo). En las del 4/12, 23:10, el servidor de PageSpeed fue unas 2,4 veces más lento (`benchmarkIndex` ~450–500, contra ~1 070
en las de las 22:45). Con el mismo código, el inicio dio 88 en un servidor rápido y 81 en uno lento. **Al comparar,
anotar el `benchmarkIndex`** (`lighthouseResult.environment.benchmarkIndex`) y no tomar una baja como retroceso si
cambió el servidor.

Antes de la fase 1, lo más pesado del inicio y de la búsqueda era el JSON del listado (313 kB comprimido, por las fotos
en base64). Después venían el paquete principal (224 kB), las fotos demo en JPEG de 130–200 kB (fase 2, punto 5) y la
fuente de íconos (156 kB, fase 2, punto 4).

Después de la fase 1 el listado pesa 3,6 kB comprimido (antes 320 kB) y la ficha 30 pesa 1,1 kB (antes 197 kB). Las
fotos tienen URL propia y el CDN de Vercel las guarda (`X-Vercel-Cache: HIT` desde la segunda visita), así que no
esperan a Render. El peso total del inicio no baja porque las fotos ahora se cuentan aparte; ya no bloquean el
JSON. Lo que más pesa ahora es lo de la fase 2: el paquete principal (224 kB), las fotos en JPEG de 100–200 kB
(demo, barrios y portadas subidas, sin `srcset`) y la fuente de íconos (156 kB).

Después de la fase 2 (imágenes), lo que queda por hacer es: la fuente de íconos (156 kB, punto 4), `theme-init.js` en
línea (punto 6), repartir `app.css` (punto 7) y bajar el paquete inicial, que está en 999,8 kB, al borde del
presupuesto de 1 MB.

Tras la parte 2 (PR #18–#20) ya no queda nada grande de la fase 2: CLS 0, FCP 0,8 s y TBT bajo en las tres páginas. Lo que frena es el LCP (3,3–3,9 s): la foto principal no se pide hasta que Angular arranca y pinta. Eso lo resuelve la fase 3 (prerenderizar el HTML).

**Ojo con el inicio (5/12).** Tras el #19 y el #20, el inicio midió ~80 (tras el #18 había dado 90) y la búsqueda ~87 (92); la ficha quedó igual (~88). Lo que se sabe:
- El carrusel del inicio **baraja los inmuebles al azar en cada carga** (`landing-hero.component.ts`, `shuffle`): el LCP es una foto distinta en cada corrida (a veces una imagen del sitio de 20 kB, a veces una foto subida de 155 kB), y no siempre la que lleva `fetchpriority="high"`. PageSpeed lo marca: «fetchpriority=high should be applied». Eso explica la dispersión (68–93), pero no seguro toda la baja.
- Cada despliegue vacía la caché de Vercel, incluidas las fotos de `/api/.../photos`; las primeras visitas las piden a Render.
- No se pudo descartar del todo el efecto de `estilos-diferidos.css` (16,6 kB con prioridad mínima). Para salir de dudas: quitar la llamada a `cargarEstilosDiferidos()` en una rama de prueba y medir igual.
- Arreglo propuesto (rápido): que el carrusel no baraje en la primera diapositiva, o que la primera sea siempre una imagen del sitio liviana con `fetchpriority="high"`, y que la reproducción automática no empiece hasta después de la carga.

**Resuelto con el PR #22 (5/12).** La primera diapositiva es una portada fija (`hero-room`, WebP de 23/47/81 kB) con
`fetchpriority="high"`. Un script en línea de `index.html` la precarga solo en `/`, y su hash está en la CSP. Mientras
llega el listado solo se ve la portada (ya no se bajan fotos de respaldo para tirarlas) y la rotación automática
empieza tras el evento `load`. El inicio volvió a 92 (LCP 3,1 s) aun con servidores lentos de PageSpeed, así que la
prueba sin `estilos-diferidos.css` ya no hace falta. La búsqueda (82) no cambió con este PR: esas tres corridas
cayeron en servidores lentos (`benchmarkIndex` 355–464).

### Pendientes tras la parte 2 (PageSpeed del 5/12, inicio en móvil)

Lo que PageSpeed sigue marcando, para revisar uno por uno en la próxima sesión (cifras de una corrida; cambian con la
foto que salga en el carrusel):

| Hallazgo | Ahorro estimado | Qué revisar |
|---|---|---|
| Mejorar la entrega de imágenes | 393 KiB | **Hecho en el inicio (PR #26):** con `loading="lazy"` el navegador igual bajaba fotos de diapositivas ocultas del carrusel (158 + 105 + 63 kB). Ahora solo llevan `<img>` la visible, las ya vistas y la siguiente (tras `load`). PageSpeed ya no lo marca. |
| Tiempos de caché eficientes | 35 KiB | **Hecho (PR #39):** las WebP de `/images` se piden con `?v=<huella>` (generada por `optimizar-imagenes.mjs`) y `vercel.json` les da un año `immutable`. Los SVG de `/figma` (menos de 1 kB cada uno) siguen con 7 días. |
| Solicitudes que bloquean el renderizado | 150 ms | **Reducido (PR #39):** `leaflet.css` salió de la hoja global (42 → 31 kB; 6,9 kB comprimida) y llega con el mapa. `inlineCritical` sigue apagado porque su `onload` en línea choca con la CSP. |
| Reprocesamiento forzado (*forced reflow*) | — | **Hecho (PR #26):** la nieve navideña leía `getBoundingClientRect()` en `ngAfterViewInit` (142 ms); ahora usa el tamaño de `ResizeObserver`. Lo que queda figura como «[unattributed]» (no sale de nuestro código). |
| Desglose y descubrimiento del LCP, árbol de red | — | Inicio: resuelto con la portada fija y su precarga (PR #22). Búsqueda y ficha: fase 3. |
| JS sin usar | 66 KiB | Sin cambios: casi todo es `App`; bajarlo exige repartir su lógica (opcional, ver pendientes-manuales). |
| CSS sin usar | 15 KiB | Es `estilos-diferidos.css` entero: es de los modales y paneles, se carga con prioridad mínima y no bloquea. Esperado; no hay que hacer nada. |
| Imágenes sin `width`/`height` | — | **Hecho (PR #26 y #27):** las del inicio, el encabezado, el pie y `/ingresar` llevan su tamaño intrínseco. Tamaños pintados comprobados idénticos en `/`, `/buscar`, `/inmueble/30` e `/ingresar` a 412 y 1280 px (la foto de `/ingresar` necesitó `height: auto`). |
| 5 tiempos de usuario | — | Marcas `performance.mark` del código o de librerías; solo informativo. |
| Animación no compuesta (1 elemento) | — | Es la transición de `color` del filtro activo de zonas (`.rg-map-tag`, «Todo Abancay»). Solo informativo: no afecta la puntuación. |
| 1 tarea larga | — | El arranque de Angular; baja con lo que se difiera de `App`. |
| Visibilidad de agentes: `llms.txt` no sigue las recomendaciones | — | **Hecho (PR #23):** `frontend/public/llms.txt` en Markdown con título, resumen, páginas públicas, sitemap y la API de solo lectura. |
| Visibilidad de agentes: el manifiesto ARD no es válido | — | **Hecho (PR #24):** PageSpeed pide `/.well-known/ard.json`. Se sirve un manifiesto vacío (`{"entries": []}`) desde `frontend/public/.well-known/`, porque no publicamos recursos para agentes. Un rewrite que excluía `/.well-known/` no funcionó: Vercel responde el `index.html` en cualquier ruta inexistente. La categoría se mide con `category=agentic-browsing` en la API de PageSpeed (dio 50 antes del cambio). |
