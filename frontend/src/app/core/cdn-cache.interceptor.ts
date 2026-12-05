import { HttpInterceptorFn, HttpResponse } from '@angular/common/http';
import { tap } from 'rxjs';
import { getApiBaseUrl } from './api-config';

/**
 * El CDN de Vercel guarda las lecturas públicas de inmuebles (búsqueda, listado y ficha) hasta 60 s y, mientras se
 * actualiza, las sirve hasta 5 min más (cabecera Vercel-CDN-Cache-Control del backend, RoomController). Para que quien
 * acaba de publicar, editar, reservar o moderar no vea datos viejos, tras una escritura exitosa sus lecturas de
 * inmuebles llevan `_v=<hora del cambio>`: esa URL no está en el CDN y llega al backend. Se guarda en sessionStorage
 * para que también valga si recarga la página, y deja de aplicarse cuando el CDN ya no puede tener datos de antes.
 */
const STORAGE_KEY = 'roomigo_cdn_bypass';
/** max-age (60 s) + stale-while-revalidate (300 s) del backend, con margen. */
export const CDN_STALE_WINDOW_MS = 6 * 60 * 1000;

/** Lecturas que el CDN guarda: GET /rooms/search, /rooms y /rooms/{id} (la query va aparte, en request.params). */
const CACHED_READ = /^\/rooms(?:\/search|\/\d+)?$/;

function relativeApiPath(url: string): string | null {
  const base = getApiBaseUrl();
  if (url.startsWith(base)) return url.slice(base.length);
  if (url.startsWith('/api/v1/')) return url.slice('/api/v1'.length);
  return null;
}

function readChangeTime(): number | null {
  try {
    const value = Number(sessionStorage.getItem(STORAGE_KEY));
    return value && Date.now() - value < CDN_STALE_WINDOW_MS ? value : null;
  } catch {
    return null;
  }
}

function saveChangeTime(): void {
  try {
    sessionStorage.setItem(STORAGE_KEY, String(Date.now()));
  } catch {
    // Sin sessionStorage (modo privado estricto): el cambio se verá cuando venza la caché del CDN.
  }
}

export const cdnCacheInterceptor: HttpInterceptorFn = (request, next) => {
  const path = relativeApiPath(request.url);
  if (path === null) return next(request);

  if (request.method === 'GET') {
    const changedAt = CACHED_READ.test(path) ? readChangeTime() : null;
    return next(changedAt ? request.clone({ setParams: { _v: String(changedAt) } }) : request);
  }

  // Iniciar o cerrar sesión no cambia ningún inmueble.
  if (/^\/auth\//.test(path)) return next(request);
  return next(request).pipe(tap(event => {
    if (event instanceof HttpResponse && event.ok) saveChangeTime();
  }));
};
