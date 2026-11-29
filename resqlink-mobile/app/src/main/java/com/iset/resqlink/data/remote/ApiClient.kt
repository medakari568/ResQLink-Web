package com.iset.resqlink.data.remote

import android.util.Log
import com.iset.resqlink.data.local.SessionStore
import com.iset.resqlink.data.model.RefreshTokenRequest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Builds the Retrofit client and manages the session tokens.
 *
 * 1. AuthInterceptor adds "Authorization: Bearer <access token>" to every call.
 *    If the access token is about to expire, it is refreshed first (proactive refresh).
 * 2. TokenAuthenticator: if the server still answers 401, it calls POST /api/auth/refresh
 *    with the refresh token, saves the new tokens and replays the request once.
 * 3. If the refresh fails too (refresh token expired / revoked), the session is over:
 *    we emit an event and the UI goes back to the login screen.
 */
class ApiClient(private val sessionStore: SessionStore) {

    private val _sessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionExpired: SharedFlow<Unit> = _sessionExpired

    @Volatile private var currentBaseUrl: String? = null
    private var currentApi: ResQLinkApi? = null
    private var refreshApi: ResQLinkApi? = null
    private val refreshLock = Any()

    private fun isAuthCall(request: Request) = request.url.encodedPath.contains("/api/auth/")

    private val authInterceptor = Interceptor { chain ->
        val original = chain.request()
        if (isAuthCall(original)) return@Interceptor chain.proceed(original)

        // Proactive refresh: access token expired (or expires in less than 30 s).
        if (sessionStore.cachedToken != null &&
            System.currentTimeMillis() >= sessionStore.cachedTokenExpiresAt - 30_000
        ) {
            refreshTokens(sessionStore.cachedToken)
        }

        val token = sessionStore.cachedToken
        val request = if (token != null) {
            original.newBuilder().header("Authorization", "Bearer $token").build()
        } else original

        val response = chain.proceed(request)
        // Still 401 after the authenticator tried to refresh: the session is really over.
        if (response.code == 401 && token != null) {
            _sessionExpired.tryEmit(Unit)
        }
        response
    }

    private val tokenAuthenticator = Authenticator { _, response ->
        val request = response.request
        if (isAuthCall(request) || response.priorResponse != null) return@Authenticator null // try once
        val sentToken = request.header("Authorization")?.removePrefix("Bearer ")
        val newToken = refreshTokens(sentToken) ?: return@Authenticator null
        request.newBuilder().header("Authorization", "Bearer $newToken").build()
    }

    /**
     * Gets a new access token with the refresh token. Synchronized so that several parallel
     * calls do only one refresh. Returns the valid access token, or null if refresh is impossible.
     */
    private fun refreshTokens(tokenThatFailed: String?): String? = synchronized(refreshLock) {
        val current = sessionStore.cachedToken
        // Another thread already refreshed while we were waiting.
        if (current != null && current != tokenThatFailed &&
            System.currentTimeMillis() < sessionStore.cachedTokenExpiresAt - 30_000
        ) return current

        val refreshToken = sessionStore.cachedRefreshToken ?: return null
        val api = refreshApi ?: return null
        return try {
            val res = api.refreshCall(RefreshTokenRequest(refreshToken)).execute()
            val body = res.body()
            if (res.isSuccessful && body != null) {
                runBlocking { sessionStore.saveSession(body) }
                Log.i("ResQLink", "Access token refreshed")
                body.token
            } else null
        } catch (e: Exception) {
            Log.w("ResQLink", "Token refresh failed: ${e.message}")
            null
        }
    }

    private val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }

    private val okHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .authenticator(tokenAuthenticator)
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    /** Plain client for the refresh call itself (no interceptor/authenticator, so no loops). */
    private val refreshHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    /** Returns the API for this base URL (re-created if the user changed the server address). */
    @Synchronized
    fun api(baseUrl: String): ResQLinkApi {
        if (currentApi == null || currentBaseUrl != baseUrl) {
            currentApi = build(baseUrl, okHttp)
            refreshApi = build(baseUrl, refreshHttp)
            currentBaseUrl = baseUrl
        }
        return currentApi!!
    }

    private fun build(baseUrl: String, client: OkHttpClient): ResQLinkApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ResQLinkApi::class.java)
}
