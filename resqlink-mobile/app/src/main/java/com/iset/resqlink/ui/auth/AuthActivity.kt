package com.iset.resqlink.ui.auth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iset.resqlink.data.model.UserProfile
import com.iset.resqlink.ui.components.LoadingView
import com.iset.resqlink.ui.container
import com.iset.resqlink.ui.main.MainActivity
import com.iset.resqlink.ui.theme.ResQLinkTheme
import kotlinx.coroutines.launch

/**
 * First activity (launcher).
 * 1. Reads the saved session from DataStore.
 * 2. If the JWT is still valid -> opens MainActivity directly.
 * 3. Otherwise shows Login / Register / Forgot password.
 */
class AuthActivity : ComponentActivity() {

    private enum class Screen { CHECKING, LOGIN, REGISTER, FORGOT }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        val sessionExpired = intent.getBooleanExtra(EXTRA_SESSION_EXPIRED, false)
        var screen by mutableStateOf(Screen.CHECKING)

        lifecycleScope.launch {
            val session = container.sessionStore.loadSession()
            if (session != null) openMain(session.user) else screen = Screen.LOGIN
        }

        setContent {
            val dark by container.sessionStore.darkTheme.collectAsStateWithLifecycle(false)
            ResQLinkTheme(darkTheme = dark) {
                val vm: AuthViewModel = viewModel {
                    AuthViewModel(container.authRepository, container.sessionStore)
                }
                val state by vm.state.collectAsStateWithLifecycle()
                var shownExpiredInfo by remember { mutableStateOf(false) }

                // Logged in (login or register) -> go to the main screen.
                LaunchedEffect(state.loggedInUser) { state.loggedInUser?.let { user -> openMain(user) } }

                when (screen) {
                    Screen.CHECKING -> LoadingView()
                    Screen.LOGIN -> LoginScreen(
                        vm = vm,
                        info = if (sessionExpired && !shownExpiredInfo) "Your session has expired. Please sign in again." else null,
                        onRegister = { vm.clearMessages(); shownExpiredInfo = true; screen = Screen.REGISTER },
                        onForgot = { vm.clearMessages(); shownExpiredInfo = true; screen = Screen.FORGOT }
                    )
                    Screen.REGISTER -> RegisterScreen(vm, onBack = { vm.clearMessages(); screen = Screen.LOGIN })
                    Screen.FORGOT -> ForgotPasswordScreen(vm, onBack = { vm.clearMessages(); screen = Screen.LOGIN })
                }
            }
        }
    }

    /** Explicit intent with parameters (the user's name and role) for MainActivity. */
    private fun openMain(user: UserProfile) {
        if (isFinishing) return
        startActivity(MainActivity.intent(this, user.fullName, user.role))
        finish()
    }

    companion object {
        const val EXTRA_SESSION_EXPIRED = "extra_session_expired"

        fun intent(context: Context, sessionExpired: Boolean = false) =
            Intent(context, AuthActivity::class.java)
                .putExtra(EXTRA_SESSION_EXPIRED, sessionExpired)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
