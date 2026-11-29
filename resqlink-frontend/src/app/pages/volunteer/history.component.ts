import { DatePipe } from '@angular/common';
import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { describeError } from '../../core/api-error';
import { AssistanceRequest, Intervention } from '../../core/models';
import { InterventionApi } from '../../core/intervention.service';
import { MotionService, MotionSession } from '../../core/motion.service';
import { RequestApi } from '../../core/request.service';
import { SessionService } from '../../core/session.service';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';

interface HistoryRow {
  intervention: Intervention;
  request: AssistanceRequest | null;
}

@Component({
  selector: 'app-volunteer-history',
  standalone: true,
  imports: [DatePipe, RouterLink, EmptyStateComponent, StatusBadgeComponent],
  template: `
    <div class="container page">
      <div class="page-head">
        <div>
          <span class="eyebrow">Volunteer record</span>
          <h1>Intervention history</h1>
          <p class="muted">Interventions associated with this volunteer on this device.</p>
        </div>
        <a routerLink="/volunteer/offers" class="btn btn-outline btn-sm">My offers</a>
      </div>
      @if (loading()) {
        <div class="card card-pad" aria-busy="true">
          <div class="skeleton s1"></div>
          <div class="skeleton s2"></div>
          <div class="skeleton s3"></div>
        </div>
      } @else if (error()) {
        <div class="notice notice-error" role="alert">
          <p>{{ error() }}</p>
          <button type="button" class="btn btn-outline btn-sm retry" (click)="load()">Retry</button>
        </div>
      } @else if (rows().length === 0) {
        <app-empty-state title="No intervention history yet"
                         text="Accepted offers and their progress will appear here.">
          <a routerLink="/volunteer/requests" class="btn btn-primary">Browse requests</a>
        </app-empty-state>
      } @else {
        <ul class="history-list">
          @for (row of rows(); track row.intervention.id) {
            <li class="card history-item rq-item-in">
              <div class="heading">
                <div>
                  <h2>{{ row.request?.title || 'Request details unavailable' }}</h2>
                  @if (row.request) {
                    <p class="meta muted">{{ row.request.location }} · Help requested {{ row.request.preferredDate | date: 'd MMM y' }}</p>
                  }
                </div>
                <app-status-badge [value]="row.intervention.status" />
              </div>

              <dl class="timeline">
                <div>
                  <dt>Assigned</dt>
                  <dd>{{ row.intervention.createdAt | date: 'd MMM y, HH:mm' }}</dd>
                </div>
                @if (row.intervention.startedAt) {
                  <div>
                    <dt>Started</dt>
                    <dd>{{ row.intervention.startedAt | date: 'd MMM y, HH:mm' }}</dd>
                  </div>
                }
                @if (row.intervention.completedAt) {
                  <div>
                    <dt>Completed</dt>
                    <dd>{{ row.intervention.completedAt | date: 'd MMM y, HH:mm' }}</dd>
                  </div>
                }
              </dl>

              <div class="foot">
                @if (row.intervention.beneficiaryConfirmed && row.intervention.rating !== null) {
                  <div class="rating-summary">
                    <span class="rating-pill">Beneficiary rating: {{ row.intervention.rating }}/5</span>
                    @if (row.intervention.ratingComment) {
                      <span class="muted rating-quote">“{{ row.intervention.ratingComment }}”</span>
                    }
                  </div>
                }
                <a class="btn btn-outline btn-sm"
                   [routerLink]="['/conversations', row.intervention.id]"
                   [queryParams]="{ role: 'volunteer' }">Open conversation</a>
              </div>
            </li>
          }
        </ul>
      }
    </div>
  `,
  styles: [`
    .eyebrow {
      display: inline-block;
      margin-bottom: 0.45rem;
      font-size: 0.78rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.08em;
      color: var(--teal);
    }
    .history-list {
      list-style: none;
      margin: 0;
      padding: 0;
      display: grid;
      gap: 1.1rem;
    }
    .history-item {
      padding: 1.45rem 1.55rem;
      border-radius: var(--radius-card);
      display: grid;
      gap: 1.05rem;
      transition: box-shadow 0.25s var(--ease-editorial), border-color 0.25s var(--ease-editorial);
    }
    .history-item:hover {
      box-shadow: var(--shadow-md);
      border-color: var(--peach);
    }
    .heading {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 1rem;
      flex-wrap: wrap;
    }
    .heading h2 {
      margin: 0;
      font-size: 1.25rem;
      line-height: 1.25;
    }
    .meta {
      margin: 0.3rem 0 0;
      font-size: 0.9rem;
    }
    .timeline {
      margin: 0;
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(175px, 1fr));
      gap: 0.85rem 1.2rem;
      padding: 0.95rem 1.15rem;
      border-radius: 16px;
      background: var(--bg);
      border: 1px solid var(--line);
    }
    .timeline dt {
      font-size: 0.72rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.05em;
      color: var(--muted);
      margin-bottom: 0.2rem;
    }
    .timeline dd {
      margin: 0;
      font-size: 0.92rem;
      font-weight: 600;
      color: var(--ink);
    }
    .foot {
      display: flex;
      flex-wrap: wrap;
      gap: 0.75rem 1rem;
      align-items: center;
      justify-content: space-between;
      padding-top: 0.85rem;
      border-top: 1px solid var(--line);
    }
    .rating-summary {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.65rem;
    }
    .rating-pill {
      display: inline-flex;
      align-items: center;
      padding: 0.28rem 0.75rem;
      border-radius: 999px;
      background: var(--sun-tint);
      color: #7a4e00;
      font-size: 0.82rem;
      font-weight: 700;
    }
    .rating-quote {
      font-size: 0.9rem;
      font-style: italic;
    }
    .retry { margin-left: auto; }
    .s1 { height: 26px; width: 45%; margin-bottom: 0.9rem; }
    .s2 { height: 74px; margin-bottom: 0.9rem; }
    .s3 { height: 34px; width: 32%; }
  `]
})
export class VolunteerHistoryComponent implements OnInit, AfterViewInit, OnDestroy {
  private readonly interventions = inject(InterventionApi);
  private readonly requests = inject(RequestApi);
  private readonly session = inject(SessionService);
  private readonly motion = inject(MotionService);
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private motionSession: MotionSession | null = null;
  readonly rows = signal<HistoryRow[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  ngOnInit(): void { this.load(); }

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
    const key = this.session.volunteerKey();
    const name = this.session.volunteerName().trim();
    if (!key && !name) {
      this.rows.set([]);
      this.loading.set(false);
      this.error.set('Make an offer with a volunteer name on this device to load its intervention history.');
      return;
    }
    this.loading.set(true);
    this.error.set(null);
    const source = key
      ? this.interventions.getByVolunteerKey(key)
      : this.interventions.getByVolunteer(name);
    source.pipe(
      catchError(err => {
        this.error.set(describeError(err, 'offer'));
        this.loading.set(false);
        return of(null);
      })
    ).subscribe(items => {
      if (items === null) return;
      if (items.length === 0) {
        this.rows.set([]);
        this.loading.set(false);
        return;
      }
      forkJoin(items.map(intervention => this.requests.getById(intervention.requestId).pipe(
        catchError(() => of(null))
      ))).subscribe({
        next: requestRows => {
          this.rows.set(items.map((intervention, index) => ({
            intervention,
            request: requestRows[index]
          })));
          this.loading.set(false);
        },
        error: err => {
          this.error.set(describeError(err, 'request'));
          this.loading.set(false);
        }
      });
    });
  }
}
