import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { describeError } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { ForgotPasswordResponse } from '../../core/models';
import { ToastService } from '../../core/toast.service';

@Component({
  selector: 'app-forgot-password',
  standalone: true,
  imports: [DatePipe, ReactiveFormsModule, RouterLink],
  template: `
    <div class="container page reset-page">
      <section class="card card-pad reset-card" aria-labelledby="reset-title">
        <a routerLink="/login" class="back">Back to sign in</a>

        <div class="head">
          <span class="eyebrow">Account recovery</span>
          <h1 id="reset-title">
            {{ step() === 1 ? 'Forgot your password?' : 'Set a new password' }}
          </h1>
          <p class="muted">
            @if (step() === 1) {
              Enter your account email to generate a one-time password reset token.
            } @else {
              Enter the reset token and choose your new password.
            }
          </p>
        </div>

        @if (error()) {
          <div class="notice notice-error" role="alert">
            <p>{{ error() }}</p>
          </div>
        }

        @if (step() === 1) {
          <form [formGroup]="requestForm" (ngSubmit)="requestReset()" novalidate>
            <div class="field">
              <label for="fp-email">Email address</label>
              <input id="fp-email" type="email" class="input" formControlName="email"
                     autocomplete="email" placeholder="you@example.com"
                     [class.invalid]="requestInvalid()">
              @if (requestInvalid()) {
                <span class="field-error">Enter a valid email address.</span>
              }
            </div>

            <button type="submit" class="btn btn-primary btn-block" [disabled]="busy()">
              @if (busy()) { <span class="spinner"></span> }
              {{ busy() ? 'Requesting token...' : 'Generate reset token' }}
            </button>
          </form>

          @if (generated(); as res) {
            <div class="notice notice-info token-box" role="status">
              <div class="token-content">
                <p><strong>{{ res.message }}</strong></p>
                <p class="hint">Development reset token (expires {{ res.expiresAt | date: 'medium' }}):</p>
                <code class="token-code">{{ res.resetToken }}</code>
                <div class="row">
                  <button type="button" class="btn btn-primary btn-sm" (click)="proceedToReset(res.resetToken)">
                    Proceed to reset password
                  </button>
                </div>
              </div>
            </div>
          }

          <p class="switch-step muted">
            Already have a reset token?
            <button type="button" class="link-btn" (click)="switchToStep(2)">Enter token</button>
          </p>
        } @else {
          <form [formGroup]="resetForm" (ngSubmit)="confirmReset()" novalidate>
            <div class="field">
              <label for="rp-token">Reset token</label>
              <input id="rp-token" type="text" class="input" formControlName="token"
                     placeholder="Paste your reset token"
                     [class.invalid]="resetInvalid('token')">
              @if (resetInvalid('token')) {
                <span class="field-error">Enter the reset token.</span>
              }
            </div>

            <div class="field">
              <label for="rp-password">New password</label>
              <input id="rp-password" type="password" class="input" formControlName="newPassword"
                     autocomplete="new-password" placeholder="At least 6 characters"
                     [class.invalid]="resetInvalid('newPassword')">
              @if (resetInvalid('newPassword')) {
                <span class="field-error">New password must be at least 6 characters.</span>
              }
            </div>

            <div class="field">
              <label for="rp-confirm">Confirm new password</label>
              <input id="rp-confirm" type="password" class="input" formControlName="confirmPassword"
                     autocomplete="new-password" placeholder="Repeat your new password"
                     [class.invalid]="passwordMismatch()">
              @if (passwordMismatch()) {
                <span class="field-error">Passwords do not match.</span>
              }
            </div>

            <button type="submit" class="btn btn-primary btn-block" [disabled]="busy()">
              @if (busy()) { <span class="spinner"></span> }
              {{ busy() ? 'Resetting password...' : 'Reset password' }}
            </button>
          </form>

          <p class="switch-step muted">
            Need a new token?
            <button type="button" class="link-btn" (click)="switchToStep(1)">Request reset token</button>
          </p>
        }
      </section>
    </div>
  `,
  styles: [`
    .reset-page { display: grid; place-items: start center; }
    .reset-card { width: min(540px, 100%); padding: clamp(1.35rem, 3vw, 2rem); }
    .back { display: inline-block; margin-bottom: 1rem; font-weight: 600; text-decoration: none; }
    .back::before { content: '‹ '; }
    .head { margin-bottom: 1.5rem; }
    .eyebrow {
      display: inline-block;
      margin-bottom: .35rem;
      font-size: .82rem;
      font-weight: 700;
      letter-spacing: .04em;
      text-transform: uppercase;
      color: var(--teal);
    }
    .head h1 { font-size: clamp(1.65rem, 3.5vw, 2.15rem); margin-bottom: .35rem; }
    .head p { margin: 0; }
    .notice-error { margin-bottom: 1.25rem; }
    .token-box { margin-top: 1.25rem; }
    .token-content { display: grid; gap: .6rem; width: 100%; }
    .token-code {
      display: block;
      padding: .65rem .8rem;
      border-radius: 10px;
      background: #fff;
      border: 1px solid #b5dad8;
      font-size: .88rem;
      word-break: break-all;
      user-select: all;
    }
    .switch-step { margin: 1.25rem 0 0; text-align: center; }
    .link-btn {
      background: none;
      border: 0;
      padding: 0;
      color: var(--teal);
      font: inherit;
      font-weight: 700;
      cursor: pointer;
      text-decoration: underline;
    }
  `]
})
export class ForgotPasswordComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  readonly step = signal<1 | 2>(1);
  readonly busy = signal(false);
  readonly error = signal<string | null>(null);
  readonly generated = signal<ForgotPasswordResponse | null>(null);

  readonly requestForm = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]]
  });

  readonly resetForm = this.fb.nonNullable.group({
    token: ['', [Validators.required]],
    newPassword: ['', [Validators.required, Validators.minLength(6), Validators.maxLength(100)]],
    confirmPassword: ['', [Validators.required]]
  });

  ngOnInit(): void {
    const tokenParam = this.route.snapshot.queryParamMap.get('token')?.trim();
    if (tokenParam) {
      this.resetForm.controls.token.setValue(tokenParam);
      this.step.set(2);
    } else if (this.router.url.startsWith('/reset-password')) {
      this.step.set(2);
    }
  }

  requestInvalid(): boolean {
    const c = this.requestForm.controls.email;
    return c.invalid && (c.touched || c.dirty);
  }

  resetInvalid(name: 'token' | 'newPassword' | 'confirmPassword'): boolean {
    const c = this.resetForm.controls[name];
    return c.invalid && (c.touched || c.dirty);
  }

  passwordMismatch(): boolean {
    const confirm = this.resetForm.controls.confirmPassword;
    const newPass = this.resetForm.controls.newPassword.value;
    return (confirm.touched || confirm.dirty) && !!confirm.value && confirm.value !== newPass;
  }

  switchToStep(target: 1 | 2): void {
    this.error.set(null);
    this.step.set(target);
  }

  proceedToReset(token: string): void {
    this.error.set(null);
    this.resetForm.controls.token.setValue(token);
    this.step.set(2);
  }

  requestReset(): void {
    this.requestForm.markAllAsTouched();
    if (this.requestForm.invalid || this.busy()) return;

    this.busy.set(true);
    this.error.set(null);

    const email = this.requestForm.controls.email.value.trim();
    this.auth.forgotPassword(email).subscribe({
      next: res => {
        this.busy.set(false);
        this.generated.set(res);
        this.toast.success('Reset token generated.');
      },
      error: err => {
        this.busy.set(false);
        this.error.set(describeError(err, 'auth'));
      }
    });
  }

  confirmReset(): void {
    this.resetForm.markAllAsTouched();
    const { token, newPassword, confirmPassword } = this.resetForm.getRawValue();
    if (this.resetForm.invalid || newPassword !== confirmPassword || this.busy()) return;

    this.busy.set(true);
    this.error.set(null);

    this.auth.resetPassword({ token: token.trim(), newPassword }).subscribe({
      next: res => {
        this.busy.set(false);
        this.toast.success(res.message || 'Password updated. Please sign in.');
        void this.router.navigate(['/login']);
      },
      error: err => {
        this.busy.set(false);
        this.error.set(describeError(err, 'auth'));
      }
    });
  }
}
