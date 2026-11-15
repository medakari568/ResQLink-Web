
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

          <span class="dot" aria-hidden="true"></span>

          <span class="text">{{ t.text }}</span>

          <button
            type="button"
            class="close"
            (click)="toasts.dismiss(t.id)"
            aria-label="Dismiss message">
            ×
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
      gap: .75rem;
      justify-items: end;
      pointer-events: none;
    }

    .toast {
      pointer-events: auto;
      display: flex;
      align-items: center;
      gap: .8rem;
      width: min(420px, 100%);
      padding: 1rem 1.15rem;
      border: 1px solid transparent;
      border-radius: 14px;
      box-shadow: 0 8px 24px rgba(12, 42, 56, .12);
      animation: pop .22s ease-out;
    }

    .success {
      background: var(--ok-tint);
      color: var(--ok);
      border-color: #b9dfcf;
    }

    .error {
      background: var(--red-tint);
      color: var(--red-dark);
      border-color: #f2b9b4;
    }

    .info {
      background: var(--teal-tint);
      color: var(--teal-dark);
      border-color: #b5dad8;
    }

    .dot {
      flex: none;
      width: .65rem;
      height: .65rem;
      border-radius: 50%;
      background: currentColor;
    }

    .text {
      flex: 1;
      font-weight: 600;
      overflow-wrap: anywhere;
    }

    .close {
      flex: none;
      background: none;
      border: 0;
      color: inherit;
      font-size: 1.4rem;
      line-height: 1;
      cursor: pointer;
      opacity: .65;
    }

    .close:hover {
      opacity: 1;
    }

    @keyframes pop {
      from {
        transform: translateY(8px);
        opacity: 0;
      }
    }

    @media (max-width: 520px) {
      .toasts {
        right: .75rem;
        left: .75rem;
        bottom: .75rem;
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
