import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { describeError } from '../../core/api-error';
import { AssistanceRequest, VolunteerOffer } from '../../core/models';
import { OfferApi } from '../../core/offer.service';
import { RequestApi } from '../../core/request.service';
import { ToastService } from '../../core/toast.service';
import { ConfirmDialogComponent } from '../../shared/confirm-dialog.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { RequestSummaryComponent } from '../../shared/request-summary.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';

@Component({
  selector: 'app-request-offers',
  standalone: true,
  imports: [RouterLink, DatePipe, RequestSummaryComponent, StatusBadgeComponent, EmptyStateComponent, ConfirmDialogComponent],
  templateUrl: './request-offers.component.html',
  styleUrl: './request-offers.component.css'
})
export class RequestOffersComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly requests = inject(RequestApi);
  private readonly offerApi = inject(OfferApi);
  private readonly toast = inject(ToastService);

  readonly id = this.route.snapshot.paramMap.get('id')!;

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly request = signal<AssistanceRequest | null>(null);
  readonly offers = signal<VolunteerOffer[] | null>(null);
  readonly offersError = signal<string | null>(null);

  readonly toChoose = signal<VolunteerOffer | null>(null);
  readonly choosing = signal(false);
  readonly confirmCancel = signal(false);
  readonly cancelling = signal(false);

  readonly sortedOffers = computed(() =>
    [...(this.offers() ?? [])].sort((a, b) => (a.offeredAt ?? '').localeCompare(b.offeredAt ?? '')));
  readonly accepted = computed(() => this.sortedOffers().find(o => o.status === 'ACCEPTED') ?? null);
  readonly isOpen = computed(() => this.request()?.status === 'OPEN');

  ngOnInit(): void { this.load(); }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    forkJoin({
      request: this.requests.getById(this.id),
      offers: this.offerApi.getByRequest(this.id).pipe(
        catchError(err => { this.offersError.set(describeError(err, 'offer')); return of(null); }))
    }).subscribe({
      next: ({ request, offers }) => {
        this.request.set(request);
        this.offers.set(offers);
        if (offers) this.offersError.set(null);
        this.loading.set(false);
      },
      error: err => {
        this.error.set(describeError(err, 'request'));
        this.loading.set(false);
      }
    });
  }

  initial(name: string | null): string {
    return (name?.trim()[0] ?? '?').toUpperCase();
  }

  choose(): void {
    const offer = this.toChoose();
    if (!offer) return;
    this.choosing.set(true);
    this.offerApi.accept(offer.id).subscribe({
      next: () => {
        this.choosing.set(false);
        this.toChoose.set(null);
        this.toast.success(`${offer.volunteerName} is now your volunteer.`);
        this.load();
      },
      error: err => {
        this.choosing.set(false);
        this.toChoose.set(null);
        this.toast.error(err?.status === 0
          ? describeError(err, 'offer')
          : 'This volunteer could not be selected. The request may already be assigned or cancelled.');
        this.load();
      }
    });
  }

  cancelRequest(): void {
    this.cancelling.set(true);
    this.requests.cancel(this.id).subscribe({
      next: updated => {
        this.request.set(updated);
        this.cancelling.set(false);
        this.confirmCancel.set(false);
        this.toast.success('Request cancelled.');
      },
      error: err => {
        this.cancelling.set(false);
        this.confirmCancel.set(false);
        this.toast.error(describeError(err, 'request'));
        this.load();
      }
    });
  }
}
