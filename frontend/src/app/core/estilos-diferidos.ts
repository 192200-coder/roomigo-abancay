/**
 * Carga `estilos-diferidos.css`: los estilos de App que solo usan los modales y paneles (componentes diferidos).
 *
 * Antes iban en app.css, que viaja dentro del JS inicial y se aplicaba en todas las páginas. Ahora Angular los
 * compila como hoja aparte sin inyectarla (`"inject": false` en angular.json) y aquí se piden al arrancar:
 * - con `media="print"` el navegador la baja con prioridad baja y sin frenar el primer pintado; al terminar de
 *   cargar pasa a `media="all"`. Para cuando alguien abre un modal o un panel, ya está aplicada;
 * - va justo después de la hoja global (`styles-*.css`) y antes de los estilos de App y de los componentes, el
 *   mismo lugar que ocupaban dentro de app.css frente a esas hojas.
 */
export const ESTILOS_DIFERIDOS_ID = 'estilos-diferidos';

export function cargarEstilosDiferidos(doc: Document | undefined = globalThis.document): void {
  if (!doc || doc.getElementById(ESTILOS_DIFERIDOS_ID)) return;
  const link = doc.createElement('link');
  link.id = ESTILOS_DIFERIDOS_ID;
  link.rel = 'stylesheet';
  link.href = 'estilos-diferidos.css';
  link.media = 'print';
  link.addEventListener('load', () => (link.media = 'all'), { once: true });
  const global = doc.head.querySelector('link[rel="stylesheet"][href^="styles"]');
  if (global) global.after(link);
  else doc.head.prepend(link);
}
