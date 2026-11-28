# Calidad, tráfico y SEO con herramientas de Google (gratis)

Guía para el laboratorio de **PageSpeed Insights y Search Console** del curso, más **Google Analytics 4** para medir
visitas. Todo es gratuito y ninguna herramienta pide tarjeta (no actives facturación en Google Cloud).

| Herramienta | Para qué | Estado en RoomiGo |
|---|---|---|
| **PageSpeed Insights** | Velocidad, accesibilidad, buenas prácticas y SEO por página (móvil y ordenador) | Mejoras aplicadas y medidas antes/después: [`auditoria/lighthouse-local.md`](auditoria/lighthouse-local.md). Falta medir el dominio publicado |
| **Search Console** | Indexación en Google, búsquedas, sitemap, Core Web Vitals, seguridad | `robots.txt`, sitemap, títulos y `noindex` listos. Falta registrar el sitio |
| **Google Analytics 4** | Visitantes, páginas vistas, acciones (búsquedas, reservas, visitas) y velocidad real | Código listo y desactivado. Falta crear la propiedad y pegar el ID |
| **Looker Studio** (opcional) | Un tablero para mostrar todo al docente | Se arma con GA4 + Search Console |

Requisito para todo: el frontend publicado en Vercel ([`despliegue-vercel.md`](despliegue-vercel.md)). En los pasos,
`https://<dominio>` es tu dominio de Vercel, sin `/` al final.

---

## 1. PageSpeed Insights (Actividad 1)

### Orden para tener «antes» y «después» del sitio real
1. Publica en Vercel la versión **sin** las mejoras (commit `9d270b6` de `main`) y mide: es el **antes**
   (`node scripts/auditoria-pagespeed.mjs https://<dominio> antes`).
2. Se suben las mejoras (`git push`); Vercel vuelve a desplegar solo.
3. Mide otra vez: es el **después** (`... https://<dominio> despues`) y compara las dos tablas.

### Desde la web (lo que pide el documento)
1. Abre `https://roomigo-api.onrender.com/health` y espera a que diga `UP` (si el backend dormía, la primera medición
   saldría peor por el arranque en frío).
2. Entra a <https://pagespeed.web.dev/>, pega `https://<dominio>/` → **Analizar**. Revisa las pestañas **Móvil** y
   **Ordenador** y toma captura de cada una (evidencia «análisis inicial / final»).
3. Repite con `https://<dominio>/buscar` (el catálogo) y una ficha `https://<dominio>/inmueble/<id>`.

### Con el script (llena la tabla solo)
Hace lo mismo con la API oficial de PageSpeed y guarda la tabla en `docs/auditoria/pagespeed-<etiqueta>.md`:

```powershell
node scripts/auditoria-pagespeed.mjs https://<dominio> despues
```

Si responde **429** (la cuota anónima de Google está agotada), crea una clave gratis:
Google Cloud Console → **APIs y servicios → Biblioteca** → «PageSpeed Insights API» → **Habilitar** →
**Credenciales → Crear credenciales → Clave de API** (no pide facturación). Luego:

```powershell
$env:PSI_API_KEY = "<clave>"; node scripts/auditoria-pagespeed.mjs https://<dominio> despues
```

### Qué esperar
- **INP** solo aparece con «datos de usuarios reales» (Chrome UX Report), que Google publica cuando un sitio tiene
  bastante tráfico; un sitio recién publicado no los tiene. Por eso RoomiGo mide INP, LCP y CLS **de sus propios
  visitantes en GA4** (sección 3).
- Resultados locales de antes y después, problemas y mejoras: [`auditoria/lighthouse-local.md`](auditoria/lighthouse-local.md).

---

## 2. Google Search Console (Actividad 2)

### Paso 1. Registrar y verificar el sitio
1. <https://search.google.com/search-console/> con tu cuenta de Google → **Añadir propiedad**.
2. Elige **Prefijo de URL** y escribe `https://<dominio>/`. (El tipo «Dominio» exige DNS y no se puede usar con un
   subdominio de `vercel.app`.)
3. Método de verificación **Archivo HTML**: descarga el archivo `googleXXXXXXXX.html` y pásamelo (o ponlo tú en
   `frontend/public/` y haz push). Cuando Vercel lo publique, pulsa **Verificar**.
   Alternativa: **Etiqueta HTML** (`<meta name="google-site-verification" …>`): pásame el `content` y la agrego a
   `index.html`. *El método «Google Analytics» no sirve aquí: GA solo carga si el visitante acepta, y el verificador
   de Google no acepta.*

### Paso 2. Enviar el sitemap
1. Genera el sitemap con el dominio real y súbelo:
   ```powershell
   node scripts/generar-sitemap.mjs https://<dominio>
   git add frontend/public/sitemap.xml frontend/public/robots.txt; git commit -m "chore: sitemap"; git push
   ```
   (Incluye el inicio, la búsqueda y cada ficha publicada; agrega la línea `Sitemap:` a `robots.txt`.)
2. Search Console → **Indexación → Sitemaps** → escribe `sitemap.xml` → **Enviar**. Debe quedar «Correcto».

### Paso 3. Inspeccionar y pedir indexación
**Inspección de URLs** → pega `https://<dominio>/` → **Probar URL publicada** → **Solicitar indexación**.
Repite con `/buscar` y una ficha. Google tarda de días a semanas; Search Console muestra datos después de unos días.

### Qué verás y por qué
| Informe | Qué esperar en RoomiGo |
|---|---|
| Indexación → Páginas | Inicio, búsqueda y fichas como «Indexadas» con el tiempo |
| Excluidas a propósito | `/inquilino`, `/propietario`, `/admin`, `/cuenta`, `/favoritos`, `/ingresar` («Bloqueada por robots.txt» o «Excluida por noindex»): son privadas, **no es un error** |
| Rendimiento → Resultados de búsqueda | Clics, impresiones, CTR = clics ÷ impresiones × 100 y posición media (tarda unos días) |
| Experiencia → Métricas web principales | Necesita tráfico de Chrome; al principio «No hay suficientes datos» |
| HTTPS | Correcto (Vercel sirve todo con HTTPS) |
| Seguridad y acciones manuales | Sin problemas |

---

## 3. Google Analytics 4 (visitas y comportamiento)

### Lo que ya hace el código
- **Aviso de consentimiento:** no se descarga nada de Google hasta que el visitante pulsa **Aceptar**; puede cambiarlo
  en **Configuración → Medición de visitas**. Si rechaza, se borran las cookies `_ga`.
- **Páginas vistas** de cada vista de la SPA (`/`, `/buscar`, `/inmueble/26`…).
- **Eventos recomendados de GA4:** `login` y `sign_up` (correo o Google), `search` (zona y tipo), `view_item`
  (ficha con precio en PEN), `add_to_wishlist` (favorito), `generate_lead` (solicitud de reserva o pedido de visita),
  `begin_checkout` (ir a pagar con Mercado Pago).
- **Core Web Vitals reales** con la librería oficial `web-vitals`: eventos `LCP`, `INP`, `CLS`, `FCP`, `TTFB` con
  `metric_rating` (good / needs-improvement / poor).

### Lo que tienes que hacer
1. <https://analytics.google.com> → **Empezar a medir** → cuenta «RoomiGo» → propiedad «RoomiGo Abancay»
   (zona horaria **Perú**, moneda **Sol peruano**) → plataforma **Web** → URL `https://<dominio>` → **Crear flujo**.
   Deja activada la «Medición mejorada».
2. Copia el **ID de medición** (`G-XXXXXXXXXX`) y pásamelo, o escríbelo en
   `frontend/src/app/core/analytics.config.ts` y haz push. Al publicarse aparecerá el aviso de consentimiento.
3. Prueba: abre el sitio, **Aceptar**, navega; en GA4 → **Informes → Tiempo real** verás tu visita en segundos.
4. **Eventos clave:** Administrar → Eventos → marca `generate_lead` y `sign_up` como **evento clave** (conversiones).
5. **Vincular Search Console:** Administrar → **Vínculos de productos → Search Console** → elige la propiedad del
   paso 2. Aparecen las consultas de Google dentro de GA4 (Informes → Search Console).
6. Opcional, ver Web Vitals por calificación: Administrar → **Definiciones personalizadas → Crear dimensión** →
   ámbito Evento, parámetro `metric_rating`. Luego en **Explorar** cruza el evento `LCP` o `INP` con esa dimensión.

Los informes estándar tardan de 24 a 48 horas en llenarse; **Tiempo real** es inmediato.

---

## 4. Opcional: un tablero para la presentación (Looker Studio)

<https://lookerstudio.google.com> → **Crear → Informe** → fuente **Google Analytics** (tu propiedad) → agrega
gráficos de usuarios, páginas vistas y eventos; **Agregar datos → Search Console** para clics e impresiones. Se
comparte con un enlace de solo lectura. Es gratis.

Otras herramientas gratuitas: **Lighthouse en Chrome** (F12 → pestaña Lighthouse) para medir sin cuota, y la
[Prueba de resultados enriquecidos](https://search.google.com/test/rich-results) de Search Console.

---

## 5. Plantilla del laboratorio

**Actividad 1 – Evaluación del rendimiento** (una tabla por página: inicio y catálogo). Valores de
`docs/auditoria/pagespeed-antes.md` y `pagespeed-despues.md`.

| Indicador | Móvil | Ordenador | Solución propuesta |
|---|---|---|---|
| Rendimiento | | | Ver mejoras 1–6 de `lighthouse-local.md` |
| Accesibilidad | | | Contraste AA y áreas táctiles (mejora 7) |
| Prácticas recomendadas | | | HTTPS, mapas de código fuente |
| SEO | | | robots.txt, sitemap, metadatos (mejora 8) |
| LCP | | | Primera foto del carrusel fija o prerender (propuesta) |
| INP (si disponible) | | | Medido en GA4 con usuarios reales |
| CLS | | | Reserva de alto y fuentes con métricas (mejoras 4–5) |

**Actividad 2 – Indexación** (Search Console)

| Elemento evaluado | Resultado | Acción correctiva |
|---|---|---|
| Páginas indexadas | | Solicitar indexación de inicio, búsqueda y fichas |
| Páginas no indexadas | | Las privadas se excluyen a propósito (robots + noindex) |
| Errores 404 | | Revisar enlaces si aparecen |
| Sitemap | | `sitemap.xml` enviado, estado «Correcto» |
| Estado HTTPS | | Vercel: HTTPS en todo el sitio |
| Problemas de seguridad | | — |
| Core Web Vitals | | Sin datos hasta tener tráfico; ver GA4 |

**Actividad 3 – Optimización:** los 8 problemas y mejoras, con el antes y después, están en
[`auditoria/lighthouse-local.md`](auditoria/lighthouse-local.md). Tras publicar, ejecuta PageSpeed de nuevo y
compara con la tabla «antes».
