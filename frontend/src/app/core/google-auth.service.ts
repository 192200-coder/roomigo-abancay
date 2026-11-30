import { Injectable, NgZone, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Subject } from 'rxjs';
import { firstValueFrom } from 'rxjs';
import { AuthService } from './auth.service';
import { supabase } from './supabase.client';
import { User, UserRole } from './models';

export interface PendingGoogleSignup {
  email: string;
  firstName: string;
  lastName: string;
  picture: string | null;
  phone: string;
  session: any;
}

export type GoogleAuthIntent = 'login' | 'register';
interface SupabaseProfile {
  id?: string; email?: string; role?: string; phone?: string; mobile_phone?: string;
  first_name?: string; last_name?: string; firstName?: string; lastName?: string;
  [key: string]: any;
}

/** OAuth de Google gestionado por Supabase. El navegador nunca recibe el client secret. */
@Injectable({ providedIn: 'root' })
export class GoogleAuthService {
  private readonly auth = inject(AuthService);
  private readonly zone = inject(NgZone);
  readonly enabled = signal(true);
  readonly loading = signal(false);
  readonly pending = signal<PendingGoogleSignup | null>(null);
  readonly pendingError = signal('');
  readonly signedIn = new Subject<{ user: User; isNew: boolean }>();
  readonly failures = new Subject<string>();
  readonly registrationPrefill = new Subject<PendingGoogleSignup>();
  private initialized = false;
  private handledSessionId = '';

  constructor() { this.listenForSupabaseSession(); }

  async signInWithGoogle(_intent: GoogleAuthIntent = 'login'): Promise<void> {
    this.loading.set(true);
    this.pendingError.set('');
    const { error } = await supabase.auth.signInWithOAuth({
      provider: 'google',
      options: {
        redirectTo: window.location.origin,
        queryParams: { prompt: 'select_account', access_type: 'offline' }
      }
    });
    if (error) {
      this.loading.set(false);
      this.failures.next('No se pudo abrir Google. Verifica las URLs autorizadas en Supabase y Google.');
    }
  }

  async completeProfile(role: UserRole, firstName: string, lastName: string, phone: string): Promise<void> {
    const pending = this.pending();
    if (!pending || this.loading()) return;
    this.loading.set(true);
    this.pendingError.set('');
    const profile = { id: pending.session.user.id, email: pending.email, first_name: firstName,
      last_name: lastName, role, phone };
    const { error } = await supabase.from('profiles').upsert(profile, { onConflict: 'id' });
    if (error) {
      console.error('[GoogleAuth] No se pudo guardar el perfil:', error);
      this.loading.set(false);
      this.pendingError.set(error.code === 'PGRST205'
        ? 'La tabla de perfiles aún no está configurada en Supabase.'
        : 'No pudimos guardar tu perfil. Inténtalo nuevamente.');
      return;
    }
    try {
      const result = await firstValueFrom(this.auth.supabaseLogin(
        pending.session.access_token, role, { firstName, lastName, phone }));
      if (!result.success || !result.data?.session) throw new Error(result.message || 'Sin sesión de RoomiGo');
      this.loading.set(false);
      this.pending.set(null);
      this.signedIn.next({ user: result.data.session.user, isNew: true });
    } catch (error) {
      console.error('[GoogleAuth] No se pudo crear la sesión RoomiGo:', error);
      this.loading.set(false);
      this.pendingError.set(this.loginError(error));
    }
  }

  cancelSignup(): void { this.pending.set(null); this.pendingError.set(''); }
  forgetAutoSelect(): void { void supabase.auth.signOut(); }

  private listenForSupabaseSession(): void {
    if (this.initialized) return;
    this.initialized = true;
    supabase.auth.onAuthStateChange((event, session) => {
      if (event !== 'SIGNED_IN' || !session) return;
      setTimeout(() => this.zone.run(() => void this.handleSignedIn(session)), 0);
    });
    void supabase.auth.getSession().then(({ data }) => { if (data.session) void this.handleSignedIn(data.session); });
  }

  private async handleSignedIn(session: any): Promise<void> {
    if (this.handledSessionId === session.user.id && !this.pending()) return;
    this.handledSessionId = session.user.id;
    if (this.loading() && this.pending()) return;
    this.loading.set(true);
    this.pendingError.set('');
    const profilesResult = await supabase.from('profiles').select('*').eq('id', session.user.id).maybeSingle();
    if (profilesResult.error && profilesResult.error.code !== 'PGRST116') {
      console.error('[GoogleAuth] No se pudo consultar el perfil:', profilesResult.error);
    }
    const profile: SupabaseProfile | null = profilesResult.error ? null : profilesResult.data;
    const role = this.normalizeRole(profile?.role);
    const phone = String(profile?.phone ?? profile?.mobile_phone ?? '').replace(/\D/g, '');
    const metadata = session.user.user_metadata ?? {};
    const fullName = String(metadata.full_name ?? metadata.name ?? '').trim().split(/\s+/).filter(Boolean);
    const firstName = String(profile?.first_name ?? profile?.firstName ?? metadata.given_name ?? fullName[0] ?? '');
    const lastName = String(profile?.last_name ?? profile?.lastName ?? metadata.family_name ?? fullName.slice(1).join(' '));
    const email = String(profile?.email ?? session.user.email ?? '');
    this.loading.set(false);
    if (role && /^\d{9}$/.test(phone) && firstName.trim().length >= 2 && lastName.trim().length >= 2) {
      try {
        const result = await firstValueFrom(this.auth.supabaseLogin(
          session.access_token, role, { firstName, lastName, phone }));
        if (!result.success || !result.data?.session) throw new Error(result.message || 'Sin sesión de RoomiGo');
        this.signedIn.next({ user: result.data.session.user, isNew: false });
      } catch (error) {
        console.error('[GoogleAuth] No se pudo intercambiar la sesión:', error);
        this.pendingError.set(this.loginError(error));
        this.pending.set({ email, firstName, lastName, picture: metadata.avatar_url ?? null, phone, session });
      }
      return;
    }
    this.pending.set({ email, firstName, lastName, picture: metadata.avatar_url ?? null, phone, session });
  }

  private loginError(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      if (error.status === 0 || error.status >= 500) {
        return 'No pudimos conectar con el servidor de RoomiGo. Tu cuenta de Google ya está verificada. Inténtalo nuevamente en unos momentos.';
      }
      const message = error.error?.message;
      if (typeof message === 'string' && message.trim()) return message;
    }
    return 'No pudimos iniciar tu sesión en RoomiGo. Tu cuenta de Google ya está verificada; no necesitas un código por correo. Inténtalo nuevamente.';
  }

  private normalizeRole(value: unknown): UserRole | '' {
    const normalized = String(value ?? '').toUpperCase();
    if (normalized.includes('TENANT') || normalized === 'INQUILINO') return 'ROLE_TENANT';
    if (normalized.includes('OWNER') || normalized === 'PROPIETARIO') return 'ROLE_OWNER';
    return '';
  }
}
