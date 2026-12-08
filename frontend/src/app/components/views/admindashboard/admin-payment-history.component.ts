import { Component, Inject, ViewEncapsulation, computed, effect, forwardRef, inject, signal, untracked } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { App } from '../../../app';
import { RoomixApiService } from '../../../core/roomix-api.service';
import { apiErrorMessage } from '../../../core/api-errors';
import { AdminPayment, PaymentPurpose, PaymentStatus, REFUND_REASON_LABELS, paymentMethodLabel } from '../../../core/models';

type StatusFilter = 'ALL' | PaymentStatus | 'WITH_REFUNDS';
type PurposeFilter = 'ALL' | PaymentPurpose;

const STATUS_LABELS: Record<PaymentStatus, string> = {
  COMPLETED: 'Acreditado',
  PENDING: 'Pendiente',
  FAILED: 'No aprobado',
  REFUNDED: 'Reembolsado'
};

/** Filas que se muestran de una vez; «Mostrar más» agrega otras tantas. */
const PAGE = 30;

/**
 * Historial de cobros (admin, dentro de Pagos): reservas y publicaciones cobradas o por cobrar, quién paga y los
 * cobros que hubo que devolver. Solo lee la base de RoomiGo: no consulta a Mercado Pago.
 */
@Component({
  selector: 'app-admin-payment-history',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './admin-payment-history.component.html',
  styleUrl: './admin-payment-history.component.css',
  encapsulation: ViewEncapsulation.None
})
export class AdminPaymentHistoryComponent {
  private readonly api = inject(RoomixApiService);

  readonly payments = signal<AdminPayment[] | null>(null);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly filter = signal<StatusFilter>('ALL');
  readonly purpose = signal<PurposeFilter>('ALL');
  readonly query = signal('');
  readonly shown = signal(PAGE);

  readonly filters: { id: StatusFilter; label: string }[] = [
    { id: 'ALL', label: 'Todos' },
    { id: 'COMPLETED', label: 'Acreditados' },
    { id: 'PENDING', label: 'Pendientes' },
    { id: 'FAILED', label: 'No aprobados' },
    { id: 'REFUNDED', label: 'Reembolsados' },
    { id: 'WITH_REFUNDS', label: 'Con devoluciones' }
  ];

  /** Cobros del tipo elegido (reserva o publicación), antes del filtro de estado y la búsqueda. */
  private readonly ofPurpose = computed(() =>
    (this.payments() ?? []).filter(p => this.purpose() === 'ALL' || p.purpose === this.purpose()));

  readonly counts = computed(() => {
    const list = this.ofPurpose();
    const counts = { ALL: list.length, WITH_REFUNDS: 0, COMPLETED: 0, PENDING: 0, FAILED: 0, REFUNDED: 0 } as Record<StatusFilter, number>;
    for (const p of list) {
      counts[p.status]++;
      if (p.refunds.length) counts.WITH_REFUNDS++;
    }
    return counts;
  });

  readonly visible = computed(() => {
    const q = this.query().trim().toLocaleLowerCase('es');
    const filter = this.filter();
    return this.ofPurpose().filter(p => {
      const matches = filter === 'ALL' || (filter === 'WITH_REFUNDS' ? p.refunds.length > 0 : p.status === filter);
      if (!matches) return false;
      if (!q) return true;
      const text = [p.concept, p.payerName, p.payerEmail, p.providerPaymentId, paymentMethodLabel(p.paymentMethod),
        ...p.refunds.map(r => r.providerPaymentId)]
        .filter(Boolean).join(' ').toLocaleLowerCase('es');
      return text.includes(q);
    });
  });

  readonly page = computed(() => this.visible().slice(0, this.shown()));

  constructor(@Inject(forwardRef(() => App)) public app: App) {
    effect(() => {
      if (this.app.adminTab() !== 'wallets') return;
      untracked(() => {
        if (!this.payments() && !this.loading()) this.load();
      });
    });
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api.getPaymentHistoryAdmin().subscribe({
      next: res => {
        this.payments.set(res.data ?? []);
        this.loading.set(false);
      },
      error: err => {
        this.error.set(apiErrorMessage(err, 'No se pudo cargar el historial de cobros.'));
        this.loading.set(false);
      }
    });
  }

  setFilter(filter: StatusFilter): void {
    this.filter.set(filter);
    this.shown.set(PAGE);
  }

  setPurpose(purpose: PurposeFilter): void {
    this.purpose.set(purpose);
    this.shown.set(PAGE);
  }

  setQuery(query: string): void {
    this.query.set(query);
    this.shown.set(PAGE);
  }

  showMore(): void {
    this.shown.update(n => n + PAGE);
  }

  /** El tipo ya va en la etiqueta: «Publicación: Cuarto…» se muestra como «Cuarto…». */
  conceptTitle(concept: string): string {
    return concept.replace(/^(Reserva|Publicación): /, '');
  }

  statusLabel(status: PaymentStatus): string {
    return STATUS_LABELS[status] ?? status;
  }

  methodLabel(method?: string | null): string {
    return paymentMethodLabel(method);
  }

  reasonLabel(reason: string): string {
    return REFUND_REASON_LABELS[reason] ?? 'Requiere revisión';
  }
}
