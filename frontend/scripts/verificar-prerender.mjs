// Revisa el inicio prerenderizado (dist/frontend/browser/index.html) después de `ng build`.
//
// Uso (desde frontend/):  node scripts/verificar-prerender.mjs
// Lo ejecuta el CI tras la compilación de producción (.github/workflows/pruebas.yml).
//
// Por qué: si un componente falla al prerenderizar (p. ej. usa window o document al pintar), Angular solo escribe
// «ERROR ...» en la consola y la compilación termina bien, pero el HTML sale a medias: el 5/12 la portada del
// carrusel quedó sin src ni srcset. Este control hace fallar el CI en ese caso.
import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { fileURLToPath } from 'node:url';

const FRONTEND = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const SITIO = 'https://roomigo-abancay-4u1s.vercel.app';
const leer = rel => fs.readFileSync(path.join(FRONTEND, rel), 'utf8');

const fallos = [];
const regla = (ok, mensaje) => { if (!ok) fallos.push(mensaje); };

const html = leer('dist/frontend/browser/index.html');
regla(fs.existsSync(path.join(FRONTEND, 'dist/frontend/browser/index.csr.html')),
  'Falta index.csr.html: vercel.json lo sirve en todas las rutas que no son el inicio.');
regla(html.includes('ng-server-context="ssg"'), 'index.html no está prerenderizado (falta ng-server-context="ssg").');

// La portada del carrusel es el LCP: debe salir con su foto y prioridad alta.
const portada = html.match(/<img[^>]*class="rg-slide-img"[^>]*>/)?.[0] ?? '';
regla(/\ssrc="\/images\/landing\/hero-room\.jpg"/.test(portada) && /\ssrcset="[^"]*hero-room-800\.webp/.test(portada)
  && /fetchpriority="high"/.test(portada),
  'La portada del carrusel salió sin src/srcset/fetchpriority: algún componente falló al prerenderizar (revisa «ERROR» en el log de ng build).');

// Sin datos de la API ni avisos: el listado se pide en el navegador.
regla(!html.includes('Error al cargar habitaciones'), 'El HTML trae el aviso de error del listado: no se debe pedir la API al prerenderizar.');
regla(!html.includes('Aún no hay inmuebles disponibles'), 'El HTML trae «Aún no hay inmuebles»: debe salir el esqueleto de carga.');

// Canónica estable (regla de indexación): nunca el host interno del prerender.
regla(html.includes(`<link rel="canonical" href="${SITIO}/">`), `La canónica del inicio debe ser ${SITIO}/.`);
regla(!html.includes('ng-localhost'), 'El HTML menciona ng-localhost (host interno del prerender).');

// Todo script en línea debe tener su hash en la CSP. La hidratación incremental (event replay) agrega 2: el código
// de captura de eventos (cambia al actualizar Angular) y la lista de eventos que usan las plantillas (cambia al
// agregar, p. ej., el primer (keydown) de la app). Sin hash, la CSP los bloquea y los clics previos a la hidratación
// se pierden.
const csp = JSON.parse(leer('vercel.json')).headers.flatMap(h => h.headers).find(h => h.key === 'Content-Security-Policy')?.value ?? '';
const scriptSrc = (/(?:^|;)\s*script-src ([^;]*)/.exec(csp)?.[1] ?? '').split(/\s+/);
for (const [, attrs, codigo] of html.matchAll(/<script(?![^>]*\bsrc=)([^>]*)>([\s\S]*?)<\/script>/g)) {
  if (/type="application\/json"/.test(attrs)) continue;
  const hash = `'sha256-${crypto.createHash('sha256').update(codigo).digest('base64')}'`;
  regla(scriptSrc.includes(hash), `Script en línea sin hash en la CSP: agrega ${hash} a script-src en frontend/vercel.json`
    + ` (y quita el hash viejo que ya no aparezca). Empieza con: ${codigo.slice(0, 60)}…`);
}

if (fallos.length) {
  console.error(`✗ El inicio prerenderizado tiene ${fallos.length} problema(s):\n`);
  for (const f of fallos) console.error(`  - ${f}`);
  process.exit(1);
}
console.log(`✓ Inicio prerenderizado en orden (${Math.round(html.length / 1024)} kB, portada con srcset, canónica y CSP).`);
