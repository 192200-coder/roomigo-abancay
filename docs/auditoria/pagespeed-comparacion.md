# PageSpeed Insights — antes y después (sitio publicado)

Mediciones oficiales con la **API de PageSpeed Insights v5** sobre `https://roomigo-abancay-4u1s.vercel.app`, el 28 de
noviembre de 2026: **antes** = versión publicada sin las mejoras (commit `9d270b6`); **después** = versión con las
mejoras (commit `f4eb96f`). Mismas páginas, mismo método (`scripts/auditoria-pagespeed.mjs`). Detalle completo de
cada corrida: [`pagespeed-antes.md`](pagespeed-antes.md) y [`pagespeed-despues.md`](pagespeed-despues.md).

> **Seguimiento del 3/12** (mediana de 3 corridas, tras bajar la carga inicial a 977 kB): inicio en móvil 82 → 90.
> Ver [`pagespeed-3dic.md`](pagespeed-3dic.md).

| Página | Dispositivo | Rendimiento | Accesibilidad | Prácticas | SEO | LCP | CLS | FCP |
|---|---|---|---|---|---|---|---|---|
| Inicio | Móvil | 74 → **82** | 93 → **100** | 100 → 100 | 92 → **100** | 9.7 s → 4.1 s | 0.000 → 0.000 | 1.7 s → 2.3 s |
| Inicio | Ordenador | 99 → 98 | 93 → **100** | 100 → 100 | 92 → **100** | 1.0 s → 1.0 s | 0.000 → 0.000 | 0.4 s → 0.2 s |
| Búsqueda | Móvil | 88 → 87 | 96 → **100** | 100 → 100 | 92 → **100** | 2.8 s → 4.1 s | 0.000 → 0.000 | 2.8 s → 0.9 s |
| Búsqueda | Ordenador | 88 → **100** | 96 → **100** | 100 → 100 | 92 → **100** | 1.8 s → 0.8 s | 0.133 → 0.000 | 0.4 s → 0.2 s |
| Ficha | Móvil | 73 → **78** | 96 → **100** | 100 → 100 | 92 → **100** | 7.6 s → 6.2 s | 0.000 → 0.000 | 1.7 s → 0.9 s |
| Ficha | Ordenador | 85 → **98** | 96 → **100** | 100 → 100 | 92 → **100** | 1.7 s → 1.1 s | 0.185 → 0.000 | 0.4 s → 0.2 s |

## Lectura

- **Accesibilidad y SEO llegan a 100 en las seis mediciones** (contraste AA, áreas táctiles, `robots.txt`, metadatos).
- **Ordenador:** búsqueda 88 → 100 y ficha 85 → 98; los desplazamientos (CLS 0,133 y 0,185) desaparecen.
- **Móvil:** el inicio sube de 74 a 82 y su LCP baja de 9,7 a 4,1 s (mapa diferido, fotos más livianas, carrusel que
  ya no descarga 8 fotos). La ficha sube de 73 a 78.
- **Búsqueda en móvil (88 → 87, LCP 2,8 → 4,1 s):** la página aparece antes (FCP 2,8 → 0,9 s), pero ahora su
  elemento más grande es un texto de los resultados, que llega de la API; antes, al pintar más tarde, el elemento
  más grande ya estaba en el primer pintado. Es la misma causa que el LCP del inicio (ver propuesta).
- **FCP del inicio en móvil 1,7 → 2,3 s:** empeoró en esta corrida, aunque en búsqueda y ficha mejoró (2,8 → 0,9 s y
  1,7 → 0,9 s). Posible causa: el CSS propio ahora incluye los íconos de Font Awesome (20 KB comprimidos) y bloquea
  el primer pintado; conviene confirmarlo con varias corridas antes de cambiar nada.
- La puntuación de una sola corrida varía unos puntos; la diferencia del inicio en ordenador (99 → 98) está dentro de
  esa variación.
- **INP:** «sin datos de usuarios reales»: Google solo los publica para sitios con mucho tráfico. RoomiGo los mide de
  sus propios visitantes con Google Analytics 4 (eventos `INP`, `LCP`, `CLS`).

## Propuesta pendiente

El contenido principal del inicio, la búsqueda y la ficha llega de la API (Render), así que el navegador no puede
descubrirlo antes de que Angular lo pida. Opciones: prerenderizar esas páginas en el servidor (Angular SSR) o mostrar
un primer contenido fijo (foto y texto propios precargados) mientras llegan los datos.
