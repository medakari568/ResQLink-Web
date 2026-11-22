
import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { VolunteerOffer } from './models';

@Injectable({ providedIn: 'root' })
export class OfferApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/offers';

  create(
    requestId: string,
    volunteerName: string,
    volunteerKey: string
  ): Observable<VolunteerOffer> {
    const params = new HttpParams()
      .set('requestId', requestId)
      .set('volunteerName', volunteerName)
      .set('volunteerKey', volunteerKey);

    return this.http.post<VolunteerOffer>(this.base, null, { params });
  }

  getByRequest(requestId: string): Observable<VolunteerOffer[]> {
    return this.http.get<VolunteerOffer[]>(
      `${this.base}/request/${requestId}`
    );
  }

  accept(offerId: string, associationId?: string): Observable<VolunteerOffer> {
    let params = new HttpParams();
    if (associationId) params = params.set('associationId', associationId);
    return this.http.patch<VolunteerOffer>(
      `${this.base}/${offerId}/accept`,
      null,
      { params }
    );
  }

  withdraw(offerId: string): Observable<VolunteerOffer> {
    return this.http.patch<VolunteerOffer>(
      `${this.base}/${offerId}/withdraw`,
      null
    );
  }
}
