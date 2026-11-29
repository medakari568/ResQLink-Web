
import { Component, inject } from '@angular/core';
import { ToastService } from '../core/toast.service';

@Component({
  selector: 'app-toast-host',
  standalone: true,
  template: `
    <div class="toasts" aria-live="polite" aria-atomic="false">
      @for (t of toasts.toasts(); track t.id) {
        <div
          class="toast"
          [class]="'toast ' + t.kind"
          [attr.role]="t.kind === 'error' ? 'alert' : 'status'">

          <span class="icon-badge" aria-hidden="true">
            @if (t.kind === 'success') {
              <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor"
                   stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
                <path d="M5 12.5 9.5 17 19 7.5"/>
              </svg>
            } @else if (t.kind === 'error') {
              <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor"
                   stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
                <path d="M12 8v5M12 16.5h.01"/>
              </svg>
            } @else {
              <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor"
                   stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
                <path d="M12 11v6M12 7.5h.01"/>
              </svg>
            }
          </span>

          <span class="text">{{ t.text }}</span>

          <button
            type="button"
            class="close"
            (click)="toasts.dismiss(t.id)"
            aria-label="Dismiss message">
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor"
                 stroke-width="2.2" stroke-linecap="round" aria-hidden="true">
              <path d="M18 6 6 18M6 6l12 12"/>
            </svg>
          </button>
        </div>
      }
    </div>
  `,
  styles: [`
    .toasts {
      position: fixed;
      z-index: 100;
      right: 1.25rem;
      bottom: 1.25rem;
      left: 1.25rem;
      display: grid;
      gap: 0.7rem;
      justify-items: end;
      pointer-events: none;
    }

    .toast {
      pointer-events: auto;
      display: flex;
      align-items: center;
      gap: 0.8rem;
      width: min(420px, 100%);
      padding: 0.85rem 0.95rem 0.85rem 0.9rem;
      background: var(--surface);
      color: var(--ink);
      border: 1px solid var(--line);
      border-left: 4px solid var(--teal);
      border-radius: 18px;
      box-shadow: var(--shadow-lg);
      transform-origin: bottom right;
      animation: toast-in 0.28s var(--ease-editorial) both;
      transition: transform 0.22s var(--ease-editorial), box-shadow 0.22s var(--ease-editorial);
    }
    .toast:hover {
      transform: translateY(-1px);
    }

    .success {
      border-left-color: var(--ok);
    }
    .success .icon-badge {
      background: var(--ok-tint);
      color: var(--ok);
    }

    .error {
      border-left-color: var(--red);
    }
    .error .icon-badge {
      background: var(--red-tint);
      color: var(--red-dark);
    }

    .info {
      border-left-color: var(--teal);
    }
    .info .icon-badge {
      background: var(--teal-tint);
      color: var(--teal-dark);
    }

    .icon-badge {
      flex: none;
      width: 28px;
      height: 28px;
      border-radius: 50%;
      display: inline-grid;
      place-items: center;
    }

    .text {
      flex: 1;
      font-size: 0.94rem;
      font-weight: 600;
      line-height: 1.4;
      color: var(--ink);
      overflow-wrap: anywhere;
    }

    .close {
      flex: none;
      width: 30px;
      height: 30px;
      display: inline-grid;
      place-items: center;
      border-radius: 50%;
      background: transparent;
      border: 0;
      color: var(--muted);
      cursor: pointer;
      transition: background-color 0.18s var(--ease-editorial), color 0.18s var(--ease-editorial);
    }

    .close:hover {
      background: var(--surface-alt);
      color: var(--ink);
    }

    @keyframes toast-in {
      from {
        transform: translateY(10px) scale(0.975);
        opacity: 0;
      }
      to {
        transform: translateY(0) scale(1);
        opacity: 1;
      }
    }

    @media (max-width: 520px) {
      .toasts {
        right: 0.75rem;
        left: 0.75rem;
        bottom: 0.75rem;
      }
    }

    @media (prefers-reduced-motion: reduce) {
      .toast {
        animation: none;
      }
    }
  `]
})
export class ToastHostComponent {
  readonly toasts = inject(ToastService);
}
