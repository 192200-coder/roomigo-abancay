#!/usr/bin/env node
/**
 * Recorta Font Awesome a los íconos que usa la app.
 *
 * Antes, la app cargaba el CSS completo del paquete (~2 000 íconos, 70 kB sin comprimir en el CSS inicial) y la
 * fuente sólida entera (156 kB). Este script:
 *   1. busca en src/ las clases `fa-*` que aparecen en plantillas, TS y CSS;
 *   2. genera src/iconos/fontawesome-recortado.css con el núcleo de Font Awesome y solo esos íconos;
 *   3. genera src/iconos/fa-{solid-900,regular-400,brands-400}.woff2 con solo esos glifos.
 *
 * Solo usa Node (zlib trae brotli para el WOFF2): no hace falta instalar nada.
 * Corre solo antes de `npm run build` y `npm start` (prebuild/prestart), así que un ícono nuevo nunca falta en
 * producción. Con `--check` no escribe nada y falla si los archivos generados no están al día (lo usa la prueba
 * de CI).
 *
 * Si se escribe un nombre que Font Awesome Free no tiene (p. ej. uno de la versión Pro), el script falla y lo
 * nombra, en vez de dejar un ícono vacío en pantalla.
 */
import { existsSync, mkdirSync, readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { dirname, join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';
import { brotliCompressSync, brotliDecompressSync, constants as zlib } from 'node:zlib';

const RAIZ = join(dirname(fileURLToPath(import.meta.url)), '..');
const FA = join(RAIZ, 'node_modules', '@fortawesome', 'fontawesome-free');
const FUENTES_APP = join(RAIZ, 'src');
const SALIDA = join(RAIZ, 'src', 'iconos');
const COMPROBAR = process.argv.includes('--check');

/** Clases `fa-*` que no son íconos ni utilidades de Font Awesome (nombres de archivo en comentarios, etc.). */
const NO_SON_ICONOS = new Set(['fa-solid-900', 'fa-regular-400', 'fa-brands-400']);

// ---------------------------------------------------------------------------------------------------------------
// 1. Íconos usados
// ---------------------------------------------------------------------------------------------------------------

function* archivosFuente(dir) {
  for (const entrada of readdirSync(dir, { withFileTypes: true })) {
    const ruta = join(dir, entrada.name);
    if (entrada.isDirectory()) {
      if (ruta !== SALIDA) yield* archivosFuente(ruta);
    } else if (/\.(html|ts|css)$/.test(entrada.name)) {
      yield ruta;
    }
  }
}

const usados = new Map(); // nombre -> primer archivo donde aparece
for (const archivo of archivosFuente(FUENTES_APP)) {
  for (const [nombre] of readFileSync(archivo, 'utf8').matchAll(/\bfa-[a-z0-9]+(?:-[a-z0-9]+)*/g)) {
    if (!NO_SON_ICONOS.has(nombre) && !usados.has(nombre)) usados.set(nombre, relative(RAIZ, archivo));
  }
}

// ---------------------------------------------------------------------------------------------------------------
// 2. CSS recortado
// ---------------------------------------------------------------------------------------------------------------

const REGLA_ICONO = /((?:\.fa-[a-z0-9-]+,?\s*)+)\{\s*--fa: "([^"]+)";\s*\}\s*/g;

/** Separa una hoja de Font Awesome en lo que va antes de los íconos, los íconos y lo que va después. */
function partirHoja(css) {
  const iconos = [];
  let inicio = -1;
  let fin = -1;
  for (const m of css.matchAll(REGLA_ICONO)) {
    if (inicio < 0) inicio = m.index;
    fin = m.index + m[0].length;
    const nombres = m[1].split(',').map((s) => s.trim().slice(1)).filter(Boolean);
    iconos.push({ nombres, valor: m[2] });
  }
  return { antes: css.slice(0, inicio), iconos, despues: css.slice(fin) };
}

function puntoDeCodigo(valor) {
  const escape = /^\\([0-9a-f]+)$/i.exec(valor);
  return escape ? parseInt(escape[1], 16) : valor.codePointAt(0);
}

const leerCss = (nombre) => readFileSync(join(FA, 'css', nombre), 'utf8').replace(/\r\n/g, '\n');
const nucleo = partirHoja(leerCss('fontawesome.css'));
const marcas = partirHoja(leerCss('brands.css'));

const licencia = /^\/\*![\s\S]*?\*\/\n/.exec(nucleo.antes)[0];
const utilidades = new Set(
  [...(nucleo.antes + nucleo.despues).matchAll(/\.(fa-[a-z0-9-]+)/g)].map((m) => m[1]),
);

const iconosUsados = []; // { nombre, valor, cp }
const conocidos = new Set();
for (const { nombres, valor } of [...nucleo.iconos, ...marcas.iconos]) {
  for (const nombre of nombres) {
    conocidos.add(nombre);
    if (usados.has(nombre)) iconosUsados.push({ nombre, valor, cp: puntoDeCodigo(valor) });
  }
}

const desconocidos = [...usados].filter(([n]) => !conocidos.has(n) && !utilidades.has(n));
if (desconocidos.length) {
  console.error('Font Awesome Free no tiene estas clases (¿ícono Pro o nombre mal escrito?):');
  for (const [nombre, archivo] of desconocidos) console.error(`  ${nombre}  (${archivo})`);
  process.exit(1);
}

iconosUsados.sort((a, b) => a.nombre.localeCompare(b.nombre));

const fuentes = [
  { archivo: 'fa-solid-900', familia: 'Font Awesome 6 Free', peso: 900 },
  { archivo: 'fa-regular-400', familia: 'Font Awesome 6 Free', peso: 400 },
  { archivo: 'fa-brands-400', familia: 'Font Awesome 6 Brands', peso: 400 },
];

const fontFace = ({ archivo, familia, peso }) => `@font-face {
  font-family: '${familia}';
  font-style: normal;
  font-weight: ${peso};
  font-display: swap;
  src: url("./${archivo}.woff2") format("woff2"); }
`;

const css = [
  licencia,
  '/* ARCHIVO GENERADO por scripts/recortar-iconos.mjs: no editar a mano.\n',
  ` * ${iconosUsados.length} íconos de Font Awesome ${JSON.parse(readFileSync(join(FA, 'package.json'), 'utf8')).version}.\n`,
  ' * font-display: swap (el paquete trae block): el texto no espera a la fuente de íconos. */\n',
  nucleo.antes.slice(licencia.length),
  `:root, :host {
  --fa-style-family-classic: 'Font Awesome 6 Free';
  --fa-font-solid: normal 900 1em/1 'Font Awesome 6 Free';
  --fa-font-regular: normal 400 1em/1 'Font Awesome 6 Free';
  --fa-style-family-brands: 'Font Awesome 6 Brands';
  --fa-font-brands: normal 400 1em/1 'Font Awesome 6 Brands'; }

`,
  fuentes.map(fontFace).join('\n'),
  `
.fas,
.fa-solid {
  font-weight: 900; }

.far,
.fa-regular {
  font-weight: 400; }

.fab,
.fa-brands {
  font-weight: 400; }

`,
  iconosUsados.map(({ nombre, valor }) => `.${nombre} {\n  --fa: "${valor}"; }\n`).join('\n'),
  '\n',
  nucleo.despues.trimStart(),
].join('');

// ---------------------------------------------------------------------------------------------------------------
// 3. Fuentes recortadas (TrueType -> subconjunto -> WOFF2 sin transformar glyf/loca)
// ---------------------------------------------------------------------------------------------------------------

function leerTablas(ttf) {
  const tablas = {};
  for (let i = 0; i < ttf.readUInt16BE(4); i++) {
    const o = 12 + 16 * i;
    const etiqueta = ttf.toString('latin1', o, o + 4);
    const desde = ttf.readUInt32BE(o + 8);
    tablas[etiqueta] = ttf.subarray(desde, desde + ttf.readUInt32BE(o + 12));
  }
  return tablas;
}

/** cmap de Windows (3,1 formato 4 o 3,10 formato 12): punto de código -> glifo. */
function leerCmap(cmap) {
  const mapa = new Map();
  const n = cmap.readUInt16BE(2);
  for (let i = 0; i < n; i++) {
    const plataforma = cmap.readUInt16BE(4 + 8 * i);
    const codificacion = cmap.readUInt16BE(6 + 8 * i);
    if (plataforma !== 3 || (codificacion !== 1 && codificacion !== 10)) continue;
    const t = cmap.subarray(cmap.readUInt32BE(8 + 8 * i));
    const formato = t.readUInt16BE(0);
    if (formato === 4) {
      const segmentos = t.readUInt16BE(6) / 2;
      const fines = 14;
      const inicios = fines + 2 * segmentos + 2;
      const deltas = inicios + 2 * segmentos;
      const rangos = deltas + 2 * segmentos;
      for (let s = 0; s < segmentos; s++) {
        const fin = t.readUInt16BE(fines + 2 * s);
        const inicio = t.readUInt16BE(inicios + 2 * s);
        const delta = t.readUInt16BE(deltas + 2 * s);
        const rango = t.readUInt16BE(rangos + 2 * s);
        for (let cp = inicio; cp <= fin && cp !== 0xffff; cp++) {
          let glifo;
          if (rango === 0) glifo = (cp + delta) & 0xffff;
          else {
            glifo = t.readUInt16BE(rangos + 2 * s + rango + 2 * (cp - inicio));
            if (glifo !== 0) glifo = (glifo + delta) & 0xffff;
          }
          if (glifo !== 0 && !mapa.has(cp)) mapa.set(cp, glifo);
        }
      }
    } else if (formato === 12) {
      for (let g = 0; g < t.readUInt32BE(12); g++) {
        const o = 16 + 12 * g;
        const inicio = t.readUInt32BE(o);
        for (let cp = inicio; cp <= t.readUInt32BE(o + 4); cp++) {
          if (!mapa.has(cp)) mapa.set(cp, t.readUInt32BE(o + 8) + cp - inicio);
        }
      }
    }
  }
  return mapa;
}

const pad4 = (n) => (n + 3) & ~3;

function sumaDeControl(datos) {
  const relleno = Buffer.alloc(pad4(datos.length));
  datos.copy(relleno);
  let suma = 0;
  for (let i = 0; i < relleno.length; i += 4) suma = (suma + relleno.readUInt32BE(i)) >>> 0;
  return suma;
}

/** Devuelve las tablas del subconjunto (glifo 0 + los glifos de `puntos`) y cuántos íconos entraron. */
function recortar(ttf, puntos) {
  const t = leerTablas(ttf);
  const cmap = leerCmap(t.cmap);
  const locaLarga = t.head.readInt16BE(50) === 1;
  const offset = (g) => (locaLarga ? t.loca.readUInt32BE(4 * g) : 2 * t.loca.readUInt16BE(2 * g));
  const glifoDe = (g) => t.glyf.subarray(offset(g), offset(g + 1));

  const presentes = [...puntos].filter((cp) => cmap.has(cp)).sort((a, b) => a - b);
  const viejos = [0, ...new Set(presentes.map((cp) => cmap.get(cp)))];
  for (const g of viejos) {
    const datos = glifoDe(g);
    if (datos.length && datos.readInt16BE(0) < 0) throw new Error(`glifo compuesto ${g}: no soportado`);
  }
  const nuevo = new Map(viejos.map((g, i) => [g, i]));

  // glyf + loca (formato largo)
  const loca = Buffer.alloc(4 * (viejos.length + 1));
  const partes = [];
  let pos = 0;
  viejos.forEach((g, i) => {
    loca.writeUInt32BE(pos, 4 * i);
    const datos = glifoDe(g);
    const relleno = Buffer.alloc(pad4(datos.length));
    datos.copy(relleno);
    partes.push(relleno);
    pos += relleno.length;
  });
  loca.writeUInt32BE(pos, 4 * viejos.length);
  const glyf = Buffer.concat(partes);

  // hmtx: todas las métricas completas
  const metricasLargas = t.hhea.readUInt16BE(34);
  const hmtx = Buffer.alloc(4 * viejos.length);
  viejos.forEach((g, i) => {
    const avance = t.hmtx.readUInt16BE(4 * Math.min(g, metricasLargas - 1));
    const lsb = g < metricasLargas
      ? t.hmtx.readInt16BE(4 * g + 2)
      : t.hmtx.readInt16BE(4 * metricasLargas + 2 * (g - metricasLargas));
    hmtx.writeUInt16BE(avance, 4 * i);
    hmtx.writeInt16BE(lsb, 4 * i + 2);
  });

  const hhea = Buffer.from(t.hhea);
  hhea.writeUInt16BE(viejos.length, 34);
  const maxp = Buffer.from(t.maxp);
  maxp.writeUInt16BE(viejos.length, 4);
  const head = Buffer.from(t.head);
  head.writeInt16BE(1, 50); // loca larga
  head.writeUInt32BE(0, 8); // checkSumAdjustment, se calcula al final
  const post = Buffer.from(t.post.subarray(0, 32));
  post.writeUInt32BE(0x00030000, 0); // formato 3: sin nombres de glifos
  const os2 = Buffer.from(t['OS/2']);
  if (presentes.length) {
    os2.writeUInt16BE(Math.min(presentes[0], 0xffff), 64);
    os2.writeUInt16BE(Math.min(presentes.at(-1), 0xffff), 66);
  }

  // cmap formato 4 (3,1): un segmento por punto de código + el segmento final 0xFFFF
  const segmentos = [...presentes.filter((cp) => cp < 0xffff), 0xffff];
  const n = segmentos.length;
  const largo = 16 + 8 * n;
  const sub = Buffer.alloc(largo);
  const potencia = 2 ** Math.floor(Math.log2(n));
  sub.writeUInt16BE(4, 0);
  sub.writeUInt16BE(largo, 2);
  sub.writeUInt16BE(2 * n, 6);
  sub.writeUInt16BE(2 * potencia, 8);
  sub.writeUInt16BE(Math.log2(potencia), 10);
  sub.writeUInt16BE(2 * n - 2 * potencia, 12);
  segmentos.forEach((cp, s) => {
    const glifo = cp === 0xffff ? 0 : nuevo.get(cmap.get(cp));
    sub.writeUInt16BE(cp, 14 + 2 * s); // fin
    sub.writeUInt16BE(cp, 16 + 2 * n + 2 * s); // inicio
    sub.writeUInt16BE(cp === 0xffff ? 1 : (glifo - cp) & 0xffff, 16 + 4 * n + 2 * s); // delta
  });
  const cmapNuevo = Buffer.concat([Buffer.from([0, 0, 0, 1, 0, 3, 0, 1, 0, 0, 0, 12]), sub]);

  const tablas = {
    'OS/2': os2, cmap: cmapNuevo, glyf, head, hhea, hmtx, loca, maxp, name: Buffer.from(t.name), post,
  };

  // checkSumAdjustment sobre el TrueType equivalente (directorio en orden alfabético)
  const etiquetas = Object.keys(tablas).sort();
  const cabecera = Buffer.alloc(12 + 16 * etiquetas.length);
  cabecera.writeUInt32BE(0x00010000, 0);
  const potenciaT = 2 ** Math.floor(Math.log2(etiquetas.length));
  cabecera.writeUInt16BE(etiquetas.length, 4);
  cabecera.writeUInt16BE(16 * potenciaT, 6);
  cabecera.writeUInt16BE(Math.log2(potenciaT), 8);
  cabecera.writeUInt16BE(16 * etiquetas.length - 16 * potenciaT, 10);
  let desplazamiento = cabecera.length;
  etiquetas.forEach((etiqueta, i) => {
    const o = 12 + 16 * i;
    cabecera.write(etiqueta, o, 'latin1');
    cabecera.writeUInt32BE(sumaDeControl(tablas[etiqueta]), o + 4);
    cabecera.writeUInt32BE(desplazamiento, o + 8);
    cabecera.writeUInt32BE(tablas[etiqueta].length, o + 12);
    desplazamiento += pad4(tablas[etiqueta].length);
  });
  let suma = sumaDeControl(cabecera);
  for (const etiqueta of etiquetas) suma = (suma + sumaDeControl(tablas[etiqueta])) >>> 0;
  head.writeUInt32BE((0xb1b0afba - suma) >>> 0, 8);

  return { tablas, totalSfnt: desplazamiento, glifos: viejos.length - 1 };
}

/** Etiquetas con índice propio en el directorio de WOFF2 (tabla «Known Table Tags» de la especificación). */
const ETIQUETAS_WOFF2 = ['cmap', 'head', 'hhea', 'hmtx', 'maxp', 'name', 'OS/2', 'post', 'cvt ', 'fpgm', 'glyf', 'loca'];

function base128(n) {
  const bytes = [n & 0x7f];
  for (n >>>= 7; n > 0; n >>>= 7) bytes.unshift(0x80 | (n & 0x7f));
  return bytes;
}

function aWoff2({ tablas, totalSfnt }) {
  // Orden alfabético con loca justo después de glyf, como el codificador de referencia.
  const orden = Object.keys(tablas).sort().filter((e) => e !== 'loca');
  orden.splice(orden.indexOf('glyf') + 1, 0, 'loca');

  const directorio = [];
  for (const etiqueta of orden) {
    const indice = ETIQUETAS_WOFF2.indexOf(etiqueta);
    // glyf y loca: versión de transformación 3 = sin transformar; las demás: 0 = sin transformar.
    const version = etiqueta === 'glyf' || etiqueta === 'loca' ? 3 : 0;
    directorio.push((version << 6) | indice, ...base128(tablas[etiqueta].length));
  }
  const datos = Buffer.concat(orden.map((e) => tablas[e]));
  const comprimido = brotliCompressSync(datos, {
    params: {
      [zlib.BROTLI_PARAM_MODE]: zlib.BROTLI_MODE_FONT,
      [zlib.BROTLI_PARAM_QUALITY]: 11,
      [zlib.BROTLI_PARAM_SIZE_HINT]: datos.length,
    },
  });

  const cabecera = Buffer.alloc(48);
  const largo = pad4(48 + directorio.length + comprimido.length);
  cabecera.write('wOF2', 0, 'latin1');
  cabecera.writeUInt32BE(0x00010000, 4);
  cabecera.writeUInt32BE(largo, 8);
  cabecera.writeUInt16BE(orden.length, 12);
  cabecera.writeUInt32BE(totalSfnt, 16);
  cabecera.writeUInt32BE(comprimido.length, 20);
  cabecera.writeUInt16BE(1, 24); // versión de la fuente (head.fontRevision no hace falta aquí)
  const archivo = Buffer.alloc(largo);
  cabecera.copy(archivo);
  Buffer.from(directorio).copy(archivo, 48);
  comprimido.copy(archivo, 48 + directorio.length);
  return { datos: archivo, largoDirectorio: directorio.length };
}

/**
 * ¿El archivo ya tiene este contenido? Para las fuentes se comparan el directorio y las tablas sin comprimir: otra
 * versión de brotli puede comprimir distinto sin que cambie nada.
 */
function alDia(ruta, { datos, largoDirectorio }) {
  if (!existsSync(ruta)) return false;
  const actual = readFileSync(ruta);
  if (actual.equals(datos)) return true;
  if (largoDirectorio === undefined) return false; // CSS: byte a byte
  const fin = 48 + largoDirectorio;
  const tablas = (b) => brotliDecompressSync(b.subarray(fin, fin + b.readUInt32BE(20)));
  try {
    return (
      actual.readUInt32BE(8) === actual.length && // largo declarado = largo real
      actual.subarray(12, 20).equals(datos.subarray(12, 20)) && // número de tablas y tamaño del TrueType
      actual.subarray(48, fin).equals(datos.subarray(48, fin)) && // directorio
      tablas(actual).equals(tablas(datos))
    );
  } catch {
    return false;
  }
}

const puntos = new Set(iconosUsados.map((i) => i.cp));
const salidas = { 'fontawesome-recortado.css': { datos: Buffer.from(css) } };
const resumen = [];
for (const fuente of fuentes) {
  const ttf = readFileSync(join(FA, 'webfonts', `${fuente.archivo}.ttf`));
  const subconjunto = recortar(ttf, puntos);
  const woff2 = aWoff2(subconjunto);
  salidas[`${fuente.archivo}.woff2`] = woff2;
  const original = readFileSync(join(FA, 'webfonts', `${fuente.archivo}.woff2`)).length;
  const kB = (n) => `${(n / 1024).toFixed(1)} kB`;
  resumen.push(`${fuente.archivo}: ${subconjunto.glifos} glifos, ${kB(original)} -> ${kB(woff2.datos.length)}`);
}

// Todo ícono sólido usado debe existir en la fuente sólida (las clases sin estilo usan fa-solid).
const solida = leerCmap(leerTablas(readFileSync(join(FA, 'webfonts', 'fa-solid-900.ttf'))).cmap);
const marcasCps = leerCmap(leerTablas(readFileSync(join(FA, 'webfonts', 'fa-brands-400.ttf'))).cmap);
const sinGlifo = iconosUsados.filter(({ cp }) => !solida.has(cp) && !marcasCps.has(cp));
if (sinGlifo.length) {
  console.error('Sin glifo en las fuentes de Font Awesome:', sinGlifo.map((i) => i.nombre).join(', '));
  process.exit(1);
}

if (COMPROBAR) {
  const viejos = Object.keys(salidas).filter((nombre) => !alDia(join(SALIDA, nombre), salidas[nombre]));
  if (viejos.length) {
    console.error(`Íconos desactualizados (${viejos.join(', ')}). Corre: node scripts/recortar-iconos.mjs`);
    process.exit(1);
  }
  console.log(`Íconos al día: ${iconosUsados.length} clases.`);
} else {
  mkdirSync(SALIDA, { recursive: true });
  for (const [nombre, salida] of Object.entries(salidas)) {
    const ruta = join(SALIDA, nombre);
    if (!alDia(ruta, salida)) writeFileSync(ruta, salida.datos);
  }
  console.log(`Font Awesome recortado: ${iconosUsados.length} clases.\n  ${resumen.join('\n  ')}`);
}
