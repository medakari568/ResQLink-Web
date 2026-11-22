import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { describeError } from '../../core/api-error';
import { AssistanceRequest, Intervention } from '../../core/models';
import { InterventionApi } from '../../core/intervention.service';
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
        <div><h1>Intervention history</h1><p class="muted">Interventions associated with this volunteer on this device.</p></div>
        <a routerLink="/volunteer/offers" class="btn btn-outline btn-sm">My offers</a>
      </div>
      @if (loading()) {
        <div class="card card-pad" aria-busy="true"><p>Loading your interventions...</p></div>
      } @else if (error()) {
        <div class="notice notice-error" role="alert">
          <p>{{ error() }}</p>
          <button type="button" class="btn btn-outline btn-sm" (click)="load()">Retry</button>
        </div>
      } @else if (rows().length === 0) {
        <app-empty-state title="No intervention history yet"
                         text="Accepted offers and their progress will appear here.">
          <a routerLink="/volunteer/requests" class="btn btn-primary">Browse requests</a>
        </app-empty-state>
      } @else {
        <ul class="history-list">
          @for (row of rows(); track row.intervention.id) {
            <li class="card history-item">
              <div class="heading">
                <div>
                  <h2>{{ row.request?.title || 'Request details unavailable' }}</h2>
                  @if (row.request) {
                    <p class="muted">{{ row.request.location }} · Help requested {{ row.request.preferredDate | date: 'd MMM y' }}</p>
                  }
                </div>
                <app-status-badge [value]="row.intervention.status" />
              </div>
              <p class="muted">Assigned {{ row.intervention.createdAt | date: 'd MMM y, HH:mm' }}</p>
              @if (row.intervention.startedAt) { <p>Started: {{ row.intervention.startedAt | date: 'd MMM y, HH:mm' }}</p> }
              @if (row.intervention.completedAt) { <p>Completed: {{ row.intervention.completedAt | date: 'd MMM y, HH:mm' }}</p> }
              <a class="btn btn-outline btn-sm"
                 [routerLink]="['/conversations', row.intervention.id]"
                 [queryParams]="{ role: 'volunteer' }">Open conversation</a>
            </li>
          }
        </ul>
      }
    </div>
  `,
  styles: [`
    .history-list { list-style: none; padding: 0; display: grid; gap: 1rem; }
    .history-item { padding: 1.25rem; }
    .heading { display: flex; justify-content: space-between; align-items: flex-start; gap: 1rem; }
    .heading h2 { margin: 0; }
    .history-item p { margin: .55rem 0; }
  `]
})
export class VolunteerHistoryComponent implements OnInit {
  private readonly interventions = inject(InterventionApi);
  private readonly requests = inject(RequestApi);
  private readonly session = inject(SessionService);
  readonly rows = signal<HistoryRow[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  ngOnInit(): void { this.load(); }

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
