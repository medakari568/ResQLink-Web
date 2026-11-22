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

export type UserRole = 'BENEFICIARY' | 'VOLUNTEER' | 'COORDINATOR' | 'ADMIN';
export type AccountStatus = 'ACTIVE' | 'SUSPENDED' | 'DELETED';
export type VerificationStatus = 'PENDING' | 'APPROVED' | 'REJECTED';
export type ReportTargetType = 'REQUEST' | 'USER';
export type ReportReason =
  | 'SPAM'
  | 'FRAUD'
  | 'HARASSMENT'
  | 'INAPPROPRIATE_CONTENT'
  | 'FAKE_ACCOUNT'
  | 'OTHER';
export type ReportStatus =
  | 'OPEN'
  | 'UNDER_REVIEW'
  | 'ACTION_TAKEN'
  | 'DISMISSED';
export type ModerationAction =
  | 'NONE'
  | 'REQUEST_REMOVED'
  | 'USER_SUSPENDED'
  | 'WARNING_ISSUED';

export interface UserProfile {
  id: string;
  fullName: string;
  email: string;
  phone?: string | null;
  location?: string | null;
  bio?: string | null;
  role: UserRole;
  accountStatus: AccountStatus;
  associationId?: string | null;
  associationName?: string | null;
  associationVerificationStatus?: VerificationStatus | null;
  createdAt?: string;
}

export interface AuthResponse {
  token: string;
  tokenType: string;
  expiresInSeconds: number;
  user: UserProfile;
}

export interface AssociationDto {
  id: string;
  name: string;
  registrationNumber?: string | null;
  description?: string | null;
  verificationStatus: VerificationStatus;
  verificationNote?: string | null;
  verifiedByUserId?: string | null;
  verifiedAt?: string | null;
  createdAt?: string;
  coordinatorId?: string | null;
  coordinatorName?: string | null;
  coordinatorEmail?: string | null;
}

export interface ModerationReportDto {
  id: string;
  reporterId: string;
  reporterName: string;
  targetType: ReportTargetType;
  targetId: string;
  reason: ReportReason;
  details: string;
  status: ReportStatus;
  actionTaken: ModerationAction;
  adminNote?: string | null;
  resolvedByAdminId?: string | null;
  createdAt: string;
  resolvedAt?: string | null;
}

export interface RegisterPayload {
  fullName: string;
  email: string;
  password: string;
  role: UserRole;
  phone?: string;
  location?: string;
  associationName?: string;
  registrationNumber?: string;
  associationDescription?: string;
}

export interface LoginPayload {
  email: string;
  password: string;
}

export interface ForgotPasswordResponse {
  message: string;
  resetToken: string;
  expiresAt: string;
}

export interface ResetPasswordPayload {
  token: string;
  newPassword: string;
}

export interface MessageResponse {
  message: string;
}

export interface UpdateProfilePayload {
  fullName: string;
  phone?: string;
  location?: string;
  bio?: string;
  currentPassword?: string;
  newPassword?: string;
}

export interface CreateReportPayload {
  targetType: ReportTargetType;
  targetId: string;
  reason: ReportReason;
  details: string;
}

export interface VerifyAssociationPayload {
  decision: 'APPROVED' | 'REJECTED';
  note?: string;
}

export interface ResolveReportPayload {
  resolution: 'ACTION_TAKEN' | 'DISMISSED';
  action: ModerationAction;
  adminNote?: string;
}

export const USER_ROLE_LABEL: Record<UserRole, string> = {
  BENEFICIARY: 'Beneficiary',
  VOLUNTEER: 'Volunteer',
  COORDINATOR: 'Coordinator',
  ADMIN: 'Admin'
};

export const ACCOUNT_STATUS_LABEL: Record<AccountStatus, string> = {
  ACTIVE: 'Active',
  SUSPENDED: 'Suspended',
  DELETED: 'Deleted'
};

export const VERIFICATION_STATUS_LABEL: Record<VerificationStatus, string> = {
  PENDING: 'Pending approval',
  APPROVED: 'Approved',
  REJECTED: 'Rejected'
};

export const REPORT_REASON_LABEL: Record<ReportReason, string> = {
  SPAM: 'Spam',
  FRAUD: 'Fraud or scam',
  HARASSMENT: 'Harassment',
  INAPPROPRIATE_CONTENT: 'Inappropriate content',
  FAKE_ACCOUNT: 'Fake account',
  OTHER: 'Other'
};

export const REPORT_STATUS_LABEL: Record<ReportStatus, string> = {
  OPEN: 'Open',
  UNDER_REVIEW: 'Under review',
  ACTION_TAKEN: 'Action taken',
  DISMISSED: 'Dismissed'
};

export const MODERATION_ACTION_LABEL: Record<ModerationAction, string> = {
  NONE: 'No action',
  REQUEST_REMOVED: 'Request removed',
  USER_SUSPENDED: 'User suspended',
  WARNING_ISSUED: 'Warning issued'
};
