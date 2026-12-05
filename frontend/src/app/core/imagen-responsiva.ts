import { Pipe, PipeTransform } from '@angular/core';
import { IMAGENES_RESPONSIVAS } from './imagenes-responsivas.generated';

/**
 * `srcset` con las versiones WebP de una foto estática del sitio (/images/landing/..., /images/demo/...), para que el
 * celular baje la de su tamaño y no el JPEG completo. Devuelve null para las demás (fotos subidas, URLs externas):
 * con `[attr.srcset]` el atributo no se pone y se usa `src` tal cual. Las versiones las genera
 * scripts/optimizar-imagenes.mjs.
 */
export function imageSrcset(url: string | null | undefined): string | null {
  if (!url) return null;
  const anchos = IMAGENES_RESPONSIVAS[url];
  if (!anchos) return null;
  const base = url.replace(/\.(jpe?g|png)$/i, '');
  return anchos.map(ancho => `${base}-${ancho}.webp ${ancho}w`).join(', ');
}

/** `<img [src]="url" [attr.srcset]="url | srcset" sizes="...">` */
@Pipe({ name: 'srcset', standalone: true })
export class SrcsetPipe implements PipeTransform {
  transform(url: string | null | undefined): string | null {
    return imageSrcset(url);
  }
}
