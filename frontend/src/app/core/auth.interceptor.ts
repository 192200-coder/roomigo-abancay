import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

/** Adjunta el JWT a peticiones protegidas y limpia sesiones expiradas. */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const token = auth.token();
  const isAuthRequest = request.url.includes('/api/v1/auth/');
  const outgoing = token && !request.headers.has('Authorization')
    ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : request;

  return next(outgoing).pipe(
    catchError(error => {
      if (error.status === 401 && token && !isAuthRequest) {
        auth.logout();
        if (typeof window !== 'undefined' && window.location.pathname !== '/ingresar') {
          window.location.assign('/ingresar');
        }
      }
      return throwError(() => error);
    })
  );
};
