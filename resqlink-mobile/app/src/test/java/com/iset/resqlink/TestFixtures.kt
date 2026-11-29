package com.iset.resqlink

import com.google.gson.Gson
import com.iset.resqlink.data.local.SessionStore
import com.iset.resqlink.data.model.AssistanceRequest
import com.iset.resqlink.data.model.AuthResponse
import com.iset.resqlink.data.model.Roles
import com.iset.resqlink.data.model.UserProfile
import okhttp3.mockwebserver.MockResponse

internal object TestFixtures {
    val gson = Gson()

    fun user(
        id: String = "user-1",
        fullName: String = "Amira Ben Salah",
        email: String = "amira@resqlink.tn",
        role: String = Roles.BENEFICIARY,
        accountStatus: String = "ACTIVE",
        associationId: String? = null,
        associationName: String? = null,
        associationVerificationStatus: String? = null
    ) = UserProfile(
        id = id,
        fullName = fullName,
        email = email,
        phone = "+21655000111",
        location = "Bizerte",
        bio = "Community member",
        role = role,
        accountStatus = accountStatus,
        associationId = associationId,
        associationName = associationName,
        associationVerificationStatus = associationVerificationStatus,
        createdAt = "2026-11-01T10:00:00"
    )

    fun authResponse(
        token: String = "access-token-1",
        expiresInSeconds: Long = 3600,
        user: UserProfile = user(),
        refreshToken: String? = "refresh-token-1",
        refreshExpiresInSeconds: Long? = 86400
    ) = AuthResponse(
        token = token,
        tokenType = "Bearer",
        expiresInSeconds = expiresInSeconds,
        user = user,
        refreshToken = refreshToken,
        refreshExpiresInSeconds = refreshExpiresInSeconds
    )

    fun request(
        id: String = "req-1",
        title: String = "Weekly groceries",
        description: String = "Need food staples for a family of four.",
        location: String = "Bizerte",
        preferredDate: String = "2026-12-05",
        createdAt: String? = "2026-11-29T10:00:00",
        status: String = "OPEN",
        category: String = "GROCERIES",
        associationId: String? = null,
        associationName: String? = null
    ) = AssistanceRequest(
        id = id,
        title = title,
        description = description,
        location = location,
        preferredDate = preferredDate,
        createdAt = createdAt,
        status = status,
        category = category,
        associationId = associationId,
        associationName = associationName
    )

    fun jsonResponse(body: Any, code: Int = 200): MockResponse =
        MockResponse()
            .setResponseCode(code)
            .addHeader("Content-Type", "application/json")
            .setBody(if (body is String) body else gson.toJson(body))

    suspend fun resetStore(store: SessionStore, baseUrl: String = BuildConfig.DEFAULT_BASE_URL) {
        store.clearSession()
        store.setDarkTheme(false)
        store.setLastCategory(null)
        store.setBaseUrl(baseUrl)
    }
}
