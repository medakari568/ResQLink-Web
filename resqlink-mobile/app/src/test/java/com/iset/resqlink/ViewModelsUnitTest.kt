package com.iset.resqlink

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.iset.resqlink.data.model.AssociationDto
import com.iset.resqlink.data.model.AssociationStatistics
import com.iset.resqlink.data.model.ConversationMessage
import com.iset.resqlink.data.model.ForgotPasswordResponse
import com.iset.resqlink.data.model.Intervention
import com.iset.resqlink.data.model.MessageResponse
import com.iset.resqlink.data.model.ModerationReport
import com.iset.resqlink.data.model.RatingSummary
import com.iset.resqlink.data.model.Roles
import com.iset.resqlink.data.model.UserNotification
import com.iset.resqlink.data.model.VolunteerOffer
import com.iset.resqlink.ui.auth.AuthViewModel
import com.iset.resqlink.ui.conversation.ConversationViewModel
import com.iset.resqlink.ui.main.AdminViewModel
import com.iset.resqlink.ui.main.AssociationViewModel
import com.iset.resqlink.ui.main.ExploreViewModel
import com.iset.resqlink.ui.main.MissionsViewModel
import com.iset.resqlink.ui.main.NotificationsViewModel
import com.iset.resqlink.ui.main.ProfileViewModel
import com.iset.resqlink.ui.request.RequestDetailViewModel
import com.iset.resqlink.ui.request.RequestFormViewModel
import com.iset.resqlink.util.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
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
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ViewModelsUnitTest {

    private lateinit var server: MockWebServer
    private lateinit var container: AppContainer
    private val stores = mutableListOf<ViewModelStore>()

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        server = MockWebServer().apply { start() }
        val app = ApplicationProvider.getApplicationContext<ResQLinkApp>()
        container = AppContainer(app)
        TestFixtures.resetStore(container.sessionStore, server.url("/").toString())
    }

    @After
    fun tearDown() = runBlocking {
        stores.forEach { it.clear() }
        stores.clear()
        TestFixtures.resetStore(container.sessionStore)
        server.shutdown()
        Dispatchers.resetMain()
    }

    private fun <T : ViewModel> createVm(clazz: Class<T>, factory: () -> T): T {
        val store = ViewModelStore().also { stores.add(it) }
        return ViewModelProvider(store, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = factory() as VM
        })[clazz]
    }

    // ---------------- AuthViewModel ----------------

    @Test
    fun authViewModel_validations_loginAndPasswordResetTransitions() = runBlocking {
        val vm = createVm(AuthViewModel::class.java) {
            AuthViewModel(container.authRepository, container.sessionStore)
        }

        // Empty login validation
        vm.login("   ", "")
        assertEquals("Please enter your email and password.", vm.state.value.error)

        // Register validations
        vm.register("", "a@b.com", "123456", Roles.BENEFICIARY, "", "", "", "", "")
        assertEquals("Please enter your full name.", vm.state.value.error)

        vm.register("Amira", "not-an-email", "123456", Roles.BENEFICIARY, "", "", "", "", "")
        assertEquals("Please enter a valid email.", vm.state.value.error)

        vm.register("Amira", "amira@resqlink.tn", "123", Roles.BENEFICIARY, "", "", "", "", "")
        assertEquals("The password needs at least 6 characters.", vm.state.value.error)

        vm.register("Amira", "amira@resqlink.tn", "123456", Roles.COORDINATOR, "", "", "   ", "", "")
        assertEquals("Please enter the association name.", vm.state.value.error)

        // Login 401 error
        server.enqueue(
            TestFixtures.jsonResponse(
                """{"status":401,"error":"Unauthorized","message":"Invalid email or password."}""",
                code = 401
            )
        )
        vm.login("amira@resqlink.tn", "wrongpass")
        val errState = withTimeout(5_000) { vm.state.first { !it.loading && it.error != null } }
        assertEquals("Invalid email or password.", errState.error)
        assertNull(errState.loggedInUser)

        // Login success
        val loggedUser = TestFixtures.user(fullName = "Amira Ben Salah")
        server.enqueue(TestFixtures.jsonResponse(TestFixtures.authResponse(user = loggedUser)))
        vm.login("amira@resqlink.tn", "secret123")
        val okState = withTimeout(5_000) { vm.state.first { !it.loading && it.loggedInUser != null } }
        assertEquals("Amira Ben Salah", okState.loggedInUser?.fullName)

        // Forgot password blank & success
        vm.forgotPassword(" ")
        assertEquals("Please enter your email.", vm.state.value.error)

        server.enqueue(TestFixtures.jsonResponse(ForgotPasswordResponse("Code sent", "RESET-999", null)))
        vm.forgotPassword("amira@resqlink.tn")
        val forgotState = withTimeout(5_000) { vm.state.first { !it.loading && it.resetToken != null } }
        assertEquals("Code sent", forgotState.info)
        assertEquals("RESET-999", forgotState.resetToken)

        // Reset password validation & success
        vm.resetPassword("RESET-999", "123")
        assertEquals("Enter the code and a new password (6 characters or more).", vm.state.value.error)

        server.enqueue(TestFixtures.jsonResponse(MessageResponse("Password changed")))
        vm.resetPassword("RESET-999", "newpass123")
        val resetState = withTimeout(5_000) { vm.state.first { !it.loading && it.resetToken == null && it.info != null } }
        assertEquals("Password changed. You can sign in now.", resetState.info)
    }

    // ---------------- ExploreViewModel ----------------

    @Test
    fun exploreViewModel_restoresCategoryAndTransitionsLoadingSuccessEmptyError() = runBlocking {
        container.sessionStore.setLastCategory("CLOTHING")
        val sample = TestFixtures.request(id = "r1", category = "CLOTHING")
        server.enqueue(TestFixtures.jsonResponse(listOf(sample)))

        val vm = createVm(ExploreViewModel::class.java) { ExploreViewModel(container) }
        val loaded = withTimeout(5_000) { vm.state.first { it is UiState.Success } } as UiState.Success
        assertEquals("CLOTHING", vm.category.value)
        assertEquals(listOf("r1"), loaded.data.map { it.id })
        val initReq = server.takeRequest()
        assertEquals("CLOTHING", initReq.requestUrl?.queryParameter("category"))

        // Empty state when switching category
        server.enqueue(TestFixtures.jsonResponse(emptyList<Any>()))
        vm.selectCategory("TUTORING")
        val emptyState = withTimeout(5_000) { vm.state.first { it is UiState.Empty } }
        assertEquals(UiState.Empty, emptyState)
        assertEquals("TUTORING", withTimeout(5_000) { container.sessionStore.lastCategory.first { it == "TUTORING" } })

        // Error state
        server.enqueue(MockResponse().setResponseCode(500))
        vm.load()
        val errorState = withTimeout(5_000) { vm.state.first { it is UiState.Error } } as UiState.Error
        assertTrue(errorState.message.contains("Server error"))
    }

    // ---------------- RequestFormViewModel ----------------

    @Test
    fun requestFormViewModel_validation_createCoordinatorPayload_andEditPrefill() = runBlocking {
        val coordinator = TestFixtures.user(
            id = "coord-1",
            role = Roles.COORDINATOR,
            associationId = "asso-9",
            associationName = "Bizerte Solidarity",
            associationVerificationStatus = "APPROVED"
        )
        container.sessionStore.saveSession(TestFixtures.authResponse(user = coordinator))

        val createVm = createVm(RequestFormViewModel::class.java) { RequestFormViewModel(container, null) }

        // Blank title
        createVm.save()
        assertEquals("Please write a short title.", createVm.form.value.error)

        // > 150 chars title
        createVm.update { it.copy(title = "a".repeat(151), description = "desc", location = "Bizerte") }
        createVm.save()
        assertEquals("The title is too long (150 characters max).", createVm.form.value.error)

        // Blank description
        createVm.update { it.copy(title = "Valid title", description = " ") }
        createVm.save()
        assertEquals("Please describe what you need.", createVm.form.value.error)

        // Blank location
        createVm.update { it.copy(description = "Valid description", location = "") }
        createVm.save()
        assertEquals("Please give a place (city or address).", createVm.form.value.error)

        // Past date
        createVm.update { it.copy(location = "Bizerte", preferredDate = LocalDate.now().minusDays(1)) }
        createVm.save()
        assertEquals("The date cannot be in the past.", createVm.form.value.error)

        // Valid create as coordinator -> attaches associationId & associationName
        val created = TestFixtures.request(id = "new-req-77", title = "Valid title", associationId = "asso-9", associationName = "Bizerte Solidarity")
        server.enqueue(TestFixtures.jsonResponse(created, 201))
        createVm.update { it.copy(preferredDate = LocalDate.now().plusDays(2)) }
        createVm.save()

        val savedForm = withTimeout(5_000) { createVm.form.first { it.savedId != null } }
        assertEquals("new-req-77", savedForm.savedId)
        val createHttp = server.takeRequest()
        assertEquals("POST", createHttp.method)
        val body = createHttp.body.readUtf8()
        assertTrue(body.contains("\"associationId\":\"asso-9\""))
        assertTrue(body.contains("\"associationName\":\"Bizerte Solidarity\""))

        // Edit mode prefill + PUT update
        val existing = TestFixtures.request(id = "edit-1", title = "Existing title", description = "Old desc", location = "Tunis", preferredDate = "2026-12-20", category = "TUTORING")
        server.enqueue(TestFixtures.jsonResponse(existing))
        val editVm = RequestFormViewModel(container, "edit-1")
        val prefilled = withTimeout(5_000) { editVm.form.first { !it.loading } }
        assertEquals("Existing title", prefilled.title)
        assertEquals("TUTORING", prefilled.category)
        assertEquals(LocalDate.parse("2026-12-20"), prefilled.preferredDate)

        server.enqueue(TestFixtures.jsonResponse(existing.copy(title = "Edited title")))
        editVm.update { it.copy(title = "Edited title", preferredDate = LocalDate.now().plusDays(3)) }
        editVm.save()
        val updatedForm = withTimeout(5_000) { editVm.form.first { it.savedId != null } }
        assertEquals("edit-1", updatedForm.savedId)
        server.takeRequest() // GET
        val putHttp = server.takeRequest()
        assertEquals("PUT", putHttp.method)
        assertEquals("/api/requests/edit-1", putHttp.path)
    }

    // ---------------- RequestDetailViewModel ----------------

    @Test
    fun requestDetailViewModel_computesIsMineAndIsMyMission_reportValidation_andDelete() = runBlocking {
        // 1. Beneficiary -> isMine = true
        val beneficiary = TestFixtures.user(id = "ben-1", role = Roles.BENEFICIARY)
        container.sessionStore.saveSession(TestFixtures.authResponse(user = beneficiary))

        val req = TestFixtures.request(id = "req-10")
        val offer = VolunteerOffer("off-1", "Karim", null, "2026-11-29T10:00:00", "req-10", "PENDING")
        val intervention = Intervention("int-10", "req-10", "off-1", "Karim", "ASSIGNED", "2026-11-29T11:00:00", null, null, null, null, null, false, null, null, null)

        server.enqueue(TestFixtures.jsonResponse(req))
        server.enqueue(TestFixtures.jsonResponse(listOf(offer)))
        server.enqueue(TestFixtures.jsonResponse(listOf(intervention)))
        server.enqueue(TestFixtures.jsonResponse(listOf(req))) // /api/requests/mine

        val vm = createVm(RequestDetailViewModel::class.java) { RequestDetailViewModel(container, "req-10") }
        val detailState = withTimeout(5_000) { vm.state.first { it is UiState.Success } } as UiState.Success
        assertTrue(detailState.data.isMine)
        assertFalse(detailState.data.isMyMission)
        assertEquals(1, detailState.data.offers.size)
        assertEquals("int-10", detailState.data.intervention?.id)

        // Blank report check
        vm.message.test {
            vm.report("SPAM", "   ")
            assertEquals("Please explain the problem.", awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        // Delete sets closed = true and changed = true
        server.enqueue(MockResponse().setResponseCode(204))
        vm.delete()
        val isClosed = withTimeout(5_000) { vm.closed.first { it } }
        assertTrue(isClosed)
        assertTrue(vm.changed)

        // 2. Volunteer -> isMyMission = true
        val volunteer = TestFixtures.user(id = "vol-1", role = Roles.VOLUNTEER)
        container.sessionStore.saveSession(TestFixtures.authResponse(user = volunteer))
        server.enqueue(TestFixtures.jsonResponse(req))
        server.enqueue(TestFixtures.jsonResponse(listOf(offer)))
        server.enqueue(TestFixtures.jsonResponse(listOf(intervention)))
        server.enqueue(TestFixtures.jsonResponse(listOf(intervention))) // /api/interventions/volunteer

        val volVm = RequestDetailViewModel(container, "req-10")
        val volState = withTimeout(5_000) { volVm.state.first { it is UiState.Success } } as UiState.Success
        assertFalse(volState.data.isMine)
        assertTrue(volState.data.isMyMission)
    }

    // ---------------- Missions, Association, Notifications, Admin, Profile, Conversation ----------------

    @Test
    fun missionsViewModel_loadsMissionsAndRatingSummary() = runBlocking {
        val volunteer = TestFixtures.user(fullName = "Karim Mansour", role = Roles.VOLUNTEER)
        container.sessionStore.saveSession(TestFixtures.authResponse(user = volunteer))

        val intervention = Intervention("int-1", "req-1", "off-1", "Karim Mansour", "COMPLETED", "2026-11-29T10:00:00", null, null, null, null, null, true, 5, "Great", null)
        val request = TestFixtures.request(id = "req-1", title = "Food parcel")
        server.enqueue(TestFixtures.jsonResponse(listOf(intervention)))
        server.enqueue(TestFixtures.jsonResponse(listOf(request)))
        server.enqueue(TestFixtures.jsonResponse(RatingSummary(4.8, 12)))

        val vm = createVm(MissionsViewModel::class.java) { MissionsViewModel(container) }
        vm.load()
        val state = withTimeout(5_000) { vm.state.first { it is UiState.Success } } as UiState.Success
        assertEquals("Food parcel", state.data.first().second?.title)
        val rating = withTimeout(5_000) { vm.rating.first { it != null } }
        assertEquals(4.8, rating!!.average, 0.01)
        assertEquals(12, rating.count)
    }

    @Test
    fun associationViewModel_handlesMissingAssociationAndLoadsStats() = runBlocking {
        // Without associationId -> Empty
        container.sessionStore.saveSession(TestFixtures.authResponse(user = TestFixtures.user(role = Roles.COORDINATOR, associationId = null)))
        val vm = createVm(AssociationViewModel::class.java) { AssociationViewModel(container) }
        vm.load()
        assertEquals(UiState.Empty, withTimeout(5_000) { vm.state.first { it !is UiState.Loading } })

        // With associationId -> loads requests + statistics
        container.sessionStore.saveSession(TestFixtures.authResponse(user = TestFixtures.user(role = Roles.COORDINATOR, associationId = "asso-1")))
        server.enqueue(TestFixtures.jsonResponse(listOf(TestFixtures.request(id = "r-asso", associationId = "asso-1"))))
        server.enqueue(TestFixtures.jsonResponse(AssociationStatistics(5, 2, 1, 2, 4)))

        vm.load()
        val loaded = withTimeout(5_000) { vm.state.first { it is UiState.Success } } as UiState.Success
        assertEquals("r-asso", loaded.data.first().id)
        val stats = withTimeout(5_000) { vm.stats.first { it != null } }
        assertEquals(5, stats!!.totalRequests)
        assertEquals(4, stats.volunteersInvolved)
    }

    @Test
    fun notificationsViewModel_loadsMarksReadAndMarksAllRead() = runBlocking {
        val n1 = UserNotification("n1", null, "BENEFICIARY", "OFFER", "New offer", "Karim offered help", "req-1", null, "2026-11-29T10:00:00", false)
        server.enqueue(TestFixtures.jsonResponse(listOf(n1)))

        val vm = createVm(NotificationsViewModel::class.java) { NotificationsViewModel(container) }
        vm.load()
        val initial = withTimeout(5_000) { vm.state.first { it is UiState.Success } } as UiState.Success
        assertFalse(initial.data.first().read)

        server.enqueue(TestFixtures.jsonResponse(n1.copy(read = true)))
        vm.markRead(n1)
        val updated = withTimeout(5_000) {
            vm.state.first { it is UiState.Success && it.data.first().read }
        } as UiState.Success
        assertTrue(updated.data.first().read)

        server.enqueue(MockResponse().setResponseCode(204))
        server.enqueue(TestFixtures.jsonResponse(emptyList<UserNotification>()))
        vm.markAllRead()
        val afterAll = withTimeout(5_000) { vm.state.first { it is UiState.Empty } }
        assertEquals(UiState.Empty, afterAll)
    }

    @Test
    fun adminViewModel_loadsAllAndPerformsActions() = runBlocking {
        val asso = AssociationDto("a1", "Hope Org", null, null, "PENDING", null, null, "Sana", "sana@org.tn")
        val rep = ModerationReport("rep1", "u1", "A", "REQUEST", "r1", "SPAM", "bad", "OPEN", null, null, null, null)
        val usr = TestFixtures.user(id = "u2", accountStatus = "ACTIVE")

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/api/admin/associations" -> TestFixtures.jsonResponse(listOf(asso))
                    "/api/admin/reports" -> TestFixtures.jsonResponse(listOf(rep))
                    "/api/admin/users" -> TestFixtures.jsonResponse(listOf(usr))
                    "/api/admin/associations/a1/verify" -> TestFixtures.jsonResponse(asso.copy(verificationStatus = "APPROVED"))
                    "/api/admin/reports/rep1/resolve" -> TestFixtures.jsonResponse(rep.copy(status = "ACTION_TAKEN"))
                    "/api/admin/users/u2/status" -> TestFixtures.jsonResponse(usr.copy(accountStatus = "SUSPENDED"))
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val vm = createVm(AdminViewModel::class.java) { AdminViewModel(container) }
        vm.loadAll()

        val assos = withTimeout(5_000) { vm.associations.first { it is UiState.Success } } as UiState.Success
        val reps = withTimeout(5_000) { vm.reports.first { it is UiState.Success } } as UiState.Success
        val users = withTimeout(5_000) { vm.users.first { it is UiState.Success } } as UiState.Success
        assertEquals("a1", assos.data.first().id)
        assertEquals("rep1", reps.data.first().id)
        assertEquals("u2", users.data.first().id)

        vm.message.test {
            vm.verify(asso, approve = true, note = "Verified")
            assertEquals("Association approved", awaitItem())

            vm.resolve(rep, removeRequest = true, note = "Removed")
            assertEquals("Request removed", awaitItem())

            vm.toggleSuspend(usr)
            assertEquals("User is now suspended", awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun profileViewModel_loadsReportsValidatesAndSavesProfile() = runBlocking {
        val user = TestFixtures.user(fullName = "Old Name")
        container.sessionStore.saveSession(TestFixtures.authResponse(user = user))

        val vm = createVm(ProfileViewModel::class.java) { ProfileViewModel(container) }
        val rep = ModerationReport("rep-9", "u1", "Old Name", "REQUEST", "r1", "OTHER", "details", "OPEN", null, null, null, null)
        server.enqueue(TestFixtures.jsonResponse(listOf(rep)))
        vm.loadReports()
        val reports = withTimeout(5_000) { vm.reports.first { it.isNotEmpty() } }
        assertEquals("rep-9", reports.first().id)

        vm.message.test {
            vm.save("  ", "", "", "", "", "")
            assertEquals("The name cannot be empty.", awaitItem())

            val updatedUser = user.copy(fullName = "New Name")
            server.enqueue(TestFixtures.jsonResponse(TestFixtures.authResponse(token = "new-tok", user = updatedUser, refreshToken = null)))
            vm.save("New Name", "+21699888777", "Tunis", "Bio", "", "")
            assertEquals("Profile saved ✔", awaitItem())
            assertEquals("New Name", container.sessionStore.currentUser()?.fullName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun conversationViewModel_loadsMessagesAndSends() = runBlocking {
        val m1 = ConversationMessage("m1", "int-5", null, "VOLUNTEER", null, "On my way", "2026-11-29T10:00:00")
        val m2 = ConversationMessage("m2", "int-5", null, "BENEFICIARY", null, "Thank you!", "2026-11-29T10:01:00")

        server.enqueue(TestFixtures.jsonResponse(listOf(m1)))
        val vm = createVm(ConversationViewModel::class.java) { ConversationViewModel(container, "int-5") }

        val initial = withTimeout(5_000) { vm.state.first { it is UiState.Success } } as UiState.Success
        assertEquals(listOf("m1"), initial.data.map { it.id })

        // Blank text does not send
        var sentCalled = false
        vm.send("   ") { sentCalled = true }
        assertFalse(sentCalled)

        // Valid send triggers callback and refreshes list
        server.enqueue(TestFixtures.jsonResponse(m2))
        server.enqueue(TestFixtures.jsonResponse(listOf(m1, m2)))
        vm.send("Thank you!") { sentCalled = true }

        val refreshed = withTimeout(5_000) {
            vm.state.first { it is UiState.Success && it.data.size == 2 }
        } as UiState.Success
        assertTrue(sentCalled)
        assertEquals(listOf("m1", "m2"), refreshed.data.map { it.id })

        // Failed send emits error
        server.enqueue(MockResponse().setResponseCode(500))
        vm.error.test {
            vm.send("Retry") {}
            assertNotNull(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
