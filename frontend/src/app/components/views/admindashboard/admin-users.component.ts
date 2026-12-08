import { Component, Inject, ViewEncapsulation, forwardRef, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { App } from '../../../app';
import { RoomixApiService } from '../../../core/roomix-api.service';
import { apiErrorMessage } from '../../../core/api-errors';
import { Room, User } from '../../../core/models';

type RoomsState = Room[] | 'loading' | 'error';

/**
 * Usuarios del panel de administración: cambiar entre inquilino y propietario, suspender (cierra sus sesiones y
 * oculta sus publicaciones) o reactivar, y ver las publicaciones de cada cuenta. La propia cuenta y las de otros
 * administradores no se tocan desde aquí (el backend también lo impide).
 */
@Component({
  selector: 'app-admin-users',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './admin-users.component.html',
  styleUrl: './admin-users.component.css',
  encapsulation: ViewEncapsulation.None
})
export class AdminUsersComponent {
  private readonly api = inject(RoomixApiService);

  /** Cuentas con un cambio en curso (evita doble clic). */
  readonly busy = signal<ReadonlySet<number>>(new Set());
  /** Cuenta con el formulario de suspensión abierto. */
  readonly suspending = signal<number | null>(null);
  suspendReason = '';
  /** Cuenta con sus publicaciones desplegadas. */
  readonly expanded = signal<number | null>(null);
  readonly rooms = signal<Record<number, RoomsState>>({});

  constructor(@Inject(forwardRef(() => App)) public app: App) {}

  isSelf(user: User): boolean {
    return user.email === this.app.auth.currentUser()?.email;
  }

  manageable(user: User): boolean {
    return user.role !== 'ROLE_ADMIN' && !this.isSelf(user);
  }

  isBusy(user: User): boolean {
    return this.busy().has(user.id);
  }

  changeRole(user: User, role: 'ROLE_TENANT' | 'ROLE_OWNER'): void {
    if (role === user.role || !this.manageable(user)) return;
    this.run(user, this.api.setUserRoleAdmin(user.id, role),
      updated => `${this.name(updated)} ahora es ${this.app.adminUserRoleLabel(updated.role).toLowerCase()}.`);
  }

  openSuspend(user: User): void {
    this.suspendReason = '';
    this.suspending.set(user.id);
  }

  cancelSuspend(): void {
    this.suspending.set(null);
  }

  confirmSuspend(user: User): void {
    const reason = this.suspendReason.trim();
    this.run(user, this.api.setUserStatusAdmin(user.id, 'SUSPENDED', reason), updated => {
      this.suspending.set(null);
      return (updated.publicationCount ?? 0) > 0
        ? `Cuenta de ${this.name(updated)} suspendida. Sus publicaciones disponibles quedaron ocultas.`
        : `Cuenta de ${this.name(updated)} suspendida.`;
    });
  }

  reactivate(user: User): void {
    this.run(user, this.api.setUserStatusAdmin(user.id, 'ACTIVE'),
      updated => `Cuenta de ${this.name(updated)} reactivada.`);
  }

  toggleRooms(user: User): void {
    if (this.expanded() === user.id) {
      this.expanded.set(null);
      return;
    }
    this.expanded.set(user.id);
    this.loadRooms(user.id);
  }

  roomsOf(user: User): RoomsState | undefined {
    return this.rooms()[user.id];
  }

  roomList(user: User): Room[] {
    const state = this.roomsOf(user);
    return Array.isArray(state) ? state : [];
  }

  private loadRooms(userId: number): void {
    this.rooms.update(all => ({ ...all, [userId]: 'loading' }));
    this.api.getUserRoomsAdmin(userId).subscribe({
      next: res => this.rooms.update(all => ({ ...all, [userId]: res.data || [] })),
      error: () => this.rooms.update(all => ({ ...all, [userId]: 'error' }))
    });
  }

  private run(user: User, request: ReturnType<RoomixApiService['setUserRoleAdmin']>, success: (updated: User) => string): void {
    if (this.isBusy(user)) return;
    this.busy.update(ids => new Set(ids).add(user.id));
    const done = () => this.busy.update(ids => { const next = new Set(ids); next.delete(user.id); return next; });
    request.subscribe({
      next: res => {
        done();
        const updated = res.data;
        this.app.adminUsers.update(list => list.map(u => u.id === updated.id ? { ...u, ...updated } : u));
        this.app.showToast(success(updated), 'success');
        // Suspender o reactivar cambia publicaciones: se refrescan la tabla, los contadores y la lista desplegada.
        this.app.loadAdminData();
        if (this.expanded() === updated.id) this.loadRooms(updated.id);
      },
      error: err => {
        done();
        this.app.showToast(apiErrorMessage(err, 'No se pudo actualizar la cuenta.'), 'error');
      }
    });
  }

  private name(user: User): string {
    return `${user.firstName || ''} ${user.lastName || ''}`.trim() || user.email;
  }
}
