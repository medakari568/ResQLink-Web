import { AfterViewInit, Component, ElementRef, OnDestroy, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { describeError } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { UserRole } from '../../core/models';
import { MotionService, MotionSession } from '../../core/motion.service';
import { ToastService } from '../../core/toast.service';
import { EditorialSvgComponent } from '../../shared/editorial-svg.component';

interface DemoAccount {
  label: string;
  roleLabel: string;
  email: string;
  password: string;
}

const DEMO_ACCOUNTS: DemoAccount[] = [
  { label: 'Admin', roleLabel: 'ADMIN', email: 'admin@resqlink.tn', password: 'Admin123!' },
  { label: 'Beneficiary', roleLabel: 'BENEFICIARY', email: 'beneficiary@resqlink.tn', password: 'User123!' },
  { label: 'Volunteer', roleLabel: 'VOLUNTEER', email: 'volunteer@resqlink.tn', password: 'User123!' },
  { label: 'Verified Coordinator', roleLabel: 'COORDINATOR (Approved)', email: 'coordinator@resqlink.tn', password: 'User123!' },
  { label: 'Pending Coordinator', roleLabel: 'COORDINATOR (Pending)', email: 'pending.coord@resqlink.tn', password: 'User123!' }
];

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, EditorialSvgComponent],
  template: `
    <div class="auth-stage">
      <div class="auth-shell">
        <aside class="auth-brand" aria-label="ResQLink community overview">
          <div class="brand-copy">
            <span class="brand-pill anim-brand">Neighbor-to-Neighbor Mutual Aid</span>
            <h2 class="anim-brand">Care travels faster when neighbors connect.</h2>
            <p class="brand-lead anim-brand">
              Sign in to coordinate local requests, respond to nearby volunteers, and stay close to your community.
            </p>
          </div>

          <div class="brand-art anim-brand">
            <app-editorial-svg kind="paper-plane" class="brand-plane" aria-hidden="true" />
            <img src="illustrations/hero-community.png"
                 alt="Neighbors sharing groceries and warm care packages together"
                 class="brand-img" />
          </div>
        </aside>

        <section class="auth-panel" aria-labelledby="login-title">
          <div class="auth-head anim-form">
            <span class="eyebrow">Welcome back</span>
            <h1 id="login-title">Sign in to ResQLink</h1>
            <p class="muted">Access your requests, offers, conversations, and account settings.</p>
          </div>

          @if (auth.user(); as current) {
            <div class="notice notice-info current-note anim-form">
              <p>
                Currently signed in as <strong>{{ current.fullName }}</strong> ({{ current.role }}).
                Signing in below switches your session.
              </p>
            </div>
          }

          @if (error()) {
            <div class="notice notice-error" role="alert">
              <p>{{ error() }}</p>
            </div>
          }

          <form [formGroup]="form" (ngSubmit)="submit()" novalidate class="auth-form anim-form">
            <div class="field">
              <label for="login-email">Email address</label>
              <input id="login-email" type="email" class="input pill-input" formControlName="email"
                     autocomplete="email" placeholder="you@example.com"
                     [class.invalid]="invalid('email')">
              @if (invalid('email')) {
                <span class="field-error">Enter a valid email address.</span>
              }
            </div>

            <div class="field">
              <div class="label-row">
                <label for="login-password">Password</label>
                <a routerLink="/forgot-password" class="forgot-link">Forgot password?</a>
              </div>
              <input id="login-password" type="password" class="input pill-input" formControlName="password"
                     autocomplete="current-password" placeholder="Enter your password"
                     [class.invalid]="invalid('password')">
              @if (invalid('password')) {
                <span class="field-error">Enter your password.</span>
              }
            </div>

            <button type="submit" class="btn btn-primary btn-lg btn-block submit-btn" [disabled]="submitting()">
              @if (submitting()) { <span class="spinner"></span> }
              {{ submitting() ? 'Signing in...' : 'Sign in' }}
            </button>
          </form>

          <p class="switch-auth muted anim-form">
            New to ResQLink?
            <a routerLink="/register">Create an account</a>
          </p>
        </section>
      </div>

      <div class="demo-card demo-dock" aria-labelledby="demo-title">
        <button type="button" class="demo-toggle" (click)="toggleDemos()"
                [attr.aria-expanded]="demosOpen()">
          <span class="demo-toggle-text">
            <strong id="demo-title">Demo quick-fill accounts</strong>
            <span class="demo-sub">One-click fill for any ResQLink role</span>
          </span>
          <svg class="chevron" [class.open]="demosOpen()" width="18" height="18" viewBox="0 0 20 20" fill="none" aria-hidden="true">
            <path d="M5 7.5L10 12.5L15 7.5" stroke="#13242e" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>
          </svg>
        </button>

        @if (demosOpen()) {
          <div class="demo-body">
            <p class="demo-intro muted">
              Select a seeded account below, then click <strong>Sign in</strong>.
            </p>
            <div class="demo-list">
              @for (demo of demos; track demo.email) {
                <button type="button" class="demo-btn"
                        [class.active]="form.controls.email.value === demo.email"
                        (click)="fillDemo(demo)">
                  <span class="demo-top">
                    <strong>{{ demo.label }}</strong>
                    <span class="demo-role">{{ demo.roleLabel }}</span>
                  </span>
                  <span class="demo-creds">{{ demo.email }} · {{ demo.password }}</span>
                </button>
              }
            </div>
          </div>
        }
      </div>
    </div>
  `,
  styles: [`
    .auth-stage {
      min-height: calc(100vh - 82px);
      padding: clamp(1.5rem, 3.5vw, 3rem) clamp(1rem, 3vw, 2rem);
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      gap: 1.1rem;
      background: var(--bg);
    }
    .demo-dock {
      width: min(1060px, 100%);
      margin-top: 0 !important;
      background: var(--surface) !important;
      box-shadow: var(--shadow-sm);
    }
    .demo-dock .demo-list {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
      gap: 0.65rem;
    }
    .auth-shell {
      width: min(1060px, 100%);
      display: grid;
      grid-template-columns: minmax(0, 0.92fr) minmax(0, 1.08fr);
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
      padding: clamp(2rem, 3.5vw, 3rem) clamp(2rem, 4vw, 3.6rem) clamp(1.5rem, 2.8vw, 2.25rem) clamp(1.75rem, 3.2vw, 2.75rem);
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
      font-size: clamp(1.75rem, 2.8vw, 2.4rem);
      line-height: 1.08;
      margin: 0 0 0.75rem;
      text-shadow: 0 2px 14px rgba(19, 36, 46, 0.18);
    }
    .brand-lead {
      margin: 0;
      color: rgba(251, 246, 241, 0.92);
      font-size: 0.96rem;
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
      width: 62px;
      height: 46px;
      pointer-events: none;
      filter: drop-shadow(0 8px 14px rgba(19, 36, 46, 0.2));
    }
    .brand-img {
      width: min(320px, 100%);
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
    .auth-head h1 {
      font-size: clamp(1.75rem, 3vw, 2.25rem);
      margin-bottom: 0.4rem;
    }
    .auth-head p { margin: 0; font-size: 0.96rem; }
    .current-note, .notice-error { margin-bottom: 1.25rem; }
    .pill-input {
      border-radius: 999px;
      min-height: 50px;
      padding: 0.72rem 1.2rem;
      background: var(--bg);
      border-color: var(--line);
    }
    .pill-input:focus { background: var(--surface); }
    .label-row { display: flex; justify-content: space-between; align-items: center; gap: 0.5rem; }
    .label-row label { font-weight: 600; font-size: 0.94rem; color: var(--ink); }
    .forgot-link {
      font-size: 0.88rem;
      font-weight: 600;
      color: var(--teal);
      text-decoration: none;
    }
    .forgot-link:hover { color: var(--teal-dark); text-decoration: underline; }
    .submit-btn { margin-top: 0.35rem; }
    .switch-auth { margin: 1.25rem 0 0; text-align: center; font-size: 0.95rem; }
    .switch-auth a { font-weight: 700; color: var(--teal); text-decoration: none; }
    .switch-auth a:hover { text-decoration: underline; }
    .demo-card {
      margin-top: 1.5rem;
      border-radius: 20px;
      background: var(--bg);
      border: 1px solid var(--line);
      overflow: hidden;
    }
    .demo-toggle {
      width: 100%;
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 0.75rem;
      padding: 0.95rem 1.15rem;
      background: transparent;
      border: 0;
      font: inherit;
      color: var(--ink);
      text-align: left;
      cursor: pointer;
      transition: background-color 0.2s var(--ease-editorial);
    }
    .demo-toggle:hover { background: var(--surface-alt); }
    .demo-toggle-text { display: grid; gap: 0.1rem; }
    .demo-toggle-text strong { font-family: var(--font-display); font-size: 0.98rem; }
    .demo-sub { font-size: 0.82rem; color: var(--muted); }
    .chevron { flex-shrink: 0; transition: transform 0.26s var(--ease-editorial); }
    .chevron.open { transform: rotate(180deg); }
    .demo-body {
      padding: 0 1.15rem 1.15rem;
      border-top: 1px solid var(--line);
    }
    .demo-intro { font-size: 0.86rem; margin: 0.85rem 0 0.75rem; }
    .demo-list { display: grid; gap: 0.5rem; }
    .demo-btn {
      display: grid;
      gap: 0.18rem;
      width: 100%;
      padding: 0.68rem 0.9rem;
      border: 1.5px solid var(--line);
      border-radius: 14px;
      background: var(--surface);
      color: var(--ink);
      text-align: left;
      font: inherit;
      cursor: pointer;
      transition: border-color 0.18s, background-color 0.18s, transform 0.18s var(--ease-editorial);
    }
    .demo-btn:hover { border-color: var(--teal); background: var(--teal-tint); transform: translateY(-1px); }
    .demo-btn.active { border-color: var(--teal); background: var(--teal-tint); }
    .demo-top { display: flex; justify-content: space-between; align-items: center; gap: 0.5rem; flex-wrap: wrap; }
    .demo-top strong { font-size: 0.92rem; }
    .demo-role {
      font-size: 0.72rem;
      font-weight: 700;
      color: var(--teal-dark);
      background: rgba(22, 116, 125, 0.12);
      padding: 0.15rem 0.55rem;
      border-radius: 999px;
    }
    .demo-creds { font-size: 0.8rem; color: var(--muted); word-break: break-all; }
    @media (max-width: 880px) {
      .auth-shell { grid-template-columns: 1fr; border-radius: 26px; }
      .auth-brand { padding: 1.85rem 1.5rem 2.3rem; gap: 1rem; }
      .brand-img { width: min(240px, 78%); }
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
export class LoginComponent implements AfterViewInit, OnDestroy {
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private readonly motion = inject(MotionService);
  private readonly fb = inject(FormBuilder);
  readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly toast = inject(ToastService);

  private motionSession?: MotionSession;

  readonly demos = DEMO_ACCOUNTS;
  readonly demosOpen = signal(false);
  readonly submitting = signal(false);
  readonly error = signal<string | null>(null);

  readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required]]
  });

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

  toggleDemos(): void {
    this.demosOpen.update(open => !open);
  }

  invalid(name: 'email' | 'password'): boolean {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || c.dirty);
  }

  fillDemo(demo: DemoAccount): void {
    this.error.set(null);
    this.form.setValue({
      email: demo.email,
      password: demo.password
    });
    this.form.markAsDirty();
  }

  submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.submitting()) return;

    this.submitting.set(true);
    this.error.set(null);

    const { email, password } = this.form.getRawValue();
    this.auth.login({ email: email.trim(), password }).subscribe({
      next: res => {
        this.submitting.set(false);
        this.toast.success(`Welcome back, ${res.user.fullName}.`);
        const target = this.resolveTargetRoute(res.user.role);
        void this.router.navigateByUrl(target);
      },
      error: err => {
        this.submitting.set(false);
        this.error.set(describeError(err, 'auth'));
      }
    });
  }

  private resolveTargetRoute(role: UserRole): string {
    const returnUrl = this.route.snapshot.queryParamMap.get('returnUrl');
    if (returnUrl && returnUrl.startsWith('/') && !returnUrl.startsWith('/login') && !returnUrl.startsWith('/register')) {
      if (returnUrl.startsWith('/admin') && role !== 'ADMIN') {
        return this.auth.roleHomeRoute(role);
      }
      if (returnUrl.startsWith('/association') && role !== 'COORDINATOR' && role !== 'ADMIN') {
        return this.auth.roleHomeRoute(role);
      }
      return returnUrl;
    }
    return this.auth.roleHomeRoute(role);
  }
}
