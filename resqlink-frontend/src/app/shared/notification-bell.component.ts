import { DatePipe } from '@angular/common';
import { Component, ElementRef, HostListener, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AppNotification, NotificationService } from '../core/notification.service';

@Component({
  selector: 'app-notification-bell',
  standalone: true,
  imports: [DatePipe],
  template: `
    <div class="wrap">
      <button type="button" class="bell" (click)="toggle()"
              [attr.aria-expanded]="open()" aria-haspopup="true"
              [attr.aria-label]="'Notifications' + (svc.unreadCount() ? ', ' + svc.unreadCount() + ' unread' : '')">
        <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2"
             stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9"/>
          <path d="M10.3 21a1.94 1.94 0 0 0 3.4 0"/>
        </svg>
        @if (svc.unreadCount() > 0) {
          <span class="badge-count" aria-hidden="true">{{ svc.unreadCount() > 9 ? '9+' : svc.unreadCount() }}</span>
        }
      </button>

      @if (open()) {
        <div class="panel" role="dialog" aria-label="Notifications">
          <div class="head">
            <strong>Notifications</strong>
            @if (svc.unreadCount() > 0) {
              <button type="button" class="link" (click)="svc.markAllRead()">Mark all as read</button>
            }
          </div>
          @if (svc.loadError()) {
            <p class="empty" role="alert">{{ svc.loadError() }}</p>
          } @else if (svc.notifications().length === 0) {
            <p class="empty">You are all caught up. Nothing new right now.</p>
          } @else {
            <ul>
              @for (n of svc.notifications(); track n.id) {
                <li>
                  <button type="button" class="item" [class.unread]="!n.read" (click)="go(n)">
                    <span class="dot" [class]="'dot ' + n.kind" aria-hidden="true"></span>
                    <span class="body">
                      <strong>{{ n.title }}</strong>
                      <span class="text">{{ n.text }}</span>
                      @if (n.at) { <span class="when">{{ n.at | date: 'd MMM, HH:mm' }}</span> }
                    </span>
                  </button>
                </li>
              }
            </ul>
          }
        </div>
      }
    </div>`,
  styles: [`
    .wrap { position: relative; }
    .bell { position: relative; width: 46px; height: 46px; display: inline-flex; align-items: center; justify-content: center;
      border: 1.5px solid var(--line); border-radius: 50%; background: #fff; color: var(--ink); cursor: pointer; }
    .bell:hover { background: var(--teal-tint); }
    .badge-count { position: absolute; top: -5px; right: -5px; min-width: 21px; height: 21px; padding: 0 5px;
      border-radius: 999px; background: var(--red); color: #fff; font: 700 .72rem/21px var(--font-body); text-align: center;
      border: 2px solid #fff; box-sizing: content-box; }
    .panel { position: absolute; right: 0; top: calc(100% + .6rem); width: min(380px, calc(100vw - 1.5rem)); z-index: 80;
      background: #fff; border: 1px solid var(--line); border-radius: 16px; box-shadow: var(--shadow-md); overflow: hidden; }
    .head { display: flex; align-items: center; justify-content: space-between; padding: .85rem 1rem; border-bottom: 1px solid var(--line); }
    .link { background: none; border: 0; color: var(--teal); font: 600 .88rem var(--font-body); cursor: pointer; padding: 0; }
    .link:hover { text-decoration: underline; }
    ul { list-style: none; margin: 0; padding: 0; max-height: min(420px, 60vh); overflow-y: auto; }
    li + li { border-top: 1px solid var(--line); }
    .item { display: flex; gap: .75rem; width: 100%; text-align: left; padding: .85rem 1rem; border: 0; background: #fff;
      cursor: pointer; font: inherit; color: var(--ink); }
    .item:hover { background: var(--bg); }
    .item.unread { background: var(--teal-tint); }
    .dot { flex: none; width: .6rem; height: .6rem; margin-top: .5rem; border-radius: 50%; background: var(--teal); }
    .item:not(.unread) .dot { background: #b8c7cf; }
    .dot.chosen { background: var(--ok); }
    .dot.not-chosen { background: #8aa0ab; }
    .dot.request { background: var(--sun); }
    .body { display: grid; gap: .1rem; }
    .text { color: var(--muted); font-size: .92rem; }
    .when { color: var(--muted); font-size: .8rem; }
    .empty { margin: 0; padding: 1.5rem 1rem; text-align: center; color: var(--muted); }
    @media (max-width: 760px) {
      .panel { position: fixed; left: .75rem; right: .75rem; top: 76px; width: auto; }
    }
  `]
})
export class NotificationBellComponent {
  readonly svc = inject(NotificationService);
  private readonly router = inject(Router);
  private readonly host = inject(ElementRef<HTMLElement>);
  readonly open = signal(false);

  toggle(): void {
    this.open.update(v => !v);
    if (this.open()) this.svc.refresh();
  }

  go(n: AppNotification): void {
    this.svc.markRead(n.id);
    this.open.set(false);
    this.router.navigate(n.link, n.kind === 'message'
      ? { queryParams: { role: n.recipientRole.toLowerCase() } }
      : undefined);
  }

  @HostListener('document:click', ['$event'])
  onDocClick(e: MouseEvent): void {
    if (this.open() && !this.host.nativeElement.contains(e.target as Node)) this.open.set(false);
  }

  @HostListener('document:keydown.escape')
  onEsc(): void { this.open.set(false); }
}
