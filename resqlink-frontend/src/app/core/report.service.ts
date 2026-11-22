import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CreateReportPayload, ModerationReportDto } from './models';

@Injectable({ providedIn: 'root' })
export class ReportService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/reports';

  submitReport(payload: CreateReportPayload): Observable<ModerationReportDto> {
    return this.http.post<ModerationReportDto>(this.base, payload);
  }

  getMyReports(): Observable<ModerationReportDto[]> {
    return this.http.get<ModerationReportDto[]>(`${this.base}/my`);
  }
}
