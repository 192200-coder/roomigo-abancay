/** true en el navegador; false al prerenderizar el inicio con @angular/ssr (no hay window, document ni localStorage). */
export const EN_NAVEGADOR = typeof window !== 'undefined' && typeof document !== 'undefined';

/** Lectura de localStorage que no falla al prerenderizar (no hay navegador) ni en modo privado estricto. */
export function leerLocal(clave: string): string | null {
  try {
    return typeof localStorage === 'undefined' ? null : localStorage.getItem(clave);
  } catch {
    return null;
  }
}
