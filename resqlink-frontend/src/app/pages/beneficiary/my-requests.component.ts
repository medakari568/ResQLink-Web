import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { describeError } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { AssistanceRequest } from '../../core/models';
import { MotionService, MotionSession } from '../../core/motion.service';
import { OfferApi } from '../../core/offer.service';
import { RequestApi } from '../../core/request.service';
import { SessionService } from '../../core/session.service';
import { ToastService } from '../../core/toast.service';
import { CardSkeletonsComponent } from '../../shared/card-skeleton.component';
import { ConfirmDialogComponent } from '../../shared/confirm-dialog.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { RequestCardComponent } from '../../shared/request-card.component';

@Component({
  selector: 'app-my-requests',
  standalone: true,
  imports: [RouterLink, FormsModule, RequestCardComponent, EmptyStateComponent, CardSkeletonsComponent, ConfirmDialogComponent],
  templateUrl: './my-requests.component.html',
  styleUrl: './my-requests.component.css'
})
export class MyRequestsComponent implements OnInit, AfterViewInit, OnDestroy {
  private readonly auth = inject(AuthService);
  private readonly requests = inject(RequestApi);
  private readonly offers = inject(OfferApi);
  private readonly session = inject(SessionService);
  private readonly toast = inject(ToastService);
  private readonly motion = inject(MotionService);
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private motionSession: MotionSession | null = null;

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly items = signal<AssistanceRequest[]>([]);
  readonly offerCounts = signal<Record<string, number>>({});

  readonly toCancel = signal<AssistanceRequest | null>(null);
  readonly cancelling = signal(false);

  trackId = '';
  readonly tracking = signal(false);

  readonly open = computed(() => this.items().filter(r => r.status === 'OPEN').length);
  readonly assigned = computed(() => this.items().filter(r => r.status === 'ASSIGNED').length);
  readonly cancelled = computed(() => this.items().filter(r => r.status === 'CANCELLED').length);

  ngOnInit(): void { this.load(); }

  ngAfterViewInit(): void {
    this.motionSession = this.motion.createSession(
      this.host.nativeElement,
      ({ gsap, mm }) => {
        mm.add('(prefers-reduced-motion: no-preference)', () => {
          gsap.from(['.page-head', '.track'], {
            y: 14,
            opacity: 0,
            duration: 0.38,
            stagger: 0.08,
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

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    const ids = this.session.requestIds();
    const isSignedIn = !!this.auth.user();

    if (!isSignedIn && ids.length === 0) {
      this.items.set([]);
      this.loading.set(false);
      return;
    }

    if (isSignedIn) {
      forkJoin({
        mine: this.requests.getMine(),
        all: ids.length > 0 ? this.requests.getAll().pipe(catchError(() => of([] as AssistanceRequest[]))) : of([] as AssistanceRequest[])
      }).subscribe({
        next: ({ mine, all }) => {
          const mapById = new Map<string, AssistanceRequest>();
          for (const r of all) {
            if (ids.includes(r.id)) mapById.set(r.id, r);
          }
          for (const r of mine) {
            mapById.set(r.id, r);
            this.session.rememberRequest(r.id);
          }
          const combined = Array.from(mapById.values())
            .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
          this.items.set(combined);
          this.loading.set(false);
          this.loadOfferCounts(combined);
        },
        error: err => {
          this.error.set(describeError(err, 'request'));
          this.loading.set(false);
        }
      });
      return;
    }

    this.requests.getAll().subscribe({
      next: all => {
        const mine = all
          .filter(r => ids.includes(r.id))
          .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
        this.items.set(mine);
        this.loading.set(false);
        this.loadOfferCounts(mine);
      },
      error: err => {
        this.error.set(describeError(err, 'request'));
        this.loading.set(false);
      }
    });
  }

  private loadOfferCounts(list: AssistanceRequest[]): void {
    const open = list.filter(r => r.status === 'OPEN');
    if (open.length === 0) { this.offerCounts.set({}); return; }
    forkJoin(open.map(r => this.offers.getByRequest(r.id).pipe(catchError(() => of(null))))).subscribe(results => {
      const counts: Record<string, number> = {};
      open.forEach((r, i) => { if (results[i]) counts[r.id] = results[i]!.length; });
      this.offerCounts.set(counts);
    });
  }

  countLabel(id: string): string | null {
    const n = this.offerCounts()[id];
    if (n === undefined) return null;
    return n === 0 ? 'No offers yet' : n === 1 ? '1 offer' : `${n} offers`;
  }

  askCancel(r: AssistanceRequest): void { this.toCancel.set(r); }

  confirmCancel(): void {
    const r = this.toCancel();
    if (!r) return;
    this.cancelling.set(true);
    this.requests.cancel(r.id).subscribe({
      next: updated => {
        this.items.update(list => list.map(x => (x.id === updated.id ? updated : x)));
        this.toCancel.set(null);
        this.cancelling.set(false);
        this.toast.success('Request cancelled.');
      },
      error: err => {
        this.cancelling.set(false);
        this.toCancel.set(null);
        this.toast.error(err?.status === 400
          ? 'Only open requests can be cancelled. Refresh the list.'
          : describeError(err, 'request'));
        this.load();
      }
    });
  }

  addById(): void {
    const id = this.trackId.trim();
    if (!id) return;
    this.tracking.set(true);
    this.requests.getById(id).subscribe({
      next: r => {
        this.session.rememberRequest(r.id);
        this.trackId = '';
        this.tracking.set(false);
        this.toast.success('Request added to your list.');
        this.load();
      },
      error: err => {
        this.tracking.set(false);
        this.toast.error(err?.status === 400 || err?.status === 404
          ? 'No request found with this ID.'
          : describeError(err, 'request'));
      }
    });
  }
}
