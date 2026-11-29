package com.iset.resqlink

import android.app.Application
import com.iset.resqlink.data.local.SessionStore
import com.iset.resqlink.data.remote.ApiClient
import com.iset.resqlink.data.repository.AdminRepository
import com.iset.resqlink.data.repository.AuthRepository
import com.iset.resqlink.data.repository.HelpRepository
import com.iset.resqlink.data.repository.RequestRepository
import com.iset.resqlink.util.NotificationHelper

/** Simple dependency container, created once for the whole app. */
class AppContainer(app: Application) {
    val sessionStore = SessionStore(app)
    val apiClient = ApiClient(sessionStore)
    val authRepository = AuthRepository(apiClient, sessionStore)
    val requestRepository = RequestRepository(apiClient, sessionStore)
    val helpRepository = HelpRepository(apiClient, sessionStore)
    val adminRepository = AdminRepository(apiClient, sessionStore)
}

class ResQLinkApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannel(this)
    }
}
