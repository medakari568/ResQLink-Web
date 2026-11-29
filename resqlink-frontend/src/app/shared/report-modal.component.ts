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
      <div class="backdrop rq-fade-in" (click)="close()">
        <div class="dialog rq-sheet-in" role="dialog" aria-modal="true"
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
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor"
                   stroke-width="2.2" stroke-linecap="round" aria-hidden="true">
                <path d="M18 6 6 18M6 6l12 12"/>
              </svg>
            </button>
          </div>

          <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
            <div class="modal-body">
              @if (error()) {
                <div class="notice notice-error" role="alert">
                  <p>{{ error() }}</p>
                </div>
              }

              <div class="field">
                <label for="report-reason">Reason</label>
                <select id="report-reason" class="input" formControlName="reason"
                        [class.invalid]="invalid('reason')">
                  @for (opt of reasons; track opt.value) {
                    <option [value]="opt.value">{{ opt.label }}</option>
                  }
                </select>
              </div>

              <div class="field last-field">
                <label for="report-details">Details</label>
                <textarea id="report-details" class="input" formControlName="details"
                          rows="4" maxlength="1000"
                          placeholder="Describe what happened so moderators can review."
                          [class.invalid]="invalid('details')"></textarea>
                @if (invalid('details')) {
                  <span class="field-error">Please explain why you are reporting this.</span>
                }
              </div>
            </div>

            <div class="modal-foot">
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
      padding: 1.25rem;
      background: rgba(19, 36, 46, 0.45);
      backdrop-filter: blur(8px);
      -webkit-backdrop-filter: blur(8px);
    }
    .dialog {
      width: min(510px, 100%);
      background: var(--surface);
      border: 1px solid var(--line);
      border-radius: 26px;
      box-shadow: var(--shadow-lg);
      max-height: 92vh;
      overflow-y: auto;
    }
    .modal-head {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 1rem;
      padding: 1.45rem 1.75rem 1.15rem;
      border-bottom: 1px solid var(--line);
    }
    .modal-head h3 {
      margin: 0;
      font-size: 1.3rem;
      color: var(--ink);
    }
    .target-label {
      margin: 0.25rem 0 0;
      font-size: 0.92rem;
      overflow-wrap: anywhere;
    }
    .close-btn {
      flex: none;
      width: 36px;
      height: 36px;
      display: inline-grid;
      place-items: center;
      border-radius: 50%;
      background: var(--bg);
      border: 1px solid var(--line);
      color: var(--muted);
      cursor: pointer;
      transition: background-color 0.2s var(--ease-editorial), color 0.2s var(--ease-editorial);
    }
    .close-btn:hover:not(:disabled) {
      background: var(--surface-alt);
      color: var(--ink);
      transform: scale(1.04);
    }
    .close-btn:active:not(:disabled) {
      transform: scale(0.96);
    }
    .modal-body {
      padding: 1.35rem 1.75rem 1.45rem;
    }
    .last-field { margin-bottom: 0; }
    .notice-error { margin-bottom: 1.15rem; }
    textarea.input { min-height: 112px; }
    .modal-foot {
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
