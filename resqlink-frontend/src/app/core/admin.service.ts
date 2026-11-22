import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AccountStatus,
  AssociationDto,
  ModerationReportDto,
  ReportStatus,
  ResolveReportPayload,
  UserProfile,
  UserRole,
  VerificationStatus,
  VerifyAssociationPayload
} from './models';

export interface AdminUserFilters {
  role?: UserRole | '';
  status?: AccountStatus | '';
  search?: string;
}

@Injectable({ providedIn: 'root' })
export class AdminService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/admin';

  getUsers(filters?: AdminUserFilters): Observable<UserProfile[]> {
    let params = new HttpParams();
    if (filters?.role) params = params.set('role', filters.role);
    if (filters?.status) params = params.set('status', filters.status);
    if (filters?.search?.trim()) params = params.set('search', filters.search.trim());
    return this.http.get<UserProfile[]>(`${this.base}/users`, { params });
  }

  updateUserStatus(id: string, status: AccountStatus): Observable<UserProfile> {
    return this.http.patch<UserProfile>(`${this.base}/users/${id}/status`, { status });
  }

  deleteUser(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/users/${id}`);
  }

  updateUserRole(id: string, role: UserRole): Observable<UserProfile> {
    return this.http.patch<UserProfile>(`${this.base}/users/${id}/role`, { role });
  }

  getAssociations(status?: VerificationStatus | 'ALL' | ''): Observable<AssociationDto[]> {
    let params = new HttpParams();
    if (status && status !== 'ALL') params = params.set('status', status);
    return this.http.get<AssociationDto[]>(`${this.base}/associations`, { params });
  }

  verifyAssociation(id: string, payload: VerifyAssociationPayload): Observable<AssociationDto> {
    return this.http.patch<AssociationDto>(`${this.base}/associations/${id}/verify`, payload);
  }

  getReports(status?: ReportStatus | 'ALL' | ''): Observable<ModerationReportDto[]> {
    let params = new HttpParams();
    if (status && status !== 'ALL') params = params.set('status', status);
    return this.http.get<ModerationReportDto[]>(`${this.base}/reports`, { params });
  }

  resolveReport(id: string, payload: ResolveReportPayload): Observable<ModerationReportDto> {
    return this.http.patch<ModerationReportDto>(`${this.base}/reports/${id}/resolve`, payload);
  }
}
