import { Component, Inject, ViewEncapsulation, computed, effect, forwardRef, inject, signal, untracked } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { App } from '../../../app';
import { RoomixApiService } from '../../../core/roomix-api.service';
import { apiErrorMessage } from '../../../core/api-errors';
import { AdminReview } from '../../../core/models';

type Filter = 'PUBLISHED' | 'REMOVED' | 'LOW' | 'ALL';

/**
 * Moderación de opiniones: el administrador revisa las opiniones de todas las fichas y retira las ofensivas o
 * falsas. Retirada = deja de verse y de contar en el promedio; queda en la base y en Actividad.
 */
@Component({
  selector: 'app-admin-reviews',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './admin-reviews.component.html',
  styleUrl: './admin-reviews.component.css',
  encapsulation: ViewEncapsulation.None
})
export class AdminReviewsComponent {
  private readonly api = inject(RoomixApiService);

  readonly reviews = signal<AdminReview[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly filter = signal<Filter>('PUBLISHED');
  readonly query = signal('');
  /** Opinión con la confirmación abierta. */
  readonly removing = signal<number | null>(null);
  readonly busy = signal<number | null>(null);
  reason = '';

  readonly filters: { id: Filter; label: string }[] = [
    { id: 'PUBLISHED', label: 'Publicadas' },
    { id: 'LOW', label: '1 y 2 estrellas' },
    { id: 'REMOVED', label: 'Retiradas' },
    { id: 'ALL', label: 'Todas' }
  ];

  readonly visible = computed(() => {
    const q = this.query().trim().toLocaleLowerCase('es');
    return this.reviews().filter(r => {
      const matchesFilter = this.filter() === 'ALL'
        || (this.filter() === 'LOW' ? r.status === 'PUBLISHED' && r.rating <= 2 : r.status === this.filter());
      const text = `${r.comment ?? ''} ${r.authorName} ${r.authorEmail ?? ''} ${r.roomTitle}`.toLocaleLowerCase('es');
      return matchesFilter && (!q || text.includes(q));
    });
  });

  readonly counts = computed(() => {
    const all = this.reviews();
    return {
      PUBLISHED: all.filter(r => r.status === 'PUBLISHED').length,
      LOW: all.filter(r => r.status === 'PUBLISHED' && r.rating <= 2).length,
      REMOVED: all.filter(r => r.status === 'REMOVED').length,
      ALL: all.length
    } as Record<Filter, number>;
  });

  constructor(@Inject(forwardRef(() => App)) public app: App) {
    effect(() => {
      if (this.app.adminTab() !== 'reviews') return;
      untracked(() => this.load());
    });
  }

  load(): void {
    if (this.loading()) return;
    this.loading.set(true);
    this.error.set(null);
    this.api.getAdminReviews().subscribe({
      next: res => {
        this.reviews.set(res.data || []);
        this.loading.set(false);
      },
      error: err => {
        this.error.set(apiErrorMessage(err, 'No se pudieron cargar las opiniones.'));
        this.loading.set(false);
      }
    });
  }

  stars(rating: number): number[] {
    return [1, 2, 3, 4, 5].map(n => (n <= rating ? 1 : 0));
  }

  openRemove(review: AdminReview): void {
    this.reason = '';
    this.removing.set(review.id);
  }

  confirmRemove(review: AdminReview): void {
    if (this.busy() !== null) return;
    this.busy.set(review.id);
    this.api.removeReviewAdmin(review.id, this.reason.trim() || undefined).subscribe({
      next: res => {
        this.busy.set(null);
        this.removing.set(null);
        this.reviews.update(list => list.map(r => (r.id === review.id ? { ...r, ...res.data } : r)));
        this.app.showToast(`Opinión de ${review.authorName} retirada: ya no se ve en «${review.roomTitle}».`, 'success');
      },
      error: err => {
        this.busy.set(null);
        this.app.showToast(apiErrorMessage(err, 'No se pudo retirar la opinión.'), 'error');
      }
    });
  }
}
