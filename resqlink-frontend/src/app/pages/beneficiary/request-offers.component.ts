import { DatePipe } from '@angular/common';
import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';

import { describeError } from '../../core/api-error';
import {
  AssistanceRequest,
  Intervention,
  VolunteerOffer
} from '../../core/models';
import { InterventionApi } from '../../core/intervention.service';
import { MotionService, MotionSession } from '../../core/motion.service';
import { OfferApi } from '../../core/offer.service';
import { RequestApi } from '../../core/request.service';
import { SessionService } from '../../core/session.service';
import { ToastService } from '../../core/toast.service';
import { ConfirmDialogComponent } from '../../shared/confirm-dialog.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { RequestSummaryComponent } from '../../shared/request-summary.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';

@Component({
  selector: 'app-request-offers',
  standalone: true,
  imports: [
    RouterLink,
    FormsModule,
    DatePipe,
    RequestSummaryComponent,
    StatusBadgeComponent,
    EmptyStateComponent,
    ConfirmDialogComponent
  ],
  templateUrl: './request-offers.component.html',
  styleUrl: './request-offers.component.css'
})
export class RequestOffersComponent implements OnInit, AfterViewInit, OnDestroy {
  private readonly route = inject(ActivatedRoute);
  private readonly requests = inject(RequestApi);
  private readonly offerApi = inject(OfferApi);
  private readonly interventionApi = inject(InterventionApi);
  readonly session = inject(SessionService);
  private readonly toast = inject(ToastService);
  private readonly motion = inject(MotionService);
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private motionSession: MotionSession | null = null;

  readonly id = this.route.snapshot.paramMap.get('id')!;
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly request = signal<AssistanceRequest | null>(null);
  readonly offers = signal<VolunteerOffer[] | null>(null);
  readonly offersError = signal<string | null>(null);
  readonly intervention = signal<Intervention | null>(null);
  readonly interventionError = signal<string | null>(null);
  readonly interventionLoading = signal(false);
  readonly confirmingHelp = signal(false);
  readonly toChoose = signal<VolunteerOffer | null>(null);
  readonly choosing = signal(false);
  readonly confirmCancel = signal(false);
  readonly cancelling = signal(false);
  ratingValue = 5;
  ratingComment = '';

  readonly sortedOffers = computed(() =>
    [...(this.offers() ?? [])].sort(
      (a, b) => (a.offeredAt ?? '').localeCompare(b.offeredAt ?? '')
    )
  );
  readonly accepted = computed(() =>
    this.sortedOffers().find(offer => offer.status === 'ACCEPTED') ?? null
  );
  readonly isOpen = computed(() => this.request()?.status === 'OPEN');

  ngOnInit(): void {
    this.load();
  }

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

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.intervention.set(null);
    this.interventionError.set(null);
    forkJoin({
      request: this.requests.getById(this.id),
      offers: this.offerApi.getByRequest(this.id).pipe(
        catchError(err => {
          this.offersError.set(describeError(err, 'offer'));
          return of(null);
        })
      )
    }).subscribe({
      next: ({ request, offers }) => {
        this.request.set(request);
        this.offers.set(offers);
        if (offers) this.offersError.set(null);
        this.loading.set(false);
        if (request.status === 'ASSIGNED'
            || request.status === 'IN_PROGRESS'
            || request.status === 'COMPLETED') {
          this.loadIntervention();
        }
      },
      error: err => {
        this.error.set(describeError(err, 'request'));
        this.loading.set(false);
      }
    });
  }

  loadIntervention(): void {
    this.interventionLoading.set(true);
    this.interventionError.set(null);
    this.interventionApi.getByRequest(this.id).subscribe({
      next: interventions => {
        const selected = this.accepted();
        this.intervention.set(selected
          ? interventions.find(item => item.offerId === selected.id) ?? null
          : null);
        this.interventionLoading.set(false);
      },
      error: err => {
        this.interventionError.set(describeError(err, 'offer'));
        this.interventionLoading.set(false);
      }
    });
  }

  confirmHelp(): void {
    const intervention = this.intervention();
    if (!intervention
        || intervention.status !== 'COMPLETED'
        || intervention.beneficiaryConfirmed
        || this.confirmingHelp()) return;

    this.confirmingHelp.set(true);
    this.interventionApi.confirmHelp(
      intervention.id,
      this.ratingValue,
      this.ratingComment.trim()
    ).subscribe({
      next: updated => {
        this.intervention.set(updated);
        this.confirmingHelp.set(false);
        this.toast.success('Help confirmed. Thank you for rating your volunteer.');
      },
      error: err => {
        this.confirmingHelp.set(false);
        this.toast.error(describeError(err, 'offer'));
        if (err?.status === 409) this.loadIntervention();
      }
    });
  }

  initial(name: string | null): string {
    return (name?.trim()[0] ?? '?').toUpperCase();
  }

  choose(): void {
    const offer = this.toChoose();
    if (!offer) return;
    this.choosing.set(true);
    this.offerApi.accept(offer.id).subscribe({
      next: () => {
        this.choosing.set(false);
        this.toChoose.set(null);
        this.toast.success(`${offer.volunteerName} is now your volunteer.`);
        this.load();
      },
      error: err => {
        this.choosing.set(false);
        this.toChoose.set(null);
        this.toast.error(err?.status === 0
          ? describeError(err, 'offer')
          : 'This volunteer could not be selected. The request may already be assigned or cancelled.');
        this.load();
      }
    });
  }

  cancelRequest(): void {
    this.cancelling.set(true);
    this.requests.cancel(this.id).subscribe({
      next: updated => {
        this.request.set(updated);
        this.cancelling.set(false);
        this.confirmCancel.set(false);
        this.toast.success('Request cancelled.');
      },
      error: err => {
        this.cancelling.set(false);
        this.confirmCancel.set(false);
        this.toast.error(describeError(err, 'request'));
        this.load();
      }
    });
  }
}
