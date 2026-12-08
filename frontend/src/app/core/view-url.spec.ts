import { describe, expect, it } from 'vitest';
import { DEFAULT_SECTIONS, urlToView, viewToUrl, ViewState } from './view-url';

const base: ViewState = { tab: 'admin-panel', ...DEFAULT_SECTIONS, roomId: null };

describe('dirección de la pasarela de pagos (admin)', () => {
  it('usa /admin/pasarela-pagos como dirección canónica', () => {
    expect(viewToUrl({ ...base, admin: 'wallets' })).toBe('/admin/pasarela-pagos');
    expect(urlToView('/admin/pasarela-pagos')).toEqual({ tab: 'admin-panel', admin: 'wallets' });
  });

  it('sigue aceptando la dirección antigua /admin/billeteras', () => {
    expect(urlToView('/admin/billeteras')).toEqual({ tab: 'admin-panel', admin: 'wallets' });
    expect(urlToView('/admin/billeteras/')).toEqual({ tab: 'admin-panel', admin: 'wallets' });
  });

  it('no confunde propiedades del objeto con secciones', () => {
    expect(urlToView('/admin/constructor')).toBeNull();
    expect(urlToView('/admin/toString')).toBeNull();
  });
});

describe('dirección de la bitácora (admin)', () => {
  it('usa /admin/actividad en los dos sentidos', () => {
    expect(viewToUrl({ ...base, admin: 'activity' })).toBe('/admin/actividad');
    expect(urlToView('/admin/actividad')).toEqual({ tab: 'admin-panel', admin: 'activity' });
  });
});

describe('dirección de la moderación de opiniones (admin)', () => {
  it('usa /admin/opiniones en los dos sentidos', () => {
    expect(viewToUrl({ ...base, admin: 'reviews' })).toBe('/admin/opiniones');
    expect(urlToView('/admin/opiniones')).toEqual({ tab: 'admin-panel', admin: 'reviews' });
  });
});
