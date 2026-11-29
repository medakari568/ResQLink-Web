import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { describeError } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { AssistanceRequest, VolunteerOffer } from '../../core/models';
import { MotionService, MotionSession } from '../../core/motion.service';
import { OfferApi } from '../../core/offer.service';
import { RequestApi } from '../../core/request.service';
import { SessionService } from '../../core/session.service';
import { ToastService } from '../../core/toast.service';
import { ReportModalComponent } from '../../shared/report-modal.component';
import { RequestSummaryComponent } from '../../shared/request-summary.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';

@Component({
  selector: 'app-volunteer-request-detail',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, RequestSummaryComponent, StatusBadgeComponent, ReportModalComponent],
  templateUrl: './request-detail.component.html',
  styleUrl: './request-detail.component.css'
})
export class VolunteerRequestDetailComponent implements OnInit, AfterViewInit, OnDestroy {
  private readonly route = inject(ActivatedRoute);
  private readonly fb = inject(FormBuilder);
  readonly auth = inject(AuthService);
  private readonly requests = inject(RequestApi);
  private readonly offerApi = inject(OfferApi);
  private readonly session = inject(SessionService);
  private readonly toast = inject(ToastService);
  private readonly motion = inject(MotionService);
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private motionSession: MotionSession | null = null;

  readonly id = this.route.snapshot.paramMap.get('id')!;

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly request = signal<AssistanceRequest | null>(null);
  readonly offers = signal<VolunteerOffer[]>([]);
  readonly sending = signal(false);
  readonly reportOpen = signal(false);

  readonly form = this.fb.nonNullable.group({
    volunteerName: [this.session.volunteerName(), [Validators.required, Validators.maxLength(100)]]
  });

  /** The latest offer this volunteer/device made on this request, prioritizing active/final offers over withdrawn ones. */
  readonly myOffer = computed(() => {
    const mineIds = new Set(
      this.session.offers()
        .filter(o => o.requestId === this.id)
        .map(o => o.offerId)
    );
    const user = this.auth.user();
    const myKey = (user?.id ?? this.session.volunteerKey()).trim();
    const myName = this.normalize(user?.fullName ?? this.session.volunteerName());

    const matching = this.offers().filter(o =>
      mineIds.has(o.id)
      || (!!myKey && o.volunteerKey === myKey)
      || (this.auth.isAuthenticated() && !!myName && this.normalize(o.volunteerName) === myName)
    );
    return matching.find(o => o.status !== 'WITHDRAWN') ?? matching[0] ?? null;
  });

  readonly activeOffersCount = computed(() =>
    this.offers().filter(o => o.status !== 'WITHDRAWN').length
  );

  readonly nameTaken = computed(() => {
    const typed = this.normalize(this.form.controls.volunteerName.value);
    return !!typed && this.offers().some(o =>
      o.status !== 'WITHDRAWN' && this.normalize(o.volunteerName) === typed
    );
  });

  ngOnInit(): void { this.load(); }

  ngAfterViewInit(): void {
    this.motionSession = this.motion.createSession(
      this.host.nativeElement,
      ({ gsap, mm }) => {
        mm.add('(prefers-reduced-motion: no-preference)', () => {
          gsap.from('.back', { y: 10, opacity: 0, duration: 0.3, ease: 'power3.out', clearProps: 'transform,opacity' });
        });
      },
      { smoothScroll: false }
    );
  }

  ngOnDestroy(): void {
    this.motionSession?.destroy();
    this.motionSession = null;
  }

  private normalize(v: string | null): string { return (v ?? '').trim().toLowerCase(); }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    forkJoin({
      request: this.requests.getById(this.id),
      offers: this.offerApi.getByRequest(this.id).pipe(catchError(() => of([] as VolunteerOffer[])))
    }).subscribe({
      next: ({ request, offers }) => {
        this.request.set(request);
        this.offers.set(offers);
        this.loading.set(false);
      },
      error: err => {
        this.error.set(describeError(err, 'request'));
        this.loading.set(false);
      }
    });
  }

  get nameInvalid(): boolean {
    const c = this.form.controls.volunteerName;
    return c.invalid && (c.touched || c.dirty);
  }

  submit(): void {
    this.form.markAllAsTouched();
    const name = this.form.controls.volunteerName.value.trim();
    if (this.form.invalid || !name || this.nameTaken()) return;

    this.sending.set(true);
    const volunteerKey = this.session.getOrCreateVolunteerKey();
    this.offerApi.create(this.id, name, volunteerKey).subscribe({
      next: offer => {
        this.session.setVolunteerName(name);
        this.session.rememberOffer({ offerId: offer.id, requestId: this.id });
        this.offers.update(list => [...list, offer]);
        this.sending.set(false);
        this.toast.success('Your offer was sent.');
      },
      error: err => {
        this.sending.set(false);
        this.toast.error(describeError(err, 'offer'));
      }
    });
  }
}
