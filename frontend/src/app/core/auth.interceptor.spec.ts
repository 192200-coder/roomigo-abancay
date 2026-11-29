import { describe, expect, it } from 'vitest';
import { jwtExpired } from './auth.interceptor';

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
