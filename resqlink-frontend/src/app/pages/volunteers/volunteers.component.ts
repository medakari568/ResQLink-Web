import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of, switchMap } from 'rxjs';
import { describeError } from '../../core/api-error';
import { VolunteerSummary } from '../../core/models';
import { OfferApi } from '../../core/offer.service';
import { RequestApi } from '../../core/request.service';
import { CardSkeletonsComponent } from '../../shared/card-skeleton.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';

@Component({
  selector: 'app-volunteers',
  standalone: true,
  imports: [RouterLink, EmptyStateComponent, CardSkeletonsComponent],
  template: `
    <div class="container page">
      <div class="page-head">
        <div>
          <h1>Volunteers</h1>
          <p>People who have offered their help on ResQLink.</p>
        </div>
        <a routerLink="/volunteer/requests" class="btn btn-primary">Browse requests</a>
      </div>

      @if (loading()) {
        <app-card-skeletons [count]="3" />
      } @else if (error()) {
        <div class="notice notice-error banner" role="alert">
          <p>{{ error() }}</p>
          <button type="button" class="btn btn-outline btn-sm" (click)="load()">Retry</button>
        </div>
      } @else if (volunteers().length === 0) {
        <app-empty-state title="No volunteers yet" text="Volunteers appear here as soon as they offer help on a request.">
          <a routerLink="/volunteer/requests" class="btn btn-primary">Be the first to help</a>
        </app-empty-state>
      } @else {
        <p class="muted count">{{ volunteers().length }} {{ volunteers().length === 1 ? 'volunteer' : 'volunteers' }}</p>
        <ul class="grid-cards list">
          @for (v of volunteers(); track v.volunteerName) {
            <li class="card item">
              <span class="avatar" aria-hidden="true">{{ initial(v.volunteerName) }}</span>
              <div>
                <strong>{{ v.volunteerName }}</strong>
                <span class="muted">
                  {{ v.offerCount }} {{ v.offerCount === 1 ? 'offer' : 'offers' }}
                  @if (v.acceptedCount > 0) { · {{ v.acceptedCount }} chosen }
                </span>
              </div>
            </li>
          }
        </ul>
      }
    </div>`,
  styles: [`
    .list { list-style: none; margin: 0; padding: 0; }
    .count { margin: 0 0 1rem; }
    .item { display: flex; align-items: center; gap: .9rem; padding: 1.1rem 1.25rem; }
    .item div { display: grid; }
    .avatar { flex: none; width: 46px; height: 46px; border-radius: 50%; display: inline-flex; align-items: center; justify-content: center;
      background: var(--teal-tint); color: var(--teal-dark); font: 700 1.2rem var(--font-display); }
    .banner { display: flex; align-items: center; justify-content: space-between; gap: 1rem; }
  `]
})
export class VolunteersComponent implements OnInit {
  private readonly requestApi = inject(RequestApi);
  private readonly offerApi = inject(OfferApi);

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly volunteers = signal<VolunteerSummary[]>([]);

  ngOnInit(): void { this.load(); }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    // No dedicated endpoint: gather the offers of every request and group them by volunteer.
    this.requestApi.getAll().pipe(
      switchMap(requests => requests.length === 0
        ? of([])
        : forkJoin(requests.map(r => this.offerApi.getByRequest(r.id).pipe(catchError(() => of([]))))))
    ).subscribe({
      next: lists => {
        const groups = new Map<string, VolunteerSummary>();
        for (const o of lists.flat()) {
          const name = o.volunteerName?.trim();
          if (!name) continue;
          const key = name.toLowerCase();
          const g = groups.get(key) ?? { volunteerName: name, offerCount: 0, acceptedCount: 0 };
          g.offerCount++;
          if (o.status === 'ACCEPTED') g.acceptedCount++;
          groups.set(key, g);
        }
        this.volunteers.set([...groups.values()]
          .sort((a, b) => a.volunteerName.localeCompare(b.volunteerName)));
        this.loading.set(false);
      },
      error: err => { this.error.set(describeError(err, 'request')); this.loading.set(false); }
    });
  }

  initial(name: string): string { return (name.trim()[0] ?? '?').toUpperCase(); }
}
