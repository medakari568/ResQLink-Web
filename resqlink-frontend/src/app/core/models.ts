export type RequestCategory = 'GROCERIES' | 'CLOTHING' | 'TUTORING' | 'OTHER';
export type RequestStatus =
  | 'OPEN'
  | 'ASSIGNED'
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'CANCELLED';
export type OfferStatus =
  | 'PENDING'
  | 'ACCEPTED'
  | 'REJECTED'
  | 'WITHDRAWN';

export interface AssistanceRequest {
  id: string;
  title: string;
  description: string;
  location: string;
  preferredDate: string; // yyyy-MM-dd
  createdAt: string;
  status: RequestStatus;
  category: RequestCategory;
  associationId: string | null;
  associationName: string | null;
  deleted: boolean;
}

export interface RequestPayload {
  title: string;
  description: string;
  location: string;
  preferredDate: string;
  category: RequestCategory;
  associationId?: string;
  associationName?: string;
  beneficiaryKey?: string;
}

export interface VolunteerOffer {
  id: string;
  volunteerName: string;
  offeredAt: string;
  requestId: string;
  status: OfferStatus;
  volunteerKey?: string | null;
}

export interface VolunteerSummary {
  volunteerName: string;
  offerCount: number;
  acceptedCount: number;
}

export interface RequestFilter {
  category?: RequestCategory | '';
  location?: string;
  preferredDate?: string;
}

export interface CategoryMeta {
  value: RequestCategory;
  label: string;
  hint: string;
  color: string;
  tint: string;
  icon: string; // SVG path data, 24x24 stroke icon
}

export const CATEGORIES: CategoryMeta[] = [
  {
    value: 'GROCERIES', label: 'Groceries', hint: 'Shopping, meals, essentials',
    color: '#17714f', tint: '#dff3ea',
    icon: 'M6 6h15l-1.5 8.5H8L6 3H3 M9 20h.01 M18 20h.01'
  },
  {
    value: 'CLOTHING', label: 'Clothing', hint: 'Winter coats, school clothes',
    color: '#5b3fb5', tint: '#ebe6fa',
    icon: 'M8 3 3 6l2 4 2-1v12h10V9l2 1 2-4-5-3a4 4 0 0 1-8 0Z'
  },
  {
    value: 'TUTORING', label: 'Tutoring', hint: 'Homework, languages, exams',
    color: '#9a5800', tint: '#fdeccf',
    icon: 'M2 9l10-5 10 5-10 5L2 9Z M6 11.5V16c0 1.5 3 3 6 3s6-1.5 6-3v-4.5'
  },
  {
    value: 'OTHER', label: 'Other', hint: 'Anything else you need',
    color: '#24648f', tint: '#dcecf7',
    icon: 'M12 21s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 11c0 5.6-7 10-7 10Z'
  }
];

export function categoryMeta(value: RequestCategory): CategoryMeta {
  return CATEGORIES.find(c => c.value === value) ?? CATEGORIES[3];
}

export const REQUEST_STATUS_LABEL: Record<RequestStatus, string> = {
  OPEN: 'Pending',
  ASSIGNED: 'Pending',
  IN_PROGRESS: 'In progress',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled'
};

export const OFFER_STATUS_LABEL: Record<OfferStatus, string> = {
  PENDING: 'Waiting for answer',
  ACCEPTED: 'Accepted',
  REJECTED: 'Rejected',
  WITHDRAWN: 'Withdrawn'
};

export type InterventionStatus =
  | 'PENDING'
  | 'IN_PROGRESS'
  | 'COMPLETED';

export interface Intervention {
  id: string;
  requestId: string;
  offerId: string;
  volunteerName: string;
  status: InterventionStatus;
  createdAt: string;
  startedAt: string | null;
  completedAt: string | null;
  associationId: string | null;
  beneficiaryKey: string | null;
  volunteerKey: string | null;
  beneficiaryConfirmed: boolean;
  rating: number | null;
  ratingComment: string | null;
  confirmedAt: string | null;
}

export interface RatingSummary {
  average: number;
  count: number;
}

export interface AssociationStatistics {
  totalRequests: number;
  completedRequests: number;
  pendingRequests: number;
  ongoingInterventions: number;
  volunteersInvolved: number;
}

export interface UserNotification {
  id: string;
  recipientKey: string;
  recipientRole: 'BENEFICIARY' | 'VOLUNTEER';
  eventType: string;
  title: string;
  message: string;
  requestId: string | null;
  interventionId: string | null;
  createdAt: string;
  read: boolean;
}

export interface ConversationMessage {
  id: string;
  interventionId: string;
  senderRole: 'BENEFICIARY' | 'VOLUNTEER';
  body: string;
  sentAt: string;
}
