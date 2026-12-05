import { cargarEstilosDiferidos, ESTILOS_DIFERIDOS_ID } from './estilos-diferidos';

describe('cargarEstilosDiferidos', () => {
  beforeEach(() => {
    document.head.innerHTML = '<link rel="stylesheet" href="styles-ABC.css"><style>.app-layout{}</style>';
  });

  it('inserta la hoja justo después de la global y antes de los estilos de App', () => {
    cargarEstilosDiferidos(document);
    const hijos = [...document.head.children];
    const link = document.getElementById(ESTILOS_DIFERIDOS_ID) as HTMLLinkElement;
    expect(hijos.indexOf(link)).toBe(1);
    expect(link.getAttribute('href')).toBe('estilos-diferidos.css');
  });

  it('no frena el primer pintado: empieza con media="print" y pasa a "all" al cargar', () => {
    cargarEstilosDiferidos(document);
    const link = document.getElementById(ESTILOS_DIFERIDOS_ID) as HTMLLinkElement;
    expect(link.media).toBe('print');
    link.dispatchEvent(new Event('load'));
    expect(link.media).toBe('all');
  });

  it('no la agrega dos veces', () => {
    cargarEstilosDiferidos(document);
    cargarEstilosDiferidos(document);
    expect(document.querySelectorAll(`#${ESTILOS_DIFERIDOS_ID}`).length).toBe(1);
  });
});
