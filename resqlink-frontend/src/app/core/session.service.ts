import { Injectable, WritableSignal, signal } from '@angular/core';
import { UserProfile } from './models';

export interface StoredOffer {
  offerId: string;
  requestId: string;
}

const KEYS = {
  requests: 'resqlink.myRequestIds',
  offers: 'resqlink.myOffers',
  name: 'resqlink.volunteerName',
  associationId: 'resqlink.associationId',
  associationName: 'resqlink.associationName',
  beneficiaryKey: 'resqlink.beneficiaryKey',
  volunteerKey: 'resqlink.volunteerKey'
};

/**
 * Stores per-device request/offer references and syncs participant keys
 * from the authenticated user so Sprint 1/2 components continue working seamlessly.
 */
@Injectable({ providedIn: 'root' })
export class SessionService {
  readonly requestIds = signal<string[]>(this.read<string[]>(KEYS.requests, []));
  readonly offers = signal<StoredOffer[]>(this.read<StoredOffer[]>(KEYS.offers, []));
  readonly volunteerName = signal<string>(this.read<string>(KEYS.name, ''));
  readonly associationId = signal<string>(this.read<string>(KEYS.associationId, ''));
  readonly associationName = signal<string>(this.read<string>(KEYS.associationName, ''));
  readonly beneficiaryKey = signal<string>(this.read<string>(KEYS.beneficiaryKey, ''));
  readonly volunteerKey = signal<string>(this.read<string>(KEYS.volunteerKey, ''));

  syncFromAuth(user: UserProfile): void {
    this.beneficiaryKey.set(user.id);
    this.write(KEYS.beneficiaryKey, user.id);

    this.volunteerKey.set(user.id);
    this.write(KEYS.volunteerKey, user.id);

    this.volunteerName.set(user.fullName);
    this.write(KEYS.name, user.fullName);

    const assocId = user.associationId ?? '';
    const assocName = user.associationName ?? '';
    this.associationId.set(assocId);
    this.associationName.set(assocName);
    if (assocId) {
      this.write(KEYS.associationId, assocId);
    } else {
      this.remove(KEYS.associationId);
    }
    if (assocName) {
      this.write(KEYS.associationName, assocName);
    } else {
      this.remove(KEYS.associationName);
    }
  }

  clearAuthSync(): void {
    this.beneficiaryKey.set('');
    this.volunteerKey.set('');
    this.volunteerName.set('');
    this.associationId.set('');
    this.associationName.set('');
    this.remove(KEYS.beneficiaryKey);
    this.remove(KEYS.volunteerKey);
    this.remove(KEYS.name);
    this.remove(KEYS.associationId);
    this.remove(KEYS.associationName);
  }

  getOrCreateBeneficiaryKey(): string {
    return this.getOrCreateKey(this.beneficiaryKey, KEYS.beneficiaryKey);
  }

  getOrCreateVolunteerKey(): string {
    return this.getOrCreateKey(this.volunteerKey, KEYS.volunteerKey);
  }

  getOrCreateAssociationId(): string {
    const stored = this.associationId();
    if (stored) return stored;
    const id = globalThis.crypto?.randomUUID?.()
      ?? `${Date.now()}-${Math.random().toString(16).slice(2)}`;
    this.associationId.set(id);
    this.write(KEYS.associationId, id);
    return id;
  }

  setAssociationName(name: string): void {
    this.associationName.set(name);
    this.write(KEYS.associationName, name);
  }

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

  private remove(key: string): void {
    try {
      localStorage.removeItem(key);
    } catch {
      /* storage unavailable */
    }
  }

  private getOrCreateKey(
    target: WritableSignal<string>,
    key: string
  ): string {
    const stored = target();
    if (stored) return stored;
    const id = globalThis.crypto?.randomUUID?.()
      ?? `${Date.now()}-${Math.random().toString(16).slice(2)}`;
    target.set(id);
    this.write(key, id);
    return id;
  }
}
