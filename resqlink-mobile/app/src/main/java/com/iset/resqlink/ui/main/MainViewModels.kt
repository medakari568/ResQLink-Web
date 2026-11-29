package com.iset.resqlink.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iset.resqlink.AppContainer
import com.iset.resqlink.data.model.*
import com.iset.resqlink.util.ApiResult
import com.iset.resqlink.util.UiState
import com.iset.resqlink.util.toListState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Shared state of MainActivity: user, theme, notifications polling. */
class MainViewModel(private val c: AppContainer) : ViewModel() {

    val user: StateFlow<UserProfile?> = c.sessionStore.session.map { it?.user }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val darkTheme = c.sessionStore.darkTheme.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val baseUrl = c.sessionStore.baseUrl.stateIn(viewModelScope, SharingStarted.Eagerly, "")

    private val _unread = MutableStateFlow(0)
    val unread: StateFlow<Int> = _unread

    /** New notifications that the activity should show as Android notifications. */
    private val _newNotifications = MutableSharedFlow<List<UserNotification>>(extraBufferCapacity = 4)
    val newNotifications: SharedFlow<List<UserNotification>> = _newNotifications

    init {
        // Check for new notifications every 20 seconds while the app is open.
        viewModelScope.launch {
            while (isActive) {
                checkNotifications()
                delay(20_000)
            }
        }
        // Refresh the profile once (role / association status may have changed).
        viewModelScope.launch {
            val r = c.authRepository.refreshProfile()
            if (r is ApiResult.Success) {
                val s = c.sessionStore.loadSession()
                if (s != null) {
                    c.sessionStore.saveSession(s.token, (s.expiresAtMillis - System.currentTimeMillis()) / 1000, r.data)
                }
            }
        }
    }

    suspend fun checkNotifications() {
        val r = c.helpRepository.notifications()
        if (r is ApiResult.Success) {
            val unreadList = r.data.filter { !it.read }
            _unread.value = unreadList.size
            val seen = c.sessionStore.seenNotificationIds()
            val fresh = unreadList.filter { it.id !in seen }
            if (fresh.isNotEmpty()) {
                c.sessionStore.addSeenNotificationIds(fresh.map { it.id })
                // The first time, we only remember them (no flood of old notifications).
                if (seen.isNotEmpty()) _newNotifications.tryEmit(fresh)
                else if (fresh.size <= 2) _newNotifications.tryEmit(fresh)
            }
        }
    }

    fun setDarkTheme(enabled: Boolean) = viewModelScope.launch { c.sessionStore.setDarkTheme(enabled) }
    fun setBaseUrl(url: String) = viewModelScope.launch { c.sessionStore.setBaseUrl(url) }
    suspend fun logout() = c.authRepository.logout()
}

/** Explore: open requests with category / city filters. */
class ExploreViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<AssistanceRequest>>>(UiState.Loading)
    val state: StateFlow<UiState<List<AssistanceRequest>>> = _state

    private val _category = MutableStateFlow<String?>(null)
    val category: StateFlow<String?> = _category
    val city = MutableStateFlow("")

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing

    init {
        viewModelScope.launch {
            // Restore the last chosen category (DataStore).
            _category.value = c.sessionStore.lastCategory.first()
            load()
        }
    }

    fun selectCategory(cat: String?) {
        _category.value = cat
        viewModelScope.launch { c.sessionStore.setLastCategory(cat) }
        load()
    }

    fun load(pullToRefresh: Boolean = false) = viewModelScope.launch {
        if (pullToRefresh) _refreshing.value = true else _state.value = UiState.Loading
        _state.value = c.requestRepository.available(_category.value, city.value).toListState()
        _refreshing.value = false
    }

    /** Same database as the web app: reload quietly every 15 s, so a request added on the web appears here. */
    private val autoRefresh = viewModelScope.launch {
        while (isActive) {
            delay(15_000)
            val r = c.requestRepository.available(_category.value, city.value)
            if (r is ApiResult.Success) _state.value = r.toListState() // keep the old list on a network error
        }
    }
}

/** Beneficiary: my requests. */
class MyRequestsViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<AssistanceRequest>>>(UiState.Loading)
    val state: StateFlow<UiState<List<AssistanceRequest>>> = _state

    fun load() = viewModelScope.launch {
        _state.value = UiState.Loading
        _state.value = c.requestRepository.mine().toListState()
    }
}

/** Volunteer: my missions (interventions) + my rating. */
class MissionsViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<Pair<Intervention, AssistanceRequest?>>>>(UiState.Loading)
    val state: StateFlow<UiState<List<Pair<Intervention, AssistanceRequest?>>>> = _state
    private val _rating = MutableStateFlow<RatingSummary?>(null)
    val rating: StateFlow<RatingSummary?> = _rating

    fun load() = viewModelScope.launch {
        _state.value = UiState.Loading
        _state.value = c.helpRepository.myMissions().toListState()
        val name = c.sessionStore.currentUser()?.fullName ?: return@launch
        (c.helpRepository.ratingSummary(name) as? ApiResult.Success)?.let { _rating.value = it.data }
    }
}

/** Coordinator: association requests + statistics. */
class AssociationViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<AssistanceRequest>>>(UiState.Loading)
    val state: StateFlow<UiState<List<AssistanceRequest>>> = _state
    private val _stats = MutableStateFlow<AssociationStatistics?>(null)
    val stats: StateFlow<AssociationStatistics?> = _stats

    fun load() = viewModelScope.launch {
        _state.value = UiState.Loading
        val assoId = c.sessionStore.currentUser()?.associationId
        if (assoId == null) {
            _state.value = UiState.Empty
            return@launch
        }
        _state.value = c.requestRepository.forAssociation(assoId).toListState()
        (c.helpRepository.statistics(assoId) as? ApiResult.Success)?.let { _stats.value = it.data }
    }
}

/** Notifications list. */
class NotificationsViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<UserNotification>>>(UiState.Loading)
    val state: StateFlow<UiState<List<UserNotification>>> = _state

    fun load() = viewModelScope.launch {
        _state.value = UiState.Loading
        _state.value = c.helpRepository.notifications().toListState()
    }

    fun markRead(n: UserNotification) = viewModelScope.launch {
        if (!n.read) c.helpRepository.markRead(n.id)
        _state.value = (_state.value as? UiState.Success)?.let { s ->
            UiState.Success(s.data.map { if (it.id == n.id) it.copy(read = true) else it })
        } ?: _state.value
    }

    fun markAllRead() = viewModelScope.launch {
        c.helpRepository.markAllRead()
        load()
    }
}

/** Profile: edit my information, see my reports. */
class ProfileViewModel(private val c: AppContainer) : ViewModel() {
    val user = c.sessionStore.session.map { it?.user }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val _reports = MutableStateFlow<List<ModerationReport>>(emptyList())
    val reports: StateFlow<List<ModerationReport>> = _reports
    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving
    private val _message = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val message: SharedFlow<String> = _message

    fun loadReports() = viewModelScope.launch {
        (c.authRepository.myReports() as? ApiResult.Success)?.let { _reports.value = it.data }
    }

    fun save(fullName: String, phone: String, location: String, bio: String, currentPw: String, newPw: String) =
        viewModelScope.launch {
            if (fullName.isBlank()) { _message.tryEmit("The name cannot be empty."); return@launch }
            _saving.value = true
            val r = c.authRepository.updateProfile(
                UpdateProfileRequest(
                    fullName.trim(), phone.ifBlank { null }, location.ifBlank { null }, bio.ifBlank { null },
                    currentPw.ifBlank { null }, newPw.ifBlank { null }
                )
            )
            _saving.value = false
            _message.tryEmit(if (r is ApiResult.Error) r.message else "Profile saved ✔")
        }
}

/** Admin: associations, reports, users. */
class AdminViewModel(private val c: AppContainer) : ViewModel() {
    private val _associations = MutableStateFlow<UiState<List<AssociationDto>>>(UiState.Loading)
    val associations: StateFlow<UiState<List<AssociationDto>>> = _associations
    private val _reports = MutableStateFlow<UiState<List<ModerationReport>>>(UiState.Loading)
    val reports: StateFlow<UiState<List<ModerationReport>>> = _reports
    private val _users = MutableStateFlow<UiState<List<UserProfile>>>(UiState.Loading)
    val users: StateFlow<UiState<List<UserProfile>>> = _users
    val search = MutableStateFlow("")
    private val _message = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val message: SharedFlow<String> = _message

    fun loadAll() { loadAssociations(); loadReports(); loadUsers() }

    fun loadAssociations() = viewModelScope.launch {
        _associations.value = UiState.Loading
        _associations.value = c.adminRepository.associations().toListState()
    }

    fun loadReports() = viewModelScope.launch {
        _reports.value = UiState.Loading
        _reports.value = c.adminRepository.reports().toListState()
    }

    fun loadUsers() = viewModelScope.launch {
        _users.value = UiState.Loading
        _users.value = c.adminRepository.users(search.value).toListState()
    }

    fun verify(a: AssociationDto, approve: Boolean, note: String) = viewModelScope.launch {
        report(c.adminRepository.verify(a.id, approve, note.ifBlank { null }), if (approve) "Association approved" else "Association rejected")
        loadAssociations()
    }

    fun resolve(r: ModerationReport, removeRequest: Boolean, note: String) = viewModelScope.launch {
        report(c.adminRepository.resolve(r.id, removeRequest, note.ifBlank { null }), if (removeRequest) "Request removed" else "Report dismissed")
        loadReports()
    }

    fun toggleSuspend(u: UserProfile) = viewModelScope.launch {
        val newStatus = if (u.accountStatus == "SUSPENDED") "ACTIVE" else "SUSPENDED"
        report(c.adminRepository.setUserStatus(u.id, newStatus), "User is now ${newStatus.lowercase()}")
        loadUsers()
    }

    private fun report(r: ApiResult<*>, ok: String) {
        _message.tryEmit(if (r is ApiResult.Error) r.message else ok)
    }
}
