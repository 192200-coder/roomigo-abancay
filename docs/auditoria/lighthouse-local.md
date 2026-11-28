# Auditoría con Lighthouse en local — antes y después (27/11/2026)

Medición previa a publicar el frontend, con **Lighthouse 13.6** (el mismo motor de PageSpeed Insights) sobre el build
de producción servido como en Vercel (rutas a `index.html`, `/api/v1` reenviado al backend de Render, cabeceras
de `vercel.json`). Móvil = Moto G Power simulado con red 4G lenta y CPU ×4; ordenador = perfil de escritorio.

La evidencia oficial del laboratorio se toma con **PageSpeed Insights sobre el dominio publicado**
(`node scripts/auditoria-pagespeed.mjs https://<dominio> antes|despues`); estas cifras sirven para comparar.

| Página | Dispositivo | Rendimiento | Accesibilidad | Prácticas | SEO | LCP | CLS | FCP |
|---|---|---|---|---|---|---|---|---|
| Inicio | Móvil | 23 → **45** | 93 → **100** | 78 → 78* | 92 → **100** | 11.8 s → 8.2 s | 0.217 → **0.000** | 3.9 s → 1.0 s |
| Inicio | Ordenador | 94 → **93** | 93 → **100** | 78 → 78* | 92 → **100** | 1.4 s → 1.7 s | 0.054 → **0.000** | 0.9 s → 0.3 s |
| Búsqueda | Móvil | 73 → **93** | 96 → **100** | 78 → 78* | 92 → **100** | 3.6 s → 1.0 s | 0.000 → **0.000** | 3.6 s → 1.0 s |
| Búsqueda | Ordenador | 82 → **94** | 96 → **100** | 78 → 78* | 92 → **100** | 2.1 s → 1.6 s | 0.150 → **0.000** | 0.9 s → 0.3 s |
| Ficha | Móvil | 33 → **59** | 96 → **100** | 78 → 78* | 92 → **100** | 9.9 s → 7.7 s | 0.378 → **0.000** | 3.5 s → 1.0 s |
| Ficha | Ordenador | 83 → **94** | 96 → **100** | 78 → 78* | 92 → **100** | 1.7 s → 1.4 s | 0.185 → **0.000** | 0.9 s → 0.3 s |

\* «Prácticas recomendadas» queda en 78 solo por dos auditorías propias de la prueba local (`is-on-https` y
`redirects-http`: el servidor local usa HTTP). En Vercel, con HTTPS, desaparecen.

**Variación:** en esta máquina el TBT del inicio en móvil varía mucho entre corridas del mismo build (de 0,6 s a 6,4 s),
por eso no se usa para comparar; las demás cifras son estables. Un caso medido 5 veces con el build final: CLS 0 en
las 5, rendimiento 44–56.

## Problemas encontrados (Actividad 3) y mejoras aplicadas

| # | Problema detectado por Lighthouse | Mejora aplicada | Efecto medido |
|---|---|---|---|
| 1 | Google Maps cargaba ~485 KiB de JavaScript al abrir el inicio aunque el mapa está al final (TBT, hilo principal) | El mapa se monta con `@defer (on viewport)` solo al llegar a él, con un marcador del mismo alto | 0 peticiones a Google Maps al cargar |
| 2 | Imágenes pesadas (hasta 363 KiB; «image delivery» con 0,5–1,2 MiB de ahorro posible) | Recompresión mozjpeg progresiva, máx. 1200 px, mismos nombres (las rutas guardadas en la base siguen valiendo) | 3 054 → 1 492 KiB (−51 %) |
| 3 | El carrusel descargaba sus 8 fotos a la vez | Solo la foto visible (con `fetchpriority="high"`) y la siguiente; el resto, `loading="lazy"` | Menos competencia con el LCP |
| 4 | Desplazamientos: el pie «saltaba» en la ficha (CLS 0,378) y el panel de cercanos en la búsqueda (0,15) | Área principal de al menos una pantalla de alto; el estado «cargando» reserva el alto de la grilla | CLS 0 |
| 5 | Fuentes de 3 servidores externos con CSS que bloquea el pintado; íconos con `font-display: block`; el título cambiaba de tamaño al llegar la fuente (CLS 0,217, «Web font loaded») | Fuentes propias (variables, solo latín), Font Awesome desde el paquete con `swap`, y respaldo Arial con métricas ajustadas (`size-adjust`) | FCP móvil 3,9 → 1,0 s; CLS 0 |
| 6 | Caché ineficiente | `Cache-Control: immutable` de un año para archivos con hash y una semana para fotos (`vercel.json`) | — |
| 7 | Contraste insuficiente (3,5–4,4:1) en textos secundarios y puntos del carrusel de 7 px | Gris secundario `#5b6b82` (≥ 4,82:1 en todos los fondos) y botones de 24×24 px | Accesibilidad 93–96 → 100 |
| 8 | `robots.txt` inexistente (la ruta devolvía la página) y mismo título en todas las vistas | `robots.txt`, sitemap generado desde la API, título/descripción/canonical/Open Graph por vista y `noindex` en vistas privadas | SEO 92 → 100 |

## Pendiente (propuesta)

- **LCP del inicio en móvil (~8 s en local):** el elemento principal es la primera foto del carrusel, cuya dirección
  llega de la API (la publicación destacada), así que el navegador no puede descubrirla antes. Mejorarlo implica un
  cambio de diseño: una primera diapositiva fija con imagen propia precargada, o prerenderizar el inicio en el servidor.
