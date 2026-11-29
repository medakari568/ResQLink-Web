import { AfterViewInit, Component, ElementRef, OnDestroy, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { describeError } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { RegisterPayload, UserRole } from '../../core/models';
import { MotionService, MotionSession } from '../../core/motion.service';
import { ToastService } from '../../core/toast.service';
import { EditorialSvgComponent } from '../../shared/editorial-svg.component';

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
  imports: [ReactiveFormsModule, RouterLink, EditorialSvgComponent],
  template: `
    <div class="auth-stage">
      <div class="auth-shell">
        <aside class="auth-brand" aria-label="Join ResQLink community">
          <div class="brand-copy">
            <span class="brand-pill anim-brand">Neighbor-to-Neighbor Mutual Aid</span>
            <h2 class="anim-brand">Start showing up for your neighborhood.</h2>
            <p class="brand-lead anim-brand">
              Whether you need a hand, can spare an hour, or coordinate a local association, every account strengthens the circle.
            </p>
          </div>

          <div class="brand-art anim-brand">
            <app-editorial-svg kind="paper-plane" class="brand-plane" aria-hidden="true" />
            <img src="illustrations/hero-community.png"
                 alt="Neighbors coming together to share mutual aid"
                 class="brand-img" />
          </div>
        </aside>

        <section class="auth-panel" aria-labelledby="register-title">
          <div class="auth-head anim-form">
            <span class="eyebrow">Join ResQLink</span>
            <h1 id="register-title">Create your account</h1>
            <p class="muted">Choose how you participate in the community.</p>
          </div>

          @if (error()) {
            <div class="notice notice-error" role="alert">
              <p>{{ error() }}</p>
            </div>
          }

          <form [formGroup]="form" (ngSubmit)="submit()" novalidate class="anim-form">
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
                <input id="reg-name" type="text" class="input pill-input" formControlName="fullName"
                       autocomplete="name" placeholder="Amira Ben Salah"
                       [class.invalid]="invalid('fullName')">
                @if (invalid('fullName')) {
                  <span class="field-error">Enter your full name.</span>
                }
              </div>

              <div class="field">
                <label for="reg-email">Email address</label>
                <input id="reg-email" type="email" class="input pill-input" formControlName="email"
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
                <input id="reg-password" type="password" class="input pill-input" formControlName="password"
                       autocomplete="new-password" placeholder="At least 6 characters"
                       [class.invalid]="invalid('password')">
                @if (invalid('password')) {
                  <span class="field-error">Password must be at least 6 characters.</span>
                }
              </div>

              <div class="field">
                <label for="reg-phone">Phone (optional)</label>
                <input id="reg-phone" type="tel" class="input pill-input" formControlName="phone"
                       autocomplete="tel" placeholder="+216 20 000 000">
              </div>
            </div>

            <div class="field">
              <label for="reg-location">City / neighborhood (optional)</label>
              <input id="reg-location" type="text" class="input pill-input" formControlName="location"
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
                    <input id="reg-assoc-name" type="text" class="input pill-input" formControlName="associationName"
                           placeholder="Croissant Rouge Tunis"
                           [class.invalid]="invalid('associationName')">
                    @if (invalid('associationName')) {
                      <span class="field-error">Association name is required for coordinators.</span>
                    }
                  </div>

                  <div class="field">
                    <label for="reg-reg-num">Registration number (optional)</label>
                    <input id="reg-reg-num" type="text" class="input pill-input" formControlName="registrationNumber"
                           placeholder="REG-2026-001">
                  </div>
                </div>

                <div class="field last-field">
                  <label for="reg-assoc-desc">Association description (optional)</label>
                  <textarea id="reg-assoc-desc" class="input soft-textarea" formControlName="associationDescription"
                            rows="3" placeholder="Briefly describe your association's mission and coverage area."></textarea>
                </div>
              </section>
            }

            <button type="submit" class="btn btn-primary btn-lg btn-block" [disabled]="submitting()">
              @if (submitting()) { <span class="spinner"></span> }
              {{ submitting() ? 'Creating account...' : 'Create account' }}
            </button>
          </form>

          <p class="switch-auth muted anim-form">
            Already have an account?
            <a routerLink="/login">Sign in</a>
          </p>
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
      width: min(1140px, 100%);
      display: grid;
      grid-template-columns: minmax(0, 0.78fr) minmax(0, 1.22fr);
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
      padding: clamp(2rem, 3.5vw, 3rem) clamp(2rem, 4vw, 3.4rem) clamp(1.5rem, 2.8vw, 2.25rem) clamp(1.75rem, 3vw, 2.5rem);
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
      font-size: clamp(1.7rem, 2.6vw, 2.25rem);
      line-height: 1.08;
      margin: 0 0 0.75rem;
      text-shadow: 0 2px 14px rgba(19, 36, 46, 0.18);
    }
    .brand-lead {
      margin: 0;
      color: rgba(251, 246, 241, 0.92);
      font-size: 0.95rem;
      line-height: 1.55;
      max-width: 32ch;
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
      right: 4px;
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
      padding: clamp(1.85rem, 3.6vw, 2.9rem) clamp(1.5rem, 3.8vw, 3rem);
      box-shadow: -16px 0 34px -22px rgba(19, 36, 46, 0.28);
    }
    .auth-head { margin-bottom: 1.35rem; }
    .eyebrow {
      display: inline-block;
      margin-bottom: 0.35rem;
      font-size: 0.78rem;
      font-weight: 700;
      letter-spacing: 0.08em;
      text-transform: uppercase;
      color: var(--teal);
    }
    .auth-head h1 { font-size: clamp(1.75rem, 3vw, 2.2rem); margin-bottom: 0.35rem; }
    .auth-head p { margin: 0; font-size: 0.95rem; }
    .notice-error { margin-bottom: 1.25rem; }
    .pill-input {
      border-radius: 999px;
      min-height: 48px;
      padding: 0.7rem 1.15rem;
      background: var(--bg);
      border-color: var(--line);
    }
    .pill-input:focus { background: var(--surface); }
    .soft-textarea {
      border-radius: 18px;
      min-height: 96px;
      background: var(--surface);
      border-color: var(--line);
    }
    .role-grid {
      display: grid;
      grid-template-columns: repeat(3, minmax(0, 1fr));
      gap: 0.7rem;
    }
    .role-card {
      display: grid;
      align-content: start;
      gap: 0.28rem;
      padding: 0.85rem 0.9rem;
      border: 1.5px solid var(--line);
      border-radius: 18px;
      background: var(--bg);
      color: var(--ink);
      text-align: left;
      font: inherit;
      cursor: pointer;
      transition: border-color 0.2s, background-color 0.2s, box-shadow 0.2s, transform 0.2s var(--ease-editorial);
    }
    .role-card strong { font-family: var(--font-display); font-size: 0.96rem; line-height: 1.2; }
    .role-card span { font-size: 0.82rem; color: var(--muted); line-height: 1.35; }
    .role-card:hover { border-color: var(--teal); transform: translateY(-1px); }
    .role-card.selected {
      border-color: var(--teal);
      background: var(--teal-tint);
      box-shadow: 0 0 0 3px rgba(22, 116, 125, 0.16);
    }
    .assoc-box {
      padding: 1.2rem;
      margin-bottom: 1.25rem;
      border: 1px solid var(--line);
      border-radius: 20px;
      background: var(--bg);
    }
    .assoc-box h2 { font-size: 1.1rem; margin-bottom: 0.75rem; }
    .assoc-note { margin-bottom: 1rem; font-size: 0.9rem; }
    .assoc-box .pill-input { background: var(--surface); }
    .last-field { margin-bottom: 0; }
    .switch-auth { margin: 1.25rem 0 0; text-align: center; font-size: 0.95rem; }
    .switch-auth a { font-weight: 700; color: var(--teal); text-decoration: none; }
    .switch-auth a:hover { text-decoration: underline; }
    @media (max-width: 960px) {
      .auth-shell { grid-template-columns: 1fr; border-radius: 26px; }
      .auth-brand { padding: 1.85rem 1.5rem 2.3rem; gap: 1rem; }
      .brand-img { width: min(230px, 75%); }
      .auth-panel {
        margin-left: 0;
        margin-top: -22px;
        border-radius: 26px 26px 0 0;
        box-shadow: 0 -14px 30px -20px rgba(19, 36, 46, 0.22);
        padding: 1.85rem 1.35rem 2.1rem;
      }
    }
    @media (max-width: 680px) { .role-grid { grid-template-columns: 1fr; } }
  `]
})
export class RegisterComponent implements AfterViewInit, OnDestroy {
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private readonly motion = inject(MotionService);
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  private motionSession?: MotionSession;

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
