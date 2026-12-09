import { Component, OnInit, input, signal } from '@angular/core';
import { EN_NAVEGADOR } from '../../../core/almacen';

/** Guarda en sessionStorage cuándo se recargó la página sola, para no entrar en un bucle de recargas. */
const CLAVE_RECARGA = 'roomigo:recarga-por-fallo';
const ESPERA_ENTRE_RECARGAS_MS = 60_000;

/**
 * Va en el bloque `@error` de los `@defer` de app.html. Sin ese bloque, si falla la descarga del código de una
 * vista, Angular no muestra nada y el panel queda en blanco bajo la barra superior.
 *
 * El caso típico es una pestaña abierta antes de un despliegue nuevo: su main.js pide trozos (chunk-XXXX.js) que
 * ya no existen y Vercel responde el index.csr.html, que el navegador no acepta como módulo. Recargar trae la
 * versión nueva, así que se recarga sola una vez (si hay conexión y no se recargó hace menos de un minuto).
 * Si no, muestra el aviso con el botón para reintentar.
 */
@Component({
  selector: 'app-vista-no-cargada',
  standalone: true,
  template: `
    @if (mostrarAviso()) {
      <section class="vista-no-cargada" [class.vista-no-cargada--flotante]="flotante()" role="alert">
        <span class="vista-no-cargada__icono" aria-hidden="true"><i class="fa-solid fa-arrows-rotate"></i></span>
        <div class="vista-no-cargada__texto">
          <h2 class="vista-no-cargada__titulo">{{ flotante() ? 'Parte de RoomiGo no terminó de cargar' : 'No pudimos abrir esta sección' }}</h2>
          <p class="vista-no-cargada__detalle">
            {{ enLinea ? 'Puede que haya una versión nueva de RoomiGo. Recarga la página para continuar.'
                       : 'Parece que no hay conexión a internet. Revisa tu red y vuelve a intentarlo.' }}
          </p>
        </div>
        <button type="button" class="btn btn-primary vista-no-cargada__boton" (click)="recargar()">Recargar página</button>
      </section>
    }
  `,
  styles: [`
    :host { display: block; }
    .vista-no-cargada {
      display: grid;
      grid-template-columns: auto 1fr;
      align-items: start;
      gap: 16px;
      width: min(100% - 32px, 560px);
      margin: 48px auto;
      padding: 24px;
      border: 1px solid var(--ui-border, rgba(15, 23, 42, 0.08));
      border-radius: 16px;
      background: var(--ui-surface, #ffffff);
      box-shadow: inset 0 1px 0 var(--ui-panel-highlight, rgba(255, 255, 255, 0.6)), 0 1px 2px rgba(15, 23, 42, 0.04), 0 8px 24px rgba(15, 23, 42, 0.06);
      color: var(--ui-text-strong, #0f172a);
    }
    .vista-no-cargada--flotante {
      position: fixed;
      right: 16px;
      bottom: max(16px, env(safe-area-inset-bottom));
      z-index: 1300;
      width: min(100% - 32px, 440px);
      margin: 0;
      padding: 16px;
    }
    .vista-no-cargada__icono {
      display: grid;
      place-items: center;
      width: 40px;
      height: 40px;
      border-radius: 12px;
      background: var(--ui-tint-accent, rgba(0, 82, 255, 0.08));
      color: var(--ui-accent-text, #2563eb);
    }
    .vista-no-cargada__titulo {
      margin: 0 0 4px;
      font-family: 'Outfit', sans-serif;
      font-size: 1.125rem;
      font-weight: 700;
      line-height: 1.25;
      letter-spacing: -0.01em;
    }
    .vista-no-cargada__detalle {
      margin: 0;
      color: var(--ui-text-muted, #64748b);
      font-size: 0.9375rem;
      line-height: 1.5;
    }
    .vista-no-cargada__boton { grid-column: 2; justify-self: start; }
    @media (max-width: 520px) {
      .vista-no-cargada { grid-template-columns: 1fr; }
      .vista-no-cargada__boton { grid-column: 1; justify-self: stretch; }
    }
  `]
})
export class VistaNoCargadaComponent implements OnInit {
  /** true para el bloque de los modales: aviso fijo en la esquina, en lugar de ocupar el lugar de una vista. */
  readonly flotante = input(false);

  readonly mostrarAviso = signal(false);
  readonly enLinea = !EN_NAVEGADOR || navigator.onLine;

  ngOnInit(): void {
    if (!EN_NAVEGADOR) return;
    if (this.enLinea && this.puedeRecargarSola()) {
      this.recargar();
      return;
    }
    this.mostrarAviso.set(true);
  }

  recargar(): void {
    try {
      sessionStorage.setItem(CLAVE_RECARGA, String(Date.now()));
    } catch {
      // Modo privado estricto: se recarga igual.
    }
    location.reload();
  }

  private puedeRecargarSola(): boolean {
    try {
      const ultima = Number(sessionStorage.getItem(CLAVE_RECARGA) ?? 0);
      return Date.now() - ultima > ESPERA_ENTRE_RECARGAS_MS;
    } catch {
      return false;
    }
  }
}
