import { Injectable, signal } from '@angular/core';

export interface StoredOffer {
  offerId: string;
  requestId: string;
}

const KEYS = {
  requests: 'resqlink.myRequestIds',
  offers: 'resqlink.myOffers',
  name: 'resqlink.volunteerName'
};

/**
 * The backend has no accounts yet (Sprint 3), so this device remembers
 * which requests and offers belong to the person using it.
 */
@Injectable({ providedIn: 'root' })
export class SessionService {
  readonly requestIds = signal<string[]>(this.read<string[]>(KEYS.requests, []));
  readonly offers = signal<StoredOffer[]>(this.read<StoredOffer[]>(KEYS.offers, []));
  readonly volunteerName = signal<string>(this.read<string>(KEYS.name, ''));

  rememberRequest(id: string): void {
    if (this.requestIds().includes(id)) return;
    this.requestIds.update(list => [id, ...list]);
    this.write(KEYS.requests, this.requestIds());
  }

  forgetRequest(id: string): void {
    this.requestIds.update(list => list.filter(x => x !== id));
    this.write(KEYS.requests, this.requestIds());
  }

  rememberOffer(offer: StoredOffer): void {
    this.offers.update(list => [offer, ...list.filter(o => o.offerId !== offer.offerId)]);
    this.write(KEYS.offers, this.offers());
  }

  setVolunteerName(name: string): void {
    this.volunteerName.set(name);
    this.write(KEYS.name, name);
  }

  private read<T>(key: string, fallback: T): T {
    try {
      const raw = localStorage.getItem(key);
      return raw ? (JSON.parse(raw) as T) : fallback;
    } catch {
      return fallback;
    }
  }

  private write(key: string, value: unknown): void {
    try {
      localStorage.setItem(key, JSON.stringify(value));
    } catch {
      /* storage unavailable: the app still works for this session */
    }
  }
}
