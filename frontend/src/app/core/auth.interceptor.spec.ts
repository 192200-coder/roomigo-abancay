import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from './auth.service';
import { authInterceptor, jwtExpired } from './auth.interceptor';

/** JWT sin firma válida: a `jwtExpired` solo le importa el `exp` del payload. */
function token(payload: object): string {
  const encode = (value: object) => btoa(JSON.stringify(value)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
  return `${encode({ alg: 'HS256' })}.${encode(payload)}.firma`;
}

describe('jwtExpired', () => {
  const now = Date.UTC(2026, 10, 28, 12, 0, 0);

  it('mantiene la sesión si el token aún no vence', () => {
    expect(jwtExpired(token({ exp: now / 1000 + 3600 }), now)).toBe(false);
  });

  it('cierra la sesión si el token ya venció', () => {
    expect(jwtExpired(token({ exp: now / 1000 - 1 }), now)).toBe(true);
  });

  it('trata como vencido un token ilegible o sin exp', () => {
    expect(jwtExpired('no-es-un-jwt', now)).toBe(true);
    expect(jwtExpired(token({ sub: 'ana@roomix.test' }), now)).toBe(true);
  });
});

describe('authInterceptor en rutas de acceso', () => {
  let http: HttpClient;
  let requests: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [
      provideHttpClient(withInterceptors([authInterceptor])),
      provideHttpClientTesting(),
      { provide: AuthService, useValue: { token: () => 'previous-session', logout: vi.fn() } },
    ] });
    http = TestBed.inject(HttpClient);
    requests = TestBed.inject(HttpTestingController);
  });
  afterEach(() => requests.verify());

  for (const url of ['/api/v1/auth/google', '/api/v1/auth/login', 'https://api.example.com/api/v1/auth/password/reset']) {
    it(`no adjunta la sesión anterior a ${url}`, () => {
      http.post(url, { credential: 'google-session' }).subscribe();
      const request = requests.expectOne(url);
      expect(request.request.headers.has('Authorization')).toBe(false);
      request.flush({});
    });
  }

  it('sigue autenticando las peticiones protegidas', () => {
    http.get('/api/v1/users/me').subscribe();
    const request = requests.expectOne('/api/v1/users/me');
    expect(request.request.headers.get('Authorization')).toBe('Bearer previous-session');
    request.flush({});
  });
});
