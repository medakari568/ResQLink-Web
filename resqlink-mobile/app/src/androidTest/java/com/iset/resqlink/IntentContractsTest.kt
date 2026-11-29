package com.iset.resqlink

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.intent.Intents
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.iset.resqlink.data.model.Roles
import com.iset.resqlink.ui.auth.AuthActivity
import com.iset.resqlink.ui.conversation.ConversationActivity
import com.iset.resqlink.ui.main.MainActivity
import com.iset.resqlink.ui.request.RequestDetailActivity
import com.iset.resqlink.ui.request.RequestFormActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IntentContractsTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun mainActivityIntent_populatesUserNameAndRoleExtras() {
        val intent = MainActivity.intent(context, name = "Amira Ben Salah", role = Roles.COORDINATOR)

        assertEquals(MainActivity::class.java.name, intent.component?.className)
        assertEquals("Amira Ben Salah", intent.getStringExtra(MainActivity.EXTRA_USER_NAME))
        assertEquals(Roles.COORDINATOR, intent.getStringExtra(MainActivity.EXTRA_USER_ROLE))
    }

    @Test
    fun authActivityIntent_populatesSessionExpiredAndTaskClearFlags() {
        val expiredIntent = AuthActivity.intent(context, sessionExpired = true)
        assertEquals(AuthActivity::class.java.name, expiredIntent.component?.className)
        assertTrue(expiredIntent.getBooleanExtra(AuthActivity.EXTRA_SESSION_EXPIRED, false))
        assertTrue((expiredIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
        assertTrue((expiredIntent.flags and Intent.FLAG_ACTIVITY_CLEAR_TASK) != 0)

        val normalIntent = AuthActivity.intent(context)
        assertFalse(normalIntent.getBooleanExtra(AuthActivity.EXTRA_SESSION_EXPIRED, true))
    }

    @Test
    fun requestDetailActivityIntent_populatesRequestIdExtra() {
        val intent = RequestDetailActivity.intent(context, requestId = "req-42")

        assertEquals(RequestDetailActivity::class.java.name, intent.component?.className)
        assertEquals("req-42", intent.getStringExtra(RequestDetailActivity.EXTRA_REQUEST_ID))
    }

    @Test
    fun requestFormActivityIntent_handlesCreateAndEditExtras() {
        val createIntent = RequestFormActivity.intent(context, requestId = null)
        assertEquals(RequestFormActivity::class.java.name, createIntent.component?.className)
        assertFalse(createIntent.hasExtra(RequestFormActivity.EXTRA_REQUEST_ID))

        val editIntent = RequestFormActivity.intent(context, requestId = "req-99")
        assertEquals(RequestFormActivity::class.java.name, editIntent.component?.className)
        assertEquals("req-99", editIntent.getStringExtra(RequestFormActivity.EXTRA_REQUEST_ID))
    }

    @Test
    fun conversationActivityIntent_populatesInterventionIdAndTitleExtras() {
        val intent = ConversationActivity.intent(
            context,
            interventionId = "int-77",
            title = "Weekly groceries"
        )

        assertEquals(ConversationActivity::class.java.name, intent.component?.className)
        assertEquals("int-77", intent.getStringExtra(ConversationActivity.EXTRA_INTERVENTION_ID))
        assertEquals("Weekly groceries", intent.getStringExtra(ConversationActivity.EXTRA_TITLE))
        // Verify Espresso Intents API is available and links cleanly
        assertEquals(Intents::class.java.simpleName, "Intents")
    }
}
