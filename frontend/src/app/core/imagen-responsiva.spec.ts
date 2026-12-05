import { describe, expect, it } from 'vitest';
import { imageSrcset } from './imagen-responsiva';
import { IMAGENES_RESPONSIVAS } from './imagenes-responsivas.generated';

describe('imageSrcset', () => {
  it('arma el srcset WebP de una foto estática con sus anchos reales y su huella', () => {
    const v = IMAGENES_RESPONSIVAS['/images/demo/fachada-2.jpg'].v;
    expect(v).toMatch(/^[0-9a-f]{8}$/);
    expect(imageSrcset('/images/demo/fachada-2.jpg')).toBe(
      `/images/demo/fachada-2-480.webp?v=${v} 480w, /images/demo/fachada-2-800.webp?v=${v} 800w, ` +
      `/images/demo/fachada-2-1200.webp?v=${v} 1200w`
    );
    // Original de 960 px: no se agranda a 1200.
    expect(imageSrcset('/images/landing/abancay-centro.jpg')).toMatch(/\/images\/landing\/abancay-centro-960\.webp\?v=[0-9a-f]{8} 960w/);
    expect(imageSrcset('/images/landing/patibamba-instituto.jpeg')).toContain('/images/landing/patibamba-instituto-480.webp?v=');
  });

  it('pide a la API versiones de 480 y 800 px de las fotos subidas', () => {
    expect(imageSrcset('/api/v1/rooms/30/photos/main?v=4a4eecb2')).toBe(
      '/api/v1/rooms/30/photos/main?v=4a4eecb2&w=480 480w, /api/v1/rooms/30/photos/main?v=4a4eecb2&w=800 800w, ' +
      '/api/v1/rooms/30/photos/main?v=4a4eecb2 1600w'
    );
    expect(imageSrcset('/api/v1/rooms/7/photos/2?v=1e526841')).toContain('/api/v1/rooms/7/photos/2?v=1e526841&w=480 480w');
    // Sin versión (URL que no armó la API) no se toca.
    expect(imageSrcset('/api/v1/rooms/7/photos/2')).toBeNull();
  });

  it('no toca fotos externas, desconocidas ni vacías', () => {
    expect(imageSrcset('https://images.unsplash.com/photo-1?w=800')).toBeNull();
    expect(imageSrcset('/images/demo/no-existe.jpg')).toBeNull();
    expect(imageSrcset('constructor')).toBeNull();
    expect(imageSrcset(null)).toBeNull();
    expect(imageSrcset('')).toBeNull();
  });

  it('el índice generado cubre las fotos que usa el inicio', () => {
    for (const url of ['/images/landing/hero-room.jpg', '/images/landing/owner-home.jpg', '/images/landing/tamburco-plaza.jpg',
      '/images/landing/room-a.jpg', '/images/demo/bano-1.jpg']) {
      expect(IMAGENES_RESPONSIVAS[url]?.anchos.length).toBeGreaterThan(0);
    }
  });
});
