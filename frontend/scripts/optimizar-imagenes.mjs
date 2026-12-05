// Genera versiones WebP más livianas de las fotos estáticas del sitio, para que el celular baje la del tamaño que
// necesita (srcset) en vez del JPEG completo. Ver docs/plan-rendimiento-movil.md (fase 2, punto 5).
//
// Uso (desde frontend/):
//   npm i --no-save sharp
//   node scripts/optimizar-imagenes.mjs
//
// Por cada JPEG/PNG de public/images/{landing,demo} crea <nombre>-<ancho>.webp con los anchos de ANCHOS que no
// superen el original (nunca agranda) y escribe src/app/core/imagenes-responsivas.generated.ts con los anchos
// reales de cada foto. Volver a correrlo al agregar o cambiar una foto; los archivos generados se suben al repo.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import sharp from 'sharp';

const ANCHOS = [480, 800, 1200];
const CALIDAD = 72;
const CARPETAS = ['landing', 'demo'];

const raiz = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const publico = path.join(raiz, 'public', 'images');
const salida = path.join(raiz, 'src', 'app', 'core', 'imagenes-responsivas.generated.ts');

const indice = {};
let antes = 0;
let despues = 0;
for (const carpeta of CARPETAS) {
  const dir = path.join(publico, carpeta);
  const fotos = fs.readdirSync(dir).filter(f => /\.(jpe?g|png)$/i.test(f)).sort();
  for (const foto of fotos) {
    const origen = path.join(dir, foto);
    const { width } = await sharp(origen).metadata();
    const base = foto.replace(/\.(jpe?g|png)$/i, '');
    const anchos = [...new Set([...ANCHOS.filter(a => a < width), Math.min(width, ANCHOS.at(-1))])];
    for (const ancho of anchos) {
      const destino = path.join(dir, `${base}-${ancho}.webp`);
      await sharp(origen).resize({ width: ancho, withoutEnlargement: true }).webp({ quality: CALIDAD }).toFile(destino);
    }
    indice[`/images/${carpeta}/${foto}`] = anchos;
    const chica = fs.statSync(path.join(dir, `${base}-${anchos[0]}.webp`)).size;
    antes += fs.statSync(origen).size;
    despues += chica;
    console.log(`${carpeta}/${foto}  ${width}px  ${Math.round(fs.statSync(origen).size / 1024)} kB -> ${anchos.join('/')} (la más chica ${Math.round(chica / 1024)} kB)`);
  }
}

const filas = Object.entries(indice).map(([url, anchos]) => `  '${url}': [${anchos.join(', ')}],`).join('\n');
fs.writeFileSync(salida, `// Generado por scripts/optimizar-imagenes.mjs: no editar a mano.
// Anchos (px) de las versiones WebP de cada foto estática: <nombre>-<ancho>.webp junto al original.
export const IMAGENES_RESPONSIVAS: Readonly<Record<string, readonly number[]>> = {
${filas}
};
`);
console.log(`\n${Object.keys(indice).length} fotos. Originales ${Math.round(antes / 1024)} kB; versión más chica ${Math.round(despues / 1024)} kB.`);
