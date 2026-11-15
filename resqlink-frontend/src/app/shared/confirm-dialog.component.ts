import { Component, EventEmitter, Input, Output } from '@angular/core';

@Component({
  selector: 'app-confirm-dialog',
  standalone: true,
  template: `
    @if (open) {
      <div class="backdrop" (click)="cancelled.emit()">
        <div class="dialog card" role="alertdialog" aria-modal="true" [attr.aria-label]="title"
             (click)="$event.stopPropagation()" (keydown.escape)="cancelled.emit()">
          <h3>{{ title }}</h3>
          <p class="muted">{{ text }}</p>
          <div class="row end">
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
    .backdrop { position: fixed; inset: 0; z-index: 90; display: grid; place-items: center; padding: 1rem;
      background: rgba(12, 42, 56, .55); }
    .dialog { width: min(440px, 100%); padding: 1.6rem; box-shadow: var(--shadow-md); }
    .end { justify-content: flex-end; margin-top: 1.25rem; }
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
