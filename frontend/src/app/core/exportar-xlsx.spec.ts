import { describe, expect, it } from 'vitest';
import { crc32, crearZip, partesXlsx, textoXml, type HojaXlsx } from './exportar-xlsx';

/** Lee el directorio central del ZIP y devuelve cada archivo con su contenido (método «stored»). */
function leerZip(zip: Uint8Array): Map<string, string> {
  const v = new DataView(zip.buffer, zip.byteOffset, zip.byteLength);
  const fin = zip.length - 22;
  expect(v.getUint32(fin, true)).toBe(0x06054b50);
  const total = v.getUint16(fin + 10, true);
  let pos = v.getUint32(fin + 16, true);
  const archivos = new Map<string, string>();
  const utf8 = new TextDecoder();
  for (let i = 0; i < total; i++) {
    expect(v.getUint32(pos, true)).toBe(0x02014b50);
    const crc = v.getUint32(pos + 16, true);
    const tam = v.getUint32(pos + 20, true);
    const largoNombre = v.getUint16(pos + 28, true);
    const local = v.getUint32(pos + 42, true);
    const nombre = utf8.decode(zip.subarray(pos + 46, pos + 46 + largoNombre));
    expect(v.getUint32(local, true)).toBe(0x04034b50);
    const inicio = local + 30 + v.getUint16(local + 26, true) + v.getUint16(local + 28, true);
    const datos = zip.subarray(inicio, inicio + tam);
    expect(crc32(datos)).toBe(crc);
    archivos.set(nombre, utf8.decode(datos));
    pos += 46 + largoNombre;
  }
  return archivos;
}

const hoja: HojaXlsx = {
  nombre: 'Inventario',
  titulo: 'Título',
  subtitulo: 'Subtítulo',
  columnas: [
    { encabezado: 'ID', ancho: 7, tipo: 'entero' },
    { encabezado: 'Inmueble', ancho: 40 },
    { encabezado: 'Precio (S/)', ancho: 15, tipo: 'moneda' }
  ],
  filas: [
    [26, 'Casa en venta & más', 320000],
    [3, '=HYPERLINK("http://x","clic")', 200.5]
  ]
};

describe('crc32', () => {
  it('da el valor de referencia de «123456789»', () => {
    expect(crc32(new TextEncoder().encode('123456789'))).toBe(0xcbf43926);
  });
});

describe('crearZip', () => {
  it('guarda los archivos con nombres y contenidos UTF-8 legibles', () => {
    const zip = crearZip([['a.txt', 'hola'], ['carpeta/ñ.xml', '<x>Apurímac</x>']]);
    const archivos = leerZip(zip);
    expect([...archivos.keys()]).toEqual(['a.txt', 'carpeta/ñ.xml']);
    expect(archivos.get('carpeta/ñ.xml')).toBe('<x>Apurímac</x>');
  });
});

describe('partesXlsx', () => {
  const partes = new Map(partesXlsx(hoja));

  it('trae las partes mínimas de un libro de Excel', () => {
    expect([...partes.keys()]).toEqual([
      '[Content_Types].xml', '_rels/.rels', 'xl/workbook.xml', 'xl/_rels/workbook.xml.rels', 'xl/worksheets/sheet1.xml', 'xl/styles.xml'
    ]);
    for (const [ruta, xml] of partes) {
      const doc = new DOMParser().parseFromString(xml, 'application/xml');
      expect(doc.getElementsByTagName('parsererror').length, ruta).toBe(0);
    }
  });

  it('pone números como números y textos como cadenas (nunca como fórmula)', () => {
    const doc = new DOMParser().parseFromString(partes.get('xl/worksheets/sheet1.xml')!, 'application/xml');
    const celda = (ref: string) => [...doc.getElementsByTagName('c')].find(c => c.getAttribute('r') === ref)!;
    // Título en la fila 1, subtítulo en la 2, fila 3 vacía, encabezados en la 4 y datos desde la 5.
    expect(celda('B4').textContent).toBe('Inmueble');
    expect(celda('A5').getElementsByTagName('v')[0].textContent).toBe('26');
    expect(celda('C5').getElementsByTagName('v')[0].textContent).toBe('320000');
    expect(celda('B5').textContent).toBe('Casa en venta & más');
    expect(celda('B6').getAttribute('t')).toBe('inlineStr');
    expect(celda('B6').textContent).toBe('=HYPERLINK("http://x","clic")');
    expect(doc.getElementsByTagName('f').length).toBe(0);
  });
});

describe('textoXml', () => {
  it('escapa y quita caracteres de control que romperían el XML', () => {
    expect(textoXml('a < b & "c"\u0007')).toBe('a &lt; b &amp; &quot;c&quot;');
    expect(textoXml(null)).toBe('');
  });
});
