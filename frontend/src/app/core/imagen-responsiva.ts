import { Pipe, PipeTransform } from '@angular/core';
import { IMAGENES_RESPONSIVAS } from './imagenes-responsivas.generated';

/** Foto subida por un usuario, servida por la API (`/api/v1/rooms/{id}/photos/{main|n}?v=...`). */
const FOTO_SUBIDA = /^\/api\/v1\/rooms\/\d+\/photos\/(main|\d+)\?v=[0-9a-f]+$/;

/**
 * `srcset` para que el celular baje la foto del tamaño que necesita y no la completa:
 * - Fotos estáticas del sitio (/images/landing/..., /images/demo/...): sus versiones WebP, generadas por
 *   scripts/optimizar-imagenes.mjs, con `?v=<huella>` para que vercel.json las guarde un año (immutable).
 * - Fotos subidas: la API entrega 480 y 800 px con `&w=` (nunca agranda; la original llega hasta 1600 px).
 * Devuelve null para las demás (URLs externas): con `[attr.srcset]` el atributo no se pone y se usa `src`.
 */
export function imageSrcset(url: string | null | undefined): string | null {
  if (!url) return null;
  if (FOTO_SUBIDA.test(url)) {
    return `${url}&w=480 480w, ${url}&w=800 800w, ${url} 1600w`;
  }
  const imagen = Object.hasOwn(IMAGENES_RESPONSIVAS, url) ? IMAGENES_RESPONSIVAS[url] : undefined;
  if (!imagen) return null;
  const base = url.replace(/\.(jpe?g|png)$/i, '');
  return imagen.anchos.map(ancho => `${base}-${ancho}.webp?v=${imagen.v} ${ancho}w`).join(', ');
}

/** `<img [src]="url" [attr.srcset]="url | srcset" sizes="...">` */
@Pipe({ name: 'srcset', standalone: true })
export class SrcsetPipe implements PipeTransform {
  transform(url: string | null | undefined): string | null {
    return imageSrcset(url);
  }
}
