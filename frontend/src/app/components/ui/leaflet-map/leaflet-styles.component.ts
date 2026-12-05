import { ChangeDetectionStrategy, Component, ViewEncapsulation } from '@angular/core';

/**
 * Hoja de Leaflet (controles, capas, ventanas emergentes), cargada solo cuando aparece un mapa.
 *
 * Antes iba en la hoja global (angular.json → styles) y frenaba el primer pintado de todas las páginas, aunque el
 * inicio no tiene mapa (~15 kB de los ~42 kB de esa hoja). Sin encapsulado, Angular la agrega a <head> una sola vez,
 * al crear el primer mapa y antes de que el JS de Leaflet (import dinámico) arme el mapa.
 */
@Component({
  selector: 'app-leaflet-styles',
  template: '',
  styleUrl: '../../../../../node_modules/leaflet/dist/leaflet.css',
  encapsulation: ViewEncapsulation.None,
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class LeafletStylesComponent {}
