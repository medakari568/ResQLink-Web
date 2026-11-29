import { DatePipe } from '@angular/common';
import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, inject, signal } from '@angular/core';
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
import { MotionService, MotionSession } from '../../core/motion.service';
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
          <span class="eyebrow">Account settings</span>
          <h1>My profile</h1>
          <p class="muted">Manage your personal details, password, and submitted moderation reports.</p>
        </div>
      </div>

      @if (profileError()) {
        <div class="notice notice-error top-gap err-banner" role="alert">
          <p>{{ profileError() }}</p>
          <button type="button" class="btn btn-outline btn-sm" (click)="loadAll()">Retry</button>
        </div>
      }

      @if (auth.user(); as u) {
        <section class="profile-hero rq-sheet-in" aria-label="Account summary">
          <div class="hero-identity">
            <span class="hero-avatar" aria-hidden="true">{{ (u.fullName.trim()[0] || '?').toUpperCase() }}</span>
            <div>
              <h2>{{ u.fullName }}</h2>
              <p class="hero-email">{{ u.email }}</p>
            </div>
          </div>
          <div class="badges">
            <app-status-badge [value]="u.role" />
            <app-status-badge [value]="u.accountStatus" />
          </div>
        </section>

        <div class="profile-layout">
          <section class="card card-pad rq-sheet-in" aria-labelledby="profile-form-title">
            <div class="section-head">
              <h2 id="profile-form-title">Personal details</h2>
              <p class="muted">Keep your contact information and community bio up to date.</p>
            </div>

            @if (u.role === 'COORDINATOR') {
              <div class="assoc-panel"
                   [class.is-approved]="u.associationVerificationStatus === 'APPROVED'"
                   [class.is-pending]="u.associationVerificationStatus === 'PENDING'"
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

          <section class="card card-pad rq-sheet-in" aria-labelledby="reports-title">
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
                  <li class="report-item rq-item-in">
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
    .eyebrow {
      display: inline-block;
      font-size: 0.78rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.08em;
      color: var(--teal);
      margin-bottom: 0.35rem;
    }
    .err-banner { justify-content: space-between; align-items: center; }
    .profile-hero {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 1.25rem;
      padding: 1.75rem 2rem;
      margin-bottom: 1.5rem;
      border-radius: var(--radius-card);
      background: linear-gradient(128deg, #13242e 0%, #165966 64%, #247281 100%);
      color: #fff;
      box-shadow: var(--shadow-md);
    }
    .hero-identity { display: flex; align-items: center; gap: 1.15rem; }
    .hero-avatar {
      width: 60px;
      height: 60px;
      border-radius: 50%;
      background: var(--peach-light);
      color: var(--ink);
      display: inline-flex;
      align-items: center;
      justify-content: center;
      font: 800 1.55rem var(--font-display);
      flex: none;
    }
    .profile-hero h2 { color: #fff; margin-bottom: 0.2rem; font-size: clamp(1.35rem, 2.5vw, 1.75rem); }
    .hero-email { margin: 0; color: rgba(255, 255, 255, 0.8); font-size: 0.95rem; }
    .badges { display: flex; flex-wrap: wrap; gap: 0.5rem; }
    .profile-layout {
      display: grid;
      grid-template-columns: minmax(0, 1.25fr) minmax(0, 1fr);
      gap: 1.5rem;
      align-items: start;
    }
    .top-gap { margin-bottom: 1.25rem; }
    .section-head {
      margin-bottom: 1.25rem;
      padding-bottom: 0.95rem;
      border-bottom: 1px solid var(--line);
    }
    .section-head h2 { margin-bottom: 0.25rem; font-size: 1.35rem; }
    .section-head p { margin: 0; font-size: 0.92rem; }
    .assoc-panel {
      padding: 1rem 1.15rem;
      border-radius: 16px;
      border: 1px solid var(--line);
      background: var(--bg);
      margin-bottom: 1.25rem;
    }
    .assoc-panel.is-approved { background: var(--ok-tint); border-color: #b9dfcf; }
    .assoc-panel.is-pending { background: var(--sun-tint); border-color: #ecd194; }
    .assoc-panel.is-rejected { background: var(--red-tint); border-color: #f3c1bc; }
    .assoc-row { display: flex; justify-content: space-between; align-items: center; gap: 0.75rem; flex-wrap: wrap; }
    .label-sm { display: block; font-size: 0.78rem; color: var(--muted); font-weight: 700; text-transform: uppercase; letter-spacing: 0.05em; }
    .assoc-panel .hint { margin: 0.45rem 0 0; }
    textarea.input { min-height: 96px; }
    .password-box {
      background: var(--bg);
      border: 1px solid var(--line);
      border-radius: 16px;
      padding: 1.05rem 1.2rem 0.4rem;
      margin: 0 0 1.35rem;
    }
    .password-box legend {
      padding: 0 0.55rem;
      font-family: var(--font-display);
      font-weight: 700;
      font-size: 0.98rem;
      color: var(--ink);
    }
    .reports-head {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 0.75rem;
      margin-bottom: 1.15rem;
      padding-bottom: 0.95rem;
      border-bottom: 1px solid var(--line);
    }
    .reports-head h2 { margin-bottom: 0.25rem; font-size: 1.35rem; }
    .reports-head p { margin: 0; font-size: 0.92rem; }
    .report-list { list-style: none; padding: 0; margin: 0; display: grid; gap: 0.95rem; }
    .report-item {
      padding: 1rem 1.1rem;
      border: 1px solid var(--line);
      border-radius: 16px;
      background: var(--bg);
      display: grid;
      gap: 0.45rem;
    }
    .report-top { display: flex; justify-content: space-between; align-items: center; gap: 0.5rem; flex-wrap: wrap; }
    .reason-pill { font-family: var(--font-display); font-weight: 700; font-size: 0.98rem; color: var(--ink); }
    .target-meta, .report-details, .action-line, .admin-note { margin: 0; font-size: 0.92rem; }
    .target-meta code { font-size: 0.82rem; word-break: break-all; background: var(--surface-alt); padding: 0.1rem 0.35rem; border-radius: 6px; }
    .admin-note { padding: 0.55rem 0.75rem; border-radius: 10px; background: var(--surface); border: 1px solid var(--line); }
    @media (max-width: 900px) { .profile-layout { grid-template-columns: 1fr; } }
    @media (max-width: 560px) { .profile-hero { padding: 1.35rem 1.25rem; } }
  `]
})
export class ProfileComponent implements OnInit, AfterViewInit, OnDestroy {
  private readonly fb = inject(FormBuilder);
  readonly auth = inject(AuthService);
  private readonly reportService = inject(ReportService);
  private readonly toast = inject(ToastService);
  private readonly motion = inject(MotionService);
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private motionSession: MotionSession | null = null;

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

  ngAfterViewInit(): void {
    this.motionSession = this.motion.createSession(
      this.host.nativeElement,
      ({ gsap, mm }) => {
        mm.add('(prefers-reduced-motion: no-preference)', () => {
          gsap.from('.page-head', { y: 14, opacity: 0, duration: 0.36, ease: 'power3.out', clearProps: 'transform,opacity' });
        });
      },
      { smoothScroll: false }
    );
  }

  ngOnDestroy(): void {
    this.motionSession?.destroy();
    this.motionSession = null;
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
