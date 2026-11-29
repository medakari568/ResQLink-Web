package com.iset.resqlink

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.iset.resqlink.data.local.SessionStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SessionStoreTest {

    private lateinit var context: Context
    private lateinit var store: SessionStore

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        store = SessionStore(context)
        TestFixtures.resetStore(store)
    }

    @After
    fun tearDown() = runBlocking {
        TestFixtures.resetStore(store)
    }

    @Test
    fun saveSession_and_loadSession_validToken_persistsAcrossInstances() = runBlocking {
        val user = TestFixtures.user(email = "persisted@resqlink.tn")
        store.saveSession(TestFixtures.authResponse(token = "jwt-123", expiresInSeconds = 3600, user = user, refreshToken = "ref-456", refreshExpiresInSeconds = 7200))

        assertEquals("jwt-123", store.cachedToken)
        assertEquals("ref-456", store.cachedRefreshToken)

        // New SessionStore instance reading from the same DataStore
        val freshStore = SessionStore(context)
        val loaded = freshStore.loadSession()
        assertNotNull(loaded)
        assertEquals("jwt-123", loaded!!.token)
        assertEquals("ref-456", loaded.refreshToken)
        assertEquals(user, loaded.user)
        assertEquals("jwt-123", freshStore.cachedToken)
        assertEquals("ref-456", freshStore.cachedRefreshToken)
        assertEquals("persisted@resqlink.tn", freshStore.lastEmail.first())
    }

    @Test
    fun saveSession_withoutRefreshToken_preservesExistingRefreshToken() = runBlocking {
        val user = TestFixtures.user(fullName = "Old Name")
        store.saveSession(TestFixtures.authResponse(token = "tok-1", user = user, refreshToken = "keep-me", refreshExpiresInSeconds = 7200))

        val updatedUser = user.copy(fullName = "New Name")
        store.saveSession(token = "tok-2", expiresInSeconds = 3600, user = updatedUser, refreshToken = null, refreshExpiresInSeconds = null)

        val loaded = SessionStore(context).loadSession()
        assertNotNull(loaded)
        assertEquals("tok-2", loaded!!.token)
        assertEquals("keep-me", loaded.refreshToken)
        assertEquals("New Name", loaded.user.fullName)
        assertEquals("keep-me", store.cachedRefreshToken)
    }

    @Test
    fun loadSession_expiredAccessWithValidRefresh_keepsSessionForRefresh() = runBlocking {
        val user = TestFixtures.user()
        store.saveSession(
            token = "expired-access",
            expiresInSeconds = -60,
            user = user,
            refreshToken = "still-valid-refresh",
            refreshExpiresInSeconds = 3600
        )

        val freshStore = SessionStore(context)
        val loaded = freshStore.loadSession()
        assertNotNull(loaded)
        assertEquals("expired-access", loaded!!.token)
        assertEquals("still-valid-refresh", loaded.refreshToken)
        assertEquals("still-valid-refresh", freshStore.cachedRefreshToken)
    }

    @Test
    fun loadSession_bothExpired_clearsSessionAndReturnsNull() = runBlocking {
        store.saveSession(
            token = "expired-access",
            expiresInSeconds = -60,
            user = TestFixtures.user(),
            refreshToken = "expired-refresh",
            refreshExpiresInSeconds = -10
        )

        val freshStore = SessionStore(context)
        val loaded = freshStore.loadSession()
        assertNull(loaded)
        assertNull(freshStore.cachedToken)
        assertNull(freshStore.cachedRefreshToken)
        assertNull(freshStore.currentUser())
    }

    @Test
    fun preferences_darkTheme_baseUrl_lastCategory_seenNotifications_persist() = runBlocking {
        store.setDarkTheme(true)
        store.setBaseUrl("  http://192.168.1.42:4200  ")
        store.setLastCategory("TUTORING")
        store.addSeenNotificationIds(listOf("n1", "n2"))
        store.addMyRequestIds("user-1", listOf("r1", "r2"))

        val freshStore = SessionStore(context)
        assertTrue(freshStore.darkTheme.first())
        assertEquals("http://192.168.1.42:4200/", freshStore.baseUrl.first())
        assertEquals("TUTORING", freshStore.lastCategory.first())
        assertEquals(setOf("n1", "n2"), freshStore.seenNotificationIds())
        assertEquals(setOf("r1", "r2"), freshStore.myRequestIds("user-1"))

        freshStore.setLastCategory(null)
        assertNull(SessionStore(context).lastCategory.first())
    }

    @Test
    fun clearSession_removesTokensUserAndSeenNotifications_butKeepsPreferences() = runBlocking {
        val user = TestFixtures.user(id = "u-99", email = "keep@resqlink.tn")
        store.saveSession(TestFixtures.authResponse(user = user))
        store.setDarkTheme(true)
        store.setBaseUrl("http://10.0.2.2:9090/")
        store.addSeenNotificationIds(listOf("n-1"))
        store.addMyRequestIds("u-99", listOf("req-99"))

        store.clearSession()

        assertNull(store.cachedToken)
        assertNull(store.cachedRefreshToken)
        assertNull(store.session.first())
        assertTrue(store.seenNotificationIds().isEmpty())
        assertEquals("keep@resqlink.tn", store.lastEmail.first())
        assertTrue(store.darkTheme.first())
        assertEquals("http://10.0.2.2:9090/", store.baseUrl.first())
        assertEquals(setOf("req-99"), store.myRequestIds("u-99"))
        assertFalse(store.loadSession() != null)
    }
}
