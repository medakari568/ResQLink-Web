import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AssistanceRequest, RequestFilter, RequestPayload } from './models';

@Injectable({ providedIn: 'root' })
export class RequestApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/requests';

  create(payload: RequestPayload): Observable<AssistanceRequest> {
    return this.http.post<AssistanceRequest>(this.base, payload);
  }

  update(id: string, payload: RequestPayload): Observable<AssistanceRequest> {
    return this.http.put<AssistanceRequest>(`${this.base}/${id}`, payload);
  }

  cancel(id: string): Observable<AssistanceRequest> {
    return this.http.patch<AssistanceRequest>(`${this.base}/${id}/cancel`, null);
  }

  delete(id: string, associationId: string): Observable<void> {
    const params = new HttpParams().set('associationId', associationId);
    return this.http.delete<void>(`${this.base}/${id}`, { params });
  }

  getById(id: string): Observable<AssistanceRequest> {
    return this.http.get<AssistanceRequest>(`${this.base}/${id}`);
  }

  getAll(): Observable<AssistanceRequest[]> {
    return this.http.get<AssistanceRequest[]>(this.base);
  }

  getMine(): Observable<AssistanceRequest[]> {
    return this.http.get<AssistanceRequest[]>(`${this.base}/mine`);
  }

  getByAssociation(associationId: string): Observable<AssistanceRequest[]> {
    return this.http.get<AssistanceRequest[]>(
      `${this.base}/association/${associationId}`
    );
  }

  getAvailable(): Observable<AssistanceRequest[]> {
    return this.http.get<AssistanceRequest[]>(`${this.base}/available`);
  }

  filter(filter: RequestFilter): Observable<AssistanceRequest[]> {
    let params = new HttpParams();
    if (filter.category) params = params.set('category', filter.category);
    if (filter.location?.trim()) params = params.set('location', filter.location.trim());
    if (filter.preferredDate) params = params.set('preferredDate', filter.preferredDate);
    return this.http.get<AssistanceRequest[]>(`${this.base}/filter`, { params });
  }
}
