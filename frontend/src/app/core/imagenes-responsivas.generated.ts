// Generado por scripts/optimizar-imagenes.mjs: no editar a mano.
// Anchos (px) de las versiones WebP de cada foto estática (<nombre>-<ancho>.webp junto al original) y huella de esas
// versiones: el srcset las pide con ?v=<huella> y vercel.json guarda esas URL un año.
export interface ImagenResponsiva {
  readonly anchos: readonly number[];
  readonly v: string;
}

export const IMAGENES_RESPONSIVAS: Readonly<Record<string, ImagenResponsiva>> = {
  '/images/landing/abancay-centro.jpg': { anchos: [480, 800, 960], v: 'c663c6c7' },
  '/images/landing/hero-room.jpg': { anchos: [480, 800, 1200], v: '2e4c7e7b' },
  '/images/landing/owner-home.jpg': { anchos: [480, 800, 1200], v: '25de7b34' },
  '/images/landing/patibamba-instituto.jpeg': { anchos: [480, 800, 960], v: 'ca6c4bb5' },
  '/images/landing/room-a.jpg': { anchos: [480, 800, 900], v: '4aae0ca5' },
  '/images/landing/room-b.jpg': { anchos: [480, 800, 900], v: 'c00ff009' },
  '/images/landing/room-c.jpg': { anchos: [480, 800, 900], v: 'a376f62b' },
  '/images/landing/tamburco-plaza.jpg': { anchos: [480, 800, 960], v: '99bc7a3a' },
  '/images/demo/bano-1.jpg': { anchos: [480, 800, 1200], v: '9235ccbc' },
  '/images/demo/bano-2.jpg': { anchos: [480, 800, 1200], v: '40251388' },
  '/images/demo/bano-3.jpg': { anchos: [480, 800, 1200], v: 'b429da01' },
  '/images/demo/fachada-1.jpg': { anchos: [480, 800, 1200], v: '7ed79659' },
  '/images/demo/fachada-2.jpg': { anchos: [480, 800, 1200], v: '154983cd' },
  '/images/demo/fachada-3.jpg': { anchos: [480, 800, 1200], v: 'fd29a17e' },
};
