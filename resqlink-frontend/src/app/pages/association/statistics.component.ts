import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { describeError } from '../../core/api-error';
import { AssociationStatistics } from '../../core/models';
import { InterventionApi } from '../../core/intervention.service';
import { SessionService } from '../../core/session.service';

@Component({
  selector: 'app-association-statistics',
  standalone: true,
  imports: [RouterLink],
  template: `
    <div class="container page">
      <a routerLink="/association/requests" class="back">Association requests</a>
      <div class="page-head">
        <div>
          <h1>Association impact</h1>
          <p class="muted">Statistics for {{ session.associationName() || 'this association' }}.</p>
        </div>
        <button type="button" class="btn btn-outline btn-sm" (click)="load()">Refresh</button>
      </div>

      @if (loading()) {
        <div class="card card-pad" aria-busy="true"><p>Loading statistics...</p></div>
      } @else if (error()) {
        <div class="notice notice-error" role="alert">
          <p>{{ error() }}</p>
          <button type="button" class="btn btn-outline btn-sm" (click)="load()">Retry</button>
        </div>
      } @else if (stats()) {
        @let data = stats()!;
        <section class="metrics" aria-label="Association statistics">
          <article class="card metric"><span>Total requests</span><strong>{{ data.totalRequests }}</strong></article>
          <article class="card metric"><span>Completed requests</span><strong>{{ data.completedRequests }}</strong></article>
          <article class="card metric"><span>Pending requests</span><strong>{{ data.pendingRequests }}</strong></article>
          <article class="card metric"><span>Ongoing interventions</span><strong>{{ data.ongoingInterventions }}</strong></article>
          <article class="card metric"><span>Volunteers involved</span><strong>{{ data.volunteersInvolved }}</strong></article>
        </section>

        <section class="card chart" aria-labelledby="chart-title">
          <h2 id="chart-title">Request progress</h2>
          <div class="bar-row">
            <span>Completed</span>
            <div class="track"><div class="fill complete" [style.width.%]="percentage(data.completedRequests)"></div></div>
            <strong>{{ data.completedRequests }}</strong>
          </div>
          <div class="bar-row">
            <span>Pending</span>
            <div class="track"><div class="fill pending" [style.width.%]="percentage(data.pendingRequests)"></div></div>
            <strong>{{ data.pendingRequests }}</strong>
          </div>
          <div class="bar-row">
            <span>Ongoing</span>
            <div class="track"><div class="fill ongoing" [style.width.%]="percentage(data.ongoingInterventions)"></div></div>
            <strong>{{ data.ongoingInterventions }}</strong>
          </div>
          @if (data.totalRequests === 0) {
            <p class="muted">No requests are registered for this association yet.</p>
          }
        </section>
      }
    </div>
  `,
  styles: [`
    .metrics { display: grid; grid-template-columns: repeat(auto-fit, minmax(175px, 1fr)); gap: 1rem; }
    .metric { padding: 1.25rem; display: grid; gap: .45rem; }
    .metric span { color: var(--muted); }
    .metric strong { font-size: 2rem; }
    .chart { margin-top: 1.5rem; padding: 1.5rem; }
    .chart h2 { margin-top: 0; }
    .bar-row { display: grid; grid-template-columns: 130px 1fr 36px; align-items: center; gap: .8rem; margin: 1rem 0; }
    .track { height: 12px; background: var(--bg); border-radius: 999px; overflow: hidden; }
    .fill { height: 100%; border-radius: inherit; min-width: 0; }
    .complete { background: var(--ok); } .pending { background: var(--sun); } .ongoing { background: var(--teal); }
    @media (max-width: 520px) { .bar-row { grid-template-columns: 95px 1fr 28px; gap: .5rem; } }
  `]
})
export class AssociationStatisticsComponent implements OnInit {
  readonly session = inject(SessionService);
  private readonly interventions = inject(InterventionApi);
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

  ngOnInit(): void { this.load(); }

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
      },
      error: err => {
        this.error.set(describeError(err, 'offer'));
        this.loading.set(false);
      }
    });
  }
}
