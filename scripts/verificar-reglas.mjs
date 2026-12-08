// Comprueba las reglas de CONTRIBUTING.md que, si se rompen, dañan el sitio publicado o su indexación en Google.
//
// Uso (desde la raíz del repo):  node scripts/verificar-reglas.mjs
// GitHub Actions lo ejecuta en cada push y pull request (.github/workflows/verificar-reglas.yml).
//
// Sin dependencias: solo lee archivos del repositorio. Si una regla cambia a propósito (p. ej. otro dominio),
// actualiza este archivo y CONTRIBUTING.md en el mismo commit.
import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { fileURLToPath } from 'node:url';

const RAIZ = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const SITIO = 'https://roomigo-abancay-4u1s.vercel.app';
const BACKEND = 'https://roomigo-api.onrender.com';
const GA_ID = 'G-BFCD3G3GD4';

// Migraciones ya aplicadas en la base de producción. Flyway se niega a arrancar si una cambia o si su número
// se repite con otro nombre: nunca se editan, se agrega una nueva (V11, V12...).
// Huella = sha256 (16 primeros caracteres) del archivo con saltos de línea LF.
const MIGRACIONES_APLICADAS = {
  'V1__esquema_inicial.sql': '39e55b0b99adc70f',
  'V2__reserva_por_meses.sql': 'fd9743a8c638dd6f',
  'V3__pagos_mercado_pago.sql': '253335f759e78a77',
  'V4__indices_notificaciones.sql': '158b09cee059f6e3',
  'V5__publicaciones_venta_y_segmentacion.sql': '7ce5f72bbb53886c',
  'V6__categorias_de_fotos.sql': 'f5fb7a0d5bcbfec3',
  'V7__pedidos_de_visita.sql': 'd28325910c14eeb4',
  'V8__perfil_y_recuperacion_de_contrasena.sql': '02a1f8b01964b0f4',
  'V9__retirar_codigos_de_acceso_social.sql': '671feec5ef9c7b98',
  'V10__proteger_tablas_en_supabase.sql': '5028c5c5a1ee87fc',
  'V11__cobros_por_reembolsar.sql': 'cb6eb654a05c1f83',
  'V12__tarifa_de_publicacion_configurable.sql': '286711862fb21965',
  'V13__conservar_pagos_al_eliminar.sql': '27aefd70c2787285',
  'V14__gestion_de_usuarios_y_bitacora.sql': '0455298550c4572d',
};

// Archivos que producción necesita (despliegue, Google, datos demo).
const OBLIGATORIOS = [
  'render.yaml',
  '.github/workflows/mantener-despierto.yml',
  'frontend/vercel.json',
  'frontend/public/robots.txt',
  'frontend/public/sitemap.xml',
  'frontend/public/google04ec2b921cdda66a.html',
  'frontend/src/app/core/analytics.config.ts',
  'frontend/src/app/core/seo.service.ts',
  'scripts/datos-demo.mjs',
  'scripts/generar-sitemap.mjs',
];

const fallos = [];
const regla = (ok, mensaje) => { if (!ok) fallos.push(mensaje); };
const leer = rel => {
  const ruta = path.join(RAIZ, rel);
  return fs.existsSync(ruta) ? fs.readFileSync(ruta, 'utf8').replace(/\r\n/g, '\n') : null;
};

// 1. Archivos obligatorios
for (const rel of OBLIGATORIOS) regla(fs.existsSync(path.join(RAIZ, rel)), `Falta ${rel} (lo usa producción).`);

// 2. robots.txt: Google necesita /api/ para renderizar las fichas
const robots = leer('frontend/public/robots.txt') ?? '';
regla(!/^\s*Disallow:\s*\/api/im.test(robots),
  'robots.txt bloquea /api/: Google no podría leer los datos y las fichas se verían vacías (regla 1).');
regla(robots.includes(`Sitemap: ${SITIO}/sitemap.xml`), `robots.txt debe declarar "Sitemap: ${SITIO}/sitemap.xml".`);

// 3. vercel.json: proxy a NUESTRO backend, API sin indexar, CSP con GA4
const vercelTexto = leer('frontend/vercel.json');
if (vercelTexto) {
  let vercel = null;
  try { vercel = JSON.parse(vercelTexto); } catch { fallos.push('frontend/vercel.json no es JSON válido.'); }
  if (vercel) {
    const api = (vercel.rewrites ?? []).find(r => r.source?.startsWith('/api/'));
    regla(api?.destination?.startsWith(`${BACKEND}/api/`),
      `vercel.json debe reenviar /api/ a ${BACKEND} (otro backend deja el sitio sin inmuebles; regla 2).`);
    const cabeceras = (vercel.headers ?? []).flatMap(h => (h.headers ?? []).map(x => ({ source: h.source, ...x })));
    regla(cabeceras.some(h => h.source?.startsWith('/api/') && h.key === 'X-Robots-Tag' && /noindex/.test(h.value)),
      'vercel.json debe enviar "X-Robots-Tag: noindex" en /api/(.*) para que Google no indexe el JSON.');
    const csp = cabeceras.find(h => h.key === 'Content-Security-Policy')?.value ?? '';
    regla(/google-analytics\.com/.test(csp), 'La CSP de vercel.json debe permitir Google Analytics (GA4 dejaría de medir).');
    // Los scripts en línea de index.html (p. ej. el que aplica el tema oscuro antes de pintar) solo corren si su
    // hash está en script-src. El navegador calcula el hash con los saltos de línea normalizados a LF.
    const scriptSrc = /(?:^|;)\s*script-src ([^;]*)/.exec(csp)?.[1] ?? '';
    for (const [, codigo] of (leer('frontend/src/index.html') ?? '').matchAll(/<script>([\s\S]*?)<\/script>/g)) {
      const normalizado = codigo.replace(/\r\n?/g, '\n');
      const hash = `'sha256-${crypto.createHash('sha256').update(normalizado).digest('base64')}'`;
      regla(scriptSrc.split(/\s+/).includes(hash),
        `Un script en línea de frontend/src/index.html cambió: pon ${hash} en script-src de la CSP de vercel.json ` +
        '(si no, el navegador lo bloquea) y quita el hash viejo.');
    }
    // Con el inicio prerenderizado, dist/.../index.html ES el inicio: las demás rutas deben recibir la página vacía
    // (index.csr.html). Si no, /buscar, /inmueble/:id y los paneles mostrarían el inicio hasta que cargue Angular.
    const prerender = /"outputMode"\s*:\s*"static"/.test(leer('frontend/angular.json') ?? '');
    const general = (vercel.rewrites ?? []).find(r => r.source === '/(.*)');
    regla(!prerender || general?.destination === '/index.csr.html',
      'vercel.json: con el prerender del inicio (outputMode "static"), el rewrite "/(.*)" debe ir a /index.csr.html.');
  }
}

// 4. GA4 y Search Console
// La canónica y og:url salen de una constante: al prerenderizar no hay dominio real (saldría http://ng-localhost/).
regla((leer('frontend/src/app/core/seo.service.ts') ?? '').includes(`SITE_ORIGIN = '${SITIO}'`),
  `seo.service.ts debe tener SITE_ORIGIN = '${SITIO}' (canónicas estables; regla 1).`);
regla((leer('frontend/src/app/core/analytics.config.ts') ?? '').includes(GA_ID), `analytics.config.ts debe usar ${GA_ID}.`);
const sitemap = leer('frontend/public/sitemap.xml') ?? '';
regla(sitemap.includes(`<loc>${SITIO}/</loc>`) && sitemap.includes(`<loc>${SITIO}/inmueble/`),
  `sitemap.xml debe listar ${SITIO}/ y las fichas /inmueble/:id (node scripts/generar-sitemap.mjs ${SITIO}).`);

// 5. Migraciones: las aplicadas no cambian y ningún número se repite
const dirMig = path.join(RAIZ, 'api/src/main/resources/db/migration');
const archivos = fs.existsSync(dirMig) ? fs.readdirSync(dirMig).filter(f => /^V\d+__.+\.sql$/.test(f)) : [];
const porVersion = new Map();
for (const f of archivos) {
  const v = Number(f.match(/^V(\d+)__/)[1]);
  porVersion.set(v, [...(porVersion.get(v) ?? []), f]);
}
for (const [v, lista] of porVersion) {
  regla(lista.length === 1, `La versión V${v} está repetida (${lista.join(', ')}): Flyway no arranca. Usa el siguiente número libre.`);
}
for (const [nombre, huella] of Object.entries(MIGRACIONES_APLICADAS)) {
  const texto = leer(`api/src/main/resources/db/migration/${nombre}`);
  if (texto === null) { fallos.push(`Falta la migración aplicada ${nombre} (regla 4).`); continue; }
  const actual = crypto.createHash('sha256').update(texto).digest('hex').slice(0, 16);
  regla(actual === huella, `La migración aplicada ${nombre} cambió: Flyway rechazaría el arranque. Revierte el cambio y crea una nueva.`);
}

// 5b. Flyway debe validar las migraciones aplicadas: apagarlo esconde las diferencias de esquema
const renderYaml = leer('render.yaml') ?? '';
const validacion = renderYaml.match(/key:\s*SPRING_FLYWAY_VALIDATE_ON_MIGRATE\b[^\n]*\n\s*value:\s*"?(\w+)"?/);
regla(!validacion || validacion[1].toLowerCase() === 'true',
  'render.yaml apaga SPRING_FLYWAY_VALIDATE_ON_MIGRATE: Flyway dejaría de detectar migraciones cambiadas (regla 4). Déjalo en "true".');
for (const f of fs.existsSync(path.join(RAIZ, 'api/src/main/resources')) ? fs.readdirSync(path.join(RAIZ, 'api/src/main/resources')).filter(f => /^application.*\.properties$/.test(f)) : []) {
  regla(!/^\s*spring\.flyway\.validate-on-migrate\s*=\s*false/m.test(leer(`api/src/main/resources/${f}`) ?? ''),
    `${f}: spring.flyway.validate-on-migrate=false esconde migraciones cambiadas (regla 4).`);
}

// 6. Secretos: el JWT solo por variable de entorno
const dirRes = path.join(RAIZ, 'api/src/main/resources');
for (const f of fs.existsSync(dirRes) ? fs.readdirSync(dirRes).filter(f => /^application.*\.properties$/.test(f)) : []) {
  const linea = (leer(`api/src/main/resources/${f}`) ?? '').split('\n').find(l => /^\s*app\.jwt\.secret\s*=/.test(l));
  regla(!linea || /=\s*\$\{[A-Z_]+\}\s*$/.test(linea),
    `${f}: app.jwt.secret debe ser \${APP_JWT_SECRET}; una clave fija en un repo público permite falsificar sesiones (regla 5).`);
}

if (fallos.length) {
  console.error(`✗ ${fallos.length} regla(s) de CONTRIBUTING.md incumplida(s):\n`);
  for (const f of fallos) console.error(`  - ${f}`);
  console.error('\nDetalle y motivo de cada regla: CONTRIBUTING.md');
  process.exit(1);
}
console.log(`✓ Reglas de producción en orden (${OBLIGATORIOS.length} archivos, ${archivos.length} migraciones, validación de Flyway, robots, vercel.json, GA4, sitemap, secretos).`);
