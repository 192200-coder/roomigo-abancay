// Genera versiones WebP más livianas de las fotos estáticas del sitio, para que el celular baje la del tamaño que
// necesita (srcset) en vez del JPEG completo. Ver docs/plan-rendimiento-movil.md (fase 2, punto 5).
//
// Uso (desde frontend/):
//   npm i --no-save sharp
//   node scripts/optimizar-imagenes.mjs
//   node scripts/optimizar-imagenes.mjs --solo-indice   (sin sharp: rehace el índice con los .webp que ya hay)
//
// Por cada JPEG/PNG de public/images/{landing,demo} crea <nombre>-<ancho>.webp con los anchos de ANCHOS que no
// superen el original (nunca agranda) y escribe src/app/core/imagenes-responsivas.generated.ts con los anchos
// reales de cada foto y una huella de sus .webp. El srcset las pide con ?v=<huella> y vercel.json guarda esas URL
// un año (immutable): si una foto cambia, cambia su huella y el navegador baja la nueva. Volver a correrlo al
// agregar o cambiar una foto; los archivos generados se suben al repo.
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const ANCHOS = [480, 800, 1200];
const CALIDAD = 72;
const CARPETAS = ['landing', 'demo'];
const SOLO_INDICE = process.argv.includes('--solo-indice');
const sharp = SOLO_INDICE ? null : (await import('sharp')).default;

const raiz = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const publico = path.join(raiz, 'public', 'images');
const salida = path.join(raiz, 'src', 'app', 'core', 'imagenes-responsivas.generated.ts');

/** Anchos de los .webp que ya existen para una foto (modo --solo-indice). */
function anchosExistentes(dir, base) {
  const prefijo = `${base}-`;
  return fs.readdirSync(dir)
    .filter(f => f.startsWith(prefijo) && f.endsWith('.webp') && /^\d+$/.test(f.slice(prefijo.length, -5)))
    .map(f => Number(f.slice(prefijo.length, -5)))
    .sort((a, b) => a - b);
}

const indice = {};
let antes = 0;
let despues = 0;
for (const carpeta of CARPETAS) {
  const dir = path.join(publico, carpeta);
  const fotos = fs.readdirSync(dir).filter(f => /\.(jpe?g|png)$/i.test(f)).sort();
  for (const foto of fotos) {
    const origen = path.join(dir, foto);
    const base = foto.replace(/\.(jpe?g|png)$/i, '');
    let anchos;
    if (SOLO_INDICE) {
      anchos = anchosExistentes(dir, base);
      if (anchos.length === 0) throw new Error(`${carpeta}/${foto} no tiene versiones .webp: corre el script sin --solo-indice.`);
    } else {
      const { width } = await sharp(origen).metadata();
      anchos = [...new Set([...ANCHOS.filter(a => a < width), Math.min(width, ANCHOS.at(-1))])];
      for (const ancho of anchos) {
        const destino = path.join(dir, `${base}-${ancho}.webp`);
        await sharp(origen).resize({ width: ancho, withoutEnlargement: true }).webp({ quality: CALIDAD }).toFile(destino);
      }
    }
    const huella = crypto.createHash('sha256');
    for (const ancho of anchos) huella.update(fs.readFileSync(path.join(dir, `${base}-${ancho}.webp`)));
    indice[`/images/${carpeta}/${foto}`] = { anchos, v: huella.digest('hex').slice(0, 8) };
    const chica = fs.statSync(path.join(dir, `${base}-${anchos[0]}.webp`)).size;
    antes += fs.statSync(origen).size;
    despues += chica;
    console.log(`${carpeta}/${foto}  ${Math.round(fs.statSync(origen).size / 1024)} kB -> ${anchos.join('/')} (la más chica ${Math.round(chica / 1024)} kB)`);
  }
}

const filas = Object.entries(indice)
  .map(([url, { anchos, v }]) => `  '${url}': { anchos: [${anchos.join(', ')}], v: '${v}' },`)
  .join('\n');
fs.writeFileSync(salida, `// Generado por scripts/optimizar-imagenes.mjs: no editar a mano.
// Anchos (px) de las versiones WebP de cada foto estática (<nombre>-<ancho>.webp junto al original) y huella de esas
// versiones: el srcset las pide con ?v=<huella> y vercel.json guarda esas URL un año.
export interface ImagenResponsiva {
  readonly anchos: readonly number[];
  readonly v: string;
}

export const IMAGENES_RESPONSIVAS: Readonly<Record<string, ImagenResponsiva>> = {
${filas}
};
`);
console.log(`\n${Object.keys(indice).length} fotos. Originales ${Math.round(antes / 1024)} kB; versión más chica ${Math.round(despues / 1024)} kB.`);
