package com.iset.resqlink.data.model

/*
 * Data classes that match the JSON of the Spring Boot backend.
 * UUIDs, dates and enums are kept as String: Gson reads them directly.
 */

// ---------- auth-service ----------

data class LoginRequest(val email: String, val password: String)

data class RegisterRequest(
    val fullName: String,
    val email: String,
    val password: String,
    val role: String,
    val phone: String? = null,
    val location: String? = null,
    val associationName: String? = null,
    val registrationNumber: String? = null,
    val associationDescription: String? = null
)

data class AuthResponse(
    val token: String,
    val tokenType: String?,
    val expiresInSeconds: Long,
    val user: UserProfile,
    /** Long-lived token for POST /api/auth/refresh (null when the server does not send a new one). */
    val refreshToken: String? = null,
    val refreshExpiresInSeconds: Long? = null
)

data class RefreshTokenRequest(val refreshToken: String)

data class UserProfile(
    val id: String,
    val fullName: String,
    val email: String,
    val phone: String?,
    val location: String?,
    val bio: String?,
    val role: String,
    val accountStatus: String?,
    val associationId: String?,
    val associationName: String?,
    val associationVerificationStatus: String?,
    val createdAt: String?
) {
    val isBeneficiary get() = role == Roles.BENEFICIARY
    val isVolunteer get() = role == Roles.VOLUNTEER
    val isCoordinator get() = role == Roles.COORDINATOR
    val isAdmin get() = role == Roles.ADMIN
    val isVerifiedCoordinator get() = isCoordinator && associationVerificationStatus == "APPROVED"
    val canCreateRequests get() = isBeneficiary || isVerifiedCoordinator || isAdmin
}

object Roles {
    const val BENEFICIARY = "BENEFICIARY"
    const val VOLUNTEER = "VOLUNTEER"
    const val COORDINATOR = "COORDINATOR"
    const val ADMIN = "ADMIN"
}

data class UpdateProfileRequest(
    val fullName: String,
    val phone: String?,
    val location: String?,
    val bio: String?,
    val currentPassword: String? = null,
    val newPassword: String? = null
)

data class ForgotPasswordRequest(val email: String)
data class ForgotPasswordResponse(val message: String?, val resetToken: String?, val expiresAt: String?)
data class ResetPasswordRequest(val token: String, val newPassword: String)
data class MessageResponse(val message: String?)

data class AssociationDto(
    val id: String,
    val name: String,
    val registrationNumber: String?,
    val description: String?,
    val verificationStatus: String,
    val verificationNote: String?,
    val createdAt: String?,
    val coordinatorName: String?,
    val coordinatorEmail: String?
)

data class VerifyAssociationRequest(val decision: String, val note: String?)
data class UpdateUserStatusRequest(val status: String)

data class CreateReportRequest(
    val targetType: String,
    val targetId: String,
    val reason: String,
    val details: String
)

data class ModerationReport(
    val id: String,
    val reporterId: String?,
    val reporterName: String?,
    val targetType: String,
    val targetId: String,
    val reason: String,
    val details: String?,
    val status: String,
    val actionTaken: String?,
    val adminNote: String?,
    val createdAt: String?,
    val resolvedAt: String?
)

data class ResolveReportRequest(val resolution: String, val action: String, val adminNote: String?)

// ---------- request-service ----------

data class AssistanceRequest(
    val id: String,
    val title: String,
    val description: String,
    val location: String,
    val preferredDate: String,
    val createdAt: String?,
    val status: String,
    val category: String,
    val associationId: String?,
    val associationName: String?,
    val beneficiaryKey: String? = null
)

data class RequestPayload(
    val title: String,
    val description: String,
    val location: String,
    val preferredDate: String,
    val category: String,
    val associationId: String? = null,
    val associationName: String? = null
)

object Categories {
    val all = listOf("GROCERIES", "CLOTHING", "TUTORING", "OTHER")
}

// ---------- offer-service ----------

data class VolunteerOffer(
    val id: String,
    val volunteerName: String,
    val volunteerKey: String?,
    val offeredAt: String?,
    val requestId: String,
    val status: String
)

data class Intervention(
    val id: String,
    val requestId: String,
    val offerId: String?,
    val volunteerName: String,
    val status: String,
    val createdAt: String?,
    val startedAt: String?,
    val completedAt: String?,
    val associationId: String?,
    val beneficiaryKey: String?,
    val volunteerKey: String?,
    val beneficiaryConfirmed: Boolean,
    val rating: Int?,
    val ratingComment: String?,
    val confirmedAt: String?
)

data class ConfirmHelpRequest(val rating: Int, val comment: String?)
data class RatingSummary(val average: Double, val count: Int)

data class AssociationStatistics(
    val totalRequests: Int,
    val completedRequests: Int,
    val pendingRequests: Int,
    val ongoingInterventions: Int,
    val volunteersInvolved: Int
)

data class UserNotification(
    val id: String,
    val recipientKey: String?,
    val recipientRole: String?,
    val eventType: String?,
    val title: String,
    val message: String,
    val requestId: String?,
    val interventionId: String?,
    val createdAt: String?,
    val read: Boolean
)

data class ConversationMessage(
    val id: String,
    val interventionId: String,
    val senderKey: String? = null,
    val senderRole: String?,
    val recipientKey: String? = null,
    val body: String,
    val sentAt: String?
)

data class SendMessageRequest(val body: String)

/** Error body sent by the Spring Boot services: {"status":403,"error":"Forbidden","message":"..."} */
data class ApiErrorBody(val status: Int?, val error: String?, val message: String?)
