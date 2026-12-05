import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { CDN_STALE_WINDOW_MS, cdnCacheInterceptor } from './cdn-cache.interceptor';

describe('cdnCacheInterceptor', () => {
  let http: HttpClient;
  let requests: HttpTestingController;
  const api = 'http://localhost:8081/api/v1';

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [
      provideHttpClient(withInterceptors([cdnCacheInterceptor])),
      provideHttpClientTesting(),
    ] });
    http = TestBed.inject(HttpClient);
    requests = TestBed.inject(HttpTestingController);
  });
  afterEach(() => {
    requests.verify();
    vi.useRealTimers();
  });

  const lee = (url: string) => {
    http.get(url, { params: { city: 'Abancay' } }).subscribe();
    const request = requests.expectOne(r => r.url === url);
    request.flush({});
    return request.request.params.get('_v');
  };

  it('sin cambios propios, las lecturas de inmuebles van tal cual (las sirve el CDN)', () => {
    expect(lee(`${api}/rooms/search`)).toBeNull();
    expect(lee(`${api}/rooms/30`)).toBeNull();
  });

  it('tras una escritura exitosa, búsqueda, listado y ficha saltan el CDN con _v', () => {
    http.put(`${api}/rooms/30`, {}).subscribe();
    requests.expectOne(`${api}/rooms/30`).flush({});

    for (const url of [`${api}/rooms/search`, `${api}/rooms`, `${api}/rooms/30`]) {
      expect(lee(url)).toMatch(/^\d+$/);
    }
    // Lo que el CDN no guarda no lleva _v.
    expect(lee(`${api}/rooms/my-rooms`)).toBeNull();
    expect(lee(`${api}/admin/rooms`)).toBeNull();
    expect(lee(`${api}/rooms/30/photos/main`)).toBeNull();
  });

  it('una escritura fallida o el inicio de sesión no cambian nada', () => {
    http.post(`${api}/rooms`, {}).subscribe({ error: () => undefined });
    requests.expectOne(`${api}/rooms`).flush({}, { status: 400, statusText: 'Bad Request' });
    http.post(`${api}/auth/login`, {}).subscribe();
    requests.expectOne(`${api}/auth/login`).flush({});

    expect(lee(`${api}/rooms/search`)).toBeNull();
  });

  it('deja de saltar el CDN cuando ya no puede tener datos de antes del cambio', () => {
    vi.useFakeTimers();
    http.patch(`${api}/rooms/30/status`, {}).subscribe();
    requests.expectOne(`${api}/rooms/30/status`).flush({});
    expect(lee(`${api}/rooms/search`)).not.toBeNull();

    vi.advanceTimersByTime(CDN_STALE_WINDOW_MS + 1);
    expect(lee(`${api}/rooms/search`)).toBeNull();
  });

  it('no toca peticiones a otros servicios', () => {
    http.post('https://www.google-analytics.com/g/collect', {}).subscribe();
    requests.expectOne('https://www.google-analytics.com/g/collect').flush({});
    expect(sessionStorage.length).toBe(0);
  });
});
