import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { describeError } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import {
  MODERATION_ACTION_LABEL,
  ModerationReportDto,
  REPORT_REASON_LABEL,
  UpdateProfilePayload,
  UserProfile
} from '../../core/models';
import { ReportService } from '../../core/report.service';
import { ToastService } from '../../core/toast.service';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [DatePipe, ReactiveFormsModule, StatusBadgeComponent, EmptyStateComponent],
  template: `
    <div class="container page">
      <div class="page-head">
        <div>
          <h1>My profile</h1>
          <p class="muted">Manage your personal details, password, and submitted moderation reports.</p>
        </div>
      </div>

      @if (profileError()) {
        <div class="notice notice-error top-gap" role="alert">
          <p>{{ profileError() }}</p>
          <button type="button" class="btn btn-outline btn-sm" (click)="loadAll()">Retry</button>
        </div>
      }

      @if (auth.user(); as u) {
        <div class="profile-layout">
          <section class="card card-pad" aria-labelledby="profile-form-title">
            <div class="summary-head">
              <div>
                <h2 id="profile-form-title">{{ u.fullName }}</h2>
                <p class="muted email-line">{{ u.email }}</p>
              </div>
              <div class="badges">
                <app-status-badge [value]="u.role" />
                <app-status-badge [value]="u.accountStatus" />
              </div>
            </div>

            @if (u.role === 'COORDINATOR') {
              <div class="assoc-panel" [class.is-pending]="u.associationVerificationStatus === 'PENDING'"
                   [class.is-rejected]="u.associationVerificationStatus === 'REJECTED'">
                <div class="assoc-row">
                  <div>
                    <span class="label-sm">Association</span>
                    <strong>{{ u.associationName || 'Unnamed association' }}</strong>
                  </div>
                  @if (u.associationVerificationStatus) {
                    <app-status-badge [value]="u.associationVerificationStatus" />
                  }
                </div>
                @if (u.associationVerificationStatus === 'PENDING') {
                  <p class="hint">Your association is awaiting administrator verification.</p>
                } @else if (u.associationVerificationStatus === 'REJECTED') {
                  <p class="hint">Verification was rejected. Contact an administrator if you need review.</p>
                } @else if (u.associationVerificationStatus === 'APPROVED') {
                  <p class="hint">Verified association coordinator.</p>
                }
              </div>
            }

            @if (saveError()) {
              <div class="notice notice-error top-gap" role="alert">
                <p>{{ saveError() }}</p>
              </div>
            }

            <form [formGroup]="form" (ngSubmit)="saveProfile()" novalidate>
              <div class="form-grid">
                <div class="field">
                  <label for="prof-name">Full name</label>
                  <input id="prof-name" type="text" class="input" formControlName="fullName"
                         maxlength="120" [class.invalid]="nameInvalid()">
                  @if (nameInvalid()) {
                    <span class="field-error">Full name is required.</span>
                  }
                </div>

                <div class="field">
                  <label for="prof-phone">Phone</label>
                  <input id="prof-phone" type="tel" class="input" formControlName="phone"
                         maxlength="40" placeholder="+216 20 000 000">
                </div>
              </div>

              <div class="field">
                <label for="prof-location">Location</label>
                <input id="prof-location" type="text" class="input" formControlName="location"
                       maxlength="160" placeholder="City or neighborhood">
              </div>

              <div class="field">
                <label for="prof-bio">Bio</label>
                <textarea id="prof-bio" class="input" formControlName="bio"
                          rows="3" maxlength="1000"
                          placeholder="Tell community members a bit about how you participate."></textarea>
              </div>

              <fieldset class="password-box">
                <legend>Change password (optional)</legend>
                <div class="form-grid">
                  <div class="field">
                    <label for="prof-cur-pw">Current password</label>
                    <input id="prof-cur-pw" type="password" class="input"
                           formControlName="currentPassword" autocomplete="current-password"
                           [class.invalid]="passwordPairError() && !form.controls.currentPassword.value">
                  </div>

                  <div class="field">
                    <label for="prof-new-pw">New password</label>
                    <input id="prof-new-pw" type="password" class="input"
                           formControlName="newPassword" autocomplete="new-password"
                           placeholder="At least 6 characters"
                           [class.invalid]="newPasswordInvalid()">
                  </div>
                </div>
                @if (passwordPairError()) {
                  <p class="field-error">{{ passwordPairError() }}</p>
                }
              </fieldset>

              <button type="submit" class="btn btn-primary" [disabled]="saving()">
                @if (saving()) { <span class="spinner"></span> }
                {{ saving() ? 'Saving changes...' : 'Save profile' }}
              </button>
            </form>
          </section>

          <section class="card card-pad" aria-labelledby="reports-title">
            <div class="reports-head">
              <div>
                <h2 id="reports-title">My Submitted Reports</h2>
                <p class="muted">Track moderation decisions on reports you have submitted.</p>
              </div>
              <button type="button" class="btn btn-outline btn-sm" (click)="loadReports()" [disabled]="reportsLoading()">
                Refresh
              </button>
            </div>

            @if (reportsLoading()) {
              <p class="muted">Loading your reports...</p>
            } @else if (reportsError()) {
              <div class="notice notice-error" role="alert">
                <p>{{ reportsError() }}</p>
              </div>
            } @else if (reports().length === 0) {
              <app-empty-state
                title="No submitted reports"
                text="Reports you submit on requests or users will appear here with their resolution status." />
            } @else {
              <ul class="report-list">
                @for (rep of reports(); track rep.id) {
                  <li class="report-item">
                    <div class="report-top">
                      <span class="reason-pill">{{ reasonLabel(rep.reason) }}</span>
                      <app-status-badge [value]="rep.status" />
                    </div>
                    <p class="target-meta muted">
                      Target: <strong>{{ rep.targetType }}</strong> · <code>{{ rep.targetId }}</code>
                    </p>
                    <p class="report-details">{{ rep.details }}</p>
                    @if (rep.actionTaken !== 'NONE') {
                      <p class="action-line">
                        Action: <strong>{{ actionLabel(rep.actionTaken) }}</strong>
                      </p>
                    }
                    @if (rep.adminNote) {
                      <p class="admin-note">Admin note: {{ rep.adminNote }}</p>
                    }
                    <p class="hint">
                      Submitted {{ rep.createdAt | date: 'd MMM y, HH:mm' }}
                      @if (rep.resolvedAt) {
                        · Resolved {{ rep.resolvedAt | date: 'd MMM y, HH:mm' }}
                      }
                    </p>
                  </li>
                }
              </ul>
            }
          </section>
        </div>
      }
    </div>
  `,
  styles: [`
    .profile-layout {
      display: grid;
      grid-template-columns: minmax(0, 1.25fr) minmax(0, 1fr);
      gap: 1.5rem;
      align-items: start;
    }
    .top-gap { margin-bottom: 1.25rem; }
    .summary-head {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 1rem;
      flex-wrap: wrap;
      margin-bottom: 1.25rem;
      padding-bottom: 1rem;
      border-bottom: 1px solid var(--line);
    }
    .summary-head h2 { margin-bottom: .2rem; }
    .email-line { margin: 0; }
    .badges { display: flex; flex-wrap: wrap; gap: .45rem; }
    .assoc-panel {
      padding: .9rem 1rem;
      border-radius: 12px;
      border: 1px solid var(--line);
      background: var(--bg);
      margin-bottom: 1.25rem;
    }
    .assoc-panel.is-pending { background: var(--sun-tint); border-color: #edd08c; }
    .assoc-panel.is-rejected { background: var(--red-tint); border-color: #f2b9b4; }
    .assoc-row { display: flex; justify-content: space-between; align-items: center; gap: .75rem; flex-wrap: wrap; }
    .label-sm { display: block; font-size: .78rem; color: var(--muted); font-weight: 600; }
    .assoc-panel .hint { margin: .45rem 0 0; }
    textarea.input { min-height: 96px; }
    .password-box {
      border: 1px solid var(--line);
      border-radius: 14px;
      padding: 1rem 1.1rem .35rem;
      margin: 0 0 1.25rem;
    }
    .password-box legend { padding: 0 .45rem; font-weight: 700; font-size: .95rem; }
    .reports-head {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: .75rem;
      margin-bottom: 1rem;
    }
    .reports-head h2 { margin-bottom: .25rem; }
    .reports-head p { margin: 0; font-size: .92rem; }
    .report-list { list-style: none; padding: 0; margin: 0; display: grid; gap: .9rem; }
    .report-item {
      padding: .95rem 1rem;
      border: 1px solid var(--line);
      border-radius: 14px;
      background: var(--bg);
      display: grid;
      gap: .4rem;
    }
    .report-top { display: flex; justify-content: space-between; align-items: center; gap: .5rem; flex-wrap: wrap; }
    .reason-pill { font-weight: 700; font-size: .92rem; color: var(--ink); }
    .target-meta, .report-details, .action-line, .admin-note { margin: 0; font-size: .92rem; }
    .target-meta code { font-size: .82rem; word-break: break-all; }
    .admin-note { padding: .45rem .65rem; border-radius: 8px; background: #fff; border: 1px solid var(--line); }
    @media (max-width: 900px) { .profile-layout { grid-template-columns: 1fr; } }
  `]
})
export class ProfileComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  readonly auth = inject(AuthService);
  private readonly reportService = inject(ReportService);
  private readonly toast = inject(ToastService);

  readonly profileError = signal<string | null>(null);
  readonly saveError = signal<string | null>(null);
  readonly saving = signal(false);

  readonly reports = signal<ModerationReportDto[]>([]);
  readonly reportsLoading = signal(true);
  readonly reportsError = signal<string | null>(null);

  readonly form = this.fb.nonNullable.group({
    fullName: ['', [Validators.required, Validators.maxLength(120)]],
    phone: ['', [Validators.maxLength(40)]],
    location: ['', [Validators.maxLength(160)]],
    bio: ['', [Validators.maxLength(1000)]],
    currentPassword: [''],
    newPassword: ['']
  });

  ngOnInit(): void {
    const cached = this.auth.user();
    if (cached) {
      this.patchForm(cached);
    }
    this.loadAll();
  }

  loadAll(): void {
    this.profileError.set(null);
    this.auth.loadProfile().subscribe({
      next: user => this.patchForm(user),
      error: err => this.profileError.set(describeError(err, 'auth'))
    });
    this.loadReports();
  }

  loadReports(): void {
    this.reportsLoading.set(true);
    this.reportsError.set(null);
    this.reportService.getMyReports().subscribe({
      next: list => {
        this.reports.set(list);
        this.reportsLoading.set(false);
      },
      error: err => {
        this.reportsError.set(describeError(err, 'auth'));
        this.reportsLoading.set(false);
      }
    });
  }

  nameInvalid(): boolean {
    const c = this.form.controls.fullName;
    return c.invalid && (c.touched || c.dirty);
  }

  newPasswordInvalid(): boolean {
    const c = this.form.controls.newPassword;
    return (c.touched || c.dirty) && !!c.value && c.value.length < 6;
  }

  passwordPairError(): string | null {
    const cur = this.form.controls.currentPassword.value;
    const next = this.form.controls.newPassword.value;
    if (!cur && !next) return null;
    if (!cur || !next) return 'Enter both your current and new password to change it.';
    if (next.length < 6) return 'New password must be at least 6 characters.';
    return null;
  }

  saveProfile(): void {
    this.form.markAllAsTouched();
    this.saveError.set(null);
    if (this.form.invalid || this.passwordPairError() || this.saving()) return;

    const raw = this.form.getRawValue();
    const payload: UpdateProfilePayload = {
      fullName: raw.fullName.trim(),
      phone: raw.phone.trim() || undefined,
      location: raw.location.trim() || undefined,
      bio: raw.bio.trim() || undefined
    };

    if (raw.currentPassword && raw.newPassword) {
      payload.currentPassword = raw.currentPassword;
      payload.newPassword = raw.newPassword;
    }

    this.saving.set(true);
    this.auth.updateProfile(payload).subscribe({
      next: res => {
        this.saving.set(false);
        this.patchForm(res.user);
        this.form.patchValue({ currentPassword: '', newPassword: '' });
        this.form.markAsPristine();
        this.toast.success('Profile updated.');
      },
      error: err => {
        this.saving.set(false);
        this.saveError.set(describeError(err, 'auth'));
      }
    });
  }

  reasonLabel(reason: ModerationReportDto['reason']): string {
    return REPORT_REASON_LABEL[reason] ?? reason;
  }

  actionLabel(action: ModerationReportDto['actionTaken']): string {
    return MODERATION_ACTION_LABEL[action] ?? action;
  }

  private patchForm(user: UserProfile): void {
    this.form.patchValue({
      fullName: user.fullName ?? '',
      phone: user.phone ?? '',
      location: user.location ?? '',
      bio: user.bio ?? ''
    });
  }
}
