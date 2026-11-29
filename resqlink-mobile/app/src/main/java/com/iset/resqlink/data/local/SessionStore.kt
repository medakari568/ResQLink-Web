package com.iset.resqlink.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.iset.resqlink.BuildConfig
import com.iset.resqlink.data.model.AuthResponse
import com.iset.resqlink.data.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "resqlink_prefs")

/**
 * The logged-in user and their tokens.
 * token = access token (JWT, short life). refreshToken = used to get a new access token without logging in again.
 */
data class Session(
    val token: String,
    val expiresAtMillis: Long,
    val user: UserProfile,
    val refreshToken: String?,
    val refreshExpiresAtMillis: Long
) {
    fun isAccessExpired(now: Long = System.currentTimeMillis()) = now >= expiresAtMillis
    fun canRefresh(now: Long = System.currentTimeMillis()) = refreshToken != null && now < refreshExpiresAtMillis
}

/**
 * Local storage with Preferences DataStore.
 * Everything here survives when the app is closed and opened again.
 */
class SessionStore(private val context: Context) {

    private val gson = Gson()

    private object Keys {
        val TOKEN = stringPreferencesKey("jwt_token")
        val EXPIRES_AT = longPreferencesKey("jwt_expires_at")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val REFRESH_EXPIRES_AT = longPreferencesKey("refresh_expires_at")
        val USER = stringPreferencesKey("user_json")
        val BASE_URL = stringPreferencesKey("base_url")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val LAST_EMAIL = stringPreferencesKey("last_email")
        val LAST_CATEGORY = stringPreferencesKey("last_category")
        val SEEN_NOTIFICATIONS = stringSetPreferencesKey("seen_notification_ids")
    }

    // Kept in memory so the OkHttp interceptor / authenticator can read them without suspending.
    @Volatile var cachedToken: String? = null
        private set
    @Volatile var cachedTokenExpiresAt: Long = 0
        private set
    @Volatile var cachedRefreshToken: String? = null
        private set

    val session: Flow<Session?> = context.dataStore.data.map { prefs -> prefs.toSession() }
    val baseUrl: Flow<String> = context.dataStore.data.map { it[Keys.BASE_URL] ?: BuildConfig.DEFAULT_BASE_URL }
    val darkTheme: Flow<Boolean> = context.dataStore.data.map { it[Keys.DARK_THEME] ?: false }
    val lastEmail: Flow<String> = context.dataStore.data.map { it[Keys.LAST_EMAIL] ?: "" }
    val lastCategory: Flow<String?> = context.dataStore.data.map { it[Keys.LAST_CATEGORY] }

    /**
     * Reads the saved session once (at app start).
     * - access token still valid -> session
     * - access token expired but refresh token valid -> session (the first API call refreshes it)
     * - both expired -> removed, the user must sign in
     */
    suspend fun loadSession(): Session? {
        val s = session.first()
        if (s == null || (s.isAccessExpired() && !s.canRefresh())) {
            if (s != null) clearSession()
            cache(null)
            return null
        }
        cache(s)
        return s
    }

    suspend fun currentUser(): UserProfile? = session.first()?.user

    /** Saves a login / register / refresh / profile response. Keeps the old refresh token if none is sent. */
    suspend fun saveSession(res: AuthResponse) =
        saveSession(res.token, res.expiresInSeconds, res.user, res.refreshToken, res.refreshExpiresInSeconds)

    suspend fun saveSession(
        token: String,
        expiresInSeconds: Long,
        user: UserProfile,
        refreshToken: String? = null,
        refreshExpiresInSeconds: Long? = null
    ) {
        val now = System.currentTimeMillis()
        val expiresAt = now + expiresInSeconds * 1000
        cachedToken = token
        cachedTokenExpiresAt = expiresAt
        if (refreshToken != null) cachedRefreshToken = refreshToken
        context.dataStore.edit {
            it[Keys.TOKEN] = token
            it[Keys.EXPIRES_AT] = expiresAt
            it[Keys.USER] = gson.toJson(user)
            it[Keys.LAST_EMAIL] = user.email
            if (refreshToken != null) {
                it[Keys.REFRESH_TOKEN] = refreshToken
                it[Keys.REFRESH_EXPIRES_AT] = now + (refreshExpiresInSeconds ?: 0L) * 1000
            }
        }
    }

    suspend fun clearSession() {
        cache(null)
        context.dataStore.edit {
            it.remove(Keys.TOKEN)
            it.remove(Keys.EXPIRES_AT)
            it.remove(Keys.REFRESH_TOKEN)
            it.remove(Keys.REFRESH_EXPIRES_AT)
            it.remove(Keys.USER)
            it.remove(Keys.SEEN_NOTIFICATIONS)
        }
    }

    suspend fun setBaseUrl(url: String) {
        val clean = url.trim().let { if (it.endsWith("/")) it else "$it/" }
        context.dataStore.edit { it[Keys.BASE_URL] = clean }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setLastCategory(category: String?) {
        context.dataStore.edit {
            if (category == null) it.remove(Keys.LAST_CATEGORY) else it[Keys.LAST_CATEGORY] = category
        }
    }

    /**
     * Ids of the requests this user created, like the web app keeps them in localStorage
     * (the backend hides beneficiaryKey in its JSON, and has no "my requests" endpoint).
     * Kept after logout so the list is still there next time.
     */
    suspend fun myRequestIds(userId: String): Set<String> =
        context.dataStore.data.first()[stringSetPreferencesKey("my_requests_$userId")] ?: emptySet()

    suspend fun addMyRequestIds(userId: String, ids: Collection<String>) {
        if (ids.isEmpty()) return
        val key = stringSetPreferencesKey("my_requests_$userId")
        context.dataStore.edit { it[key] = (it[key] ?: emptySet()) + ids }
    }

    suspend fun seenNotificationIds(): Set<String> =
        context.dataStore.data.first()[Keys.SEEN_NOTIFICATIONS] ?: emptySet()

    suspend fun addSeenNotificationIds(ids: Collection<String>) {
        context.dataStore.edit {
            it[Keys.SEEN_NOTIFICATIONS] = (it[Keys.SEEN_NOTIFICATIONS] ?: emptySet()) + ids
        }
    }

    private fun cache(s: Session?) {
        cachedToken = s?.token
        cachedTokenExpiresAt = s?.expiresAtMillis ?: 0
        cachedRefreshToken = s?.refreshToken
    }

    private fun Preferences.toSession(): Session? {
        val token = this[Keys.TOKEN] ?: return null
        val expires = this[Keys.EXPIRES_AT] ?: return null
        val userJson = this[Keys.USER] ?: return null
        val user = runCatching { gson.fromJson(userJson, UserProfile::class.java) }.getOrNull() ?: return null
        return Session(token, expires, user, this[Keys.REFRESH_TOKEN], this[Keys.REFRESH_EXPIRES_AT] ?: 0)
    }
}
