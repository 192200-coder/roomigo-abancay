import { Component, effect, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { GoogleAuthService } from '../../../../core/google-auth.service';
import { UserRole } from '../../../../core/models';

/**
 * Primera vez con Google: la persona ya se identificó con Google y solo falta
 * que elija cómo usará RoomiGo. Recién al confirmar se crea la cuenta.
 */
@Component({
  selector: 'app-auth-social',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './auth-social.component.html',
  host: { style: 'display: contents' }
})
export class AuthSocialComponent {
  readonly google = inject(GoogleAuthService);
  /** Inquilino por defecto (lo más común); se cambia en un clic aquí o después en Configuración. */
  readonly role = signal<UserRole>('ROLE_TENANT');
  firstName = '';
  lastName = '';
  phone = '';

  constructor() {
    effect(() => {
      const person = this.google.pending();
      if (person) {
        this.firstName = person.firstName;
        this.lastName = person.lastName;
        this.phone = person.phone;
      }
    });
  }

  choose(role: UserRole): void {
    this.role.set(role);
  }

  confirm(): void {
    if (this.firstName.trim().length < 2 || this.lastName.trim().length < 2) {
      this.google.pendingError.set('Completa tu nombre y apellido para continuar.');
      return;
    }
    this.google.completeProfile(this.role(), this.firstName, this.lastName, this.phone);
  }

  cancel(): void {
    this.role.set('ROLE_TENANT');
    this.firstName = '';
    this.lastName = '';
    this.phone = '';
    this.google.cancelSignup();
  }
}
