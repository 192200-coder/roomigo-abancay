import { Component, Inject, ViewEncapsulation, computed, effect, forwardRef, inject, signal, untracked } from '@angular/core';
import { CommonModule } from '@angular/common';
import { App } from '../../../app';
import { RoomixApiService } from '../../../core/roomix-api.service';
import { PaymentGatewayStatus } from '../../../core/models';

/** Grupos de medios de pago, en el orden en que se muestran. Yape va aparte aunque Mercado Pago lo trate como débito. */
const METHOD_GROUPS: { key: string; label: string; icon: string }[] = [
  { key: 'wallet', label: 'Billeteras', icon: 'fa-mobile-screen-button' },
  { key: 'credit_card', label: 'Tarjetas de crédito', icon: 'fa-credit-card' },
  { key: 'debit_card', label: 'Tarjetas de débito', icon: 'fa-money-check' },
  { key: 'prepaid_card', label: 'Tarjetas prepago', icon: 'fa-wallet' },
  { key: 'cash', label: 'Efectivo y banca', icon: 'fa-building-columns' }
];

const SITES: Record<string, string> = { MPE: 'Perú', MLA: 'Argentina', MLM: 'México', MLC: 'Chile', MCO: 'Colombia', MLB: 'Brasil', MLU: 'Uruguay' };

const REFUND_REASONS: Record<string, string> = {
  reserva_no_vigente: 'Se pagó una reserva ya cancelada o rechazada',
  monto_no_coincide: 'Mercado Pago cobró un monto distinto al esperado',
  cobro_duplicado: 'Cobro adicional de algo que ya estaba pagado'
};

/**
 * Pasarela de pagos (admin): a qué cuenta de Mercado Pago cobra RoomiGo, con qué medios, si la vuelta del
 * comprador y el webhook están bien configurados y qué cobros hay que reembolsar. Solo lectura: las
 * credenciales viven en las variables de entorno del backend.
 */
@Component({
  selector: 'app-admin-wallets',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './admin-wallets.component.html',
  styleUrl: './admin-wallets.component.css',
  encapsulation: ViewEncapsulation.None
})
export class AdminWalletsComponent {
  private api = inject(RoomixApiService);

  readonly status = signal<PaymentGatewayStatus | null>(null);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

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
      untracked(() => { if (!this.status() && !this.loading()) this.load(); });
    });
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
    return (detail && REFUND_REASONS[detail]) || 'Requiere revisión';
  }
}
