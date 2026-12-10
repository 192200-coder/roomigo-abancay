import { Component, ElementRef, Inject, afterRenderEffect, forwardRef, viewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { App } from '../../../app';

@Component({
  selector: 'app-toast',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './toast.component.html',
  styleUrls: []
})
export class ToastComponent {
  private readonly region = viewChild.required<ElementRef<HTMLElement>>('region');

  constructor(@Inject(forwardRef(() => App)) public app: App) {
    // La región es un popover: así el aviso se ve también encima de un <dialog> modal (acceso),
    // que vive en la capa superior. Se vuelve a abrir con cada aviso para quedar arriba de todo.
    afterRenderEffect(() => {
      const region = this.region().nativeElement;
      if (typeof region.showPopover !== 'function') return;
      if (region.matches(':popover-open')) region.hidePopover();
      if (this.app.toast()) region.showPopover();
    });
  }
}
