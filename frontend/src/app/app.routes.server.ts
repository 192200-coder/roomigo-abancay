import { RenderMode, ServerRoute } from '@angular/ssr';

/** Ensayo de la fase 3: solo el inicio se prerenderiza al compilar; el resto se arma en el navegador como hoy. */
export const serverRoutes: ServerRoute[] = [
  { path: '', renderMode: RenderMode.Prerender },
  { path: '**', renderMode: RenderMode.Client },
];
