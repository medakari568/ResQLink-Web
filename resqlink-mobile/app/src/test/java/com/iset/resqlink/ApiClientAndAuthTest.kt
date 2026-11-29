package com.iset.resqlink

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.iset.resqlink.data.local.SessionStore
import com.iset.resqlink.data.model.LoginRequest
import com.iset.resqlink.data.model.RefreshTokenRequest
import com.iset.resqlink.data.remote.ApiClient
import com.iset.resqlink.util.ApiResult
import com.iset.resqlink.util.apiCall
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ApiClientAndAuthTest {

    private lateinit var server: MockWebServer
    private lateinit var store: SessionStore
    private lateinit var apiClient: ApiClient
    private lateinit var baseUrl: String

    @Before
    fun setUp() = runBlocking {
        server = MockWebServer().apply { start() }
        baseUrl = server.url("/").toString()
        val context = ApplicationProvider.getApplicationContext<Context>()
        store = SessionStore(context)
        TestFixtures.resetStore(store, baseUrl)
        apiClient = ApiClient(store)
    }

    @After
    fun tearDown() = runBlocking {
        TestFixtures.resetStore(store)
        server.shutdown()
    }

    @Test
    fun authInterceptor_skipsAuthHeaderOnLoginAndRefresh_andInjectsBearerOnRequests() = runBlocking {
        store.saveSession(TestFixtures.authResponse(token = "jwt-active-token", expiresInSeconds = 3600))

        server.enqueue(TestFixtures.jsonResponse(TestFixtures.authResponse(token = "login-tok")))
        server.enqueue(TestFixtures.jsonResponse(TestFixtures.authResponse(token = "refreshed-tok")))
        server.enqueue(TestFixtures.jsonResponse(listOf(TestFixtures.request())))

        val api = apiClient.api(baseUrl)
        api.login(LoginRequest("amira@resqlink.tn", "secret123"))
        api.refreshCall(RefreshTokenRequest("refresh-token-1")).execute()

        // Restore active token before calling /api/requests
        store.saveSession(TestFixtures.authResponse(token = "jwt-active-token", expiresInSeconds = 3600))
        val requests = api.allRequests()
        assertEquals(1, requests.size)

        val loginReq = server.takeRequest()
        assertEquals("/api/auth/login", loginReq.path)
        assertNull(loginReq.getHeader("Authorization"))

        val refreshReq = server.takeRequest()
        assertEquals("/api/auth/refresh", refreshReq.path)
        assertNull(refreshReq.getHeader("Authorization"))

        val listReq = server.takeRequest()
        assertEquals("/api/requests", listReq.path)
        assertEquals("Bearer jwt-active-token", listReq.getHeader("Authorization"))
    }

    @Test
    fun tokenAuthenticator_refreshesOn401_persistsRotatedToken_andReplaysOriginalCall() = runBlocking {
        store.saveSession(
            TestFixtures.authResponse(
                token = "stale-access-token",
                expiresInSeconds = 3600,
                refreshToken = "valid-refresh-token"
            )
        )

        // 1. Original /api/requests responds 401
        server.enqueue(MockResponse().setResponseCode(401))
        // 2. Authenticator calls POST /api/auth/refresh -> returns rotated tokens
        server.enqueue(
            TestFixtures.jsonResponse(
                TestFixtures.authResponse(
                    token = "rotated-access-token",
                    expiresInSeconds = 3600,
                    refreshToken = "rotated-refresh-token"
                )
            )
        )
        // 3. Replayed /api/requests succeeds with 200
        server.enqueue(TestFixtures.jsonResponse(listOf(TestFixtures.request(id = "req-replayed"))))

        val result = apiClient.api(baseUrl).allRequests()
        assertEquals(listOf("req-replayed"), result.map { it.id })

        val firstAttempt = server.takeRequest()
        assertEquals("/api/requests", firstAttempt.path)
        assertEquals("Bearer stale-access-token", firstAttempt.getHeader("Authorization"))

        val refreshCall = server.takeRequest()
        assertEquals("POST", refreshCall.method)
        assertEquals("/api/auth/refresh", refreshCall.path)
        assertNull(refreshCall.getHeader("Authorization"))
        assertTrue(refreshCall.body.readUtf8().contains("valid-refresh-token"))

        val replayed = server.takeRequest()
        assertEquals("/api/requests", replayed.path)
        assertEquals("Bearer rotated-access-token", replayed.getHeader("Authorization"))

        // Verify persisted into SessionStore
        assertEquals("rotated-access-token", store.cachedToken)
        assertEquals("rotated-refresh-token", store.cachedRefreshToken)
        val persisted = SessionStore(ApplicationProvider.getApplicationContext()).loadSession()
        assertEquals("rotated-access-token", persisted?.token)
        assertEquals("rotated-refresh-token", persisted?.refreshToken)
    }

    @Test
    fun sessionExpired_emitsWhenRefreshFailsWith401() = runBlocking {
        store.saveSession(
            TestFixtures.authResponse(
                token = "stale-access-token",
                expiresInSeconds = 3600,
                refreshToken = "revoked-refresh-token"
            )
        )

        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(401))

        apiClient.sessionExpired.test {
            val result = apiCall { apiClient.api(baseUrl).allRequests() }
            assertTrue(result is ApiResult.Error)
            assertEquals(401, (result as ApiResult.Error).code)
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun apiCall_parsesSpringBootApiErrorBody_andFallsBackWhenMissing() = runBlocking {
        server.enqueue(
            TestFixtures.jsonResponse(
                """{"status":403,"error":"Forbidden","message":"Only verified coordinators can delete association requests."}""",
                code = 403
            )
        )
        server.enqueue(MockResponse().setResponseCode(403).setBody("{}"))
        server.enqueue(MockResponse().setResponseCode(502).setBody("Bad Gateway"))

        val api = apiClient.api(baseUrl)

        val parsed = apiCall { api.allRequests() }
        assertEquals(
            ApiResult.Error("Only verified coordinators can delete association requests.", 403),
            parsed
        )

        val fallback403 = apiCall { api.allRequests() }
        assertEquals(ApiResult.Error("You are not allowed to do this.", 403), fallback403)

        val fallback502 = apiCall { api.allRequests() }
        assertEquals(ApiResult.Error("Server error. Please try again later.", 502), fallback502)
    }
}
