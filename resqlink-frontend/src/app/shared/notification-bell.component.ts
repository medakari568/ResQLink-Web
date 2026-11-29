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
        <div class="panel rq-pop-in" role="dialog" aria-label="Notifications">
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
                <li class="rq-item-in">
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
    .bell {
      position: relative;
      width: 44px;
      height: 44px;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      border: 1.5px solid var(--line);
      border-radius: 50%;
      background: var(--surface);
      color: var(--ink);
      box-shadow: var(--shadow-sm);
      cursor: pointer;
      transition:
        background-color 0.22s var(--ease-editorial),
        border-color 0.22s var(--ease-editorial),
        transform 0.22s var(--ease-editorial);
    }
    .bell:hover {
      background: var(--surface-alt);
      border-color: var(--peach);
      transform: translateY(-1px);
    }
    .bell:active {
      transform: scale(0.96);
    }
    .badge-count {
      position: absolute;
      top: -5px;
      right: -5px;
      min-width: 20px;
      height: 20px;
      padding: 0 5px;
      border-radius: 999px;
      background: var(--red);
      color: #fff;
      font: 700 0.72rem/20px var(--font-body);
      text-align: center;
      border: 2px solid var(--surface);
      box-sizing: content-box;
    }
    .panel {
      position: absolute;
      right: 0;
      top: calc(100% + 0.65rem);
      width: min(390px, calc(100vw - 1.5rem));
      z-index: 80;
      background: var(--bg);
      border: 1px solid var(--line);
      border-radius: 22px;
      box-shadow: var(--shadow-lg);
      padding: 0.45rem;
      overflow: hidden;
      transform-origin: top right;
    }
    .head {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 0.75rem;
      padding: 0.65rem 0.75rem 0.7rem;
    }
    .head strong {
      font-family: var(--font-display);
      font-size: 1rem;
      color: var(--ink);
    }
    .link {
      background: none;
      border: 0;
      color: var(--teal);
      font: 600 0.85rem var(--font-body);
      cursor: pointer;
      padding: 0.25rem 0.6rem;
      border-radius: 999px;
      transition: background-color 0.18s var(--ease-editorial);
    }
    .link:hover {
      background: var(--teal-tint);
    }
    ul {
      list-style: none;
      margin: 0;
      padding: 0;
      display: grid;
      gap: 0.35rem;
      max-height: min(420px, 60vh);
      overflow-y: auto;
    }
    .item {
      display: flex;
      gap: 0.75rem;
      width: 100%;
      text-align: left;
      padding: 0.85rem 0.95rem;
      border: 1px solid transparent;
      border-radius: 15px;
      background: var(--surface);
      cursor: pointer;
      font: inherit;
      color: var(--ink);
      transition:
        background-color 0.18s var(--ease-editorial),
        border-color 0.18s var(--ease-editorial);
    }
    .item:hover {
      background: var(--surface-alt);
      border-color: var(--line);
    }
    .item.unread {
      border-color: var(--line);
      box-shadow: var(--shadow-sm);
    }
    .item.unread:hover {
      background: var(--surface-alt);
      border-color: var(--peach);
    }
    .dot {
      flex: none;
      width: 0.56rem;
      height: 0.56rem;
      margin-top: 0.48rem;
      border-radius: 50%;
      background: var(--red);
    }
    .item:not(.unread) .dot { background: #cfc2b6; }
    .item.unread .dot.chosen { background: var(--ok); }
    .item.unread .dot.not-chosen { background: var(--muted); }
    .item.unread .dot.request { background: var(--red); }
    .body { display: grid; gap: 0.14rem; min-width: 0; }
    .body strong { font-size: 0.93rem; color: var(--ink); }
    .text { color: var(--muted); font-size: 0.88rem; line-height: 1.45; }
    .when { color: var(--muted); font-size: 0.78rem; margin-top: 0.1rem; }
    .empty {
      margin: 0;
      padding: 1.6rem 1rem;
      text-align: center;
      color: var(--muted);
      background: var(--surface);
      border-radius: 15px;
      border: 1px solid var(--line);
      font-size: 0.92rem;
    }
    @media (max-width: 760px) {
      .panel { position: fixed; left: 0.75rem; right: 0.75rem; top: 76px; width: auto; }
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
