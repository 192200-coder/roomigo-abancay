import { Component, Inject, forwardRef, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { App } from '../../../app';

@Component({
  selector: 'app-owner-requests',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './owner-requests.component.html',
  host: { style: 'display: contents' }
})
export class OwnerRequestsComponent {
  /** Reserva cuya conclusión se está confirmando (confirmación en línea). */
  readonly confirmingCompleteId = signal<number | null>(null);

  constructor(@Inject(forwardRef(() => App)) public app: App) {}

  complete(bookingId: number): void {
    this.confirmingCompleteId.set(null);
    this.app.updateBookingStatus(bookingId, 'COMPLETED');
  }
}
