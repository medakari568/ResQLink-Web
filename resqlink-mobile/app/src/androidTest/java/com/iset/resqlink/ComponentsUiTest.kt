package com.iset.resqlink

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.iset.resqlink.data.model.AssistanceRequest
import com.iset.resqlink.ui.auth.AuthViewModel
import com.iset.resqlink.ui.auth.LoginScreen
import com.iset.resqlink.ui.components.RequestCard
import com.iset.resqlink.ui.components.StateContent
import com.iset.resqlink.ui.main.ExploreScreen
import com.iset.resqlink.ui.theme.ResQLinkTheme
import com.iset.resqlink.util.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ComponentsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun requestCard_rendersDetailsAssociationStatus_andHandlesClick() {
        var clicked = false
        val request = AssistanceRequest(
            id = "req-1",
            title = "School supplies pack",
            description = "Notebooks and pens for primary school students.",
            location = "Bizerte Center",
            preferredDate = "2026-12-12",
            createdAt = "2026-11-29T10:00:00",
            status = "IN_PROGRESS",
            category = "TUTORING",
            associationId = "asso-1",
            associationName = "Bizerte Youth Aid"
        )

        composeRule.setContent {
            ResQLinkTheme {
                RequestCard(request = request, onClick = { clicked = true })
            }
        }

        composeRule.onNodeWithText("School supplies pack").assertIsDisplayed()
        composeRule.onNodeWithText("Bizerte Center").assertIsDisplayed()
        composeRule.onNodeWithText("By Bizerte Youth Aid").assertIsDisplayed()
        composeRule.onNodeWithText("In progress").assertIsDisplayed()

        composeRule.onNodeWithText("School supplies pack").performClick()
        assertTrue(clicked)
    }

    @Test
    fun stateContent_rendersLoadingEmptyErrorWithRetryAndSuccess() {
        var state by mutableStateOf<UiState<String>>(UiState.Loading)
        var retryCount = 0

        composeRule.setContent {
            ResQLinkTheme {
                StateContent(
                    state = state,
                    onRetry = { retryCount++ },
                    emptyTitle = "Nothing here yet",
                    emptyText = "Check back soon"
                ) { data ->
                    Text("Loaded: $data")
                }
            }
        }

        // Loading
        composeRule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()

        // Empty
        state = UiState.Empty
        composeRule.onNodeWithText("Nothing here yet").assertIsDisplayed()
        composeRule.onNodeWithText("Check back soon").assertIsDisplayed()

        // Error + Retry button
        state = UiState.Error("Network unavailable")
        composeRule.onNodeWithText("Network unavailable").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").assertIsDisplayed().performClick()
        assertEquals(1, retryCount)

        // Success
        state = UiState.Success("42 items")
        composeRule.onNodeWithText("Loaded: 42 items").assertIsDisplayed()
    }

    @Test
    fun exploreScreen_categoryFilterChipSelectionUpdatesState() {
        composeRule.setContent {
            ResQLinkTheme {
                ExploreScreen(modifier = Modifier, refreshKey = 0)
            }
        }

        val allChip = composeRule.onNodeWithText("All")
        val groceriesChip = composeRule.onNodeWithText("🛒 Groceries")

        allChip.assertIsDisplayed().assertIsSelected()
        groceriesChip.assertIsDisplayed().assertIsNotSelected()

        groceriesChip.performClick()

        groceriesChip.assertIsSelected()
        allChip.assertIsNotSelected()
    }

    @Test
    fun loginScreen_rendersCoastalTealHeaderSignInButtonAndServerSettingsIcon() {
        val app = ApplicationProvider.getApplicationContext<ResQLinkApp>()
        val vm = AuthViewModel(app.container.authRepository, app.container.sessionStore)

        composeRule.setContent {
            ResQLinkTheme {
                LoginScreen(vm = vm, info = null, onRegister = {}, onForgot = {})
            }
        }

        composeRule.onNodeWithText("ResQLink").assertIsDisplayed()
        composeRule.onNodeWithText("Ask for a hand. Offer one.").assertIsDisplayed()
        composeRule.onNode(hasText("Sign in") and hasClickAction()).assertIsDisplayed()

        val settingsButton = composeRule.onNodeWithContentDescription("Server settings")
        settingsButton.assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Server address").assertIsDisplayed()
    }
}
