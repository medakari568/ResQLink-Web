import { Injectable, computed, inject, signal } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { Subject, catchError, filter, forkJoin, merge, of, switchMap, timer } from 'rxjs';
import { AssistanceRequest, VolunteerOffer } from './models';
import { OfferApi } from './offer.service';
import { RequestApi } from './request.service';
import { SessionService } from './session.service';

export interface AppNotification {
  id: string;
  kind: 'offer' | 'chosen' | 'not-chosen' | 'request';
  title: string;
  text: string;
  link: string[];
  at: string | null;
  read: boolean;
}

const KEYS = { read: 'resqlink.readNotifications', since: 'resqlink.notificationsSince' };
const POLL_MS = 30_000;

/**
 * The backend has no notification endpoint (US-16 is out of scope), so notifications
 * are derived from data both services already expose:
 *  - beneficiary: every offer received on one of my requests
 *  - volunteer: my offer was chosen / another volunteer was chosen
 *  - volunteer: a new open request was published after this device first opened the app
 * Read state is kept on this device.
 */
@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly requestApi = inject(RequestApi);
  private readonly offerApi = inject(OfferApi);
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);

  private readonly items = signal<Omit<AppNotification, 'read'>[]>([]);
  private readonly readIds = signal<Set<string>>(new Set(this.read<string[]>(KEYS.read, [])));
  private readonly since = this.initSince();
  private readonly trigger$ = new Subject<void>();

  readonly notifications = computed<AppNotification[]>(() =>
    this.items()
      .map(n => ({ ...n, read: this.readIds().has(n.id) }))
      .sort((a, b) => Number(a.read) - Number(b.read) || this.time(b.at) - this.time(a.at)));

  readonly unreadCount = computed(() => this.notifications().filter(n => !n.read).length);

  start(): void {
    merge(
      timer(0, POLL_MS),
      this.trigger$,
      this.router.events.pipe(filter(e => e instanceof NavigationEnd))
    ).pipe(switchMap(() => this.fetch())).subscribe(list => {
      if (list) this.items.set(list);
    });
  }

  refresh(): void { this.trigger$.next(); }

  markRead(id: string): void {
    if (this.readIds().has(id)) return;
    this.readIds.update(s => new Set(s).add(id));
    this.persistRead();
  }

  markAllRead(): void {
    this.readIds.update(s => {
      const next = new Set(s);
      this.items().forEach(n => next.add(n.id));
      return next;
    });
    this.persistRead();
  }

  private fetch() {
    const myRequestIds = this.session.requestIds();
    const myOffers = this.session.offers();

    return this.requestApi.getAll().pipe(
      switchMap(all => {
        const byId = new Map(all.map(r => [r.id, r]));
        const requestIdsToCheck = [...new Set([...myRequestIds, ...myOffers.map(o => o.requestId)])]
          .filter(id => byId.has(id));

        const offers$ = requestIdsToCheck.length === 0
          ? of([] as { id: string; offers: VolunteerOffer[] | null }[])
          : forkJoin(requestIdsToCheck.map(id => this.offerApi.getByRequest(id).pipe(
              catchError(() => of(null)),
              switchMap(offers => of({ id, offers }))
            )));

        return offers$.pipe(switchMap(results => of(this.build(all, byId, results))));
      }),
      catchError(() => of(null))
    );
  }

  private build(
    all: AssistanceRequest[],
    byId: Map<string, AssistanceRequest>,
    results: { id: string; offers: VolunteerOffer[] | null }[]
  ): Omit<AppNotification, 'read'>[] {
    const out: Omit<AppNotification, 'read'>[] = [];
    const offersByRequest = new Map(results.map(r => [r.id, r.offers]));
    const myRequestIds = new Set(this.session.requestIds());

    // Beneficiary: offers received on my requests
    for (const id of myRequestIds) {
      const req = byId.get(id);
      const offers = offersByRequest.get(id);
      if (!req || !offers) continue;
      for (const o of offers) {
        out.push({
          id: `offer:${o.id}`,
          kind: 'offer',
          title: 'New offer received',
          text: `${o.volunteerName || 'A volunteer'} offered to help with "${req.title}".`,
          link: ['/beneficiary/requests', req.id],
          at: o.offeredAt
        });
      }
    }

    // Volunteer: outcome of my offers
    for (const mine of this.session.offers()) {
      const req = byId.get(mine.requestId);
      const offer = offersByRequest.get(mine.requestId)?.find(o => o.id === mine.offerId);
      if (!req || !offer) continue;
      if (offer.status === 'ACCEPTED') {
        out.push({
          id: `chosen:${offer.id}`, kind: 'chosen', title: 'You were chosen',
          text: `Your offer for "${req.title}" was accepted. Thank you for helping.`,
          link: ['/volunteer/offers'], at: null
        });
      } else if (offer.status === 'REJECTED') {
        out.push({
          id: `not-chosen:${offer.id}`, kind: 'not-chosen', title: 'Another volunteer was chosen',
          text: `Your offer for "${req.title}" was not selected.`,
          link: ['/volunteer/offers'], at: null
        });
      }
    }

    // Volunteer: new open requests published since this device first opened the app
    for (const r of all) {
      if (r.status !== 'OPEN' || myRequestIds.has(r.id)) continue;
      if (this.time(r.createdAt) < this.since) continue;
      out.push({
        id: `request:${r.id}`, kind: 'request', title: 'New request nearby',
        text: `${r.title} · ${r.location}`,
        link: ['/volunteer/requests', r.id], at: r.createdAt
      });
    }
    return out;
  }

  private time(value: string | null): number {
    if (!value) return Number.MAX_SAFE_INTEGER;
    const t = new Date(value).getTime();
    return Number.isNaN(t) ? 0 : t;
  }

  private initSince(): number {
    const stored = this.read<number>(KEYS.since, 0);
    if (stored) return stored;
    const now = Date.now();
    this.write(KEYS.since, now);
    return now;
  }

  private persistRead(): void {
    this.write(KEYS.read, [...this.readIds()].slice(-500));
  }

  private read<T>(key: string, fallback: T): T {
    try {
      const raw = localStorage.getItem(key);
      return raw ? (JSON.parse(raw) as T) : fallback;
    } catch { return fallback; }
  }

  private write(key: string, value: unknown): void {
    try { localStorage.setItem(key, JSON.stringify(value)); } catch { /* ignore */ }
  }
}
