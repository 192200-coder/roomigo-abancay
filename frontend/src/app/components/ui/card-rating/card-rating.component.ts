import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

/**
 * Calificación compacta de las tarjetas: «★ 4.5 (3)» o «Nuevo» si aún no tiene opiniones.
 * El texto para lectores de pantalla va completo («4.5 de 5, 3 opiniones»).
 */
@Component({
  selector: 'app-card-rating',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (total() > 0) {
      <span class="rg-card-rating" [title]="description()">
        <i class="fa-solid fa-star" aria-hidden="true"></i>
        <strong aria-hidden="true">{{ average() }}</strong>
        <span class="rg-card-rating__count" aria-hidden="true">({{ total() }})</span>
        <span class="rg-card-rating__sr">{{ description() }}</span>
      </span>
    } @else {
      <span class="rg-card-rating rg-card-rating--new" title="Todavía no tiene opiniones">Nuevo</span>
    }
  `,
  styles: [`
    :host { display: inline-flex; flex: none; }
    .rg-card-rating {
      display: inline-flex;
      align-items: center;
      gap: 4px;
      color: var(--ui-text-body, #314967);
      font-size: inherit;
      font-weight: 600;
      line-height: 1.2;
      white-space: nowrap;
    }
    .rg-card-rating i { color: var(--ui-warning-text, #e6a233); font-size: 0.9em; }
    .rg-card-rating strong { font-weight: 700; font-feature-settings: 'tnum'; }
    .rg-card-rating__count { color: var(--ui-text-muted, #5b6b82); font-weight: 500; font-feature-settings: 'tnum'; }
    .rg-card-rating--new {
      padding: 2px 8px;
      color: var(--ui-accent-text, #1d4f9c);
      background: var(--ui-tint-accent, rgba(0, 82, 255, 0.08));
      border: 1px solid var(--ui-border-accent, rgba(0, 82, 255, 0.12));
      border-radius: 999px;
      font-size: 0.9em;
    }
    .rg-card-rating__sr {
      position: absolute;
      width: 1px;
      height: 1px;
      overflow: hidden;
      clip-path: inset(50%);
      white-space: nowrap;
    }
  `]
})
export class CardRatingComponent {
  readonly averageRating = input<number | null | undefined>(0);
  readonly totalReviews = input<number | null | undefined>(0);

  protected readonly total = computed(() => Math.max(0, this.totalReviews() ?? 0));
  protected readonly average = computed(() => (this.averageRating() ?? 0).toFixed(1));
  protected readonly description = computed(() =>
    `Calificación ${this.average()} de 5, ${this.total()} ${this.total() === 1 ? 'opinión' : 'opiniones'}`);
}
