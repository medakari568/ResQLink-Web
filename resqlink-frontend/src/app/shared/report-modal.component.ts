import {
  Component,
  EventEmitter,
  HostListener,
  Input,
  OnChanges,
  Output,
  SimpleChanges,
  inject,
  signal
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { describeError } from '../core/api-error';
import {
  ModerationReportDto,
  REPORT_REASON_LABEL,
  ReportReason,
  ReportTargetType
} from '../core/models';
import { ReportService } from '../core/report.service';
import { ToastService } from '../core/toast.service';

const REASON_OPTIONS: { value: ReportReason; label: string }[] = [
  { value: 'SPAM', label: REPORT_REASON_LABEL.SPAM },
  { value: 'FRAUD', label: REPORT_REASON_LABEL.FRAUD },
  { value: 'HARASSMENT', label: REPORT_REASON_LABEL.HARASSMENT },
  { value: 'INAPPROPRIATE_CONTENT', label: REPORT_REASON_LABEL.INAPPROPRIATE_CONTENT },
  { value: 'FAKE_ACCOUNT', label: REPORT_REASON_LABEL.FAKE_ACCOUNT },
  { value: 'OTHER', label: REPORT_REASON_LABEL.OTHER }
];

@Component({
  selector: 'app-report-modal',
  standalone: true,
  imports: [ReactiveFormsModule],
  template: `
    @if (open) {
      <div class="backdrop" (click)="close()">
        <div class="dialog card" role="dialog" aria-modal="true"
             aria-labelledby="report-modal-title"
             (click)="$event.stopPropagation()">
          <div class="modal-head">
            <div>
              <h3 id="report-modal-title">Report {{ targetType === 'USER' ? 'user' : 'request' }}</h3>
              @if (targetLabel) {
                <p class="muted target-label">{{ targetLabel }}</p>
              }
            </div>
            <button type="button" class="close-btn" (click)="close()"
                    [disabled]="submitting()" aria-label="Close modal">
              ×
            </button>
          </div>

          @if (error()) {
            <div class="notice notice-error" role="alert">
              <p>{{ error() }}</p>
            </div>
          }

          <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
            <div class="field">
              <label for="report-reason">Reason</label>
              <select id="report-reason" class="input" formControlName="reason"
                      [class.invalid]="invalid('reason')">
                @for (opt of reasons; track opt.value) {
                  <option [value]="opt.value">{{ opt.label }}</option>
                }
              </select>
            </div>

            <div class="field">
              <label for="report-details">Details</label>
              <textarea id="report-details" class="input" formControlName="details"
                        rows="4" maxlength="1000"
                        placeholder="Describe what happened so moderators can review."
                        [class.invalid]="invalid('details')"></textarea>
              @if (invalid('details')) {
                <span class="field-error">Please explain why you are reporting this.</span>
              }
            </div>

            <div class="row end">
              <button type="button" class="btn btn-outline btn-sm"
                      (click)="close()" [disabled]="submitting()">
                Cancel
              </button>
              <button type="submit" class="btn btn-danger btn-sm" [disabled]="submitting()">
                @if (submitting()) { <span class="spinner"></span> }
                {{ submitting() ? 'Submitting...' : 'Submit report' }}
              </button>
            </div>
          </form>
        </div>
      </div>
    }
  `,
  styles: [`
    .backdrop {
      position: fixed;
      inset: 0;
      z-index: 95;
      display: grid;
      place-items: center;
      padding: 1rem;
      background: rgba(12, 42, 56, .55);
    }
    .dialog {
      width: min(500px, 100%);
      padding: 1.5rem;
      box-shadow: var(--shadow-md);
      max-height: 92vh;
      overflow-y: auto;
    }
    .modal-head {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 1rem;
      margin-bottom: 1rem;
    }
    .modal-head h3 { margin: 0; }
    .target-label { margin: .25rem 0 0; font-size: .92rem; overflow-wrap: anywhere; }
    .close-btn {
      background: none;
      border: 0;
      font-size: 1.5rem;
      line-height: 1;
      color: var(--muted);
      cursor: pointer;
      padding: .15rem .35rem;
    }
    .close-btn:hover:not(:disabled) { color: var(--ink); }
    .notice-error { margin-bottom: 1rem; }
    textarea.input { min-height: 110px; }
    .end { justify-content: flex-end; margin-top: .5rem; }
  `]
})
export class ReportModalComponent implements OnChanges {
  private readonly fb = inject(FormBuilder);
  private readonly reportService = inject(ReportService);
  private readonly toast = inject(ToastService);

  @Input() open = false;
  @Input({ required: true }) targetType!: ReportTargetType;
  @Input({ required: true }) targetId!: string;
  @Input() targetLabel = '';

  @Output() closed = new EventEmitter<void>();
  @Output() submitted = new EventEmitter<ModerationReportDto>();

  readonly reasons = REASON_OPTIONS;
  readonly submitting = signal(false);
  readonly error = signal<string | null>(null);

  readonly form = this.fb.nonNullable.group({
    reason: ['SPAM' as ReportReason, [Validators.required]],
    details: ['', [Validators.required, Validators.maxLength(1000)]]
  });

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['open'] && this.open) {
      this.error.set(null);
      this.form.reset({ reason: 'SPAM', details: '' });
    }
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.open && !this.submitting()) {
      this.close();
    }
  }

  invalid(name: 'reason' | 'details'): boolean {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || c.dirty);
  }

  close(): void {
    if (this.submitting()) return;
    this.closed.emit();
  }

  submit(): void {
    this.form.markAllAsTouched();
    const details = this.form.controls.details.value.trim();
    if (this.form.invalid || !details || this.submitting()) {
      if (!details) this.form.controls.details.setErrors({ required: true });
      return;
    }

    this.submitting.set(true);
    this.error.set(null);

    this.reportService.submitReport({
      targetType: this.targetType,
      targetId: this.targetId,
      reason: this.form.controls.reason.value,
      details
    }).subscribe({
      next: report => {
        this.submitting.set(false);
        this.toast.success('Report submitted. Moderators will review it shortly.');
        this.submitted.emit(report);
        this.closed.emit();
      },
      error: err => {
        this.submitting.set(false);
        this.error.set(describeError(err, 'auth'));
      }
    });
  }
}
