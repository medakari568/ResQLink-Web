package com.iset.resqlink.data.remote

import com.iset.resqlink.data.model.*
import retrofit2.Response
import retrofit2.http.*

/**
 * All REST endpoints used by the mobile app.
 * One base URL (the Nginx gateway) routes each prefix to the right microservice:
 *  /api/auth, /api/users, /api/admin, /api/reports  -> auth-service    (8082)
 *  /api/requests                                    -> request-service (8080)
 *  /api/offers, /api/interventions,
 *  /api/notifications, /api/messages                -> offer-service   (8081)
 */
interface ResQLinkApi {

    // ----- Authentication (auth-service) -----
    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): AuthResponse

    @POST("api/auth/register")
    suspend fun register(@Body body: RegisterRequest): AuthResponse

    @POST("api/auth/forgot-password")
    suspend fun forgotPassword(@Body body: ForgotPasswordRequest): ForgotPasswordResponse

    @POST("api/auth/logout")
    suspend fun logout(@Body body: RefreshTokenRequest): Response<Unit>

    /** Not suspend: called synchronously by the OkHttp Authenticator when the access token expired. */
    @POST("api/auth/refresh")
    fun refreshCall(@Body body: RefreshTokenRequest): retrofit2.Call<AuthResponse>

    @POST("api/auth/reset-password")
    suspend fun resetPassword(@Body body: ResetPasswordRequest): MessageResponse

    // ----- Profile -----
    @GET("api/users/me")
    suspend fun me(): UserProfile

    @PUT("api/users/me")
    suspend fun updateMe(@Body body: UpdateProfileRequest): AuthResponse

    // ----- Requests (request-service) -----
    @GET("api/requests")
    suspend fun allRequests(): List<AssistanceRequest>

    @GET("api/requests/mine")
    suspend fun myRequests(): List<AssistanceRequest>

    @GET("api/requests/filter")
    suspend fun filterRequests(
        @Query("category") category: String?,
        @Query("location") location: String?,
        @Query("preferredDate") preferredDate: String? = null
    ): List<AssistanceRequest>

    @GET("api/requests/{id}")
    suspend fun request(@Path("id") id: String): AssistanceRequest

    @GET("api/requests/association/{associationId}")
    suspend fun associationRequests(@Path("associationId") associationId: String): List<AssistanceRequest>

    @POST("api/requests")
    suspend fun createRequest(@Body body: RequestPayload): AssistanceRequest

    @PUT("api/requests/{id}")
    suspend fun updateRequest(@Path("id") id: String, @Body body: RequestPayload): AssistanceRequest

    @PATCH("api/requests/{id}/cancel")
    suspend fun cancelRequest(@Path("id") id: String): AssistanceRequest

    @DELETE("api/requests/{id}")
    suspend fun deleteRequest(
        @Path("id") id: String,
        @Query("associationId") associationId: String?
    ): Response<Unit>

    // ----- Offers (offer-service) -----
    @POST("api/offers")
    suspend fun createOffer(@Query("requestId") requestId: String): VolunteerOffer

    @GET("api/offers/request/{requestId}")
    suspend fun offersForRequest(@Path("requestId") requestId: String): List<VolunteerOffer>

    @PATCH("api/offers/{offerId}/accept")
    suspend fun acceptOffer(
        @Path("offerId") offerId: String,
        @Query("associationId") associationId: String?
    ): VolunteerOffer

    @PATCH("api/offers/{offerId}/withdraw")
    suspend fun withdrawOffer(@Path("offerId") offerId: String): VolunteerOffer

    // ----- Interventions -----
    @GET("api/interventions/request/{requestId}")
    suspend fun interventionsForRequest(@Path("requestId") requestId: String): List<Intervention>

    @GET("api/interventions/volunteer")
    suspend fun myInterventions(): List<Intervention>

    @PATCH("api/interventions/{id}/status")
    suspend fun updateInterventionStatus(
        @Path("id") id: String,
        @Query("status") status: String
    ): Intervention

    @POST("api/interventions/{id}/confirmation")
    suspend fun confirmHelp(@Path("id") id: String, @Body body: ConfirmHelpRequest): Intervention

    @GET("api/interventions/rating-summary")
    suspend fun ratingSummary(@Query("volunteerName") volunteerName: String): RatingSummary

    @GET("api/interventions/association/{associationId}/statistics")
    suspend fun associationStatistics(@Path("associationId") associationId: String): AssociationStatistics

    // ----- Notifications & messages -----
    @GET("api/notifications")
    suspend fun notifications(): List<UserNotification>

    @PATCH("api/notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: String): UserNotification

    @PATCH("api/notifications/read-all")
    suspend fun markAllNotificationsRead(): Response<Unit>

    @GET("api/messages/intervention/{interventionId}")
    suspend fun messages(@Path("interventionId") interventionId: String): List<ConversationMessage>

    @POST("api/messages/intervention/{interventionId}")
    suspend fun sendMessage(
        @Path("interventionId") interventionId: String,
        @Body body: SendMessageRequest
    ): ConversationMessage

    // ----- Abuse reports -----
    @POST("api/reports")
    suspend fun createReport(@Body body: CreateReportRequest): ModerationReport

    @GET("api/reports/my")
    suspend fun myReports(): List<ModerationReport>

    // ----- Admin -----
    @GET("api/admin/users")
    suspend fun adminUsers(@Query("search") search: String?): List<UserProfile>

    @PATCH("api/admin/users/{id}/status")
    suspend fun adminSetUserStatus(@Path("id") id: String, @Body body: UpdateUserStatusRequest): UserProfile

    @GET("api/admin/associations")
    suspend fun adminAssociations(@Query("status") status: String?): List<AssociationDto>

    @PATCH("api/admin/associations/{id}/verify")
    suspend fun adminVerifyAssociation(@Path("id") id: String, @Body body: VerifyAssociationRequest): AssociationDto

    @GET("api/admin/reports")
    suspend fun adminReports(@Query("status") status: String?): List<ModerationReport>

    @PATCH("api/admin/reports/{id}/resolve")
    suspend fun adminResolveReport(@Path("id") id: String, @Body body: ResolveReportRequest): ModerationReport
}
