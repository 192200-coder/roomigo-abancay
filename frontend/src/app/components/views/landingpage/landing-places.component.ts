import { Component, Inject, forwardRef } from '@angular/core';
import { SrcsetPipe } from '../../../core/imagen-responsiva';
import { App } from '../../../app';

@Component({
  selector: 'app-landing-places',
  standalone: true,
  imports: [SrcsetPipe],
  templateUrl: './landing-places.component.html',
  styleUrls: ['./landing-places.component.css', './landing-places-responsive.css']
})
export class LandingPlacesComponent {
  constructor(@Inject(forwardRef(() => App)) public app: App) {}
}
