import { Component, Inject, ViewEncapsulation, computed, effect, forwardRef, inject, signal, untracked } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { App } from '../../../app';
import { RoomixApiService } from '../../../core/roomix-api.service';
import { apiErrorMessage } from '../../../core/api-errors';
import { AdminAction, AdminActionType } from '../../../core/models';

const ACTION_LABELS: Record<AdminActionType, string> = {
  ROOM_APPROVED: 'Aprobó una publicación',
  ROOM_REJECTED: 'Rechazó una publicación',
  ROOM_EDITED: 'Editó una publicación',
  ROOM_STATUS_CHANGED: 'Cambió el estado de una publicación',
  ROOM_LOCATION_CHANGED: 'Corrigió una ubicación',
  ROOM_DELETED: 'Eliminó una publicación',
  USER_SUSPENDED: 'Suspendió una cuenta',
  USER_REACTIVATED: 'Reactivó una cuenta',
  USER_ROLE_CHANGED: 'Cambió el rol de una cuenta',
  PUBLICATION_FEE_UPDATED: 'Cambió la tarifa de publicación',
  REVIEW_DELETED: 'Eliminó una opinión',
  REFUND_MARKED: 'Marcó un cobro como devuelto'
};

const ACTION_ICONS: Record<AdminActionType, string> = {
  ROOM_APPROVED: 'fa-circle-check', ROOM_REJECTED: 'fa-circle-xmark', ROOM_EDITED: 'fa-pen-to-square',
  ROOM_STATUS_CHANGED: 'fa-eye-slash', ROOM_LOCATION_CHANGED: 'fa-map-location-dot', ROOM_DELETED: 'fa-trash-can',
  USER_SUSPENDED: 'fa-ban', USER_REACTIVATED: 'fa-unlock', USER_ROLE_CHANGED: 'fa-user-pen',
  PUBLICATION_FEE_UPDATED: 'fa-tag', REVIEW_DELETED: 'fa-comment-slash', REFUND_MARKED: 'fa-rotate-left'
};

/** Tono de la acción: las que quitan algo en rojo, las que aprueban o devuelven en verde. */
const ACTION_TONE: Partial<Record<AdminActionType, 'danger' | 'success'>> = {
  ROOM_REJECTED: 'danger', ROOM_DELETED: 'danger', USER_SUSPENDED: 'danger', REVIEW_DELETED: 'danger',
  ROOM_APPROVED: 'success', USER_REACTIVATED: 'success', REFUND_MARKED: 'success'
};

type Filter = 'ALL' | 'ROOM' | 'USER' | 'REVIEW' | 'PAYMENT';

/** Bitácora de solo lectura: quién hizo qué en el panel de administración y cuándo (GET /admin/activity). */
@Component({
  selector: 'app-admin-activity',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './admin-activity.component.html',
  styleUrl: './admin-activity.component.css',
  encapsulation: ViewEncapsulation.None
})
export class AdminActivityComponent {
  private readonly api = inject(RoomixApiService);

  readonly actions = signal<AdminAction[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly filter = signal<Filter>('ALL');

  readonly visible = computed(() => {
    const filter = this.filter();
    if (filter === 'ALL') return this.actions();
    // La tarifa (SETTINGS) se agrupa con los pagos.
    return this.actions().filter(a => a.targetType === filter || (filter === 'PAYMENT' && a.targetType === 'SETTINGS'));
  });

  constructor(@Inject(forwardRef(() => App)) public app: App) {
    // Se consulta al abrir la sección y cada vez que se vuelve a ella (lo que se hizo en otras secciones aparece).
    effect(() => {
      if (this.app.adminTab() !== 'activity') return;
      untracked(() => this.load());
    });
  }

  load(): void {
    if (this.loading()) return;
    this.loading.set(true);
    this.error.set(null);
    this.api.getAdminActivity(200).subscribe({
      next: res => {
        this.actions.set(res.data || []);
        this.loading.set(false);
      },
      error: err => {
        this.error.set(apiErrorMessage(err, 'No se pudo cargar la actividad.'));
        this.loading.set(false);
      }
    });
  }

  label(action: AdminAction): string {
    return ACTION_LABELS[action.action] ?? action.action;
  }

  icon(action: AdminAction): string {
    return ACTION_ICONS[action.action] ?? 'fa-circle-info';
  }

  tone(action: AdminAction): string {
    return ACTION_TONE[action.action] ?? 'neutral';
  }
}
