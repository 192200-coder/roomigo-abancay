import { Component, Inject, forwardRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { App } from '../../../../app';
import { PaymentStatus, PaymentStatusResult } from '../../../../core/models';

/** Cobros que Mercado Pago hizo pero RoomiGo no aplicó: se devuelven (ver PaymentReconciler en el backend). */
const REFUND_MESSAGES: Record<string, string> = {
  reserva_no_vigente: 'Mercado Pago registró el cobro, pero la reserva ya no estaba aprobada. Te devolveremos el importe; no tienes que hacer nada.',
  monto_no_coincide: 'Mercado Pago cobró un monto distinto al de la reserva. Te devolveremos el importe; no tienes que hacer nada.',
  publicacion_sin_costo: 'Tu publicación quedó sin costo mientras pagabas, así que no se aplicó el cobro. Te devolveremos el importe; no tienes que hacer nada.',
  publicacion_eliminada: 'La publicación se eliminó mientras pagabas, así que no se aplicó el cobro. Te devolveremos el importe; no tienes que hacer nada.'
};

/** Nombres legibles de los medios de pago de Mercado Pago Perú. */
const PAYMENT_METHODS: Record<string, string> = {
  yape: 'Yape',
  visa: 'Visa',
  master: 'Mastercard',
  amex: 'American Express',
  diners: 'Diners Club',
  debvisa: 'Visa Débito',
  debmaster: 'Mastercard Débito',
  pagoefectivo_atm: 'PagoEfectivo',
  paycash: 'PayCash',
  account_money: 'Saldo de Mercado Pago',
  MERCADO_PAGO: 'Mercado Pago'
};

@Component({
  selector: 'app-mp-receipt-modal',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './mp-receipt-modal.component.html',
  styleUrls: ['./mp-receipt-modal.component.css']
})
export class MpReceiptModalComponent {
  constructor(@Inject(forwardRef(() => App)) public app: App) {}

  title(p: PaymentStatusResult): string {
    if (this.needsRefund(p)) return 'Pago en revisión';
    return {
      COMPLETED: '¡Pago acreditado!',
      PENDING: 'Pago pendiente',
      FAILED: 'Pago no aprobado',
      REFUNDED: 'Pago reembolsado'
    }[p.status];
  }

  subtitle(p: PaymentStatusResult): string {
    if (this.needsRefund(p)) return REFUND_MESSAGES[p.statusDetail!];
    return {
      COMPLETED: 'Mercado Pago confirmó tu pago.',
      PENDING: 'Si pagaste con PagoEfectivo o en efectivo, se acreditará cuando completes el pago. Te avisaremos.',
      FAILED: 'No se realizó ningún cobro. Puedes intentarlo de nuevo con otro medio de pago.',
      REFUNDED: 'Mercado Pago devolvió el importe de esta operación.'
    }[p.status];
  }

  needsRefund(p: PaymentStatusResult): boolean {
    return p.status === 'FAILED' && !!p.statusDetail && p.statusDetail in REFUND_MESSAGES;
  }

  statusLabel(status: PaymentStatus): string {
    return { COMPLETED: 'Acreditado', PENDING: 'Pendiente', FAILED: 'Rechazado', REFUNDED: 'Reembolsado' }[status];
  }

  methodLabel(method?: string): string {
    return (method && PAYMENT_METHODS[method]) || method || 'Mercado Pago';
  }
}
