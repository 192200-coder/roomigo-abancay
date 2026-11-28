# Contexto para redactar el informe del laboratorio (pegar en Claude chat)

> **Instrucciones para Claude:** redacta en español, con tono académico y claro, el informe del «Laboratorio
> práctico de auditoría SEO» del curso de Comercio Electrónico. Usa **solo** los datos de este documento y de las
> capturas que adjunto; no inventes cifras. Si una captura muestra un número distinto al de las tablas, usa el de la
> captura e indica que PageSpeed varía unos puntos entre corridas. Donde corresponda una imagen, deja la marca
> `[Captura N: descripción]` usando la lista del final. Deja los datos de portada entre corchetes para completarlos.
> Formato: títulos, tablas y párrafos breves; extensión de 5 a 8 páginas.

## 1. Lo que pide la guía del docente

- **Actividad 1 – Evaluación del rendimiento:** analizar la página principal y el catálogo con PageSpeed Insights
  (móvil y ordenador) y completar una tabla por página: Rendimiento, Accesibilidad, Prácticas recomendadas, SEO, LCP,
  INP (si disponible), CLS y solución propuesta.
- **Actividad 2 – Evaluación de la indexación:** registrar el proyecto en Search Console y completar la tabla:
  Páginas indexadas, Páginas no indexadas, Errores 404, Sitemap, Estado HTTPS, Problemas de seguridad, Core Web
  Vitals (resultado y acción correctiva).
- **Actividad 3 – Optimización:** identificar cinco problemas, aplicar al menos tres mejoras técnicas, volver a
  ejecutar PageSpeed y comparar el antes y después; solicitar la validación de las correcciones de indexación
  cuando corresponda.
- **Evidencias:** capturas del análisis inicial y final; reporte de errores y cuadro comparativo de indicadores;
  descripción de mejoras y conclusiones sobre rendimiento y SEO.
- Umbrales de la guía: Lighthouse 0–49 deficiente, 50–89 necesita mejorar, 90–100 bueno. LCP bueno ≤ 2,5 s
  (deficiente > 4 s); INP bueno ≤ 200 ms (deficiente > 500 ms); CLS bueno ≤ 0,1 (deficiente > 0,25).
- La guía advierte: «Search Console puede requerir varios días para mostrar datos de un sitio recién publicado».

## 2. El proyecto

- **RoomiGo Abancay:** plataforma web para buscar, reservar y pagar habitaciones y departamentos en alquiler o venta
  en Abancay (Apurímac, Perú). Inquilinos buscan y reservan; propietarios publican; pagos de prueba con Mercado Pago.
- **Sitio publicado:** <https://roomigo-abancay-4u1s.vercel.app> (catálogo: `/buscar`, ficha: `/inmueble/<id>`).
- **Arquitectura:** frontend Angular 21 (aplicación de una sola página) en Vercel; backend Spring Boot (Java) en
  Render; base de datos PostgreSQL en Supabase. Todo en planes gratuitos. El backend gratuito se «duerme» tras
  15 minutos sin uso y tarda cerca de 1,5 minutos en despertar.
- **Fechas:** sitio publicado el 27/11/2026; mediciones y registro en Google el 28/11/2026.

## 3. Actividad 1 — PageSpeed Insights (antes → después)

Mediciones con la API oficial de PageSpeed Insights v5 (el mismo motor que pagespeed.web.dev). **Antes** = versión
publicada sin mejoras; **después** = versión con las mejoras. Mismas páginas y mismo método.

### Página principal (`/`)

| Indicador | Móvil (antes → después) | Ordenador (antes → después) | Solución aplicada / propuesta |
|---|---|---|---|
| Rendimiento | 74 → 82 | 99 → 98 | Mapa de Google diferido, fotos recomprimidas, carrusel que carga solo la foto visible |
| Accesibilidad | 93 → 100 | 93 → 100 | Contraste AA del texto secundario; botones del carrusel de 24×24 px |
| Prácticas recomendadas | 100 → 100 | 100 → 100 | — |
| SEO | 92 → 100 | 92 → 100 | `robots.txt` válido; título, descripción y canonical por página |
| LCP | 9,7 s → 4,1 s | 1,0 s → 1,0 s | Propuesta: primera foto fija precargada o prerender en el servidor |
| INP | Sin datos de usuarios reales | Sin datos de usuarios reales | Se mide con visitantes reales en Google Analytics 4 |
| CLS | 0 → 0 | 0 → 0 | Fuentes propias con métricas de respaldo |
| FCP | 1,7 s → 2,3 s | 0,4 s → 0,2 s | Ver nota 3 |

### Catálogo (`/buscar`)

| Indicador | Móvil (antes → después) | Ordenador (antes → después) | Solución aplicada / propuesta |
|---|---|---|---|
| Rendimiento | 88 → 87 | 88 → 100 | Fuentes e íconos servidos por el propio sitio; caché de un año |
| Accesibilidad | 96 → 100 | 96 → 100 | Contraste AA; nombre accesible en las tarjetas |
| Prácticas recomendadas | 100 → 100 | 100 → 100 | — |
| SEO | 92 → 100 | 92 → 100 | `robots.txt`; metadatos por vista |
| LCP | 2,8 s → 4,1 s | 1,8 s → 0,8 s | Ver nota 2; propuesta: prerender |
| INP | Sin datos de usuarios reales | Sin datos de usuarios reales | Google Analytics 4 |
| CLS | 0 → 0 | 0,133 → 0 | Alto reservado mientras cargan los resultados |
| FCP | 2,8 s → 0,9 s | 0,4 s → 0,2 s | — |

### Ficha de un inmueble (medición adicional)

| Dispositivo | Rendimiento | Accesibilidad | SEO | LCP | CLS |
|---|---|---|---|---|---|
| Móvil | 73 → 78 | 96 → 100 | 92 → 100 | 7,6 s → 6,2 s | 0 → 0 |
| Ordenador | 85 → 98 | 96 → 100 | 92 → 100 | 1,7 s → 1,1 s | 0,185 → 0 |

**Notas de lectura**
1. Accesibilidad y SEO llegaron a 100 en las seis mediciones (3 páginas × 2 dispositivos).
2. Catálogo en móvil (88 → 87; LCP 2,8 → 4,1 s): la página aparece antes (FCP 2,8 → 0,9 s), pero ahora el elemento
   más grande es el texto de los resultados, que llega desde el backend. Es la misma causa que el LCP del inicio.
3. FCP del inicio en móvil (1,7 → 2,3 s): empeoró en esa corrida, aunque mejoró en catálogo y ficha. Causa probable:
   la hoja de estilos ahora incluye los íconos (unos 20 KB comprimidos). Conviene confirmarlo con varias corridas.
4. La diferencia del inicio en ordenador (99 → 98) está dentro de la variación normal entre corridas.
5. INP no aparece porque Google solo publica datos de usuarios reales (Chrome UX Report) en sitios con tráfico
   suficiente.

## 4. Actividad 2 — Search Console (estado al 28/11/2026)

- Propiedad tipo **Prefijo de URL** (`https://roomigo-abancay-4u1s.vercel.app/`), **verificada con archivo HTML**.
  El tipo «Dominio» no se puede usar porque exige verificación DNS y el subdominio `vercel.app` no es propio.
- Sitemap enviado: `sitemap.xml` con 28 URL (inicio, catálogo y 26 fichas). Se comprobó que el archivo responde
  200, con tipo `application/xml`, XML válido, y que Googlebot puede descargarlo; `robots.txt` lo declara.

| Elemento evaluado | Resultado | Acción correctiva |
|---|---|---|
| Páginas indexadas | 0 por ahora. Informe «Páginas»: «Se están procesando los datos; vuelve a comprobar esta sección mañana» | Indexación solicitada con «Inspección de URLs»; volver a revisar en unos días |
| Páginas no indexadas | Página principal: **«Rastreada: actualmente sin indexar»** (último rastreo 28/11/2026, 02:05). Las vistas privadas (`/inquilino`, `/propietario`, `/admin`, `/cuenta`, `/favoritos`, `/ingresar`) se excluyen **a propósito** con `robots.txt` y `noindex` | Según la guía, revisar calidad del contenido. Causa probable: el contenido se genera con JavaScript y llega del backend, que podía estar dormido cuando Google renderizó. **Aplicado:** «ping» gratuito cada 10 min con GitHub Actions para que el backend siempre responda, y nueva solicitud de indexación. **Propuesto:** prerenderizar las páginas públicas |
| Errores 404 | Ninguno reportado; las rutas públicas responden 200 | Revisar el informe cuando haya datos |
| Sitemap | Enviado el 28/11. Estado: **«No se ha podido obtener»**; en la inspección de la URL figura «Error temporal de procesamiento». El archivo sí es accesible (comprobado) | Habitual en propiedades nuevas; esperar el procesamiento y reenviarlo si sigue igual en 2–3 días |
| Estado HTTPS | Todo el sitio por HTTPS (certificado de Vercel) | — |
| Problemas de seguridad | Sin problemas detectados; sin acciones manuales | — |
| Core Web Vitals | «No hay suficientes datos»: el informe necesita tráfico real de Chrome | Medición propia de LCP, INP y CLS de visitantes reales con Google Analytics 4 |

**Rendimiento → Resultados de búsqueda** (clics, impresiones, CTR = clics ÷ impresiones × 100, posición media):
sin datos todavía porque el sitio aún no está indexado. Explicar la fórmula y que se llenará con el tiempo.

## 5. Actividad 3 — Problemas encontrados y mejoras aplicadas

Se identificaron **8 problemas** (la guía pide 5) con Lighthouse/PageSpeed y se aplicaron **8 mejoras** (la guía
pide 3):

| # | Problema detectado | Mejora aplicada | Tipo de problema según la guía |
|---|---|---|---|
| 1 | Google Maps cargaba unos 485 KiB de JavaScript al abrir el inicio | El mapa se carga solo cuando el usuario llega a él | Exceso de JavaScript |
| 2 | Imágenes pesadas | Recomprimidas: de 3,0 a 1,5 MiB | Imágenes pesadas |
| 3 | El carrusel descargaba 8 fotos a la vez | Solo la foto visible (con prioridad alta) y la siguiente | Imágenes fuera de pantalla (carga diferida) |
| 4 | Desplazamientos de contenido (CLS 0,133–0,378) | Alto reservado mientras cargan los datos | Desplazamiento inesperado de elementos |
| 5 | Fuentes de 3 servidores externos que bloqueaban el primer pintado | Fuentes e íconos servidos por el propio sitio con `font-display: swap` y métricas de respaldo | Recursos que bloquean la renderización |
| 6 | Caché ineficiente | Caché `immutable` de un año para archivos con huella (hash) | Caché ineficiente |
| 7 | Contraste insuficiente y botones pequeños | Contraste AA y áreas táctiles de 24×24 px | Accesibilidad |
| 8 | Sin `robots.txt` válido y el mismo título en todas las páginas | `robots.txt`, `sitemap.xml`, título/descripción/canonical por vista y `noindex` en vistas privadas | SEO técnico |

**Validación de indexación:** no hay errores de indexación que validar todavía (Search Console aún procesa el
sitio); se solicitó la indexación de la página principal y del catálogo.

**Pendiente (propuesta):** el LCP en móvil del inicio, el catálogo y la ficha depende de datos que llegan del
backend, por lo que el navegador no puede adelantar su descarga. Solución propuesta: prerenderizar las páginas
públicas en el servidor (Angular SSR) o mostrar un primer contenido fijo mientras llegan los datos. Esta misma
mejora ayudaría a la indexación («Rastreada: actualmente sin indexar»).

## 6. Complemento: Google Analytics 4 (visitas de usuarios)

- Propiedad «RoomiGo Abancay» con ID `G-BFCD3G3GD4`, instalada el 28/11 y comprobada en el sitio publicado.
- Respeta la privacidad: no se carga nada de Google hasta que el visitante acepta el aviso de medición (se puede
  cambiar en Configuración).
- Mide páginas vistas, búsquedas (`search`), fichas vistas (`view_item`), favoritos (`add_to_wishlist`),
  solicitudes de reserva o visita (`generate_lead`), inicio de pago (`begin_checkout`), registro e inicio de sesión
  (`sign_up`, `login`) y las Core Web Vitals de visitantes reales (eventos `LCP`, `INP`, `CLS`, `FCP`, `TTFB`).
- Es la respuesta a «INP sin datos»: el sitio mide su propio INP con usuarios reales mientras Google no tenga
  suficientes datos.
- Datos de las capturas de Tiempo real: `[usuarios activos y eventos que se ven en la captura]`.

## 7. Conclusiones sugeridas

- Accesibilidad y SEO pasaron a 100 en todas las páginas y dispositivos medidos.
- En ordenador, el catálogo subió de 88 a 100 y la ficha de 85 a 98; los desplazamientos de contenido
  desaparecieron (CLS 0).
- En móvil, el inicio subió de 74 a 82 y su LCP bajó de 9,7 a 4,1 s, aunque aún no llega al umbral «bueno»
  (≤ 2,5 s). La causa restante es que el contenido principal llega del backend; la mejora propuesta es el prerender.
- Search Console ya rastreó el sitio, pero la indexación, el sitemap y Core Web Vitals tardarán días en mostrar
  datos, como advierte la guía. Se dejaron las bases: propiedad verificada, sitemap, `robots.txt`, metadatos por
  página y exclusión intencional de las vistas privadas.
- Google Analytics 4 complementa a Search Console con datos de comportamiento y velocidad de usuarios reales.

## 8. Capturas adjuntas (para colocar en el informe)

Ajusta la numeración a las capturas que realmente adjunte:

1. PageSpeed — Inicio, móvil (puntuaciones y métricas) — análisis final.
2. PageSpeed — Inicio, ordenador — análisis final.
3. PageSpeed — Catálogo `/buscar`, móvil — análisis final.
4. PageSpeed — Catálogo `/buscar`, ordenador — análisis final.
5. Search Console — Indexación → Sitemaps (estado del `sitemap.xml`).
6. Search Console — Inspección de URLs de la página principal («Rastreada: actualmente sin indexar», último rastreo).
7. Search Console — Indexación → Páginas («Se están procesando los datos»).
8. Search Console — Seguridad y acciones manuales (sin problemas).
9. Search Console — Core Web Vitals («No hay suficientes datos»).
10. Google Analytics 4 — Informes → Tiempo real.
11. Google Analytics 4 — Eventos recibidos.

El análisis **inicial** se documenta con la tabla «antes» obtenida con la API oficial de PageSpeed (sección 3).

## 9. Referencias

- Google Developers. *Acerca de PageSpeed Insights.* <https://developers.google.com/speed/docs/insights/v5/about?hl=es-419>
- Ayuda de Search Console. <https://support.google.com/webmasters/answer/7440203?hl=es>
- web.dev. *Core Web Vitals.* <https://web.dev/articles/vitals>
