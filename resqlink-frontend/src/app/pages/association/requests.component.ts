import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { describeError } from '../../core/api-error';
import {
  AssistanceRequest,
  Intervention,
  VolunteerOffer
} from '../../core/models';
import { InterventionApi } from '../../core/intervention.service';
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
export class AssociationRequestsComponent implements OnInit {
  private readonly requestApi = inject(RequestApi);
  private readonly offerApi = inject(OfferApi);
  private readonly interventionApi = inject(InterventionApi);
  private readonly session = inject(SessionService);
  private readonly toast = inject(ToastService);

  readonly associationId = this.session.getOrCreateAssociationId();
  readonly associationName = signal(this.session.associationName());
  readonly nameDraft = signal(this.session.associationName());
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly rows = signal<AssociationRequestRow[]>([]);
  readonly busyOffer = signal<string | null>(null);
  readonly deleting = signal(false);
  readonly requestToDelete = signal<AssistanceRequest | null>(null);

  ngOnInit(): void {
    if (this.associationName().trim()) this.load();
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
