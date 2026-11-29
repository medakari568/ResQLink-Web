import { Component, EventEmitter, Input, Output } from '@angular/core';

@Component({
  selector: 'app-confirm-dialog',
  standalone: true,
  template: `
    @if (open) {
      <div class="backdrop rq-fade-in" (click)="cancelled.emit()">
        <div class="dialog rq-sheet-in" role="alertdialog" aria-modal="true" [attr.aria-label]="title"
             (click)="$event.stopPropagation()" (keydown.escape)="cancelled.emit()">
          <div class="dialog-body">
            <h3>{{ title }}</h3>
            <p class="muted">{{ text }}</p>
          </div>
          <div class="dialog-foot">
            <button type="button" class="btn btn-outline btn-sm" (click)="cancelled.emit()" [disabled]="busy">{{ cancelLabel }}</button>
            <button type="button" class="btn btn-sm" [class.btn-danger]="danger" [class.btn-primary]="!danger"
                    (click)="confirmed.emit()" [disabled]="busy" autofocus>
              @if (busy) { <span class="spinner"></span> }
              {{ confirmLabel }}
            </button>
          </div>
        </div>
      </div>
    }`,
  styles: [`
    .backdrop {
      position: fixed;
      inset: 0;
      z-index: 90;
      display: grid;
      place-items: center;
      padding: 1.25rem;
      background: rgba(19, 36, 46, 0.45);
      backdrop-filter: blur(8px);
      -webkit-backdrop-filter: blur(8px);
    }
    .dialog {
      width: min(440px, 100%);
      background: var(--surface);
      border: 1px solid var(--line);
      border-radius: 26px;
      box-shadow: var(--shadow-lg);
      overflow: hidden;
    }
    .dialog-body {
      padding: 1.7rem 1.75rem 1.4rem;
    }
    .dialog-body h3 {
      margin: 0 0 0.5rem;
      font-size: 1.3rem;
      color: var(--ink);
    }
    .dialog-body p {
      margin: 0;
      line-height: 1.58;
    }
    .dialog-foot {
      display: flex;
      flex-wrap: wrap;
      justify-content: flex-end;
      gap: 0.65rem;
      padding: 1.05rem 1.75rem;
      background: var(--bg);
      border-top: 1px solid var(--line);
    }
  `]
})
export class ConfirmDialogComponent {
  @Input() open = false;
  @Input() title = 'Are you sure?';
  @Input() text = '';
  @Input() confirmLabel = 'Confirm';
  @Input() cancelLabel = 'Keep it';
  @Input() danger = false;
  @Input() busy = false;
  @Output() confirmed = new EventEmitter<void>();
  @Output() cancelled = new EventEmitter<void>();
}
