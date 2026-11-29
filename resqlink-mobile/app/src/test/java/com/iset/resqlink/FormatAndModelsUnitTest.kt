package com.iset.resqlink

import com.iset.resqlink.data.local.Session
import com.iset.resqlink.data.model.Categories
import com.iset.resqlink.data.model.Roles
import com.iset.resqlink.util.ApiResult
import com.iset.resqlink.util.UiState
import com.iset.resqlink.util.formatDateTime
import com.iset.resqlink.util.formatDay
import com.iset.resqlink.util.prettyEnum
import com.iset.resqlink.util.toListState
import com.iset.resqlink.util.toState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatAndModelsUnitTest {

    @Test
    fun prettyEnum_formatsUnderscoredEnumsAndNulls() {
        assertEquals("", prettyEnum(null))
        assertEquals("Open", prettyEnum("OPEN"))
        assertEquals("In progress", prettyEnum("IN_PROGRESS"))
        assertEquals("Under review", prettyEnum("UNDER_REVIEW"))
        assertEquals("Action taken", prettyEnum("ACTION_TAKEN"))
    }

    @Test
    fun formatDay_parsesIsoDatesAndFallsBackSafely() {
        assertEquals("", formatDay(null))
        assertEquals("30 Nov 2026", formatDay("2026-11-30"))
        assertEquals("30 Nov 2026", formatDay("2026-11-30T14:05:12.123"))
        assertEquals("not-a-date", formatDay("not-a-date"))
    }

    @Test
    fun formatDateTime_parsesIsoDateTimeAndFallsBackSafely() {
        assertEquals("", formatDateTime(null))
        assertEquals("30 Nov, 14:05", formatDateTime("2026-11-30T14:05:12.123"))
        assertEquals("30 Nov, 09:30", formatDateTime("2026-11-30T09:30:00"))
        assertEquals("invalid", formatDateTime("invalid"))
    }

    @Test
    fun userProfile_roleAndCapabilityHelpers() {
        val beneficiary = TestFixtures.user(role = Roles.BENEFICIARY)
        assertTrue(beneficiary.isBeneficiary)
        assertFalse(beneficiary.isVolunteer)
        assertFalse(beneficiary.isCoordinator)
        assertFalse(beneficiary.isAdmin)
        assertFalse(beneficiary.isVerifiedCoordinator)
        assertTrue(beneficiary.canCreateRequests)

        val volunteer = TestFixtures.user(role = Roles.VOLUNTEER)
        assertTrue(volunteer.isVolunteer)
        assertFalse(volunteer.isVerifiedCoordinator)
        assertFalse(volunteer.canCreateRequests)

        val pendingCoordinator = TestFixtures.user(
            role = Roles.COORDINATOR,
            associationId = "asso-1",
            associationName = "Bizerte Aid",
            associationVerificationStatus = "PENDING"
        )
        assertTrue(pendingCoordinator.isCoordinator)
        assertFalse(pendingCoordinator.isVerifiedCoordinator)
        assertFalse(pendingCoordinator.canCreateRequests)

        val approvedCoordinator = pendingCoordinator.copy(associationVerificationStatus = "APPROVED")
        assertTrue(approvedCoordinator.isCoordinator)
        assertTrue(approvedCoordinator.isVerifiedCoordinator)
        assertTrue(approvedCoordinator.canCreateRequests)

        val admin = TestFixtures.user(role = Roles.ADMIN)
        assertTrue(admin.isAdmin)
        assertFalse(admin.isVerifiedCoordinator)
        assertTrue(admin.canCreateRequests)
    }

    @Test
    fun session_expiryAndRefreshChecks() {
        val now = 1_000_000L
        val valid = Session("tok", expiresAtMillis = now + 5_000, user = TestFixtures.user(), refreshToken = "rt", refreshExpiresAtMillis = now + 50_000)
        assertFalse(valid.isAccessExpired(now))
        assertTrue(valid.canRefresh(now))

        val accessExpired = valid.copy(expiresAtMillis = now)
        assertTrue(accessExpired.isAccessExpired(now))
        assertTrue(accessExpired.canRefresh(now))

        val bothExpired = accessExpired.copy(refreshExpiresAtMillis = now - 1)
        assertFalse(bothExpired.canRefresh(now))

        val noRefreshToken = accessExpired.copy(refreshToken = null)
        assertFalse(noRefreshToken.canRefresh(now))
    }

    @Test
    fun apiResult_stateConversionsAndCategories() {
        assertEquals(UiState.Empty, ApiResult.Success(emptyList<String>()).toListState())
        assertEquals(UiState.Success(listOf("a")), ApiResult.Success(listOf("a")).toListState())
        val errListResult: ApiResult<List<String>> = ApiResult.Error("boom", 500)
        assertEquals(UiState.Error("boom"), errListResult.toListState())

        assertEquals(UiState.Success(42), ApiResult.Success(42).toState())
        assertEquals(UiState.Error("fail"), ApiResult.Error("fail", 400).toState())

        assertEquals(listOf("GROCERIES", "CLOTHING", "TUTORING", "OTHER"), Categories.all)
    }
}
