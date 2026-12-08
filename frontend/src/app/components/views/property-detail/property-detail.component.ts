import { SrcsetPipe } from '../../../core/imagen-responsiva';
import { Component, Inject, forwardRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { App } from '../../../app';
import { PhotoCategory, Room } from '../../../core/models';

interface GalleryPhoto {
  url: string;
  category: PhotoCategory | null;
}

@Component({
  selector: 'app-property-detail',
  standalone: true,
  imports: [CommonModule, SrcsetPipe],
  templateUrl: './property-detail.component.html',
  styleUrls: ['./property-detail.component.css', './property-detail-styles-1.css']
})
export class PropertyDetailComponent {
  /** Foto activa de la galería. Se reinicia al cambiar de publicación. */
  private activeIndex = 0;
  private activeRoomId: number | null = null;

  constructor(@Inject(forwardRef(() => App)) public app: App) {}

  /**
   * Galería de la publicación: las fotos categorizadas del detalle o, mientras cargan
   * (o en publicaciones antiguas), solo la imagen principal.
   */
  gallery(room: Room): GalleryPhoto[] {
    if (room.photos?.length) return room.photos;
    return room.mainImageUrl ? [{ url: room.mainImageUrl, category: null }] : [];
  }

  activePhoto(room: Room): GalleryPhoto | null {
    if (this.activeRoomId !== room.id) {
      this.activeRoomId = room.id;
      this.activeIndex = 0;
    }
    const photos = this.gallery(room);
    return photos[Math.min(this.activeIndex, photos.length - 1)] ?? null;
  }

  isActive(index: number): boolean {
    return index === this.activeIndex;
  }

  selectPhoto(index: number): void {
    this.activeIndex = index;
  }

  step(room: Room, delta: number): void {
    const total = this.gallery(room).length;
    if (total > 1) this.activeIndex = (this.activeIndex + delta + total) % total;
  }

  /**
   * «Otros inmuebles en Abancay»: los siguientes por número (en círculo), primero los de la misma
   * operación. Así cada ficha recibe enlaces <a href> desde otras y Google llega a todas sin
   * depender del sitemap ni de la paginación del catálogo (que usa botones).
   */
  relatedRooms(room: Room): Room[] {
    const others = this.app.rooms()
      .filter(r => r.id !== room.id)
      .sort((a, b) => this.circularGap(room.id, a.id) - this.circularGap(room.id, b.id));
    const sale = this.app.isForSale(room);
    const same = others.filter(r => this.app.isForSale(r) === sale);
    const rest = others.filter(r => this.app.isForSale(r) !== sale);
    return [...same, ...rest].slice(0, RELATED_LIMIT);
  }

  /** Abre la ficha dentro de la app; con Ctrl, Cmd, Shift o clic central deja que el navegador abra otra pestaña. */
  openRelated(event: MouseEvent, room: Room): void {
    if (event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
    event.preventDefault();
    this.app.openRoomPage(room);
  }

  /** Distancia «hacia adelante» de un id a otro: los ids mayores primero, luego vuelve a los menores. */
  private circularGap(from: number, to: number): number {
    return to > from ? to - from : WRAP_OFFSET + to;
  }
}

const RELATED_LIMIT = 4;
/** Mayor que cualquier id real y lejos del límite de precisión de Number. */
const WRAP_OFFSET = 1_000_000_000;
