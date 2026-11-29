import { Component, Input } from '@angular/core';

import {
  ACCOUNT_STATUS_LABEL,
  AccountStatus,
  InterventionStatus,
  OFFER_STATUS_LABEL,
  OfferStatus,
  REPORT_STATUS_LABEL,
  ReportStatus,
  REQUEST_STATUS_LABEL,
  RequestStatus,
  USER_ROLE_LABEL,
  UserRole,
  VERIFICATION_STATUS_LABEL,
  VerificationStatus
} from '../core/models';

export type BadgeStatusValue =
  | RequestStatus
  | OfferStatus
  | InterventionStatus
  | AccountStatus
  | VerificationStatus
  | ReportStatus
  | UserRole;

@Component({
  selector: 'app-status-badge',
  standalone: true,
  template: `
    <span class="badge" [class]="'badge badge-' + value.toLowerCase()">
      {{ label }}
    </span>
  `
})
export class StatusBadgeComponent {
  @Input({ required: true })
  value!: BadgeStatusValue;

  get label(): string {
    const interventionLabels: Record<InterventionStatus, string> = {
      PENDING: 'Pending',
      IN_PROGRESS: 'In progress',
      COMPLETED: 'Completed'
    };

    if (this.value === 'PENDING') {
      return 'Pending';
    }
    return (REQUEST_STATUS_LABEL as Record<string, string>)[this.value]
      ?? (OFFER_STATUS_LABEL as Record<string, string>)[this.value]
      ?? (interventionLabels as Record<string, string>)[this.value]
      ?? (ACCOUNT_STATUS_LABEL as Record<string, string>)[this.value]
      ?? (VERIFICATION_STATUS_LABEL as Record<string, string>)[this.value]
      ?? (REPORT_STATUS_LABEL as Record<string, string>)[this.value]
      ?? (USER_ROLE_LABEL as Record<string, string>)[this.value]
      ?? this.value;
  }
}
