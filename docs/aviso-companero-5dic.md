# Aviso para el equipo: cambios del 3 al 5 de diciembre de 2026

Resumen de lo que entró a `main` desde tu último aporte (PR #5 del 3/12) hasta el PR #39, qué tienes que hacer para
ponerte al día y qué cuidar al programar a partir de ahora. El detalle técnico está en el
[plan de rendimiento](plan-rendimiento-movil.md) y en las [reglas para contribuir](../CONTRIBUTING.md).

## 1. Ponerte al día

```bash
git checkout main
git pull
cd frontend
npm ci          # cambiaron dependencias: Angular 21.2.24 -> 21.2.27, @angular/ssr y @angular/platform-server nuevos
npx ng build    # debe terminar sin líneas «ERROR» (ver punto 3.1)
npx ng test --watch=false
cd .. && node scripts/verificar-reglas.mjs
```

- **Backend:** hay una migración nueva, **V11** (`payment_refunds`, PR #37); Flyway la aplica sola al arrancar. No
  hay variables nuevas en Render. Basta con compilar de nuevo (`cd api && ./mvnw test`). Si tu rama ya tenía una
  V11 propia, renómbrala a V12 (ver regla 4 de CONTRIBUTING).
- Si tienes una rama propia empezada antes del 5/12, actualízala con `main` (`git merge main`) antes de seguir:
  `vercel.json`, `app.config.ts`, `app.ts` y los estilos cambiaron bastante.
- Ramas que **no** se fusionan: `perf/hidratacion-incremental` (experimento sin mejora, ver punto 4) y
  `origin/develop-Roger` (ya está contenida en `main`).

## 2. Qué cambió

Todo vino del [plan de rendimiento en celulares](plan-rendimiento-movil.md). **PageSpeed móvil del inicio: 67 → 97**
(accesibilidad, recomendaciones y SEO en 100; navegación con agentes 4/4). Search Console confirma que el inicio se
puede indexar.

| Tema | Qué se hizo | PR |
|---|---|---|
| Fotos de inmuebles | Ya no viajan en base64 dentro del JSON: `GET /api/v1/rooms/{id}/photos/{main\|n}?v=…` con caché inmutable y tamaños `&w=480\|800`. El listado público ya no expone correo ni datos de pago del propietario. | #9, #14, #15 |
| Imágenes del sitio | WebP 480/800/1200 + `srcset` (pipe `srcset`), `width`/`height` en las imágenes, fotos del carrusel bajo demanda, portada fija con prioridad alta. | #13, #22, #26, #27 |
| Íconos y tema | Font Awesome recortado a los íconos usados (154 kB → 13 kB) y script del tema oscuro en línea con su hash en la CSP. | #18 |
| CSS | 150 kB de CSS sin uso borrados; los estilos que solo usan modales y paneles van en `src/app/estilos-diferidos.css`, que se carga después. | #19, #20 |
| Caché de la API | El CDN de Vercel guarda búsqueda, listado y ficha 60 s (cabecera `Vercel-CDN-Cache-Control` en `RoomController`). Tras una escritura, el interceptor `cdn-cache` agrega `_v` para que quien escribió vea lo suyo. | #28 |
| Prerender del inicio | `/` se arma al compilar (`@angular/ssr`, `outputMode: "static"`) y Angular lo hidrata. Las demás rutas reciben `index.csr.html` (rewrite de `vercel.json`). | #30 |
| Agentes y CI | `llms.txt` y `.well-known/ard.json`. CI con caché de Maven y reintentos, y control nuevo del prerender (`frontend/scripts/verificar-prerender.mjs`). | #17, #23, #24, #30 |
| Otros | Barra del carrusel sincronizada, nieve sin reflujo, CLS 0 en el inicio. | #12, #25, #26 |
| Caché y CSS (5/12, noche) | Las WebP del sitio se piden con `?v=<huella>` y se guardan un año; `leaflet.css` salió de la hoja global y llega con el mapa (`LeafletStylesComponent`); se quitó la precarga de la portada de `index.html` (el HTML prerenderizado ya la trae) y su hash de la CSP; la API recomprime fotos subidas poco comprimidas. | #39 |

### Pagos, seguridad y moderación (PR #35–#37)

| Tema | Qué se hizo | PR |
|---|---|---|
| Reservas pagadas | Transiciones con 409: una reserva pagada no se cancela sin reembolsar antes en Mercado Pago; un pago que llega para una reserva ya cancelada no alquila el cuarto y queda para devolver (`reserva_no_vigente`). | #35 |
| Checkout | La preferencia vence a las 24 h, lleva `category_id` y el comprador; si vuelve sin sesión, el pago se confirma al iniciar sesión (`sessionStorage`). | #35 |
| Pasarela de pagos (admin) | Reemplaza a «Billeteras QR»: cuenta que cobra (prueba o real), medios activos, URLs, webhook y cobros por reembolsar (`GET /api/v1/admin/payments/gateway`). Su dirección ahora es `/admin/pasarela-pagos` (la vieja `/admin/billeteras` redirige). | #35, #37 |
| Reportes del admin | Los datos de usuario se escapan en el PDF y el Excel (`core/escapar-html.ts`): un título con HTML ya no se ejecuta. | #36 |
| Cobros por reembolsar | Tabla nueva `payment_refunds` (V11): un registro por cobro, así dos cobros de la misma reserva no se tapan. Los cobros duplicados ahora se listan, y devolverlos ya no deshace el pago bueno. | #37 |
| Moderación | **Solo se aprueba un anuncio con la tarifa de publicación pagada** (409 si no). El propietario ya no puede publicarse solo cambiando el estado (403). | #37 |
| Permisos del admin | `RoomServiceImpl` comparaba el rol (enum) con el texto `"ROLE_ADMIN"` y nunca reconocía al admin: editar o borrar anuncios ajenos desde el panel respondía 401. Corregido. | #37 |

## 3. Qué cuidar al programar ahora

Lo que rompe el sitio está en las [reglas para contribuir](../CONTRIBUTING.md) (reglas 1–11), y el CI revisa casi
todo. Lo nuevo de estos días:

1. **El inicio se arma también en el servidor (al compilar).** Ahí no existen `window`, `document` ni
   `localStorage`. En constructores, inicializadores de campos, `ngOnInit`, `effect` o plantillas de lo que aparece
   en el inicio (menú, hero, catálogo, zonas, comunidad, pie, avisos), usa `EN_NAVEGADOR` y `leerLocal()` de
   `core/almacen.ts`. **Si un componente falla al prerenderizar, `ng build` termina bien igual** y solo escribe
   `ERROR ReferenceError: window is not defined` en el log, pero el HTML sale a medias. El paso «Inicio
   prerenderizado completo» del CI (`verificar-prerender.mjs`) lo detecta. Revisa el log de `ng build` antes de
   subir.
2. **Nada de pedir la API al prerenderizar.** `loadRooms()` ya lo evita. Si agregas datos al inicio, que se pidan en
   el navegador y que el HTML muestre un esqueleto de carga, nunca datos de ejemplo ni un aviso de error.
3. **Scripts en línea = hash en la CSP.** Si cambias un `<script>` de `src/index.html` o algo que agregue scripts al
   HTML (por ejemplo, `withEventReplay()`), su hash va en `script-src` de `frontend/vercel.json`. Los verificadores
   te dicen el hash exacto.
4. **Íconos de Font Awesome:** al usar una clase `fa-…` nueva, `npm start` y `npm run build` regeneran
   `src/iconos/`. **Sube esos archivos**: el CI corre `recortar-iconos.mjs --check` y falla si no están al día.
   Solo hay íconos gratuitos (por ejemplo, `fa-shield-check` es de pago: se usa `fa-shield-halved`).
5. **Fotos nuevas del sitio** (`public/images/landing` o `demo`): `npm i --no-save sharp` y
   `node scripts/optimizar-imagenes.mjs` desde `frontend/`. Sube los `.webp` y `imagenes-responsivas.generated.ts`
   (ahí va la huella `v` que el `srcset` agrega como `?v=`: sin ella la foto no tiene caché larga, y si cambias una
   foto sin regenerarla, los navegadores siguen viendo la vieja hasta un año).
   En la plantilla: `[src]`, `[attr.srcset]="url | srcset"`, `sizes`, `width` y `height`.
6. **Estilos:** lo que solo usa un modal o un panel va en `src/app/estilos-diferidos.css`, no en `app.css` (que
   viaja en el JS inicial y ahora también en el HTML del inicio). Cuidado con clases que comparten elementos entre
   ambas hojas: el orden de la cascada cambió (ver el comentario de `core/estilos-diferidos.ts`).
7. **Datos con caché:** búsqueda, listado y ficha pueden llegar con hasta 60 s de atraso para quien no acaba de
   escribir (5 min mientras se actualiza). Si agregas una escritura que cambia inmuebles, que pase por `HttpClient`
   (así el interceptor `cdn-cache` marca `_v`).
8. **Navidad:** el HTML del inicio usa la fecha de compilación (`seasonal-theme.ts`). Fuera de temporada, el
   navegador corrige los adornos al hidratar; no hace falta volver a publicar.
9. **Probar el inicio:** en escritorio **y** a 412 px de ancho, en claro y oscuro, con y sin sesión. El salto de
   0,79 de CLS de estos días solo se veía en escritorio.
10. **Pagos:** el estado de un pago solo lo cambia `PaymentReconciler` (webhook y vuelta del comprador). No marques
    pagos ni `publicationFeePaid` a mano en otro lado. Para probar, la cuenta configurada es **de prueba** (la
    sección Pasarela de pagos lo indica).
11. **Estado de un anuncio:** pasa siempre por `changeStatus()` de `RoomServiceImpl` (aprobación con tarifa pagada,
    estados de moderación solo del admin). Para saber si alguien es admin, compara con `UserRole.ROLE_ADMIN`, no
    con un texto.
12. **Colores fijos a propósito** (p. ej. blanco sobre una foto, igual en ambos temas): agrega
    `/* color-fijo: motivo */` en la misma línea y `tokenizar-colores.py --report` lo deja pasar.

## 4. Decisiones tomadas y cosas archivadas

- **Opción B (prerenderizar también `/buscar` y las fichas): archivada.** Cada inmueble nuevo o editado solo se vería
  en ese HTML después del siguiente despliegue. Se retoma solo si el equipo lo decide.
- **Opción C (armar las páginas en cada visita con funciones de Vercel): archivada.** Respondería más lento (función
  + backend de Render que se duerme), cambia el despliegue y hoy el beneficio es chico: el inicio ya está en 97 y
  Google indexa bien las fichas.
- **Hidratación incremental: probada y descartada** (rama `perf/hidratacion-incremental`, sin fusionar). No mejoró
  el LCP y obliga a mantener 2 hashes en la CSP que cambian al actualizar Angular.

## 5. Recomendaciones y pendientes

- Trabajar siempre en una rama con pull request y esperar el CI en verde. `main` no tiene protección activada, así
  que la disciplina es del equipo.
- Medir PageSpeed desde la **web** (pagespeed.web.dev). La API de PSI falló a rachas con
  `net::ERR_CONNECTION_FAILED` hacia `*.vercel.app` (no es un problema del sitio: Search Console lo descarga bien).
- Mejoras chicas que quedan del informe de PageSpeed, de bajo riesgo y sin prisa:
  - entrega de imágenes (~48 KiB);
  - caché de `/images` y `/figma`: hoy duran 7 días porque sus nombres no tienen huella;
  - ~68 KiB de JS y ~15 KiB de CSS sin usar;
  - ~70 ms de bloqueo del primer pintado.
- La lista completa de pendientes (incluidos los de paneles externos: GA4, Search Console, Vercel) está en
  [pendientes manuales](pendientes-manuales.md).
