import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { LifebuoyComponent } from './shared/logo.component';
import { NotificationBellComponent } from './shared/notification-bell.component';
import { NotificationService } from './core/notification.service';
import { ToastHostComponent } from './shared/toast-host.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, LifebuoyComponent, ToastHostComponent, NotificationBellComponent],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css'
})
export class AppComponent {
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);
  readonly menuOpen = signal(false);

  constructor() { this.notifications.start(); }

  private readonly url = toSignal(
    this.router.events.pipe(
      filter((e): e is NavigationEnd => e instanceof NavigationEnd),
      map(e => e.urlAfterRedirects)
    ),
    { initialValue: this.router.url }
  );

  readonly area = computed<'beneficiary' | 'volunteer' | null>(() => {
    const u = this.url();
    if (u.startsWith('/beneficiary')) return 'beneficiary';
    if (u.startsWith('/volunteer')) return 'volunteer';
    return null;
  });

  readonly year = new Date().getFullYear();

  closeMenu(): void { this.menuOpen.set(false); }
}
