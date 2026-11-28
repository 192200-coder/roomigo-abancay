// Corre PageSpeed Insights (API oficial de Google, la misma de https://pagespeed.web.dev) en móvil y ordenador
// para varias páginas del sitio publicado, y escribe la tabla del laboratorio en docs/auditoria/.
//
// Uso (desde la raíz del repo):
//   node scripts/auditoria-pagespeed.mjs https://<tu-dominio>.vercel.app [etiqueta]
//   etiqueta: "antes" o "despues" (por defecto, la fecha). Opcional: PSI_API_KEY=<clave> si Google pide cuota.
//
// Páginas: inicio, búsqueda y la ficha de la primera publicación. Si el backend de Render dormía, el script
// lo despierta antes para no medir el arranque en frío.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const RAIZ = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const sitio = (process.argv[2] || '').replace(/\/+$/, '');
const etiqueta = process.argv[3] || new Date().toISOString().slice(0, 10);
if (!/^https?:\/\/[^/]+$/.test(sitio)) {
  console.error('Uso: node scripts/auditoria-pagespeed.mjs https://<tu-dominio>.vercel.app [antes|despues]');
  process.exit(1);
}

const API = 'https://www.googleapis.com/pagespeedonline/v5/runPagespeed';
const esperar = ms => new Promise(r => setTimeout(r, ms));

async function primeraFicha() {
  try {
    const r = await fetch(`${sitio}/api/v1/rooms?size=1`, { signal: AbortSignal.timeout(240000) });
    const id = (await r.json())?.data?.content?.[0]?.id;
    return id ? `/inmueble/${id}` : null;
  } catch { return null; }
}

async function psi(url, strategy) {
  const q = new URLSearchParams({ url, strategy, locale: 'es' });
  for (const c of ['performance', 'accessibility', 'best-practices', 'seo']) q.append('category', c);
  if (process.env.PSI_API_KEY) q.set('key', process.env.PSI_API_KEY);
  for (let intento = 1; intento <= 3; intento++) {
    try {
      const r = await fetch(`${API}?${q}`, { signal: AbortSignal.timeout(180000) });
      const j = await r.json();
      if (r.ok) return j;
      if (r.status === 429 && !process.env.PSI_API_KEY) {
        throw new Error('Google respondió 429 (cuota anónima agotada). Crea una clave gratis de la "PageSpeed Insights API" '
          + 'en Google Cloud Console (sin activar facturación) y corre: $env:PSI_API_KEY="<clave>"; node scripts/auditoria-pagespeed.mjs ...');
      }
      console.warn(`  ${strategy} ${url}: ${r.status} ${j?.error?.message || ''} (intento ${intento}/3)`);
    } catch (e) {
      if (String(e.message).startsWith('Google respondió 429')) throw e;
      console.warn(`  ${strategy} ${url}: ${e.cause?.code || e.message} (intento ${intento}/3)`);
    }
    await esperar(15000 * intento);
  }
  throw new Error(`PageSpeed no respondió para ${url} (${strategy})`);
}

const fmtS = ms => ms == null ? '—' : `${(ms / 1000).toFixed(1)} s`;
const fmtMs = ms => ms == null ? '—' : `${Math.round(ms)} ms`;

function fila(nombre, strategy, j) {
  const l = j.lighthouseResult, a = l.audits, c = l.categories, campo = j.loadingExperience?.metrics || {};
  const p = k => Math.round((c[k]?.score ?? 0) * 100);
  const inpCampo = campo.INTERACTION_TO_NEXT_PAINT?.percentile;
  return {
    pagina: nombre, dispositivo: strategy === 'mobile' ? 'Móvil' : 'Ordenador',
    rendimiento: p('performance'), accesibilidad: p('accessibility'), practicas: p('best-practices'), seo: p('seo'),
    LCP: fmtS(a['largest-contentful-paint']?.numericValue), CLS: (a['cumulative-layout-shift']?.numericValue ?? 0).toFixed(3),
    TBT: fmtMs(a['total-blocking-time']?.numericValue), FCP: fmtS(a['first-contentful-paint']?.numericValue),
    SI: fmtS(a['speed-index']?.numericValue), TTFB: fmtMs(a['server-response-time']?.numericValue),
    INP: inpCampo != null ? `${inpCampo} ms (usuarios reales)` : 'sin datos de usuarios reales',
  };
}

console.log(`Despertando el backend (${sitio}/api/v1/rooms)...`);
const ficha = await primeraFicha();
const paginas = [['Inicio', '/'], ['Búsqueda', '/buscar'], ...(ficha ? [['Ficha', ficha]] : [])];
const filas = [];
for (const [nombre, ruta] of paginas) {
  for (const strategy of ['mobile', 'desktop']) {
    console.log(`PageSpeed ${strategy.padEnd(7)} ${sitio}${ruta}`);
    filas.push(fila(nombre, strategy, await psi(sitio + ruta, strategy)));
  }
}
console.table(filas);

const md = [`# PageSpeed Insights — ${etiqueta}`, '',
  `Sitio: ${sitio} · Fecha: ${new Date().toLocaleString('es-PE', { timeZone: 'America/Lima' })} · Fuente: API de PageSpeed Insights v5`, '',
  '| Página | Dispositivo | Rendimiento | Accesibilidad | Prácticas | SEO | LCP | CLS | TBT | FCP | Speed Index | TTFB | INP |',
  '|---|---|---|---|---|---|---|---|---|---|---|---|---|',
  ...filas.map(f => `| ${f.pagina} | ${f.dispositivo} | ${f.rendimiento} | ${f.accesibilidad} | ${f.practicas} | ${f.seo} | ${f.LCP} | ${f.CLS} | ${f.TBT} | ${f.FCP} | ${f.SI} | ${f.TTFB} | ${f.INP} |`),
  '', 'Escala de Lighthouse: 0–49 deficiente, 50–89 necesita mejorar, 90–100 bueno. Umbrales: LCP ≤ 2,5 s, CLS ≤ 0,1, INP ≤ 200 ms.', ''];
const dir = path.join(RAIZ, 'docs', 'auditoria');
fs.mkdirSync(dir, { recursive: true });
const archivo = path.join(dir, `pagespeed-${etiqueta}.md`);
fs.writeFileSync(archivo, md.join('\n'));
console.log(`\nTabla guardada en ${path.relative(RAIZ, archivo)}`);
