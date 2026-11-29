import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of, switchMap } from 'rxjs';
import { describeError } from '../../core/api-error';
import { VolunteerSummary } from '../../core/models';
import { MotionService, MotionSession } from '../../core/motion.service';
import { OfferApi } from '../../core/offer.service';
import { RequestApi } from '../../core/request.service';
import { CardSkeletonsComponent } from '../../shared/card-skeleton.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';

@Component({
  selector: 'app-volunteers',
  standalone: true,
  imports: [FormsModule, RouterLink, EmptyStateComponent, CardSkeletonsComponent],
  template: `
    <div class="container page">
      <div class="page-head">
        <div>
          <span class="eyebrow">Community directory</span>
          <h1>Volunteers</h1>
          <p>Neighbors and responders who have stepped up to offer help on ResQLink.</p>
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
        <div class="card directory-bar rq-fade-in">
          <div class="search-wrap">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <circle cx="11" cy="11" r="8" /><path d="m21 21-4.3-4.3" />
            </svg>
            <label class="sr-only" for="volunteer-search">Search volunteers</label>
            <input id="volunteer-search" type="search" class="search-input"
                   placeholder="Search volunteers by name..."
                   [ngModel]="searchQuery()"
                   (ngModelChange)="searchQuery.set($event)">
          </div>

          <div class="summary-pills">
            <span class="stat-pill is-ink">{{ filteredVolunteers().length }} {{ filteredVolunteers().length === 1 ? 'volunteer' : 'volunteers' }}</span>
            <span class="stat-pill">{{ totalOffers() }} total offers</span>
            @if (totalChosen() > 0) {
              <span class="stat-pill is-ok">{{ totalChosen() }} chosen</span>
            }
          </div>
        </div>

        @if (filteredVolunteers().length === 0) {
          <app-empty-state title="No matching volunteers" text="Try a different name or clear the search filter.">
            <button type="button" class="btn btn-outline btn-sm" (click)="searchQuery.set('')">Clear search</button>
          </app-empty-state>
        } @else {
          <ul class="grid-cards list">
            @for (v of filteredVolunteers(); track v.volunteerName; let i = $index) {
              <li class="card item rq-item-in">
                <span class="avatar" [class]="'avatar tone-' + (i % 4)" aria-hidden="true">
                  {{ initial(v.volunteerName) }}
                </span>
                <div class="item-body">
                  <strong>{{ v.volunteerName }}</strong>
                  <div class="item-pills">
                    <span class="mini-pill">
                      {{ v.offerCount }} {{ v.offerCount === 1 ? 'offer' : 'offers' }}
                    </span>
                    @if (v.acceptedCount > 0) {
                      <span class="mini-pill is-ok">{{ v.acceptedCount }} chosen</span>
                    }
                  </div>
                </div>
              </li>
            }
          </ul>
        }
      }
    </div>`,
  styles: [`
    .eyebrow {
      display: inline-block;
      font-size: 0.78rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.08em;
      color: var(--teal);
      margin-bottom: 0.35rem;
    }
    .directory-bar {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 0.85rem 1.25rem;
      padding: 0.85rem 1.1rem;
      margin-bottom: 1.5rem;
    }
    .search-wrap {
      display: flex;
      align-items: center;
      gap: 0.6rem;
      flex: 1 1 240px;
      color: var(--muted);
      padding-left: 0.35rem;
    }
    .search-input {
      width: 100%;
      border: none;
      background: transparent;
      color: var(--ink);
      font: inherit;
      padding: 0.45rem 0;
    }
    .search-input:focus { outline: none; }
    .summary-pills { display: flex; flex-wrap: wrap; gap: 0.45rem; align-items: center; }
    .stat-pill {
      padding: 0.32rem 0.8rem;
      border-radius: 999px;
      background: var(--bg);
      border: 1px solid var(--line);
      color: var(--muted);
      font-size: 0.84rem;
      font-weight: 700;
    }
    .stat-pill.is-ink { background: var(--ink); border-color: var(--ink); color: #fff; }
    .stat-pill.is-ok { background: var(--ok-tint); border-color: transparent; color: var(--ok); }
    .list { list-style: none; margin: 0; padding: 0; }
    .item {
      display: flex;
      align-items: center;
      gap: 1rem;
      padding: 1.2rem 1.35rem;
      transition: transform 0.24s var(--ease-editorial), box-shadow 0.24s var(--ease-editorial);
    }
    .item:hover { transform: translateY(-2px); box-shadow: var(--shadow-md); }
    .item-body { display: grid; gap: 0.4rem; min-width: 0; }
    .item-body strong {
      font-family: var(--font-display);
      font-size: 1.12rem;
      font-weight: 700;
      color: var(--ink);
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
    .item-pills { display: flex; flex-wrap: wrap; gap: 0.4rem; }
    .mini-pill {
      padding: 0.18rem 0.62rem;
      border-radius: 999px;
      background: var(--bg);
      border: 1px solid var(--line);
      color: var(--muted);
      font-size: 0.8rem;
      font-weight: 600;
    }
    .mini-pill.is-ok { background: var(--ok-tint); border-color: transparent; color: var(--ok); }
    .avatar {
      flex: none;
      width: 52px;
      height: 52px;
      border-radius: 50%;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      font: 800 1.25rem var(--font-display);
    }
    .tone-0 { background: var(--teal-tint); color: var(--teal-dark); }
    .tone-1 { background: var(--peach-light); color: var(--ink); }
    .tone-2 { background: var(--sun-tint); color: #694200; }
    .tone-3 { background: var(--ok-tint); color: var(--ok); }
    .banner { display: flex; align-items: center; justify-content: space-between; gap: 1rem; }
  `]
})
export class VolunteersComponent implements OnInit, AfterViewInit, OnDestroy {
  private readonly requestApi = inject(RequestApi);
  private readonly offerApi = inject(OfferApi);
  private readonly motion = inject(MotionService);
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private motionSession: MotionSession | null = null;

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly volunteers = signal<VolunteerSummary[]>([]);
  readonly searchQuery = signal('');

  readonly filteredVolunteers = computed(() => {
    const q = this.searchQuery().trim().toLowerCase();
    if (!q) return this.volunteers();
    return this.volunteers().filter(v => v.volunteerName.toLowerCase().includes(q));
  });
  readonly totalOffers = computed(() =>
    this.volunteers().reduce((sum, v) => sum + v.offerCount, 0)
  );
  readonly totalChosen = computed(() =>
    this.volunteers().reduce((sum, v) => sum + v.acceptedCount, 0)
  );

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
