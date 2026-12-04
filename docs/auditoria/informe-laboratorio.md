# Laboratorio de auditoría SEO y rendimiento — RoomiGo Abancay

Sitio: <https://roomigo-abancay-4u1s.vercel.app> · Fecha de las mediciones: 28 de noviembre de 2026 (seguimiento
el 3 de diciembre) ·
Herramientas: PageSpeed Insights (API v5), Google Search Console y Google Analytics 4.

## Actividad 1 — Evaluación del rendimiento (PageSpeed Insights)

Medición inicial (antes de las mejoras) y final (después), en el sitio publicado. Detalle:
[`pagespeed-comparacion.md`](pagespeed-comparacion.md).

### Página principal (`/`)

| Indicador | Móvil (antes → después) | Ordenador (antes → después) | Solución aplicada / propuesta |
|---|---|---|---|
| Rendimiento | 74 → **82** | 99 → 98 | Mapa de Google diferido, fotos recomprimidas, carrusel que carga solo la foto visible |
| Accesibilidad | 93 → **100** | 93 → **100** | Contraste AA del texto secundario y botones del carrusel de 24×24 px |
| Prácticas recomendadas | 100 → 100 | 100 → 100 | — |
| SEO | 92 → **100** | 92 → **100** | `robots.txt` válido, título, descripción y canonical por página |
| LCP | 9,7 s → **4,1 s** | 1,0 s → 1,0 s | Propuesta: primera foto fija precargada o prerender en el servidor |
| INP | Sin datos de usuarios reales | Sin datos de usuarios reales | Se mide con usuarios reales en GA4 (evento `INP`) |
| CLS | 0 → 0 | 0 → 0 | Fuentes propias con métricas de respaldo |

### Catálogo (`/buscar`)

| Indicador | Móvil (antes → después) | Ordenador (antes → después) | Solución aplicada / propuesta |
|---|---|---|---|
| Rendimiento | 88 → 87 | 88 → **100** | Fuentes e íconos servidos por el sitio, caché de un año |
| Accesibilidad | 96 → **100** | 96 → **100** | Contraste AA y nombre accesible de las tarjetas |
| Prácticas recomendadas | 100 → 100 | 100 → 100 | — |
| SEO | 92 → **100** | 92 → **100** | `robots.txt`, metadatos por vista |
| LCP | 2,8 s → 4,1 s | 1,8 s → **0,8 s** | En móvil el elemento más grande ahora es texto que llega de la API; propuesta: prerender |
| INP | Sin datos de usuarios reales | Sin datos de usuarios reales | GA4 (evento `INP`) |
| CLS | 0 → 0 | 0,133 → **0** | Alto reservado mientras cargan los resultados |

### Seguimiento del 3/12

Nueva medición (mediana de 3 corridas por página), tras reducir la carga inicial de 1,37 MB a 977 kB. Detalle:
[`pagespeed-3dic.md`](pagespeed-3dic.md).

| Página | Móvil (28/11 → 3/12) | Ordenador (28/11 → 3/12) |
|---|---|---|
| Inicio | 82 → **90** (LCP 4,1 → 3,6 s) | 98 → 99 |
| Catálogo | 87 → 78 (LCP 4,1 → 6,0 s) | 100 → 98 |
| Ficha | 78 → 76 (LCP 6,2 → 6,6 s) | 98 → 99 |

Accesibilidad, prácticas recomendadas y SEO siguen en 100 en todas. El catálogo y la ficha en móvil siguen
limitados por los datos que llegan de la API (ver «Pendiente» en las conclusiones).

## Actividad 2 — Evaluación de la indexación (Search Console)

Propiedad «Prefijo de URL» creada y **verificada** el 28/11 con archivo HTML.

| Elemento evaluado | Resultado | Acción correctiva |
|---|---|---|
| Páginas indexadas | 0 al 3/12. La solicitud de indexación del 3/12 la rechazó Search Console por el límite diario de solicitudes | Volver a solicitarla otro día; el sitemap ya le indica a Google todas las páginas públicas |
| Páginas no indexadas | Inicio: «Rastreada: actualmente sin indexar». Las vistas privadas (`/inquilino`, `/propietario`, `/admin`, `/cuenta`, `/favoritos`, `/ingresar`) se excluyen **a propósito** con `robots.txt` y `noindex` | **Causa encontrada el 30/11:** `robots.txt` bloqueaba `/api/`, así que Google veía las fichas vacías y con la canónica de `/buscar`; además faltaban enlaces `<a href>` entre páginas. **Aplicado:** `/api/` desbloqueado (sus respuestas llevan `X-Robots-Tag: noindex`), enlaces reales, reintentos si el backend tarda y ping cada 10 min. La prueba en tiempo real del 30/11 dice **«La página se puede indexar»**. **Propuesto:** prerenderizar las páginas públicas |
| Errores 404 | Ninguno reportado: las rutas públicas responden 200 | Revisar el informe cuando haya datos |
| Sitemap | `sitemap.xml` enviado el 28/11 (28 URLs) y regenerado el 30/11: hoy tiene 32 URLs (inicio, catálogo y 30 fichas). Estado «No se ha podido obtener» («Error temporal de procesamiento» en la inspección), habitual en propiedades nuevas; el archivo responde 200, `application/xml`, XML válido, accesible para Googlebot | Esperar el procesamiento de Google; reenviar solo si sigue así en 2–3 días |
| Estado HTTPS | Todo el sitio por HTTPS (Vercel) | — |
| Problemas de seguridad | Sin problemas de seguridad ni acciones manuales | — |
| Core Web Vitals | Sin datos suficientes: el informe necesita tráfico de Chrome | Medición propia con usuarios reales en GA4 |

## Actividad 3 — Optimización

Se identificaron 8 problemas con Lighthouse y se aplicaron 8 mejoras técnicas; tabla completa en
[`lighthouse-local.md`](lighthouse-local.md):

1. Google Maps cargaba ~485 KiB de JavaScript al abrir el inicio → se carga solo al llegar al mapa.
2. Imágenes pesadas → recomprimidas (3,0 → 1,5 MiB).
3. El carrusel descargaba 8 fotos a la vez → solo la visible (con prioridad alta) y la siguiente.
4. Desplazamientos de contenido (CLS 0,133–0,378) → alto reservado mientras carga.
5. Fuentes de 3 servidores externos que bloqueaban el pintado → fuentes propias con `font-display: swap` y
   métricas de respaldo.
6. Caché ineficiente → `immutable` de un año para archivos con hash.
7. Contraste insuficiente y botones pequeños → contraste AA y áreas de 24×24 px.
8. Sin `robots.txt` y mismo título en todas las páginas → `robots.txt`, `sitemap.xml`, metadatos por vista y
   `noindex` en vistas privadas.

## Medición de visitas (Google Analytics 4)

- Propiedad «RoomiGo Abancay» (`G-BFCD3G3GD4`), instalada y comprobada en el sitio publicado el 28/11.
- Solo se activa si el visitante acepta el aviso de medición (se puede cambiar en Configuración).
- Mide páginas vistas, búsquedas, fichas vistas, favoritos, solicitudes de reserva y de visita, inicio de pago, y las
  Core Web Vitals (LCP, INP, CLS) de visitantes reales.

## Conclusiones

- **Accesibilidad y SEO pasaron a 100** en todas las páginas y dispositivos medidos.
- En **ordenador**, el catálogo subió de 88 a 100 y los desplazamientos de contenido desaparecieron.
- En **móvil**, el inicio subió de 74 a 82 y su LCP bajó de 9,7 a 4,1 s; en el seguimiento del 3/12 llegó a **90**
  (LCP 3,6 s) gracias a la carga diferida de paneles y modales.
- **Pendiente:** el LCP en móvil del inicio y del catálogo depende de datos que llegan del servidor. La mejora
  propuesta es prerenderizar esas páginas o mostrar un primer contenido fijo.
- La causa de «Rastreada: actualmente sin indexar» se encontró y corrigió el 30/11 (`robots.txt` bloqueaba la API).
  Google puede tardar desde días hasta semanas en indexar un sitio nuevo en `vercel.app`, como advierte la guía del
  laboratorio.
