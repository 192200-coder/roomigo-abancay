import { Component, Inject, ViewEncapsulation, computed, effect, forwardRef, inject, signal, untracked, viewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { App } from '../../../app';
import { RoomixApiService } from '../../../core/roomix-api.service';
import { apiErrorMessage } from '../../../core/api-errors';
import { PaymentGatewayStatus, PaymentStatusResult, PublicationFeeSettings, REFUND_REASON_LABELS } from '../../../core/models';
import { AdminPaymentHistoryComponent } from './admin-payment-history.component';

/** Grupos de medios de pago, en el orden en que se muestran. Yape va aparte aunque Mercado Pago lo trate como débito. */
const METHOD_GROUPS: { key: string; label: string; icon: string }[] = [
  { key: 'wallet', label: 'Billeteras', icon: 'fa-mobile-screen-button' },
  { key: 'credit_card', label: 'Tarjetas de crédito', icon: 'fa-credit-card' },
  { key: 'debit_card', label: 'Tarjetas de débito', icon: 'fa-money-check' },
  { key: 'prepaid_card', label: 'Tarjetas prepago', icon: 'fa-wallet' },
  { key: 'cash', label: 'Efectivo y banca', icon: 'fa-building-columns' }
];

const SITES: Record<string, string> = { MPE: 'Perú', MLA: 'Argentina', MLM: 'México', MLC: 'Chile', MCO: 'Colombia', MLB: 'Brasil', MLU: 'Uruguay' };

/**
 * Pasarela de pagos (admin): la tarifa de publicación (editable), a qué cuenta de Mercado Pago cobra RoomiGo,
 * con qué medios, si la vuelta del comprador y el webhook están bien configurados, qué cobros hay que
 * reembolsar y el historial de cobros. Las credenciales viven en las variables de entorno del backend.
 */
@Component({
  selector: 'app-admin-wallets',
  standalone: true,
  imports: [CommonModule, FormsModule, AdminPaymentHistoryComponent],
  templateUrl: './admin-wallets.component.html',
  styleUrl: './admin-wallets.component.css',
  encapsulation: ViewEncapsulation.None
})
export class AdminWalletsComponent {
  private api = inject(RoomixApiService);

  readonly status = signal<PaymentGatewayStatus | null>(null);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  /** Cobro por reembolsar con la confirmación abierta, y el que se está marcando. */
  readonly confirmingRefund = signal<string | null>(null);
  readonly markingRefund = signal<string | null>(null);
  private readonly history = viewChild(AdminPaymentHistoryComponent);

  /** Tarifa de publicación guardada y el borrador del formulario. */
  readonly fee = signal<PublicationFeeSettings | null>(null);
  readonly feeError = signal<string | null>(null);
  readonly feeSaving = signal(false);
  feeDraft: number | null = null;
  firstFreeDraft = true;
  requirePaymentDraft = false;

  readonly methodGroups = computed(() => {
    const methods = this.status()?.paymentMethods ?? [];
    const seen = new Set<string>();
    const groups = new Map<string, string[]>();
    for (const m of methods) {
      const key = m.id === 'yape' ? 'wallet' : (m.type === 'atm' || m.type === 'ticket' || m.type === 'bank_transfer') ? 'cash' : m.type;
      const name = m.id === 'yape' ? 'Yape' : m.id === 'pagoefectivo_atm' ? 'PagoEfectivo' : m.name;
      if (seen.has(key + name)) continue;
      seen.add(key + name);
      groups.set(key, [...(groups.get(key) ?? []), name]);
    }
    return METHOD_GROUPS.filter(g => groups.has(g.key)).map(g => ({ ...g, names: groups.get(g.key)! }));
  });

  constructor(@Inject(forwardRef(() => App)) public app: App) {
    // Se consulta al abrir la sección, no al cargar el panel: cada consulta puede llegar a Mercado Pago.
    effect(() => {
      if (this.app.adminTab() !== 'wallets') return;
      untracked(() => {
        if (!this.status() && !this.loading()) this.load();
        if (!this.fee()) this.loadFee();
      });
    });
  }

  refresh(): void {
    this.load();
    this.loadFee();
    this.history()?.load();
  }

  /** El dinero ya se devolvió desde Mercado Pago y su aviso no llegó: sale de la lista y queda en Actividad. */
  markRefundReturned(refund: PaymentStatusResult): void {
    const id = refund.providerPaymentId;
    if (!id || this.markingRefund()) return;
    this.markingRefund.set(id);
    this.api.markRefundReturnedAdmin(id).subscribe({
      next: () => {
        this.markingRefund.set(null);
        this.confirmingRefund.set(null);
        this.status.update(s => s && { ...s, needsRefund: s.needsRefund.filter(r => r.providerPaymentId !== id) });
        this.app.showToast('Cobro marcado como devuelto.', 'success');
        this.history()?.load();
      },
      error: err => {
        this.markingRefund.set(null);
        this.app.showToast(apiErrorMessage(err, 'No se pudo marcar el cobro como devuelto.'), 'error');
      }
    });
  }

  loadFee(): void {
    this.feeError.set(null);
    this.api.getPublicationFeeSettings().subscribe({
      next: res => this.applyFee(res.data),
      error: err => this.feeError.set(err?.error?.message || 'No se pudo consultar la tarifa de publicación.')
    });
  }

  /** Motivo por el que no se puede guardar el borrador, o null si es válido. */
  feeProblem(): string | null {
    const value = this.feeDraft;
    const minimum = this.fee()?.minimumCharge ?? 1;
    if (value === null || value === undefined || Number.isNaN(value)) return 'Indica un precio (0 para publicar gratis).';
    if (value < 0) return 'El precio no puede ser negativo.';
    if (value > 500) return 'El precio no puede superar S/ 500.';
    if (value > 0 && value < minimum) return `Mercado Pago no cobra menos de S/ ${minimum.toFixed(2)}: usa 0 o al menos ese monto.`;
    if (Math.round(value * 100) !== value * 100) return 'Usa como máximo dos decimales.';
    return null;
  }

  feeDirty(): boolean {
    const saved = this.fee();
    return !!saved && (this.feeDraft !== saved.publicationFee || this.firstFreeDraft !== saved.firstPublicationFree
      || this.requirePaymentDraft !== saved.approveRequiresPayment);
  }

  /** Qué les pasa a las publicaciones que aún no pagan si se guarda el borrador. */
  feeImpact(): string | null {
    const saved = this.fee();
    if (!saved || !saved.unpaidPublications || this.feeDraft === saved.publicationFee || this.feeProblem()) return null;
    const n = saved.unpaidPublications;
    const which = n === 1 ? 'La publicación que aún no paga' : `Las ${n} publicaciones que aún no pagan`;
    return this.feeDraft === 0
      ? `${which} ${n === 1 ? 'quedará' : 'quedarán'} sin costo y el administrador podrá aprobarlas.`
      : `${which} ${n === 1 ? 'pasará' : 'pasarán'} a S/ ${this.feeDraft!.toFixed(2)}.`;
  }

  saveFee(): void {
    if (!this.feeDirty() || this.feeProblem() || this.feeSaving()) return;
    this.feeSaving.set(true);
    this.api.updatePublicationFeeSettings({
      publicationFee: this.feeDraft!,
      firstPublicationFree: this.firstFreeDraft,
      approveRequiresPayment: this.requirePaymentDraft
    }).subscribe({
      next: res => {
        this.feeSaving.set(false);
        this.applyFee(res.data);
        this.app.showToast('Tarifa de publicación actualizada.', 'success');
        this.app.loadAdminData(); // las publicaciones sin pagar pueden haber cambiado de precio
      },
      error: err => {
        this.feeSaving.set(false);
        this.app.showToast(err?.error?.message || 'No se pudo guardar la tarifa.', 'error');
      }
    });
  }

  private applyFee(settings: PublicationFeeSettings): void {
    this.fee.set(settings);
    this.feeDraft = settings.publicationFee;
    this.firstFreeDraft = settings.firstPublicationFree;
    this.requirePaymentDraft = settings.approveRequiresPayment;
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api.getPaymentGateway().subscribe({
      next: res => {
        this.status.set(res.data);
        this.loading.set(false);
      },
      error: err => {
        this.error.set(err?.error?.message || 'No se pudo consultar el estado de la pasarela.');
        this.loading.set(false);
      }
    });
  }

  siteName(siteId?: string): string {
    return (siteId && SITES[siteId]) || siteId || '—';
  }

  refundReason(detail?: string): string {
    return (detail && REFUND_REASON_LABELS[detail]) || 'Requiere revisión';
  }
}
