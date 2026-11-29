import { DatePipe } from '@angular/common';
import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { describeError } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { ForgotPasswordResponse } from '../../core/models';
import { MotionService, MotionSession } from '../../core/motion.service';
import { ToastService } from '../../core/toast.service';
import { EditorialSvgComponent } from '../../shared/editorial-svg.component';

@Component({
  selector: 'app-forgot-password',
  standalone: true,
  imports: [DatePipe, ReactiveFormsModule, RouterLink, EditorialSvgComponent],
  template: `
    <div class="auth-stage">
      <div class="auth-shell">
        <aside class="auth-brand" aria-label="ResQLink account recovery">
          <div class="brand-copy">
            <span class="brand-pill anim-brand">Neighbor-to-Neighbor Mutual Aid</span>
            <h2 class="anim-brand">We will get you back into your neighborhood circle.</h2>
            <p class="brand-lead anim-brand">
              Generate a one-time recovery token and choose a fresh password in just two quick steps.
            </p>
          </div>

          <div class="brand-art anim-brand">
            <app-editorial-svg kind="paper-plane" class="brand-plane" aria-hidden="true" />
            <img src="illustrations/story-neighbor.png"
                 alt="A warm neighbor greeting at the doorstep"
                 class="brand-img" />
          </div>
        </aside>

        <section class="auth-panel" aria-labelledby="reset-title">
          <a routerLink="/login" class="back anim-form">
            <svg width="16" height="16" viewBox="0 0 20 20" fill="none" aria-hidden="true">
              <path d="M12.5 5L7.5 10L12.5 15" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>
            </svg>
            Back to sign in
          </a>

          <div class="auth-head anim-form">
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
            <form [formGroup]="requestForm" (ngSubmit)="requestReset()" novalidate class="anim-form">
              <div class="field">
                <label for="fp-email">Email address</label>
                <input id="fp-email" type="email" class="input pill-input" formControlName="email"
                       autocomplete="email" placeholder="you@example.com"
                       [class.invalid]="requestInvalid()">
                @if (requestInvalid()) {
                  <span class="field-error">Enter a valid email address.</span>
                }
              </div>

              <button type="submit" class="btn btn-primary btn-lg btn-block" [disabled]="busy()">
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

            <p class="switch-step muted anim-form">
              Already have a reset token?
              <button type="button" class="link-btn" (click)="switchToStep(2)">Enter token</button>
            </p>
          } @else {
            <form [formGroup]="resetForm" (ngSubmit)="confirmReset()" novalidate class="anim-form">
              <div class="field">
                <label for="rp-token">Reset token</label>
                <input id="rp-token" type="text" class="input pill-input" formControlName="token"
                       placeholder="Paste your reset token"
                       [class.invalid]="resetInvalid('token')">
                @if (resetInvalid('token')) {
                  <span class="field-error">Enter the reset token.</span>
                }
              </div>

              <div class="field">
                <label for="rp-password">New password</label>
                <input id="rp-password" type="password" class="input pill-input" formControlName="newPassword"
                       autocomplete="new-password" placeholder="At least 6 characters"
                       [class.invalid]="resetInvalid('newPassword')">
                @if (resetInvalid('newPassword')) {
                  <span class="field-error">New password must be at least 6 characters.</span>
                }
              </div>

              <div class="field">
                <label for="rp-confirm">Confirm new password</label>
                <input id="rp-confirm" type="password" class="input pill-input" formControlName="confirmPassword"
                       autocomplete="new-password" placeholder="Repeat your new password"
                       [class.invalid]="passwordMismatch()">
                @if (passwordMismatch()) {
                  <span class="field-error">Passwords do not match.</span>
                }
              </div>

              <button type="submit" class="btn btn-primary btn-lg btn-block" [disabled]="busy()">
                @if (busy()) { <span class="spinner"></span> }
                {{ busy() ? 'Resetting password...' : 'Reset password' }}
              </button>
            </form>

            <p class="switch-step muted anim-form">
              Need a new token?
              <button type="button" class="link-btn" (click)="switchToStep(1)">Request reset token</button>
            </p>
          }
        </section>
      </div>
    </div>
  `,
  styles: [`
    .auth-stage {
      min-height: calc(100vh - 82px);
      padding: clamp(1.5rem, 3.5vw, 3rem) clamp(1rem, 3vw, 2rem);
      display: grid;
      place-items: center;
      background: var(--bg);
    }
    .auth-shell {
      width: min(1020px, 100%);
      display: grid;
      grid-template-columns: minmax(0, 0.9fr) minmax(0, 1.1fr);
      border-radius: 30px;
      overflow: hidden;
      background: var(--surface);
      box-shadow: var(--shadow-lg);
      border: 1px solid rgba(19, 36, 46, 0.08);
    }
    .auth-brand {
      position: relative;
      background: var(--atmo-hero);
      color: #fff;
      padding: clamp(2rem, 3.5vw, 3rem) clamp(2rem, 4vw, 3.5rem) clamp(1.5rem, 2.8vw, 2.25rem) clamp(1.75rem, 3.2vw, 2.75rem);
      display: flex;
      flex-direction: column;
      justify-content: space-between;
      gap: 1.5rem;
      overflow: hidden;
    }
    .brand-copy { position: relative; z-index: 2; }
    .brand-pill {
      display: inline-flex;
      align-items: center;
      padding: 0.42rem 0.92rem;
      border-radius: 999px;
      background: rgba(19, 36, 46, 0.24);
      border: 1px solid rgba(255, 255, 255, 0.28);
      color: #fbf6f1;
      font-size: 0.72rem;
      font-weight: 700;
      letter-spacing: 0.08em;
      text-transform: uppercase;
      margin-bottom: 1.15rem;
    }
    .brand-copy h2 {
      color: #fff;
      font-size: clamp(1.7rem, 2.7vw, 2.3rem);
      line-height: 1.08;
      margin: 0 0 0.75rem;
      text-shadow: 0 2px 14px rgba(19, 36, 46, 0.18);
    }
    .brand-lead {
      margin: 0;
      color: rgba(251, 246, 241, 0.92);
      font-size: 0.95rem;
      line-height: 1.55;
      max-width: 34ch;
    }
    .brand-art {
      position: relative;
      z-index: 2;
      padding-top: 0.75rem;
      display: grid;
      place-items: end center;
    }
    .brand-plane {
      position: absolute;
      top: -6px;
      right: 6px;
      width: 60px;
      height: 45px;
      pointer-events: none;
      filter: drop-shadow(0 8px 14px rgba(19, 36, 46, 0.2));
    }
    .brand-img {
      width: min(300px, 100%);
      height: auto;
      display: block;
      filter: drop-shadow(0 18px 28px rgba(19, 36, 46, 0.22));
    }
    .auth-panel {
      position: relative;
      z-index: 3;
      margin-left: -24px;
      border-radius: 28px 0 0 28px;
      background: var(--surface);
      padding: clamp(2rem, 4vw, 3.2rem) clamp(1.5rem, 4vw, 3.1rem);
      box-shadow: -16px 0 34px -22px rgba(19, 36, 46, 0.28);
      display: flex;
      flex-direction: column;
      justify-content: center;
    }
    .back {
      display: inline-flex;
      align-items: center;
      gap: 0.35rem;
      align-self: flex-start;
      margin-bottom: 1.25rem;
      padding: 0.35rem 0.75rem 0.35rem 0.5rem;
      border-radius: 999px;
      background: var(--bg);
      color: var(--teal-dark);
      font-size: 0.88rem;
      font-weight: 700;
      text-decoration: none;
      transition: background-color 0.2s var(--ease-editorial);
    }
    .back:hover { background: var(--teal-tint); }
    .auth-head { margin-bottom: 1.5rem; }
    .eyebrow {
      display: inline-block;
      margin-bottom: 0.35rem;
      font-size: 0.78rem;
      font-weight: 700;
      letter-spacing: 0.08em;
      text-transform: uppercase;
      color: var(--teal);
    }
    .auth-head h1 { font-size: clamp(1.7rem, 3vw, 2.2rem); margin-bottom: 0.35rem; }
    .auth-head p { margin: 0; font-size: 0.95rem; }
    .notice-error { margin-bottom: 1.25rem; }
    .pill-input {
      border-radius: 999px;
      min-height: 50px;
      padding: 0.72rem 1.2rem;
      background: var(--bg);
      border-color: var(--line);
    }
    .pill-input:focus { background: var(--surface); }
    .token-box { margin-top: 1.25rem; }
    .token-content { display: grid; gap: 0.6rem; width: 100%; }
    .token-code {
      display: block;
      padding: 0.65rem 0.85rem;
      border-radius: 12px;
      background: var(--surface);
      border: 1px solid var(--line);
      color: var(--ink);
      font-size: 0.88rem;
      word-break: break-all;
      user-select: all;
    }
    .switch-step { margin: 1.25rem 0 0; text-align: center; font-size: 0.95rem; }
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
    .link-btn:hover { color: var(--teal-dark); }
    @media (max-width: 880px) {
      .auth-shell { grid-template-columns: 1fr; border-radius: 26px; }
      .auth-brand { padding: 1.85rem 1.5rem 2.3rem; gap: 1rem; }
      .brand-img { width: min(230px, 75%); }
      .auth-panel {
        margin-left: 0;
        margin-top: -22px;
        border-radius: 26px 26px 0 0;
        box-shadow: 0 -14px 30px -20px rgba(19, 36, 46, 0.22);
        padding: 1.9rem 1.4rem 2.1rem;
      }
    }
  `]
})
export class ForgotPasswordComponent implements OnInit, AfterViewInit, OnDestroy {
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private readonly motion = inject(MotionService);
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  private motionSession?: MotionSession;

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

  ngAfterViewInit(): void {
    this.motionSession = this.motion.createSession(
      this.host.nativeElement,
      ({ gsap, mm }) => {
        mm.add('(prefers-reduced-motion: no-preference)', () => {
          const shell = this.host.nativeElement.querySelector('.auth-shell') as HTMLElement | null;
          const brandItems = this.host.nativeElement.querySelectorAll('.anim-brand');
          const formItems = this.host.nativeElement.querySelectorAll('.anim-form');
          const plane = this.host.nativeElement.querySelector('.brand-plane') as HTMLElement | null;

          if (shell) {
            gsap.from(shell, {
              y: 16,
              opacity: 0,
              duration: 0.45,
              ease: 'power2.out',
              clearProps: 'transform,opacity'
            });
          }
          if (brandItems.length) {
            gsap.from(brandItems, {
              y: 12,
              opacity: 0,
              duration: 0.45,
              stagger: 0.06,
              delay: 0.06,
              ease: 'power2.out',
              clearProps: 'transform,opacity'
            });
          }
          if (formItems.length) {
            gsap.from(formItems, {
              y: 12,
              opacity: 0,
              duration: 0.42,
              stagger: 0.05,
              delay: 0.1,
              ease: 'power2.out',
              clearProps: 'transform,opacity'
            });
          }
          if (plane) {
            gsap.to(plane, {
              y: -9,
              x: 4,
              rotation: -4,
              duration: 2.8,
              repeat: -1,
              yoyo: true,
              ease: 'sine.inOut'
            });
          }
        });
      },
      { smoothScroll: false }
    );
  }

  ngOnDestroy(): void {
    this.motionSession?.destroy();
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
