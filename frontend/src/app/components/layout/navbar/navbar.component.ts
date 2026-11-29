import { Component, ElementRef, HostListener, Inject, forwardRef, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { App } from '../../../app';
import { NotificationBellComponent } from '../notification-bell/notification-bell.component';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [CommonModule, NotificationBellComponent],
  templateUrl: './navbar.component.html',
  styleUrls: ['./navbar.component.css', './navbar-styles-1.css']
})
export class NavbarComponent {
  readonly profileMenuOpen = signal(false);

  constructor(
    @Inject(forwardRef(() => App)) public app: App,
    private elementRef: ElementRef<HTMLElement>
  ) {}

  toggleProfileMenu(): void {
    this.profileMenuOpen.update(open => !open);
  }

  closeProfileMenu(): void {
    this.profileMenuOpen.set(false);
  }

  openProfile(): void {
    this.closeProfileMenu();
    this.app.openAccountPage();
  }

  openSettings(): void {
    this.closeProfileMenu();
    this.app.openSettingsModal();
  }

  logout(): void {
    this.closeProfileMenu();
    this.app.logout();
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    if (!this.elementRef.nativeElement.contains(event.target as Node)) {
      this.closeProfileMenu();
    }
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    this.closeProfileMenu();
  }
}
