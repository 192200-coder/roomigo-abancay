# PageSpeed Insights — seguimiento del 3 de diciembre de 2026

Sitio: <https://roomigo-abancay-4u1s.vercel.app> · Fuente: API de PageSpeed Insights v5 (misma clave y método que
[`pagespeed-comparacion.md`](pagespeed-comparacion.md)) · Hora: 18:19–18:45 (Perú).

Qué cambió desde la medición del 28/11: carga inicial de 1,37 MB a 977 kB (paneles y modales en trozos diferidos),
sesión en cookie, mapa con GPS, avisos rediseñados y fotos reales de Abancay, Tamburco y Patibamba en «Barrios».

**Método:** 3 corridas por página y dispositivo, con un parámetro distinto en cada URL para que Google no devuelva un
resultado guardado. La tabla muestra la **mediana**; la columna «Corridas» muestra las tres puntuaciones de
rendimiento para que se vea cuánto varían. La ficha medida es `/inmueble/30` (la primera que devuelve la API).

| Página | Dispositivo | Corridas | Rendimiento | Accesibilidad | Prácticas | SEO | LCP | CLS | FCP |
|---|---|---|---|---|---|---|---|---|---|
| Inicio | Móvil | 90 / 90 / 86 | **90** | 100 | 100 | 100 | 3,6 s | 0,000 | 0,9 s |
| Inicio | Ordenador | 99 / 95 / 99 | **99** | 100 | 100 | 100 | 0,9 s | 0,000 | 0,2 s |
| Búsqueda | Móvil | 76 / 78 / 78 | **78** | 100 | 100 | 100 | 6,0 s | 0,000 | 0,9 s |
| Búsqueda | Ordenador | 98 / 98 / 99 | **98** | 100 | 100 | 100 | 1,1 s | 0,000 | 0,2 s |
| Ficha | Móvil | 76 / 74 / 77 | **76** | 100 | 100 | 100 | 6,6 s | 0,000 | 0,9 s |
| Ficha | Ordenador | 99 / 96 / 99 | **99** | 100 | 100 | 100 | 0,9 s | 0,000 | 0,2 s |

## Comparación con el 28/11 («después»)

| Página | Móvil | Ordenador |
|---|---|---|
| Inicio | 82 → **90** (LCP 4,1 → 3,6 s; FCP 2,3 → 0,9 s) | 98 → 99 |
| Búsqueda | 87 → 78 (LCP 4,1 → 6,0 s) | 100 → 98 |
| Ficha | 78 → 76 (LCP 6,2 → 6,6 s) | 98 → 99 |

## Lectura

- **Accesibilidad, prácticas recomendadas y SEO siguen en 100** en las seis combinaciones, y no hay
  desplazamientos de contenido (CLS 0).
- **Inicio en móvil: 82 → 90.** La carga diferida de paneles y modales se nota: el primer pintado baja de 2,3 a
  0,9 s, que resuelve la duda que dejó la medición del 28/11. Su elemento más grande (LCP) es la primera foto del
  carrusel (58 kB, con prioridad alta).
- **Ordenador:** entre 98 y 99 en las tres páginas; las diferencias están dentro de la variación normal.
- **Búsqueda y ficha en móvil siguen entre 76 y 78**, con LCP de 6 s. Es la causa que ya se había anotado: su
  elemento más grande llega de la API (Render), así que el navegador no lo conoce hasta que Angular lo pide. La
  propuesta sigue siendo prerenderizar las páginas públicas o mostrar un primer contenido fijo.
- **La variación es grande en móvil.** Una corrida suelta de las 18:19, sin repetir, dio 71 en el inicio y 98 en la
  búsqueda: por eso se toma la mediana de 3. Para comparar dos versiones conviene repetir siempre el mismo método.
- **INP:** sin datos de usuarios reales en PageSpeed (hace falta mucho tráfico); se mide en GA4.

## Después de medir

- Las fotos de «Barrios» pesaban 279 kB (Abancay), 461 kB (Tamburco) y 576 kB (Patibamba, a 4160 px de ancho).
  Tienen `loading="lazy"`, pero en el móvil de prueba se descargan al inicio porque quedan cerca de la pantalla. No
  son el LCP, pero competían con él por la red. Se recomprimieron a 960 px de ancho (las tarjetas miden unos 400 × 180
  px), JPEG progresivo y sin metadatos: **1,3 MB → 427 kB**. Se borraron las fotos anteriores, que ya no se usaban.
