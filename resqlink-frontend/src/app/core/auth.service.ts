import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import {
  AuthResponse,
  ForgotPasswordResponse,
  LoginPayload,
  MessageResponse,
  RegisterPayload,
  ResetPasswordPayload,
  UpdateProfilePayload,
  UserProfile,
  UserRole
} from './models';
import { SessionService } from './session.service';

const JWT_KEY = 'resqlink.jwt';
const USER_KEY = 'resqlink.user';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly session = inject(SessionService);

  private readonly _token = signal<string | null>(this.readToken());
  private readonly _user = signal<UserProfile | null>(this.readUser());

  readonly token = this._token.asReadonly();
  readonly user = this._user.asReadonly();
  readonly isAuthenticated = computed(() => !!this._token() && !!this._user());
  readonly role = computed<UserRole | null>(() => this._user()?.role ?? null);
  readonly isAdmin = computed(() => this.role() === 'ADMIN');
  readonly isCoordinator = computed(() => this.role() === 'COORDINATOR');
  readonly isAssociationVerified = computed(
    () => this._user()?.associationVerificationStatus === 'APPROVED'
  );

  constructor() {
    const token = this._token();
    const user = this._user();
    if (token && user) {
      this.session.syncFromAuth(user);
    } else if (token || user) {
      this.clearStorage();
      this._token.set(null);
      this._user.set(null);
    }
  }

  login(payload: LoginPayload): Observable<AuthResponse> {
    return this.http.post<AuthResponse>('/api/auth/login', payload).pipe(
      tap(res => this.setSession(res))
    );
  }

  register(payload: RegisterPayload): Observable<AuthResponse> {
    return this.http.post<AuthResponse>('/api/auth/register', payload).pipe(
      tap(res => this.setSession(res))
    );
  }

  forgotPassword(email: string): Observable<ForgotPasswordResponse> {
    return this.http.post<ForgotPasswordResponse>('/api/auth/forgot-password', { email });
  }

  resetPassword(payload: ResetPasswordPayload): Observable<MessageResponse> {
    return this.http.post<MessageResponse>('/api/auth/reset-password', payload);
  }

  loadProfile(): Observable<UserProfile> {
    return this.http.get<UserProfile>('/api/users/me').pipe(
      tap(user => this.setUser(user))
    );
  }

  updateProfile(payload: UpdateProfilePayload): Observable<AuthResponse> {
    return this.http.put<AuthResponse>('/api/users/me', payload).pipe(
      tap(res => this.setSession(res))
    );
  }

  logout(navigate = true): void {
    this._token.set(null);
    this._user.set(null);
    this.clearStorage();
    this.session.clearAuthSync();
    if (navigate) {
      void this.router.navigate(['/login']);
    }
  }

  roleHomeRoute(role: UserRole | null = this.role()): string {
    switch (role) {
      case 'ADMIN':
        return '/admin';
      case 'COORDINATOR':
        return '/association/requests';
      case 'VOLUNTEER':
        return '/volunteer/requests';
      case 'BENEFICIARY':
        return '/beneficiary/requests';
      default:
        return '/';
    }
  }

  private setSession(res: AuthResponse): void {
    this._token.set(res.token);
    this._user.set(res.user);
    this.writeStorage(JWT_KEY, res.token);
    this.writeStorage(USER_KEY, JSON.stringify(res.user));
    this.session.syncFromAuth(res.user);
  }

  private setUser(user: UserProfile): void {
    this._user.set(user);
    this.writeStorage(USER_KEY, JSON.stringify(user));
    this.session.syncFromAuth(user);
  }

  private readToken(): string | null {
    try {
      return localStorage.getItem(JWT_KEY);
    } catch {
      return null;
    }
  }

  private readUser(): UserProfile | null {
    try {
      const raw = localStorage.getItem(USER_KEY);
      return raw ? (JSON.parse(raw) as UserProfile) : null;
    } catch {
      return null;
    }
  }

  private writeStorage(key: string, value: string): void {
    try {
      localStorage.setItem(key, value);
    } catch {
      /* storage unavailable */
    }
  }

  private clearStorage(): void {
    try {
      localStorage.removeItem(JWT_KEY);
      localStorage.removeItem(USER_KEY);
    } catch {
      /* storage unavailable */
    }
  }
}
