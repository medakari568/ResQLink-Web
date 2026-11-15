
import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { AssistanceRequest, VolunteerOffer } from '../../core/models';
import { OfferApi } from '../../core/offer.service';
import { RequestApi } from '../../core/request.service';
import { SessionService } from '../../core/session.service';
import { CardSkeletonsComponent } from '../../shared/card-skeleton.component';
import { CategoryIconComponent } from '../../shared/category-icon.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';

interface OfferRow {
  offerId: string;
  requestId: string;
  request: AssistanceRequest | null;
  offer: VolunteerOffer | null;
}

@Component({
  selector: 'app-my-offers',
  standalone: true,
  imports: [
    RouterLink,
    DatePipe,
    EmptyStateComponent,
    CardSkeletonsComponent,
    CategoryIconComponent,
    StatusBadgeComponent
  ],
  templateUrl: './my-offers.component.html',
  styleUrl: './my-offers.component.css'
})
export class MyOffersComponent implements OnInit {
  private readonly requests = inject(RequestApi);
  private readonly offerApi = inject(OfferApi);
  private readonly session = inject(SessionService);

  readonly loading = signal(true);
  readonly rows = signal<OfferRow[]>([]);
  readonly partial = signal(false);
  readonly withdrawing = signal<string | null>(null);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    const stored = this.session.offers();
    this.partial.set(false);

    if (stored.length === 0) {
      this.rows.set([]);
      this.loading.set(false);
      return;
    }

    this.loading.set(true);
    const requestIds = [...new Set(stored.map(o => o.requestId))];
    let failed = false;

    const guard = <T>(v: T | null) => {
      if (v === null) failed = true;
      return v;
    };

    forkJoin(requestIds.map(id => forkJoin({
      id: of(id),
      request: this.requests.getById(id).pipe(catchError(() => of(null))),
      offers: this.offerApi.getByRequest(id).pipe(catchError(() => of(null)))
    }))).subscribe(results => {
      const byId = new Map(results.map(r => [r.id, r]));

      this.rows.set(stored.map(s => {
        const r = byId.get(s.requestId);

        return {
          offerId: s.offerId,
          requestId: s.requestId,
          request: guard(r?.request ?? null),
          offer: r?.offers?.find(o => o.id === s.offerId) ?? null
        };
      }));

      this.partial.set(failed);
      this.loading.set(false);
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
