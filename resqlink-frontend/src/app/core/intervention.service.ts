
import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Intervention,
  InterventionStatus,
  RatingSummary,
  AssociationStatistics
} from './models';

@Injectable({ providedIn: 'root' })
export class InterventionApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/interventions';

  getByVolunteer(volunteerName: string): Observable<Intervention[]> {
    const params = new HttpParams()
      .set('volunteerName', volunteerName);

    return this.http.get<Intervention[]>(
      `${this.base}/volunteer`,
      { params }
    );
  }

  getByVolunteerKey(volunteerKey: string): Observable<Intervention[]> {
    const params = new HttpParams().set('volunteerKey', volunteerKey);
    return this.http.get<Intervention[]>(`${this.base}/volunteer`, { params });
  }

  getAssociationStatistics(associationId: string): Observable<AssociationStatistics> {
    return this.http.get<AssociationStatistics>(
      `${this.base}/association/${associationId}/statistics`
    );
  }

  getByRequest(requestId: string): Observable<Intervention[]> {
    return this.http.get<Intervention[]>(
      `${this.base}/request/${requestId}`
    );
  }

  getById(interventionId: string): Observable<Intervention> {
    return this.http.get<Intervention>(
      `${this.base}/${interventionId}`
    );
  }

  updateStatus(
    interventionId: string,
    status: InterventionStatus,
    volunteerName: string
  ): Observable<Intervention> {
    const params = new HttpParams()
      .set('status', status)
      .set('volunteerName', volunteerName);

    return this.http.patch<Intervention>(
      `${this.base}/${interventionId}/status`,
      null,
      { params }
    );
  }

  confirmHelp(
    interventionId: string,
    rating: number,
    comment: string
  ): Observable<Intervention> {
    return this.http.post<Intervention>(
      `${this.base}/${interventionId}/confirmation`,
      { rating, comment }
    );
  }

  getRatingSummary(volunteerName: string): Observable<RatingSummary> {
    const params = new HttpParams().set('volunteerName', volunteerName);
    return this.http.get<RatingSummary>(
      `${this.base}/rating-summary`,
      { params }
    );
  }
}
