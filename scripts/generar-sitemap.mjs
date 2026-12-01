// Genera frontend/public/sitemap.xml y frontend/public/robots.txt con las páginas públicas de RoomiGo.
//
// Uso (desde la raíz del repo):
//   node scripts/generar-sitemap.mjs https://<tu-dominio>.vercel.app
// Opcional: ROOMIGO_API=https://roomigo-api.onrender.com/api/v1 (por defecto, ese).
//
// Incluye el inicio, la búsqueda y la ficha de cada publicación disponible. Las vistas privadas
// (paneles, cuenta, favoritos, ingreso) quedan fuera y bloqueadas en robots.txt.
// Vuelve a correrlo cuando cambien las publicaciones y sube los dos archivos (git push).
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const RAIZ = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const PUBLICO = path.join(RAIZ, 'frontend', 'public');
const API = (process.env.ROOMIGO_API || 'https://roomigo-api.onrender.com/api/v1').replace(/\/+$/, '');
const sitio = (process.argv[2] || '').replace(/\/+$/, '');

if (!/^https:\/\/[^/]+$/.test(sitio)) {
  console.error('Indica el dominio del frontend: node scripts/generar-sitemap.mjs https://<tu-dominio>.vercel.app');
  process.exit(1);
}

const hoy = new Date().toISOString().slice(0, 10);
const escapar = s => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');

async function publicaciones() {
  const todas = [];
  for (let pagina = 0; pagina < 50; pagina++) {
    const r = await fetch(`${API}/rooms?page=${pagina}&size=50`, { signal: AbortSignal.timeout(240000) });
    if (!r.ok) throw new Error(`GET /rooms -> ${r.status}`);
    const { data } = await r.json();
    todas.push(...data.content);
    if (data.last) break;
  }
  return todas.filter(r => r.status === 'AVAILABLE' || !r.status);
}

console.log(`Leyendo publicaciones de ${API} (si el backend dormía, tarda un par de minutos)...`);
const rooms = await publicaciones();
const urls = [
  { loc: `${sitio}/`, changefreq: 'daily', priority: '1.0' },
  { loc: `${sitio}/buscar`, changefreq: 'daily', priority: '0.9' },
  ...rooms.map(r => ({ loc: `${sitio}/inmueble/${r.id}`, changefreq: 'weekly', priority: '0.7' })),
];

const xml = `<?xml version="1.0" encoding="UTF-8"?>
<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
${urls.map(u => `  <url>
    <loc>${escapar(u.loc)}</loc>
    <lastmod>${hoy}</lastmod>
    <changefreq>${u.changefreq}</changefreq>
    <priority>${u.priority}</priority>
  </url>`).join('\n')}
</urlset>
`;
fs.writeFileSync(path.join(PUBLICO, 'sitemap.xml'), xml);

const robots = fs.readFileSync(path.join(PUBLICO, 'robots.txt'), 'utf8')
  .replace(/^Sitemap:.*$\n?/m, '').trimEnd() + `\n\nSitemap: ${sitio}/sitemap.xml\n`;
fs.writeFileSync(path.join(PUBLICO, 'robots.txt'), robots);

console.log(`sitemap.xml: ${urls.length} direcciones (${rooms.length} fichas). robots.txt apunta a ${sitio}/sitemap.xml`);
