package com.iset.resqlink

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.iset.resqlink.data.local.SessionStore
import com.iset.resqlink.data.model.AssociationDto
import com.iset.resqlink.data.model.AssociationStatistics
import com.iset.resqlink.data.model.Intervention
import com.iset.resqlink.data.model.ModerationReport
import com.iset.resqlink.data.model.RequestPayload
import com.iset.resqlink.data.model.Roles
import com.iset.resqlink.data.model.UserNotification
import com.iset.resqlink.data.model.VolunteerOffer
import com.iset.resqlink.data.remote.ApiClient
import com.iset.resqlink.data.repository.AdminRepository
import com.iset.resqlink.data.repository.HelpRepository
import com.iset.resqlink.data.repository.RequestRepository
import com.iset.resqlink.util.ApiResult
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
class RepositoriesContractTest {

    private lateinit var server: MockWebServer
    private lateinit var store: SessionStore
    private lateinit var apiClient: ApiClient
    private lateinit var requestRepo: RequestRepository
    private lateinit var helpRepo: HelpRepository
    private lateinit var adminRepo: AdminRepository

    @Before
    fun setUp() = runBlocking {
        server = MockWebServer().apply { start() }
        val baseUrl = server.url("/").toString()
        val context = ApplicationProvider.getApplicationContext<Context>()
        store = SessionStore(context)
        TestFixtures.resetStore(store, baseUrl)
        store.saveSession(TestFixtures.authResponse(user = TestFixtures.user(id = "u-1", role = Roles.COORDINATOR)))
        apiClient = ApiClient(store)
        requestRepo = RequestRepository(apiClient, store)
        helpRepo = HelpRepository(apiClient, store)
        adminRepo = AdminRepository(apiClient, store)
    }

    @After
    fun tearDown() = runBlocking {
        TestFixtures.resetStore(store)
        server.shutdown()
    }

    @Test
    fun requestRepository_mine_hitsMineEndpointAndSortsNewestFirst() = runBlocking {
        val older = TestFixtures.request(id = "r-old", createdAt = "2026-11-20T09:00:00")
        val newer = TestFixtures.request(id = "r-new", createdAt = "2026-11-29T18:00:00")
        server.enqueue(TestFixtures.jsonResponse(listOf(older, newer)))

        val res = requestRepo.mine() as ApiResult.Success
        assertEquals(listOf("r-new", "r-old"), res.data.map { it.id })

        val req = server.takeRequest()
        assertEquals("GET", req.method)
        assertEquals("/api/requests/mine", req.path)
    }

    @Test
    fun requestRepository_available_hitsFilterEndpointWithExactQueryParams() = runBlocking {
        server.enqueue(TestFixtures.jsonResponse(listOf(TestFixtures.request())))
        server.enqueue(TestFixtures.jsonResponse(emptyList<Any>()))

        requestRepo.available("GROCERIES", "Bizerte", "2026-12-01")
        val fullFilter = server.takeRequest()
        assertEquals("GET", fullFilter.method)
        assertEquals("/api/requests/filter", fullFilter.requestUrl?.encodedPath)
        assertEquals("GROCERIES", fullFilter.requestUrl?.queryParameter("category"))
        assertEquals("Bizerte", fullFilter.requestUrl?.queryParameter("location"))
        assertEquals("2026-12-01", fullFilter.requestUrl?.queryParameter("preferredDate"))

        // Blank location/date should be omitted as null query params
        requestRepo.available(null, "   ", "")
        val emptyFilter = server.takeRequest()
        assertNull(emptyFilter.requestUrl?.queryParameter("category"))
        assertNull(emptyFilter.requestUrl?.queryParameter("location"))
        assertNull(emptyFilter.requestUrl?.queryParameter("preferredDate"))
    }

    @Test
    fun requestRepository_createUpdateCancelDelete_sendExpectedMethodsAndPayloads() = runBlocking {
        val payload = RequestPayload(
            title = "Winter blankets",
            description = "Need 10 warm blankets",
            location = "Tunis",
            preferredDate = "2026-12-10",
            category = "CLOTHING",
            associationId = "asso-42",
            associationName = "Bizerte Aid"
        )
        val created = TestFixtures.request(
            id = "req-created-1",
            title = payload.title,
            associationId = "asso-42",
            associationName = "Bizerte Aid"
        )
        server.enqueue(TestFixtures.jsonResponse(created, 201))
        server.enqueue(TestFixtures.jsonResponse(created.copy(title = "Updated blankets")))
        server.enqueue(TestFixtures.jsonResponse(created.copy(status = "CANCELLED")))
        server.enqueue(MockResponse().setResponseCode(204))

        val createRes = requestRepo.create(payload) as ApiResult.Success
        assertEquals("req-created-1", createRes.data.id)
        assertTrue(store.myRequestIds("u-1").contains("req-created-1"))

        val createReq = server.takeRequest()
        assertEquals("POST", createReq.method)
        assertEquals("/api/requests", createReq.path)
        val createJson = createReq.body.readUtf8()
        assertTrue(createJson.contains("\"associationId\":\"asso-42\""))
        assertTrue(createJson.contains("\"associationName\":\"Bizerte Aid\""))
        assertTrue(createJson.contains("\"title\":\"Winter blankets\""))

        requestRepo.update("req-created-1", payload.copy(title = "Updated blankets"))
        val updateReq = server.takeRequest()
        assertEquals("PUT", updateReq.method)
        assertEquals("/api/requests/req-created-1", updateReq.path)
        assertTrue(updateReq.body.readUtf8().contains("\"title\":\"Updated blankets\""))

        requestRepo.cancel("req-created-1")
        val cancelReq = server.takeRequest()
        assertEquals("PATCH", cancelReq.method)
        assertEquals("/api/requests/req-created-1/cancel", cancelReq.path)

        val delRes = requestRepo.delete("req-created-1", "asso-42")
        assertTrue(delRes is ApiResult.Success)
        val deleteReq = server.takeRequest()
        assertEquals("DELETE", deleteReq.method)
        assertEquals("/api/requests/req-created-1?associationId=asso-42", deleteReq.path)
    }

    @Test
    fun helpRepository_messages_deserializesWithoutHiddenKeysAndSortsChronologically() = runBlocking {
        // Backend marks senderKey and recipientKey with @JsonIgnore so they are absent from JSON
        val messagesJson = """
            [
              {
                "id": "m2",
                "interventionId": "int-1",
                "senderRole": "VOLUNTEER",
                "body": "I will arrive at 10:00",
                "sentAt": "2026-11-29T10:05:00"
              },
              {
                "id": "m1",
                "interventionId": "int-1",
                "senderRole": "BENEFICIARY",
                "body": "Hello!",
                "sentAt": "2026-11-29T10:00:00"
              }
            ]
        """.trimIndent()
        server.enqueue(TestFixtures.jsonResponse(messagesJson))

        val res = helpRepo.messages("int-1") as ApiResult.Success
        assertEquals(listOf("m1", "m2"), res.data.map { it.id })
        assertNull(res.data[0].senderKey)
        assertNull(res.data[0].recipientKey)
        assertEquals("BENEFICIARY", res.data[0].senderRole)
        assertEquals("Hello!", res.data[0].body)

        val req = server.takeRequest()
        assertEquals("GET", req.method)
        assertEquals("/api/messages/intervention/int-1", req.path)
    }

    @Test
    fun helpRepository_offerAcceptWithdrawInterventionAndNotificationsContracts() = runBlocking {
        val offer = VolunteerOffer("off-1", "Karim", null, "2026-11-29T12:00:00", "req-1", "PENDING")
        val intervention = Intervention(
            id = "int-1", requestId = "req-1", offerId = "off-1", volunteerName = "Karim",
            status = "ASSIGNED", createdAt = "2026-11-29T12:10:00", startedAt = null, completedAt = null,
            associationId = "asso-1", beneficiaryKey = null, volunteerKey = null,
            beneficiaryConfirmed = false, rating = null, ratingComment = null, confirmedAt = null
        )
        val nOld = UserNotification("n1", null, "VOLUNTEER", "OFFER", "Old", "Msg1", "req-1", null, "2026-11-28T09:00:00", false)
        val nNew = UserNotification("n2", null, "VOLUNTEER", "OFFER", "New", "Msg2", "req-1", null, "2026-11-29T09:00:00", false)

        server.enqueue(TestFixtures.jsonResponse(offer))
        server.enqueue(TestFixtures.jsonResponse(offer.copy(status = "ACCEPTED")))
        server.enqueue(TestFixtures.jsonResponse(offer.copy(status = "WITHDRAWN")))
        server.enqueue(TestFixtures.jsonResponse(intervention.copy(status = "IN_PROGRESS")))
        server.enqueue(TestFixtures.jsonResponse(intervention.copy(status = "COMPLETED", beneficiaryConfirmed = true, rating = 5)))
        server.enqueue(TestFixtures.jsonResponse(listOf(nOld, nNew)))
        server.enqueue(TestFixtures.jsonResponse(nNew.copy(read = true)))
        server.enqueue(MockResponse().setResponseCode(204))
        server.enqueue(TestFixtures.jsonResponse(AssociationStatistics(10, 6, 2, 2, 5)))

        assertTrue(helpRepo.offer("req-1") is ApiResult.Success)
        val offerReq = server.takeRequest()
        assertEquals("POST", offerReq.method)
        assertEquals("/api/offers?requestId=req-1", offerReq.path)

        assertTrue(helpRepo.accept("off-1", "asso-1") is ApiResult.Success)
        val acceptReq = server.takeRequest()
        assertEquals("PATCH", acceptReq.method)
        assertEquals("/api/offers/off-1/accept?associationId=asso-1", acceptReq.path)

        assertTrue(helpRepo.withdraw("off-1") is ApiResult.Success)
        val withdrawReq = server.takeRequest()
        assertEquals("PATCH", withdrawReq.method)
        assertEquals("/api/offers/off-1/withdraw", withdrawReq.path)

        assertTrue(helpRepo.updateStatus("int-1", "IN_PROGRESS") is ApiResult.Success)
        val statusReq = server.takeRequest()
        assertEquals("PATCH", statusReq.method)
        assertEquals("/api/interventions/int-1/status?status=IN_PROGRESS", statusReq.path)

        assertTrue(helpRepo.confirm("int-1", 5, "Great help") is ApiResult.Success)
        val confirmReq = server.takeRequest()
        assertEquals("POST", confirmReq.method)
        assertEquals("/api/interventions/int-1/confirmation", confirmReq.path)
        val confirmBody = confirmReq.body.readUtf8()
        assertTrue(confirmBody.contains("\"rating\":5"))
        assertTrue(confirmBody.contains("\"comment\":\"Great help\""))

        val notifs = helpRepo.notifications() as ApiResult.Success
        assertEquals(listOf("n2", "n1"), notifs.data.map { it.id })
        assertEquals("GET", server.takeRequest().method)

        assertTrue(helpRepo.markRead("n2") is ApiResult.Success)
        val markReadReq = server.takeRequest()
        assertEquals("PATCH", markReadReq.method)
        assertEquals("/api/notifications/n2/read", markReadReq.path)

        assertTrue(helpRepo.markAllRead() is ApiResult.Success)
        val markAllReq = server.takeRequest()
        assertEquals("PATCH", markAllReq.method)
        assertEquals("/api/notifications/read-all", markAllReq.path)

        val stats = helpRepo.statistics("asso-1") as ApiResult.Success
        assertEquals(10, stats.data.totalRequests)
        assertEquals("/api/interventions/association/asso-1/statistics", server.takeRequest().path)
    }

    @Test
    fun adminRepository_usersAssociationsAndReportsContracts() = runBlocking {
        val u1 = TestFixtures.user(id = "u-10")
        val aApproved = AssociationDto("a1", "Approved Org", null, null, "APPROVED", null, null, "Ali", "ali@org.tn")
        val aPending = AssociationDto("a2", "Pending Org", null, null, "PENDING", null, null, "Sana", "sana@org.tn")
        val repResolved = ModerationReport("rep-1", "u1", "A", "REQUEST", "r1", "SPAM", null, "DISMISSED", "NONE", null, null, null)
        val repOpen = ModerationReport("rep-2", "u2", "B", "REQUEST", "r2", "FRAUD", "Fake", "OPEN", null, null, null, null)

        server.enqueue(TestFixtures.jsonResponse(listOf(u1)))
        server.enqueue(TestFixtures.jsonResponse(u1.copy(accountStatus = "SUSPENDED")))
        server.enqueue(TestFixtures.jsonResponse(listOf(aApproved, aPending)))
        server.enqueue(TestFixtures.jsonResponse(aPending.copy(verificationStatus = "APPROVED")))
        server.enqueue(TestFixtures.jsonResponse(listOf(repResolved, repOpen)))
        server.enqueue(TestFixtures.jsonResponse(repOpen.copy(status = "ACTION_TAKEN", actionTaken = "REQUEST_REMOVED")))

        val users = adminRepo.users("amira") as ApiResult.Success
        assertEquals(1, users.data.size)
        val usersReq = server.takeRequest()
        assertEquals("GET", usersReq.method)
        assertEquals("/api/admin/users?search=amira", usersReq.path)

        adminRepo.setUserStatus("u-10", "SUSPENDED")
        val statusReq = server.takeRequest()
        assertEquals("PATCH", statusReq.method)
        assertEquals("/api/admin/users/u-10/status", statusReq.path)
        assertTrue(statusReq.body.readUtf8().contains("\"status\":\"SUSPENDED\""))

        val associations = adminRepo.associations() as ApiResult.Success
        assertEquals(listOf("a2", "a1"), associations.data.map { it.id })
        assertEquals("/api/admin/associations", server.takeRequest().path)

        adminRepo.verify("a2", approve = true, note = "Docs OK")
        val verifyReq = server.takeRequest()
        assertEquals("PATCH", verifyReq.method)
        assertEquals("/api/admin/associations/a2/verify", verifyReq.path)
        val verifyBody = verifyReq.body.readUtf8()
        assertTrue(verifyBody.contains("\"decision\":\"APPROVED\""))
        assertTrue(verifyBody.contains("\"note\":\"Docs OK\""))

        val reports = adminRepo.reports() as ApiResult.Success
        assertEquals(listOf("rep-2", "rep-1"), reports.data.map { it.id })
        assertEquals("/api/admin/reports", server.takeRequest().path)

        adminRepo.resolve("rep-2", removeRequest = true, note = "Removed spam")
        val resolveReq = server.takeRequest()
        assertEquals("PATCH", resolveReq.method)
        assertEquals("/api/admin/reports/rep-2/resolve", resolveReq.path)
        val resolveBody = resolveReq.body.readUtf8()
        assertTrue(resolveBody.contains("\"resolution\":\"ACTION_TAKEN\""))
        assertTrue(resolveBody.contains("\"action\":\"REQUEST_REMOVED\""))
    }
}
