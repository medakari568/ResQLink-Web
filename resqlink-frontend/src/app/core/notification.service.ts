import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { Subject, catchError, filter, forkJoin, map, merge, of, switchMap, timer } from 'rxjs';
import { UserNotification } from './models';
import { SessionService } from './session.service';

export interface AppNotification extends UserNotification {
  kind: 'offer' | 'chosen' | 'not-chosen' | 'status' | 'message';
  text: string;
  link: string[];
  at: string;
}

const POLL_MS = 30_000;

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly http = inject(HttpClient);
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);
  private readonly trigger$ = new Subject<void>();
  private readonly items = signal<AppNotification[]>([]);

  readonly loadError = signal<string | null>(null);
  readonly notifications = computed(() => this.items()
    .slice()
    .sort((a, b) => Number(a.read) - Number(b.read)
      || new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()));
  readonly unreadCount = computed(() =>
    this.notifications().filter(notification => !notification.read).length);

  start(): void {
    merge(
      timer(0, POLL_MS),
      this.trigger$,
      this.router.events.pipe(filter(event => event instanceof NavigationEnd))
    ).pipe(switchMap(() => this.fetch())).subscribe({
      next: items => {
        if (items) {
          this.items.set(items);
          this.loadError.set(null);
        }
      },
      error: () => this.loadError.set('Notifications could not be loaded.')
    });
  }

  refresh(): void {
    this.trigger$.next();
  }

  markRead(id: string): void {
    const item = this.items().find(notification => notification.id === id);
    if (!item || item.read) return;
    const params = new HttpParams().set('recipientKey', item.recipientKey);
    this.http.patch<UserNotification>(
      `/api/notifications/${id}/read`, null, { params }
    ).subscribe({
      next: updated => this.items.update(items =>
        items.map(notification => notification.id === id
          ? this.toAppNotification({
              ...updated,
              recipientKey: item.recipientKey
            }) : notification)),
      error: () => this.loadError.set('Could not mark notification as read.')
    });
  }

  markAllRead(): void {
    const keys = [...new Set(this.items()
      .filter(notification => !notification.read)
      .map(notification => notification.recipientKey))];
    if (keys.length === 0) return;
    forkJoin(keys.map(key => this.http.patch<void>(
      '/api/notifications/read-all',
      null,
      { params: new HttpParams().set('recipientKey', key) }
    ))).subscribe({
      next: () => this.items.update(items =>
        items.map(notification => ({ ...notification, read: true }))),
      error: () => this.loadError.set('Could not mark notifications as read.')
    });
  }

  private fetch() {
    const keys = [...new Set([
      this.session.beneficiaryKey(),
      this.session.volunteerKey()
    ].filter(Boolean))];
    if (keys.length === 0) return of([] as AppNotification[]);

    return forkJoin(keys.map(key => this.http.get<UserNotification[]>(
      '/api/notifications',
      { params: new HttpParams().set('recipientKey', key) }
    ).pipe(
      map(items => items.map(item => ({ ...item, recipientKey: key })))
    ))).pipe(
      map(groups => groups.flat().map(item => this.toAppNotification(item))),
      catchError(() => {
        this.loadError.set('Notifications could not be loaded. Check that the services are running.');
        return of(null);
      })
    );
  }

  private toAppNotification(notification: UserNotification): AppNotification {
    const kind = notification.eventType === 'NEW_OFFER'
      ? 'offer'
      : notification.eventType === 'OFFER_ACCEPTED'
        ? 'chosen'
        : notification.eventType === 'OFFER_NOT_SELECTED'
          ? 'not-chosen'
          : notification.eventType === 'NEW_MESSAGE'
            ? 'message'
            : 'status';
    const link = notification.eventType === 'NEW_MESSAGE'
        && notification.interventionId
      ? ['/conversations', notification.interventionId]
      : notification.recipientRole === 'BENEFICIARY' && notification.requestId
        ? ['/beneficiary/requests', notification.requestId]
        : notification.eventType === 'INTERVENTION_STATUS_CHANGED'
          ? ['/volunteer/history']
          : ['/volunteer/offers'];
    return {
      ...notification,
      kind,
      text: notification.message,
      link,
      at: notification.createdAt
    };
  }
}
