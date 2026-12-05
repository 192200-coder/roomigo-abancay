/**
 * Escapado para el HTML que se arma a mano (reportes de impresión y de Excel del administrador).
 *
 * Los textos de esos reportes vienen de los usuarios (título del cuarto, nombre del propietario, dirección):
 * sin escapar, un título como `<img src=x onerror=…>` se ejecutaría en la ventana de impresión, que comparte
 * el origen de la app. Angular escapa solo lo que pasa por sus plantillas; esto cubre lo que no.
 */

const ENTIDADES: Record<string, string> = {
  '&': '&amp;',
  '<': '&lt;',
  '>': '&gt;',
  '"': '&quot;',
  "'": '&#39;'
};

/** Texto seguro para poner dentro de un elemento o de un atributo entre comillas. */
export function escaparHtml(valor: unknown): string {
  if (valor === null || valor === undefined) return '';
  return String(valor).replace(/[&<>"']/g, c => ENTIDADES[c]);
}

/**
 * Texto seguro para una celda del reporte de Excel: escapado y sin que Excel lo tome como fórmula.
 * Una celda que empieza con `=`, `+`, `-`, `@`, tabulador o retorno de carro se interpreta como fórmula
 * (inyección CSV/DDE); el apóstrofo inicial la deja como texto.
 */
export function escaparCeldaExcel(valor: unknown): string {
  const texto = valor === null || valor === undefined ? '' : String(valor);
  return escaparHtml(/^[=+\-@\t\r]/.test(texto) ? `'${texto}` : texto);
}
