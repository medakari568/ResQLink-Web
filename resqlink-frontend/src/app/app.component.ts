import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { AuthService } from './core/auth.service';
import { NotificationService } from './core/notification.service';
import { LifebuoyComponent } from './shared/logo.component';
import { NotificationBellComponent } from './shared/notification-bell.component';
import { StatusBadgeComponent } from './shared/status-badge.component';
import { ToastHostComponent } from './shared/toast-host.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    LifebuoyComponent,
    ToastHostComponent,
    NotificationBellComponent,
    StatusBadgeComponent
  ],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css'
})
export class AppComponent {
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);
  readonly auth = inject(AuthService);
  readonly menuOpen = signal(false);

  constructor() { this.notifications.start(); }

  private readonly url = toSignal(
    this.router.events.pipe(
      filter((e): e is NavigationEnd => e instanceof NavigationEnd),
      map(e => e.urlAfterRedirects)
    ),
    { initialValue: this.router.url }
  );

  readonly area = computed<'beneficiary' | 'volunteer' | 'association' | null>(() => {
    const u = this.url();
    if (u === '/beneficiary' || u.startsWith('/beneficiary/')) return 'beneficiary';
    if (u === '/volunteer' || u.startsWith('/volunteer/')) return 'volunteer';
    if (u === '/association' || u.startsWith('/association/')) return 'association';
    return null;
  });

  readonly year = new Date().getFullYear();

  closeMenu(): void { this.menuOpen.set(false); }

  logout(): void {
    this.closeMenu();
    this.auth.logout();
  }
}
