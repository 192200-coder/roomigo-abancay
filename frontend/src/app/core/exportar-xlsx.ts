/**
 * Libro de Excel (.xlsx) real, armado en el navegador sin librerías: un ZIP sin compresión con el XML mínimo de
 * Office Open XML. Hasta el 8/12/2026 el reporte del administrador se bajaba como HTML con extensión .xls y
 * Excel avisaba al abrirlo que «el formato y la extensión del archivo no coinciden».
 *
 * Los textos van como cadenas en línea (t="inlineStr"): Excel nunca los evalúa como fórmula, así que un título
 * que empieza con `=` o `@` (inyección CSV/DDE) queda como texto sin necesidad de anteponer un apóstrofo.
 */

export type CeldaXlsx = string | number | null | undefined;

export interface ColumnaXlsx {
  encabezado: string;
  /** Ancho en caracteres. */
  ancho: number;
  /** texto (por defecto), moneda en soles con 2 decimales, o entero centrado. */
  tipo?: 'texto' | 'moneda' | 'entero';
}

export interface HojaXlsx {
  /** Nombre de la pestaña (máx. 31 caracteres; se quitan los que Excel no acepta). */
  nombre: string;
  titulo?: string;
  subtitulo?: string;
  columnas: ColumnaXlsx[];
  filas: CeldaXlsx[][];
}

const MIME_XLSX = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';

// Índices de cellXfs en ESTILOS.
const ESTILO = { titulo: 1, subtitulo: 2, encabezado: 3, texto: 4, moneda: 5, entero: 6 } as const;

const ESTILOS = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<numFmts count="1"><numFmt numFmtId="164" formatCode="&quot;S/ &quot;#,##0.00"/></numFmts>
<fonts count="4">
<font><sz val="11"/><name val="Calibri"/><family val="2"/></font>
<font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/><family val="2"/></font>
<font><b/><sz val="14"/><color rgb="FF0052FF"/><name val="Calibri"/><family val="2"/></font>
<font><sz val="10"/><color rgb="FF475569"/><name val="Calibri"/><family val="2"/></font>
</fonts>
<fills count="3">
<fill><patternFill patternType="none"/></fill>
<fill><patternFill patternType="gray125"/></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FF0052FF"/><bgColor indexed="64"/></patternFill></fill>
</fills>
<borders count="2">
<border><left/><right/><top/><bottom/><diagonal/></border>
<border><left style="thin"><color rgb="FFE2E8F0"/></left><right style="thin"><color rgb="FFE2E8F0"/></right><top style="thin"><color rgb="FFE2E8F0"/></top><bottom style="thin"><color rgb="FFE2E8F0"/></bottom><diagonal/></border>
</borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="7">
<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
<xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
<xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1"/>
<xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>
<xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment vertical="top"/></xf>
<xf numFmtId="1" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="top"/></xf>
</cellXfs>
<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
</styleSheet>`;

/** Texto válido para XML: escapado y sin caracteres de control que romperían el archivo. */
export function textoXml(valor: unknown): string {
  return String(valor ?? '')
    .replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F￾￿]/g, '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

/** Letra de columna de Excel: 0 → A, 25 → Z, 26 → AA. */
function letraColumna(indice: number): string {
  let letra = '';
  for (let n = indice + 1; n > 0; n = Math.floor((n - 1) / 26)) letra = String.fromCharCode(65 + ((n - 1) % 26)) + letra;
  return letra;
}

function celdaTexto(ref: string, valor: unknown, estilo: number): string {
  return `<c r="${ref}" t="inlineStr" s="${estilo}"><is><t xml:space="preserve">${textoXml(valor)}</t></is></c>`;
}

function hojaXml(hoja: HojaXlsx): string {
  const ultimaColumna = letraColumna(hoja.columnas.length - 1);
  const filas: string[] = [];
  const combinadas: string[] = [];
  let r = 0;
  const encabezadoTexto = (texto: string | undefined, estilo: number) => {
    if (!texto) return;
    r++;
    filas.push(`<row r="${r}">${celdaTexto(`A${r}`, texto, estilo)}</row>`);
    combinadas.push(`<mergeCell ref="A${r}:${ultimaColumna}${r}"/>`);
  };
  encabezadoTexto(hoja.titulo, ESTILO.titulo);
  encabezadoTexto(hoja.subtitulo, ESTILO.subtitulo);
  if (r > 0) r++; // fila en blanco antes de la tabla

  r++;
  const filaEncabezado = r;
  filas.push(`<row r="${r}">${hoja.columnas.map((col, i) => celdaTexto(`${letraColumna(i)}${r}`, col.encabezado, ESTILO.encabezado)).join('')}</row>`);

  for (const fila of hoja.filas) {
    r++;
    const celdas = hoja.columnas.map((col, i) => {
      const ref = `${letraColumna(i)}${r}`;
      const valor = fila[i];
      const numero = typeof valor === 'number' ? valor : NaN;
      if ((col.tipo === 'moneda' || col.tipo === 'entero') && Number.isFinite(numero)) {
        return `<c r="${ref}" s="${col.tipo === 'moneda' ? ESTILO.moneda : ESTILO.entero}"><v>${numero}</v></c>`;
      }
      return celdaTexto(ref, valor, ESTILO.texto);
    });
    filas.push(`<row r="${r}">${celdas.join('')}</row>`);
  }

  const columnas = hoja.columnas.map((col, i) => `<col min="${i + 1}" max="${i + 1}" width="${col.ancho}" customWidth="1"/>`).join('');
  return `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<dimension ref="A1:${ultimaColumna}${r}"/>
<sheetViews><sheetView workbookViewId="0"><pane ySplit="${filaEncabezado}" topLeftCell="A${filaEncabezado + 1}" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>
<sheetFormatPr defaultRowHeight="15"/>
<cols>${columnas}</cols>
<sheetData>${filas.join('')}</sheetData>
${combinadas.length ? `<mergeCells count="${combinadas.length}">${combinadas.join('')}</mergeCells>` : ''}
<pageMargins left="0.5" right="0.5" top="0.6" bottom="0.6" header="0.3" footer="0.3"/>
<pageSetup paperSize="9" orientation="landscape"/>
</worksheet>`;
}

function nombreHoja(nombre: string): string {
  return nombre.replace(/[\[\]:*?/\\]/g, ' ').trim().slice(0, 31) || 'Hoja1';
}

/** Archivos del libro: [ruta dentro del ZIP, contenido]. */
export function partesXlsx(hoja: HojaXlsx): [string, string][] {
  return [
    ['[Content_Types].xml', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>`],
    ['_rels/.rels', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>`],
    ['xl/workbook.xml', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets><sheet name="${textoXml(nombreHoja(hoja.nombre))}" sheetId="1" r:id="rId1"/></sheets>
</workbook>`],
    ['xl/_rels/workbook.xml.rels', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>`],
    ['xl/worksheets/sheet1.xml', hojaXml(hoja)],
    ['xl/styles.xml', ESTILOS]
  ];
}

export function crearXlsx(hoja: HojaXlsx, fecha = new Date()): Blob {
  const zip = crearZip(partesXlsx(hoja), fecha);
  return new Blob([zip.buffer as ArrayBuffer], { type: MIME_XLSX });
}

// ------------------------------------------------------------------ ZIP sin compresión (método «stored»)

let TABLA_CRC: Uint32Array | null = null;

export function crc32(datos: Uint8Array): number {
  if (!TABLA_CRC) {
    TABLA_CRC = new Uint32Array(256);
    for (let n = 0; n < 256; n++) {
      let c = n;
      for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
      TABLA_CRC[n] = c >>> 0;
    }
  }
  let crc = 0xffffffff;
  for (const byte of datos) crc = TABLA_CRC[(crc ^ byte) & 0xff] ^ (crc >>> 8);
  return (crc ^ 0xffffffff) >>> 0;
}

export function crearZip(archivos: [string, string][], fecha = new Date()): Uint8Array {
  const utf8 = new TextEncoder();
  const hora = (fecha.getHours() << 11) | (fecha.getMinutes() << 5) | (fecha.getSeconds() >> 1);
  const dia = ((Math.max(fecha.getFullYear(), 1980) - 1980) << 9) | ((fecha.getMonth() + 1) << 5) | fecha.getDate();

  const locales: Uint8Array[] = [];
  const centrales: Uint8Array[] = [];
  let desplazamiento = 0;

  for (const [ruta, contenido] of archivos) {
    const nombre = utf8.encode(ruta);
    const datos = utf8.encode(contenido);
    const crc = crc32(datos);

    const local = new Uint8Array(30 + nombre.length + datos.length);
    const l = new DataView(local.buffer);
    l.setUint32(0, 0x04034b50, true);
    l.setUint16(4, 20, true);
    l.setUint16(6, 0x0800, true); // nombres en UTF-8
    l.setUint16(8, 0, true); // sin compresión
    l.setUint16(10, hora, true);
    l.setUint16(12, dia, true);
    l.setUint32(14, crc, true);
    l.setUint32(18, datos.length, true);
    l.setUint32(22, datos.length, true);
    l.setUint16(26, nombre.length, true);
    l.setUint16(28, 0, true);
    local.set(nombre, 30);
    local.set(datos, 30 + nombre.length);

    const central = new Uint8Array(46 + nombre.length);
    const c = new DataView(central.buffer);
    c.setUint32(0, 0x02014b50, true);
    c.setUint16(4, 20, true);
    c.setUint16(6, 20, true);
    c.setUint16(8, 0x0800, true);
    c.setUint16(10, 0, true);
    c.setUint16(12, hora, true);
    c.setUint16(14, dia, true);
    c.setUint32(16, crc, true);
    c.setUint32(20, datos.length, true);
    c.setUint32(24, datos.length, true);
    c.setUint16(28, nombre.length, true);
    c.setUint32(42, desplazamiento, true);
    central.set(nombre, 46);

    locales.push(local);
    centrales.push(central);
    desplazamiento += local.length;
  }

  const tamCentral = centrales.reduce((s, b) => s + b.length, 0);
  const fin = new Uint8Array(22);
  const f = new DataView(fin.buffer);
  f.setUint32(0, 0x06054b50, true);
  f.setUint16(8, archivos.length, true);
  f.setUint16(10, archivos.length, true);
  f.setUint32(12, tamCentral, true);
  f.setUint32(16, desplazamiento, true);

  const salida = new Uint8Array(desplazamiento + tamCentral + fin.length);
  let pos = 0;
  for (const b of [...locales, ...centrales, fin]) {
    salida.set(b, pos);
    pos += b.length;
  }
  return salida;
}
