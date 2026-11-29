
import { DatePipe, DecimalPipe } from '@angular/common';
import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';

import {
  AssistanceRequest,
  VolunteerOffer,
  Intervention,
  InterventionStatus,
  RatingSummary
} from '../../core/models';

import { MotionService, MotionSession } from '../../core/motion.service';
import { AuthService } from '../../core/auth.service';
import { OfferApi } from '../../core/offer.service';
import { RequestApi } from '../../core/request.service';
import { InterventionApi } from '../../core/intervention.service';
import { SessionService } from '../../core/session.service';
import { ToastService } from '../../core/toast.service';
import { describeError } from '../../core/api-error';

import { CardSkeletonsComponent } from '../../shared/card-skeleton.component';
import { CategoryIconComponent } from '../../shared/category-icon.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';

interface OfferRow {
  offerId: string;
  requestId: string;
  request: AssistanceRequest | null;
  offer: VolunteerOffer | null;
  intervention: Intervention | null;
}

@Component({
  selector: 'app-my-offers',
  standalone: true,
  imports: [
    RouterLink,
    DatePipe,
    DecimalPipe,
    EmptyStateComponent,
    CardSkeletonsComponent,
    CategoryIconComponent,
    StatusBadgeComponent
  ],
  templateUrl: './my-offers.component.html',
  styleUrl: './my-offers.component.css'
})
export class MyOffersComponent implements OnInit, AfterViewInit, OnDestroy {
  private readonly auth = inject(AuthService);
  private readonly requests = inject(RequestApi);
  private readonly offerApi = inject(OfferApi);
  private readonly interventionApi = inject(InterventionApi);
  private readonly session = inject(SessionService);
  private readonly toast = inject(ToastService);
  private readonly motion = inject(MotionService);
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private motionSession: MotionSession | null = null;

  readonly loading = signal(true);
  readonly rows = signal<OfferRow[]>([]);
  readonly partial = signal(false);
  readonly withdrawing = signal<string | null>(null);
  readonly updatingIntervention = signal<string | null>(null);
  readonly ratingSummary = signal<RatingSummary | null>(null);

  ngOnInit(): void {
    this.load();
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

  load(): void {
    const stored = this.session.offers();
    const user = this.auth.user();
    const volunteerKey = (user?.id ?? this.session.volunteerKey()).trim();
    const volunteerName = (user?.fullName ?? this.session.volunteerName()).trim();
    const normalizedName = volunteerName.toLowerCase();

    this.partial.set(false);

    if (volunteerName) {
      this.interventionApi.getRatingSummary(volunteerName).subscribe({
        next: summary => this.ratingSummary.set(summary),
        error: err => {
          this.ratingSummary.set(null);
          this.partial.set(true);
          this.toast.error(describeError(err, 'offer'));
        }
      });
    } else {
      this.ratingSummary.set(null);
    }

    if (!this.auth.isAuthenticated() && stored.length === 0) {
      this.rows.set([]);
      this.loading.set(false);
      return;
    }

    this.loading.set(true);
    let failed = false;

    const interventions$ = volunteerKey
      ? this.interventionApi.getByVolunteerKey(volunteerKey).pipe(
          catchError(() => {
            failed = true;
            return of([] as Intervention[]);
          })
        )
      : volunteerName
        ? this.interventionApi.getByVolunteer(volunteerName).pipe(
            catchError(() => {
              failed = true;
              return of([] as Intervention[]);
            })
          )
        : of([] as Intervention[]);

    if (this.auth.isAuthenticated()) {
      forkJoin({
        allRequests: this.requests.getAll().pipe(
          catchError(() => {
            failed = true;
            return of([] as AssistanceRequest[]);
          })
        ),
        interventions: interventions$
      }).subscribe(({ allRequests, interventions }) => {
        const reqById = new Map(allRequests.map(r => [r.id, r]));
        const requestIds = [...new Set([
          ...allRequests.map(r => r.id),
          ...stored.map(s => s.requestId),
          ...interventions.map(iv => iv.requestId)
        ])];

        if (requestIds.length === 0) {
          this.rows.set([]);
          this.partial.set(failed);
          this.loading.set(false);
          return;
        }

        const storedIds = new Set(stored.map(s => s.offerId));
        const interventionByOfferId = new Map(interventions.map(iv => [iv.offerId, iv]));

        forkJoin(
          requestIds.map(id =>
            forkJoin({
              id: of(id),
              request: reqById.has(id)
                ? of(reqById.get(id)!)
                : this.requests.getById(id).pipe(catchError(() => { failed = true; return of(null); })),
              offers: this.offerApi.getByRequest(id).pipe(catchError(() => { failed = true; return of([] as VolunteerOffer[]); }))
            })
          )
        ).subscribe(results => {
          const matchedRows: OfferRow[] = [];
          const seenOfferIds = new Set<string>();

          for (const res of results) {
            const mine = res.offers.filter(o =>
              storedIds.has(o.id)
              || (!!volunteerKey && o.volunteerKey === volunteerKey)
              || (!!normalizedName && o.volunteerName.trim().toLowerCase() === normalizedName)
            );
            for (const offer of mine) {
              if (seenOfferIds.has(offer.id)) continue;
              seenOfferIds.add(offer.id);
              matchedRows.push({
                offerId: offer.id,
                requestId: res.id,
                request: res.request,
                offer,
                intervention: interventionByOfferId.get(offer.id) ?? null
              });
            }
          }

          matchedRows.sort((a, b) => (b.offer?.offeredAt ?? '').localeCompare(a.offer?.offeredAt ?? ''));
          this.rows.set(matchedRows);
          this.partial.set(failed);
          this.loading.set(false);
        });
      });
      return;
    }

    const requestIds = [...new Set(stored.map(o => o.requestId))];
    const guard = <T>(value: T | null): T | null => {
      if (value === null) {
        failed = true;
      }
      return value;
    };

    forkJoin(
      requestIds.map(id =>
        forkJoin({
          id: of(id),
          request: this.requests.getById(id).pipe(
            catchError(() => of(null))
          ),
          offers: this.offerApi.getByRequest(id).pipe(
            catchError(() => of(null))
          )
        })
      )
    ).subscribe(results => {
      const byId = new Map(results.map(r => [r.id, r]));

      const baseRows: OfferRow[] = stored.map(s => {
        const result = byId.get(s.requestId);

        return {
          offerId: s.offerId,
          requestId: s.requestId,
          request: guard(result?.request ?? null),
          offer: result?.offers?.find(o => o.id === s.offerId) ?? null,
          intervention: null
        };
      });

      if (!volunteerName) {
        this.rows.set(baseRows);
        this.partial.set(true);
        this.loading.set(false);
        return;
      }

      interventions$.subscribe(interventions => {
        const interventionByOfferId = new Map(
          interventions.map(intervention => [
            intervention.offerId,
            intervention
          ])
        );

        this.rows.set(
          baseRows.map(row => ({
            ...row,
            intervention: interventionByOfferId.get(row.offerId) ?? null
          }))
        );

        this.partial.set(failed);
        this.loading.set(false);
      });
    });
  }

  withdraw(row: OfferRow): void {
    if (!row.offer || row.offer.status !== 'PENDING') {
      return;
    }

    this.withdrawing.set(row.offerId);

    this.offerApi.withdraw(row.offerId).subscribe({
      next: updatedOffer => {
        this.rows.update(rows =>
          rows.map(item =>
            item.offerId === row.offerId
              ? { ...item, offer: updatedOffer }
              : item
          )
        );

        this.withdrawing.set(null);
      },
      error: () => {
        this.withdrawing.set(null);
      }
    });
  }

  updateInterventionStatus(
    row: OfferRow,
    status: InterventionStatus
  ): void {
    if (!row.intervention || this.updatingIntervention()) {
      return;
    }

    const interventionId = row.intervention.id;

    this.updatingIntervention.set(interventionId);

    this.interventionApi.updateStatus(
      interventionId,
      status,
      this.session.volunteerName().trim()
    ).subscribe({
      next: updatedIntervention => {
        this.rows.update(rows =>
          rows.map(item =>
            item.offerId === row.offerId
              ? { ...item, intervention: updatedIntervention }
              : item
          )
        );

        this.updatingIntervention.set(null);
      },
      error: err => {
        this.updatingIntervention.set(null);
        this.toast.error(describeError(err, 'offer'));
      }
    });
  }

  message(row: OfferRow): string {
    switch (row.offer?.status) {
      case 'ACCEPTED':
        return 'You were chosen for this request. Thank you for helping.';
      case 'REJECTED':
        return 'Another volunteer was chosen.';
      case 'PENDING':
        return 'Waiting for the beneficiary to choose.';
      case 'WITHDRAWN':
        return 'You withdrew your offer.';
      default:
        return 'The status of this offer is unavailable right now.';
    }
  }
}
