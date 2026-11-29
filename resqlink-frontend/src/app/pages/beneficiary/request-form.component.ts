import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { describeError } from '../../core/api-error';
import { todayIso } from '../../core/date-utils';
import { CATEGORIES, RequestPayload } from '../../core/models';
import { MotionService, MotionSession } from '../../core/motion.service';
import { RequestApi } from '../../core/request.service';
import { SessionService } from '../../core/session.service';
import { ToastService } from '../../core/toast.service';
import { CategoryIconComponent } from '../../shared/category-icon.component';

@Component({
  selector: 'app-request-form',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, CategoryIconComponent],
  templateUrl: './request-form.component.html',
  styleUrl: './request-form.component.css'
})
export class RequestFormComponent implements OnInit, AfterViewInit, OnDestroy {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(RequestApi);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly session = inject(SessionService);
  private readonly toast = inject(ToastService);
  private readonly motion = inject(MotionService);
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private motionSession: MotionSession | null = null;

  readonly categories = CATEGORIES;
  readonly minDate = todayIso();

  readonly id = this.route.snapshot.paramMap.get('id');
  readonly editing = !!this.id;
  readonly associationMode = this.router.url.startsWith('/association/');
  readonly loading = signal(this.editing);
  readonly saving = signal(false);
  readonly loadError = signal<string | null>(null);

  readonly form = this.fb.nonNullable.group({
    category: ['' as RequestPayload['category'] | '', [Validators.required]],
    title: ['', [Validators.required, Validators.maxLength(150)]],
    description: ['', [Validators.required, Validators.maxLength(2000)]],
    location: ['', [Validators.required, Validators.maxLength(255)]],
    preferredDate: ['', [Validators.required]]
  });

  get backLink(): string[] {
    if (this.associationMode) return ['/association/requests'];
    return this.editing && this.id
      ? ['/beneficiary/requests', this.id]
      : ['/beneficiary/requests'];
  }

  ngOnInit(): void {
    if (this.associationMode && !this.session.associationName().trim()) {
      this.loadError.set('Set your association name before creating requests.');
      this.loading.set(false);
      return;
    }
    if (!this.id) return;
    this.api.getById(this.id).subscribe({
      next: r => {
        if (r.status !== 'OPEN') {
          this.loadError.set('Only open requests can be edited.');
        } else {
          this.form.patchValue({
            category: r.category, title: r.title, description: r.description,
            location: r.location, preferredDate: r.preferredDate
          });
        }
        this.loading.set(false);
      },
      error: err => {
        this.loadError.set(describeError(err, 'request'));
        this.loading.set(false);
      }
    });
  }

  ngAfterViewInit(): void {
    this.motionSession = this.motion.createSession(
      this.host.nativeElement,
      ({ gsap, mm }) => {
        mm.add('(prefers-reduced-motion: no-preference)', () => {
          gsap.from(['.back', '.page-head'], {
            y: 12,
            opacity: 0,
            duration: 0.36,
            stagger: 0.05,
            ease: 'power3.out',
            clearProps: 'transform,opacity'
          });
        });
      },
      { smoothScroll: false }
    );
  }

  ngOnDestroy(): void {
    this.motionSession?.destroy();
    this.motionSession = null;
  }

  invalid(name: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || c.dirty);
  }

  dateInPast(): boolean {
    const v = this.form.controls.preferredDate.value;
    return !!v && v < this.minDate;
  }

  length(name: 'title' | 'description'): number {
    return this.form.controls[name].value.length;
  }

  pick(value: RequestPayload['category']): void {
    this.form.controls.category.setValue(value);
    this.form.controls.category.markAsTouched();
  }

  submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.dateInPast()) return;

    const v = this.form.getRawValue();
    const payload: RequestPayload = {
      category: v.category as RequestPayload['category'],
      title: v.title.trim(),
      description: v.description.trim(),
      location: v.location.trim(),
      preferredDate: v.preferredDate,
      ...(this.associationMode ? {
        associationId: this.session.getOrCreateAssociationId(),
        associationName: this.session.associationName().trim()
      } : {
        beneficiaryKey: this.session.getOrCreateBeneficiaryKey()
      })
    };

    this.saving.set(true);
    const call = this.id ? this.api.update(this.id, payload) : this.api.create(payload);
    call.subscribe({
      next: saved => {
        this.session.rememberRequest(saved.id);
        this.toast.success(this.editing ? 'Request updated.' : 'Request published.');
        this.router.navigate(this.associationMode
          ? ['/association/requests']
          : ['/beneficiary/requests', saved.id]);
      },
      error: err => {
        this.saving.set(false);
        this.toast.error(describeError(err, 'request'));
      }
    });
  }
}
