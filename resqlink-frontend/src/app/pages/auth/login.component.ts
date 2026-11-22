import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { describeError } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { UserRole } from '../../core/models';
import { ToastService } from '../../core/toast.service';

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
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <div class="container page auth-page">
      <div class="auth-grid">
        <section class="card card-pad auth-card" aria-labelledby="login-title">
          <div class="auth-head">
            <span class="eyebrow">Welcome back</span>
            <h1 id="login-title">Sign in to ResQLink</h1>
            <p class="muted">Access your requests, offers, conversations, and account settings.</p>
          </div>

          @if (auth.user(); as current) {
            <div class="notice notice-info current-note">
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

          <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
            <div class="field">
              <label for="login-email">Email address</label>
              <input id="login-email" type="email" class="input" formControlName="email"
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
              <input id="login-password" type="password" class="input" formControlName="password"
                     autocomplete="current-password" placeholder="Enter your password"
                     [class.invalid]="invalid('password')">
              @if (invalid('password')) {
                <span class="field-error">Enter your password.</span>
              }
            </div>

            <button type="submit" class="btn btn-primary btn-block" [disabled]="submitting()">
              @if (submitting()) { <span class="spinner"></span> }
              {{ submitting() ? 'Signing in...' : 'Sign in' }}
            </button>
          </form>

          <p class="switch-auth muted">
            New to ResQLink?
            <a routerLink="/register">Create an account</a>
          </p>
        </section>

        <aside class="card card-pad demo-card" aria-labelledby="demo-title">
          <h2 id="demo-title">Seeded Demo Accounts</h2>
          <p class="muted demo-intro">
            One-click fill to test each ResQLink role, then click <strong>Sign in</strong>.
          </p>
          <div class="demo-list">
            @for (demo of demos; track demo.email) {
              <button type="button" class="demo-btn" (click)="fillDemo(demo)">
                <span class="demo-top">
                  <strong>{{ demo.label }}</strong>
                  <span class="demo-role">{{ demo.roleLabel }}</span>
                </span>
                <span class="demo-creds">{{ demo.email }} · {{ demo.password }}</span>
              </button>
            }
          </div>
        </aside>
      </div>
    </div>
  `,
  styles: [`
    .auth-page { display: grid; place-items: start center; }
    .auth-grid {
      width: min(920px, 100%);
      display: grid;
      grid-template-columns: minmax(0, 1.2fr) minmax(260px, .9fr);
      gap: 1.5rem;
      align-items: start;
    }
    .auth-card, .demo-card { padding: clamp(1.35rem, 3vw, 2rem); }
    .auth-head { margin-bottom: 1.5rem; }
    .eyebrow {
      display: inline-block;
      margin-bottom: .35rem;
      font-size: .82rem;
      font-weight: 700;
      letter-spacing: .04em;
      text-transform: uppercase;
      color: var(--teal);
    }
    .auth-head h1 { font-size: clamp(1.7rem, 3.5vw, 2.2rem); margin-bottom: .4rem; }
    .auth-head p { margin: 0; }
    .current-note, .notice-error { margin-bottom: 1.25rem; }
    .label-row { display: flex; justify-content: space-between; align-items: center; gap: .5rem; }
    .label-row label { font-weight: 600; font-size: .95rem; }
    .forgot-link { font-size: .88rem; font-weight: 600; text-decoration: none; }
    .forgot-link:hover { text-decoration: underline; }
    .switch-auth { margin: 1.25rem 0 0; text-align: center; }
    .switch-auth a { font-weight: 700; }
    .demo-card h2 { font-size: 1.3rem; margin-bottom: .35rem; }
    .demo-intro { font-size: .92rem; margin-bottom: 1rem; }
    .demo-list { display: grid; gap: .65rem; }
    .demo-btn {
      display: grid;
      gap: .2rem;
      width: 100%;
      padding: .75rem .9rem;
      border: 1.5px solid var(--line);
      border-radius: 12px;
      background: var(--bg);
      color: var(--ink);
      text-align: left;
      font: inherit;
      cursor: pointer;
      transition: border-color .15s, background-color .15s;
    }
    .demo-btn:hover { border-color: var(--teal); background: var(--teal-tint); }
    .demo-top { display: flex; justify-content: space-between; align-items: center; gap: .5rem; flex-wrap: wrap; }
    .demo-role { font-size: .76rem; font-weight: 700; color: var(--teal-dark); }
    .demo-creds { font-size: .84rem; color: var(--muted); word-break: break-all; }
    @media (max-width: 780px) { .auth-grid { grid-template-columns: 1fr; } }
  `]
})
export class LoginComponent {
  private readonly fb = inject(FormBuilder);
  readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly toast = inject(ToastService);

  readonly demos = DEMO_ACCOUNTS;
  readonly submitting = signal(false);
  readonly error = signal<string | null>(null);

  readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required]]
  });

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
