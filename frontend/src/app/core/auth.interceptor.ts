import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

/** ¿El JWT ya venció (o no se puede leer)? Solo mira `exp`; la firma la valida el backend. */
export function jwtExpired(token: string, nowMs = Date.now()): boolean {
  try {
    const payload = token.split('.')[1];
    const json = atob(payload.replace(/-/g, '+').replace(/_/g, '/'));
    const exp = Number(JSON.parse(json).exp);
    return !Number.isFinite(exp) || exp * 1000 <= nowMs;
  } catch {
    return true;
  }
}

/**
 * Adjunta el JWT a las peticiones y, si el backend responde 401 porque la sesión venció,
 * la cierra y lleva a «Iniciar sesión». El backend también usa 401 para «no tienes permiso
 * sobre este recurso»: en ese caso la sesión sigue abierta y el error llega a la vista.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const token = auth.token();
  const isAuthRequest = /\/api\/(?:v1\/)?auth\//.test(request.url);
  // El intercambio OAuth lleva su propia credencial. Adjuntar la sesión previa
  // obliga al servidor a autenticar también ese token y consultar otra vez al usuario.
  const outgoing = token && !isAuthRequest && !request.headers.has('Authorization')
    ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : request;

  return next(outgoing).pipe(
    catchError(error => {
      if (error.status === 401 && token && !isAuthRequest && jwtExpired(token)) {
        auth.logout();
        if (typeof window !== 'undefined' && window.location.pathname !== '/ingresar') {
          window.location.assign('/ingresar');
        }
      }
      return throwError(() => error);
    })
  );
};
