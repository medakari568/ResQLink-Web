import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { describeError } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { RegisterPayload, UserRole } from '../../core/models';
import { ToastService } from '../../core/toast.service';

interface RoleOption {
  value: Exclude<UserRole, 'ADMIN'>;
  title: string;
  description: string;
}

const ROLE_OPTIONS: RoleOption[] = [
  {
    value: 'BENEFICIARY',
    title: 'Beneficiary',
    description: 'Publish help requests and choose local volunteers.'
  },
  {
    value: 'VOLUNTEER',
    title: 'Volunteer',
    description: 'Browse nearby requests, offer help, and coordinate.'
  },
  {
    value: 'COORDINATOR',
    title: 'Association Coordinator',
    description: 'Manage requests and volunteers for an organization.'
  }
];

@Component({
  selector: 'app-register',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <div class="container page register-page">
      <section class="card card-pad register-card" aria-labelledby="register-title">
        <div class="head">
          <span class="eyebrow">Join ResQLink</span>
          <h1 id="register-title">Create your account</h1>
          <p class="muted">Choose how you participate in the community.</p>
        </div>

        @if (error()) {
          <div class="notice notice-error" role="alert">
            <p>{{ error() }}</p>
          </div>
        }

        <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
          <div class="field">
            <span class="label">I am joining as</span>
            <div class="role-grid" role="radiogroup" aria-label="Account role">
              @for (opt of roleOptions; track opt.value) {
                <button type="button" class="role-card"
                        [class.selected]="form.controls.role.value === opt.value"
                        (click)="selectRole(opt.value)"
                        [attr.aria-pressed]="form.controls.role.value === opt.value">
                  <strong>{{ opt.title }}</strong>
                  <span>{{ opt.description }}</span>
                </button>
              }
            </div>
          </div>

          <div class="form-grid">
            <div class="field">
              <label for="reg-name">Full name</label>
              <input id="reg-name" type="text" class="input" formControlName="fullName"
                     autocomplete="name" placeholder="Amira Ben Salah"
                     [class.invalid]="invalid('fullName')">
              @if (invalid('fullName')) {
                <span class="field-error">Enter your full name.</span>
              }
            </div>

            <div class="field">
              <label for="reg-email">Email address</label>
              <input id="reg-email" type="email" class="input" formControlName="email"
                     autocomplete="email" placeholder="you@example.com"
                     [class.invalid]="invalid('email')">
              @if (invalid('email')) {
                <span class="field-error">Enter a valid email address.</span>
              }
            </div>
          </div>

          <div class="form-grid">
            <div class="field">
              <label for="reg-password">Password</label>
              <input id="reg-password" type="password" class="input" formControlName="password"
                     autocomplete="new-password" placeholder="At least 6 characters"
                     [class.invalid]="invalid('password')">
              @if (invalid('password')) {
                <span class="field-error">Password must be at least 6 characters.</span>
              }
            </div>

            <div class="field">
              <label for="reg-phone">Phone (optional)</label>
              <input id="reg-phone" type="tel" class="input" formControlName="phone"
                     autocomplete="tel" placeholder="+216 20 000 000">
            </div>
          </div>

          <div class="field">
            <label for="reg-location">City / neighborhood (optional)</label>
            <input id="reg-location" type="text" class="input" formControlName="location"
                   placeholder="Tunis, Ariana, Sfax...">
          </div>

          @if (isCoordinator()) {
            <section class="assoc-box" aria-labelledby="assoc-section-title">
              <h2 id="assoc-section-title">Association details</h2>
              <div class="notice notice-warning assoc-note">
                <p>
                  Your association profile starts in <strong>PENDING</strong> status and awaits
                  administrator verification before receiving the verified badge.
                </p>
              </div>

              <div class="form-grid">
                <div class="field">
                  <label for="reg-assoc-name">Association name</label>
                  <input id="reg-assoc-name" type="text" class="input" formControlName="associationName"
                         placeholder="Croissant Rouge Tunis"
                         [class.invalid]="invalid('associationName')">
                  @if (invalid('associationName')) {
                    <span class="field-error">Association name is required for coordinators.</span>
                  }
                </div>

                <div class="field">
                  <label for="reg-reg-num">Registration number (optional)</label>
                  <input id="reg-reg-num" type="text" class="input" formControlName="registrationNumber"
                         placeholder="REG-2026-001">
                </div>
              </div>

              <div class="field">
                <label for="reg-assoc-desc">Association description (optional)</label>
                <textarea id="reg-assoc-desc" class="input" formControlName="associationDescription"
                          rows="3" placeholder="Briefly describe your association's mission and coverage area."></textarea>
              </div>
            </section>
          }

          <button type="submit" class="btn btn-primary btn-block" [disabled]="submitting()">
            @if (submitting()) { <span class="spinner"></span> }
            {{ submitting() ? 'Creating account...' : 'Create account' }}
          </button>
        </form>

        <p class="switch-auth muted">
          Already have an account?
          <a routerLink="/login">Sign in</a>
        </p>
      </section>
    </div>
  `,
  styles: [`
    .register-page { display: grid; place-items: start center; }
    .register-card { width: min(740px, 100%); padding: clamp(1.35rem, 3vw, 2.1rem); }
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
    .head h1 { font-size: clamp(1.7rem, 3.5vw, 2.2rem); margin-bottom: .35rem; }
    .head p { margin: 0; }
    .notice-error { margin-bottom: 1.25rem; }
    .role-grid {
      display: grid;
      grid-template-columns: repeat(3, minmax(0, 1fr));
      gap: .75rem;
    }
    .role-card {
      display: grid;
      gap: .3rem;
      padding: .9rem;
      border: 1.5px solid var(--line);
      border-radius: 14px;
      background: var(--bg);
      color: var(--ink);
      text-align: left;
      font: inherit;
      cursor: pointer;
      transition: border-color .15s, background-color .15s, box-shadow .15s;
    }
    .role-card span { font-size: .86rem; color: var(--muted); line-height: 1.35; }
    .role-card:hover { border-color: var(--teal); }
    .role-card.selected {
      border-color: var(--teal);
      background: var(--teal-tint);
      box-shadow: 0 0 0 3px rgba(11, 107, 111, .14);
    }
    .assoc-box {
      padding: 1.25rem;
      margin-bottom: 1.25rem;
      border: 1px solid var(--line);
      border-radius: 14px;
      background: var(--bg);
    }
    .assoc-box h2 { font-size: 1.15rem; margin-bottom: .75rem; }
    .assoc-note { margin-bottom: 1rem; }
    .assoc-box textarea.input { min-height: 96px; }
    .switch-auth { margin: 1.25rem 0 0; text-align: center; }
    .switch-auth a { font-weight: 700; }
    @media (max-width: 680px) { .role-grid { grid-template-columns: 1fr; } }
  `]
})
export class RegisterComponent {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  readonly roleOptions = ROLE_OPTIONS;
  readonly submitting = signal(false);
  readonly error = signal<string | null>(null);

  readonly form = this.fb.nonNullable.group({
    role: ['BENEFICIARY' as Exclude<UserRole, 'ADMIN'>, [Validators.required]],
    fullName: ['', [Validators.required, Validators.maxLength(120)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(160)]],
    password: ['', [Validators.required, Validators.minLength(6), Validators.maxLength(100)]],
    phone: ['', [Validators.maxLength(40)]],
    location: ['', [Validators.maxLength(160)]],
    associationName: ['', [Validators.maxLength(150)]],
    registrationNumber: ['', [Validators.maxLength(80)]],
    associationDescription: ['', [Validators.maxLength(1000)]]
  });

  isCoordinator(): boolean {
    return this.form.controls.role.value === 'COORDINATOR';
  }

  selectRole(role: Exclude<UserRole, 'ADMIN'>): void {
    this.form.controls.role.setValue(role);
    const assocCtrl = this.form.controls.associationName;
    if (role === 'COORDINATOR') {
      assocCtrl.setValidators([Validators.required, Validators.maxLength(150)]);
    } else {
      assocCtrl.setValidators([Validators.maxLength(150)]);
    }
    assocCtrl.updateValueAndValidity();
  }

  invalid(name: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || c.dirty);
  }

  submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.submitting()) return;

    const raw = this.form.getRawValue();
    const payload: RegisterPayload = {
      role: raw.role,
      fullName: raw.fullName.trim(),
      email: raw.email.trim(),
      password: raw.password
    };

    if (raw.phone.trim()) payload.phone = raw.phone.trim();
    if (raw.location.trim()) payload.location = raw.location.trim();

    if (raw.role === 'COORDINATOR') {
      payload.associationName = raw.associationName.trim();
      if (raw.registrationNumber.trim()) {
        payload.registrationNumber = raw.registrationNumber.trim();
      }
      if (raw.associationDescription.trim()) {
        payload.associationDescription = raw.associationDescription.trim();
      }
    }

    this.submitting.set(true);
    this.error.set(null);

    this.auth.register(payload).subscribe({
      next: res => {
        this.submitting.set(false);
        if (res.user.role === 'COORDINATOR') {
          this.toast.info('Account created. Your association awaits administrator verification.');
        } else {
          this.toast.success(`Welcome to ResQLink, ${res.user.fullName}.`);
        }
        void this.router.navigateByUrl(this.auth.roleHomeRoute(res.user.role));
      },
      error: err => {
        this.submitting.set(false);
        this.error.set(describeError(err, 'auth'));
      }
    });
  }
}
