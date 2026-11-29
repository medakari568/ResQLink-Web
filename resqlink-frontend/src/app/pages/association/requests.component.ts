import { DatePipe } from '@angular/common';
import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { describeError } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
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
import { StatusBadgeComponent } from '../../shared/status-badge.component';

interface AssociationRequestRow {
  request: AssistanceRequest;
  offers: VolunteerOffer[];
  intervention: Intervention | null;
}

type RequestFilter = 'ALL' | 'OPEN' | 'ACTIVE' | 'COMPLETED';

@Component({
  selector: 'app-association-requests',
  standalone: true,
  imports: [
    DatePipe,
    FormsModule,
    RouterLink,
    ConfirmDialogComponent,
    EmptyStateComponent,
    StatusBadgeComponent
  ],
  templateUrl: './requests.component.html',
  styleUrl: './requests.component.css'
})
export class AssociationRequestsComponent implements OnInit, AfterViewInit, OnDestroy {
  readonly auth = inject(AuthService);
  private readonly requestApi = inject(RequestApi);
  private readonly offerApi = inject(OfferApi);
  private readonly interventionApi = inject(InterventionApi);
  private readonly session = inject(SessionService);
  private readonly toast = inject(ToastService);
  private readonly motion = inject(MotionService);
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private motionSession: MotionSession | null = null;

  readonly isPendingVerification = computed(() =>
    this.auth.user()?.role === 'COORDINATOR'
    && this.auth.user()?.associationVerificationStatus !== 'APPROVED'
  );

  readonly associationId = this.session.getOrCreateAssociationId();
  readonly associationName = signal(this.session.associationName());
  readonly nameDraft = signal(this.session.associationName());
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly rows = signal<AssociationRequestRow[]>([]);
  readonly busyOffer = signal<string | null>(null);
  readonly deleting = signal(false);
  readonly requestToDelete = signal<AssistanceRequest | null>(null);
  readonly statusFilter = signal<RequestFilter>('ALL');

  readonly openCount = computed(() => this.rows().filter(r => r.request.status === 'OPEN').length);
  readonly activeCount = computed(() =>
    this.rows().filter(r => r.request.status === 'ASSIGNED' || r.request.status === 'IN_PROGRESS').length
  );
  readonly completedCount = computed(() => this.rows().filter(r => r.request.status === 'COMPLETED').length);
  readonly filteredRows = computed(() => {
    const f = this.statusFilter();
    const list = this.rows();
    if (f === 'ALL') return list;
    if (f === 'OPEN') return list.filter(r => r.request.status === 'OPEN');
    if (f === 'ACTIVE') return list.filter(r => r.request.status === 'ASSIGNED' || r.request.status === 'IN_PROGRESS');
    return list.filter(r => r.request.status === 'COMPLETED');
  });

  initial(name: string): string {
    return (name?.trim()[0] ?? '?').toUpperCase();
  }

  ngOnInit(): void {
    if (this.associationName().trim()) this.load();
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

  saveAssociation(): void {
    const name = this.nameDraft().trim();
    if (!name) return;
    this.session.setAssociationName(name);
    this.associationName.set(name);
    this.load();
  }

  load(): void {
    if (!this.associationName().trim()) return;
    this.loading.set(true);
    this.error.set(null);
    this.requestApi.getByAssociation(this.associationId).subscribe({
      next: requests => {
        if (requests.length === 0) {
          this.rows.set([]);
          this.loading.set(false);
          return;
        }
        forkJoin(requests.map(request => forkJoin({
          offers: this.offerApi.getByRequest(request.id).pipe(
            catchError(() => of([] as VolunteerOffer[]))
          ),
          interventions: ['ASSIGNED', 'IN_PROGRESS', 'COMPLETED'].includes(request.status)
            ? this.interventionApi.getByRequest(request.id).pipe(
                catchError(() => of([] as Intervention[]))
              )
            : of([] as Intervention[])
        }))).subscribe({
          next: rows => {
            this.rows.set(requests.map((request, index) => ({
              request,
              offers: rows[index].offers,
              intervention: rows[index].interventions[0] ?? null
            })));
            this.loading.set(false);
          },
          error: err => {
            this.error.set(describeError(err, 'offer'));
            this.loading.set(false);
          }
        });
      },
      error: err => {
        this.error.set(describeError(err, 'request'));
        this.loading.set(false);
      }
    });
  }

  assign(offer: VolunteerOffer): void {
    this.busyOffer.set(offer.id);
    this.offerApi.accept(offer.id, this.associationId).subscribe({
      next: () => {
        this.busyOffer.set(null);
        this.toast.success(`${offer.volunteerName} was assigned to the intervention.`);
        this.load();
      },
      error: err => {
        this.busyOffer.set(null);
        this.toast.error(describeError(err, 'offer'));
      }
    });
  }

  deleteRequest(): void {
    const request = this.requestToDelete();
    if (!request) return;
    this.deleting.set(true);
    this.requestApi.delete(request.id, this.associationId).subscribe({
      next: () => {
        this.rows.update(rows => rows.filter(row => row.request.id !== request.id));
        this.requestToDelete.set(null);
        this.deleting.set(false);
        this.toast.success('Association request deleted.');
      },
      error: err => {
        this.requestToDelete.set(null);
        this.deleting.set(false);
        this.toast.error(describeError(err, 'request'));
      }
    });
  }
}
