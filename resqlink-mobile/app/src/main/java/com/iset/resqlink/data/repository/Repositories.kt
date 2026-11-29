package com.iset.resqlink.data.repository

import com.iset.resqlink.data.local.SessionStore
import com.iset.resqlink.data.model.*
import com.iset.resqlink.data.remote.ApiClient
import com.iset.resqlink.data.remote.ResQLinkApi
import com.iset.resqlink.util.ApiResult
import com.iset.resqlink.util.apiCall
import kotlinx.coroutines.flow.first
import retrofit2.HttpException
import retrofit2.Response

/** Common base: gives each repository the API for the current server address. */
abstract class BaseRepository(
    protected val apiClient: ApiClient,
    protected val sessionStore: SessionStore
) {
    protected suspend fun api(): ResQLinkApi = apiClient.api(sessionStore.baseUrl.first())

    /** For calls that return "204 No Content". */
    protected fun Response<Unit>.orThrow() {
        if (!isSuccessful) throw HttpException(this)
    }
}

/** Login, register, password reset, profile. */
class AuthRepository(apiClient: ApiClient, sessionStore: SessionStore) :
    BaseRepository(apiClient, sessionStore) {

    suspend fun login(email: String, password: String): ApiResult<UserProfile> = apiCall {
        val res = api().login(LoginRequest(email.trim(), password))
        sessionStore.saveSession(res)
        res.user
    }

    suspend fun register(body: RegisterRequest): ApiResult<UserProfile> = apiCall {
        val res = api().register(body)
        sessionStore.saveSession(res)
        res.user
    }

    suspend fun forgotPassword(email: String) = apiCall { api().forgotPassword(ForgotPasswordRequest(email.trim())) }

    suspend fun resetPassword(token: String, newPassword: String) =
        apiCall { api().resetPassword(ResetPasswordRequest(token.trim(), newPassword)) }

    suspend fun refreshProfile(): ApiResult<UserProfile> = apiCall { api().me() }

    /** The server sends a new token after a profile update (the name is inside the JWT). */
    suspend fun updateProfile(body: UpdateProfileRequest): ApiResult<UserProfile> = apiCall {
        val res = api().updateMe(body)
        sessionStore.saveSession(res) // keeps the current refresh token (the server sends none here)
        res.user
    }

    suspend fun myReports() = apiCall { api().myReports() }

    suspend fun report(targetId: String, reason: String, details: String) =
        apiCall { api().createReport(CreateReportRequest("REQUEST", targetId, reason, details)) }

    /** Revokes the refresh token on the server (best effort), then clears the local session. */
    suspend fun logout() {
        sessionStore.cachedRefreshToken?.let { rt -> runCatching { api().logout(RefreshTokenRequest(rt)) } }
        sessionStore.clearSession()
    }
}

/** Help requests (request-service). */
class RequestRepository(apiClient: ApiClient, sessionStore: SessionStore) :
    BaseRepository(apiClient, sessionStore) {

    /** Open requests, optionally filtered by category and city. */
    suspend fun available(category: String?, location: String?) =
        apiCall { api().filterRequests(category, location?.takeIf { it.isNotBlank() }) }

    suspend fun all() = apiCall { api().allRequests() }

    /**
     * Requests of the logged-in beneficiary, with the original backend API:
     * ids saved on this phone when a request is created + request ids found in the user notifications
     * (new offer, status change, message: they only reach the owner of the request).
     */
    suspend fun mine(): ApiResult<List<AssistanceRequest>> = apiCall {
        val user = sessionStore.currentUser() ?: return@apiCall emptyList()
        val fromNotifications = runCatching {
            api().notifications().filter { it.recipientRole == "BENEFICIARY" }.mapNotNull { it.requestId }
        }.getOrDefault(emptyList())
        sessionStore.addMyRequestIds(user.id, fromNotifications)
        val ids = sessionStore.myRequestIds(user.id)
        if (ids.isEmpty()) emptyList()
        else api().allRequests().filter { it.id in ids }.sortedByDescending { it.createdAt }
    }

    suspend fun forAssociation(associationId: String) =
        apiCall { api().associationRequests(associationId).sortedByDescending { it.createdAt } }

    suspend fun get(id: String) = apiCall { api().request(id) }

    suspend fun create(body: RequestPayload) = apiCall {
        val created = api().createRequest(body)
        sessionStore.currentUser()?.let { sessionStore.addMyRequestIds(it.id, listOf(created.id)) }
        created
    }

    suspend fun update(id: String, body: RequestPayload) = apiCall { api().updateRequest(id, body) }

    suspend fun cancel(id: String) = apiCall { api().cancelRequest(id) }

    suspend fun delete(id: String, associationId: String?) =
        apiCall { api().deleteRequest(id, associationId).orThrow() }
}

/** Offers, interventions, ratings, notifications and messages (offer-service). */
class HelpRepository(apiClient: ApiClient, sessionStore: SessionStore) :
    BaseRepository(apiClient, sessionStore) {

    suspend fun offer(requestId: String) = apiCall { api().createOffer(requestId) }
    suspend fun offers(requestId: String) =
        apiCall { api().offersForRequest(requestId).sortedByDescending { it.offeredAt } }
    suspend fun accept(offerId: String, associationId: String?) = apiCall { api().acceptOffer(offerId, associationId) }
    suspend fun withdraw(offerId: String) = apiCall { api().withdrawOffer(offerId) }

    suspend fun interventions(requestId: String) =
        apiCall { api().interventionsForRequest(requestId).sortedByDescending { it.createdAt } }

    /** Volunteer history, with the title of each request. */
    suspend fun myMissions(): ApiResult<List<Pair<Intervention, AssistanceRequest?>>> = apiCall {
        val list = api().myInterventions()
        val requests = runCatching { api().allRequests() }.getOrDefault(emptyList()).associateBy { it.id }
        list.map { it to requests[it.requestId] }
    }

    /** Ids of the missions of the logged-in volunteer (the backend hides volunteerKey in the JSON). */
    suspend fun myInterventionIds() = apiCall { api().myInterventions().map { it.id }.toSet() }

    suspend fun updateStatus(interventionId: String, status: String) =
        apiCall { api().updateInterventionStatus(interventionId, status) }

    suspend fun confirm(interventionId: String, rating: Int, comment: String?) =
        apiCall { api().confirmHelp(interventionId, ConfirmHelpRequest(rating, comment?.takeIf { it.isNotBlank() })) }

    suspend fun ratingSummary(volunteerName: String) = apiCall { api().ratingSummary(volunteerName) }

    suspend fun statistics(associationId: String) = apiCall { api().associationStatistics(associationId) }

    suspend fun notifications() = apiCall { api().notifications().sortedByDescending { it.createdAt } }
    suspend fun markRead(id: String) = apiCall { api().markNotificationRead(id) }
    suspend fun markAllRead() = apiCall { api().markAllNotificationsRead().orThrow() }

    suspend fun messages(interventionId: String) =
        apiCall { api().messages(interventionId).sortedBy { it.sentAt } }
    suspend fun send(interventionId: String, body: String) =
        apiCall { api().sendMessage(interventionId, SendMessageRequest(body.trim())) }
}

/** Admin control center (auth-service). */
class AdminRepository(apiClient: ApiClient, sessionStore: SessionStore) :
    BaseRepository(apiClient, sessionStore) {

    suspend fun users(search: String?) = apiCall { api().adminUsers(search?.takeIf { it.isNotBlank() }) }
    suspend fun setUserStatus(id: String, status: String) =
        apiCall { api().adminSetUserStatus(id, UpdateUserStatusRequest(status)) }

    suspend fun associations() = apiCall { api().adminAssociations(null).sortedBy { it.verificationStatus != "PENDING" } }
    suspend fun verify(id: String, approve: Boolean, note: String?) =
        apiCall { api().adminVerifyAssociation(id, VerifyAssociationRequest(if (approve) "APPROVED" else "REJECTED", note)) }

    suspend fun reports() = apiCall { api().adminReports(null).sortedBy { it.status != "OPEN" } }
    suspend fun resolve(id: String, removeRequest: Boolean, note: String?) = apiCall {
        api().adminResolveReport(
            id,
            if (removeRequest) ResolveReportRequest("ACTION_TAKEN", "REQUEST_REMOVED", note)
            else ResolveReportRequest("DISMISSED", "NONE", note)
        )
    }
}
