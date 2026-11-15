import { Component, Input } from '@angular/core';
import { OFFER_STATUS_LABEL, OfferStatus, REQUEST_STATUS_LABEL, RequestStatus } from '../core/models';

@Component({
  selector: 'app-status-badge',
  standalone: true,
  template: `<span class="badge" [class]="'badge badge-' + value.toLowerCase()">{{ label }}</span>`
})
export class StatusBadgeComponent {
  @Input({ required: true }) value!: RequestStatus | OfferStatus;

  get label(): string {
    return (REQUEST_STATUS_LABEL as Record<string, string>)[this.value]
      ?? (OFFER_STATUS_LABEL as Record<string, string>)[this.value]
      ?? this.value;
  }
}
