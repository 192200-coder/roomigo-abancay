/**
 * Tema de temporada. La Navidad se activa sola del 1 de diciembre al 6 de enero (Bajada de Reyes), según la
 * fecha del visitante, así que no hace falta volver a publicar para apagarla.
 * Para forzarla mientras se prueba, cambia `christmas` por `true` o `false`.
 */
export function isChristmasSeason(date: Date): boolean {
  const month = date.getMonth();
  return month === 11 || (month === 0 && date.getDate() <= 6);
}

/*
 * Al prerenderizar el inicio (@angular/ssr) se usa la fecha de compilación. Si el visitante ya está en otra
 * temporada, la hidratación descarta o agrega los bloques *ngIf="christmas" sin error: no hace falta volver a publicar.
 */
export const SEASONAL_THEME = { christmas: isChristmasSeason(new Date()) } as const;

const CHRISTMAS_PAUSED_KEY = 'roomigo-navidad-pausada';

/** Si el visitante pausó las animaciones navideñas, la preferencia vale en todas las páginas y visitas. */
export function readChristmasPaused(): boolean {
  try { return localStorage.getItem(CHRISTMAS_PAUSED_KEY) === '1'; } catch { return false; }
}

export function saveChristmasPaused(paused: boolean): void {
  try {
    if (paused) localStorage.setItem(CHRISTMAS_PAUSED_KEY, '1');
    else localStorage.removeItem(CHRISTMAS_PAUSED_KEY);
  } catch { /* almacenamiento bloqueado: la pausa dura solo esta visita */ }
}
