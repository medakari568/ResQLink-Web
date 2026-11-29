import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { describeError } from '../../core/api-error';
import { AssociationStatistics } from '../../core/models';
import { InterventionApi } from '../../core/intervention.service';
import { MotionService, MotionSession } from '../../core/motion.service';
import { SessionService } from '../../core/session.service';

@Component({
  selector: 'app-association-statistics',
  standalone: true,
  imports: [RouterLink],
  template: `
    <div class="container page">
      <a routerLink="/association/requests" class="back-pill">
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M19 12H5" /><path d="m12 19-7-7 7-7" />
        </svg>
        Association requests
      </a>

      <div class="page-head">
        <div>
          <span class="eyebrow">Impact overview</span>
          <h1>Association impact</h1>
          <p class="muted">Live coordination metrics for <strong>{{ session.associationName() || 'this association' }}</strong>.</p>
        </div>
        <button type="button" class="btn btn-outline btn-sm" (click)="load()" [disabled]="loading()">
          {{ loading() ? 'Refreshing...' : 'Refresh' }}
        </button>
      </div>

      @if (loading()) {
        <div class="bento-skeleton" aria-busy="true" aria-label="Loading statistics">
          <div class="skeleton sk-card"></div>
          <div class="skeleton sk-card"></div>
          <div class="skeleton sk-card"></div>
          <div class="skeleton sk-card"></div>
        </div>
      } @else if (error()) {
        <div class="notice notice-error err-banner" role="alert">
          <p>{{ error() }}</p>
          <button type="button" class="btn btn-outline btn-sm" (click)="load()">Retry</button>
        </div>
      } @else if (stats()) {
        @let data = stats()!;
        <section class="bento-metrics" aria-label="Association statistics">
          <article class="bento-card is-ink" data-bento-card>
            <div class="metric-top">
              <span class="metric-label">Total requests</span>
              <span class="icon-disc is-peach" aria-hidden="true">
                <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="#13242e" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M9 5H7a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2h-2" />
                  <rect x="9" y="3" width="6" height="4" rx="1" />
                </svg>
              </span>
            </div>
            <strong class="metric-val">{{ data.totalRequests }}</strong>
            <span class="metric-sub">{{ completionRate() }}% completion rate</span>
          </article>

          <article class="card bento-card" data-bento-card>
            <div class="metric-top">
              <span class="metric-label">Completed</span>
              <span class="icon-disc is-ok" aria-hidden="true">
                <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="#13242e" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M20 6 9 17l-5-5" />
                </svg>
              </span>
            </div>
            <strong class="metric-val">{{ data.completedRequests }}</strong>
            <span class="mini-bar"><i class="fill-ok" [style.width.%]="percentage(data.completedRequests)"></i></span>
          </article>

          <article class="card bento-card" data-bento-card>
            <div class="metric-top">
              <span class="metric-label">Pending</span>
              <span class="icon-disc is-peach" aria-hidden="true">
                <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="#13242e" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                  <circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" />
                </svg>
              </span>
            </div>
            <strong class="metric-val">{{ data.pendingRequests }}</strong>
            <span class="mini-bar"><i class="fill-peach" [style.width.%]="percentage(data.pendingRequests)"></i></span>
          </article>

          <article class="card bento-card" data-bento-card>
            <div class="metric-top">
              <span class="metric-label">Ongoing</span>
              <span class="icon-disc is-teal" aria-hidden="true">
                <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="#13242e" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M22 12h-4l-3 9L9 3l-3 9H2" />
                </svg>
              </span>
            </div>
            <strong class="metric-val">{{ data.ongoingInterventions }}</strong>
            <span class="mini-bar"><i class="fill-teal" [style.width.%]="percentage(data.ongoingInterventions)"></i></span>
          </article>

          <article class="card bento-card" data-bento-card>
            <div class="metric-top">
              <span class="metric-label">Volunteers</span>
              <span class="icon-disc is-sun" aria-hidden="true">
                <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="#13242e" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
                  <circle cx="9" cy="7" r="4" />
                  <path d="M22 21v-2a4 4 0 0 0-3-3.87" /><path d="M16 3.13a4 4 0 0 1 0 7.75" />
                </svg>
              </span>
            </div>
            <strong class="metric-val">{{ data.volunteersInvolved }}</strong>
            <span class="metric-sub-muted">Active contributors</span>
          </article>
        </section>

        <section class="card chart-card" aria-labelledby="chart-title" data-bento-card>
          <div class="chart-head">
            <div>
              <h2 id="chart-title">Request progress breakdown</h2>
              <p class="muted">Distribution across completed, active, and awaiting coordination.</p>
            </div>
            <span class="rate-pill">{{ completionRate() }}% resolved</span>
          </div>

          <div class="bars">
            <div class="bar-row">
              <div class="bar-label">
                <span class="dot is-ok"></span>
                <span>Completed</span>
              </div>
              <div class="track"><div class="fill fill-ok" [style.width.%]="percentage(data.completedRequests)"></div></div>
              <div class="bar-stat">
                <strong>{{ data.completedRequests }}</strong>
                <span class="muted">{{ percentage(data.completedRequests) }}%</span>
              </div>
            </div>

            <div class="bar-row">
              <div class="bar-label">
                <span class="dot is-teal"></span>
                <span>Ongoing</span>
              </div>
              <div class="track"><div class="fill fill-teal" [style.width.%]="percentage(data.ongoingInterventions)"></div></div>
              <div class="bar-stat">
                <strong>{{ data.ongoingInterventions }}</strong>
                <span class="muted">{{ percentage(data.ongoingInterventions) }}%</span>
              </div>
            </div>

            <div class="bar-row">
              <div class="bar-label">
                <span class="dot is-peach"></span>
                <span>Pending</span>
              </div>
              <div class="track"><div class="fill fill-peach" [style.width.%]="percentage(data.pendingRequests)"></div></div>
              <div class="bar-stat">
                <strong>{{ data.pendingRequests }}</strong>
                <span class="muted">{{ percentage(data.pendingRequests) }}%</span>
              </div>
            </div>
          </div>

          @if (data.totalRequests === 0) {
            <div class="notice notice-info empty-note">
              <p>No requests are registered for this association yet. Create your first request to start tracking impact.</p>
            </div>
          }
        </section>
      }
    </div>
  `,
  styles: [`
    .back-pill {
      display: inline-flex;
      align-items: center;
      gap: 0.45rem;
      padding: 0.4rem 0.9rem;
      border-radius: 999px;
      background: var(--surface);
      border: 1px solid var(--line);
      color: var(--ink);
      font-weight: 600;
      font-size: 0.88rem;
      text-decoration: none;
      margin-bottom: 1.25rem;
      transition: border-color 0.2s var(--ease-editorial), background-color 0.2s var(--ease-editorial);
    }
    .back-pill:hover { border-color: var(--teal); background: var(--teal-tint); color: var(--teal-dark); }
    .eyebrow {
      display: inline-block;
      font-size: 0.78rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.08em;
      color: var(--teal);
      margin-bottom: 0.35rem;
    }
    .err-banner { justify-content: space-between; align-items: center; }
    .bento-skeleton {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
      gap: 1.1rem;
    }
    .sk-card { height: 148px; border-radius: var(--radius-card); }
    .bento-metrics {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(195px, 1fr));
      gap: 1.1rem;
    }
    .bento-card {
      padding: 1.35rem 1.4rem;
      border-radius: var(--radius-card);
      display: grid;
      gap: 0.65rem;
      align-content: space-between;
    }
    .bento-card.is-ink {
      background: var(--ink);
      color: #fff;
      border: 1px solid var(--ink);
      box-shadow: var(--shadow-md);
    }
    .bento-card.is-ink .metric-label { color: rgba(255, 255, 255, 0.78); }
    .bento-card.is-ink .metric-val { color: #fff; }
    .metric-top {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 0.5rem;
    }
    .metric-label { font-size: 0.9rem; font-weight: 600; color: var(--muted); }
    .metric-val {
      font-family: var(--font-display);
      font-size: clamp(2rem, 3.2vw, 2.5rem);
      font-weight: 800;
      line-height: 1.05;
      color: var(--ink);
    }
    .metric-sub {
      display: inline-flex;
      width: fit-content;
      padding: 0.22rem 0.65rem;
      border-radius: 999px;
      background: rgba(234, 191, 169, 0.22);
      color: var(--peach-light);
      font-size: 0.78rem;
      font-weight: 700;
    }
    .metric-sub-muted { font-size: 0.82rem; color: var(--muted); font-weight: 500; }
    .icon-disc {
      width: 38px;
      height: 38px;
      border-radius: 50%;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      flex: none;
    }
    .icon-disc.is-teal { background: var(--teal-tint); }
    .icon-disc.is-peach { background: var(--peach-light); }
    .icon-disc.is-ok { background: var(--ok-tint); }
    .icon-disc.is-sun { background: var(--sun-tint); }
    .mini-bar {
      display: block;
      height: 6px;
      border-radius: 999px;
      background: var(--surface-alt);
      overflow: hidden;
    }
    .mini-bar i { display: block; height: 100%; border-radius: inherit; transition: width 0.5s var(--ease-editorial); }
    .chart-card { margin-top: 1.5rem; padding: 1.75rem; }
    .chart-head {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: 0.85rem;
      margin-bottom: 1.5rem;
      padding-bottom: 1.1rem;
      border-bottom: 1px solid var(--line);
    }
    .chart-head h2 { margin-bottom: 0.25rem; font-size: 1.35rem; }
    .chart-head p { margin: 0; font-size: 0.92rem; }
    .rate-pill {
      padding: 0.35rem 0.9rem;
      border-radius: 999px;
      background: var(--teal-tint);
      color: var(--teal-dark);
      font-size: 0.84rem;
      font-weight: 700;
      white-space: nowrap;
    }
    .bars { display: grid; gap: 1.15rem; }
    .bar-row {
      display: grid;
      grid-template-columns: 128px 1fr 84px;
      align-items: center;
      gap: 1rem;
    }
    .bar-label { display: flex; align-items: center; gap: 0.55rem; font-weight: 600; font-size: 0.94rem; }
    .dot { width: 10px; height: 10px; border-radius: 50%; flex: none; }
    .dot.is-ok, .fill-ok { background: var(--ok); }
    .dot.is-teal, .fill-teal { background: var(--teal); }
    .dot.is-peach, .fill-peach { background: var(--peach); }
    .track {
      height: 14px;
      background: var(--surface-alt);
      border-radius: 999px;
      overflow: hidden;
    }
    .fill {
      height: 100%;
      border-radius: inherit;
      min-width: 0;
      transition: width 0.55s var(--ease-editorial);
    }
    .bar-stat {
      display: flex;
      align-items: baseline;
      justify-content: flex-end;
      gap: 0.4rem;
      font-variant-numeric: tabular-nums;
    }
    .bar-stat strong { font-family: var(--font-display); font-size: 1.05rem; }
    .bar-stat .muted { font-size: 0.82rem; }
    .empty-note { margin-top: 1.25rem; }
    @media (max-width: 560px) {
      .bar-row { grid-template-columns: 98px 1fr 68px; gap: 0.65rem; }
      .chart-card { padding: 1.25rem; }
    }
  `]
})
export class AssociationStatisticsComponent implements OnInit, AfterViewInit, OnDestroy {
  readonly session = inject(SessionService);
  private readonly interventions = inject(InterventionApi);
  private readonly motion = inject(MotionService);
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private motionSession: MotionSession | null = null;
  private viewReady = false;

  readonly stats = signal<AssociationStatistics | null>(null);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly maxValue = computed(() => {
    const item = this.stats();
    return Math.max(
      item?.totalRequests ?? 0,
      item?.completedRequests ?? 0,
      item?.pendingRequests ?? 0,
      item?.ongoingInterventions ?? 0,
      1
    );
  });
  readonly completionRate = computed(() => {
    const item = this.stats();
    if (!item || item.totalRequests <= 0) return 0;
    return Math.round((item.completedRequests / item.totalRequests) * 100);
  });

  ngOnInit(): void { this.load(); }

  ngAfterViewInit(): void {
    this.viewReady = true;
    if (this.stats()) {
      this.animateBento();
    }
  }

  ngOnDestroy(): void {
    this.motionSession?.destroy();
    this.motionSession = null;
  }

  percentage(value: number): number {
    return Math.round(value / this.maxValue() * 100);
  }

  load(): void {
    const associationId = this.session.associationId();
    if (!associationId) {
      this.stats.set(null);
      this.error.set('Configure this browser for an association before viewing its statistics.');
      return;
    }
    this.loading.set(true);
    this.error.set(null);
    this.interventions.getAssociationStatistics(associationId).subscribe({
      next: stats => {
        this.stats.set(stats);
        this.loading.set(false);
        if (this.viewReady) {
          requestAnimationFrame(() => this.animateBento());
        }
      },
      error: err => {
        this.error.set(describeError(err, 'offer'));
        this.loading.set(false);
      }
    });
  }

  private animateBento(): void {
    this.motionSession?.destroy();
    const scope = this.host.nativeElement;
    this.motionSession = this.motion.createSession(scope, ({ gsap, mm }) => {
      mm.add('(prefers-reduced-motion: no-preference)', () => {
        const cards = scope.querySelectorAll('[data-bento-card]');
        if (cards.length > 0) {
          gsap.from(cards, {
            y: 16,
            opacity: 0,
            duration: 0.45,
            stagger: 0.06,
            ease: 'power2.out',
            clearProps: 'transform,opacity'
          });
        }
      });
    }, { smoothScroll: false });
  }
}
