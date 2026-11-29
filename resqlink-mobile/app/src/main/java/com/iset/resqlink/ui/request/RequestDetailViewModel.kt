package com.iset.resqlink.ui.request

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iset.resqlink.AppContainer
import com.iset.resqlink.data.model.*
import com.iset.resqlink.util.ApiResult
import com.iset.resqlink.util.UiState
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class RequestDetail(
    val request: AssistanceRequest,
    val offers: List<VolunteerOffer>,
    val intervention: Intervention?,
    /** True when the logged-in beneficiary created this request. */
    val isMine: Boolean = false,
    /** True when the logged-in volunteer is the one assigned to the intervention. */
    val isMyMission: Boolean = false
)

class RequestDetailViewModel(private val c: AppContainer, private val requestId: String) : ViewModel() {

    private val _state = MutableStateFlow<UiState<RequestDetail>>(UiState.Loading)
    val state: StateFlow<UiState<RequestDetail>> = _state

    val user: StateFlow<UserProfile?> = c.sessionStore.session.map { it?.user }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    private val _message = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val message: SharedFlow<String> = _message

    /** True when something changed, so the previous screen reloads its list. */
    var changed = false
        private set

    /** Set after a delete: the activity closes. */
    private val _closed = MutableStateFlow(false)
    val closed: StateFlow<Boolean> = _closed

    init { load() }

    fun load() = viewModelScope.launch {
        if (_state.value !is UiState.Success) _state.value = UiState.Loading
        when (val r = c.requestRepository.get(requestId)) {
            is ApiResult.Error -> _state.value = UiState.Error(r.message)
            is ApiResult.Success -> {
                // Offers and interventions are optional extras: an error there must not hide the request.
                val offers = (c.helpRepository.offers(requestId) as? ApiResult.Success)?.data ?: emptyList()
                val intervention = (c.helpRepository.interventions(requestId) as? ApiResult.Success)?.data?.firstOrNull()
                val me = c.sessionStore.currentUser()
                val isMine = me?.isBeneficiary == true &&
                    (c.requestRepository.mine() as? ApiResult.Success)?.data?.any { it.id == requestId } == true
                val isMyMission = me?.isVolunteer == true && intervention != null &&
                    (c.helpRepository.myInterventionIds() as? ApiResult.Success)?.data?.contains(intervention.id) == true
                _state.value = UiState.Success(RequestDetail(r.data, offers, intervention, isMine, isMyMission))
            }
        }
    }

    private fun act(success: String, block: suspend () -> ApiResult<*>) = viewModelScope.launch {
        _busy.value = true
        val r = block()
        _busy.value = false
        if (r is ApiResult.Error) _message.tryEmit(r.message)
        else {
            changed = true
            _message.tryEmit(success)
            load()
        }
    }

    fun offerHelp() = act("Your offer was sent 🙌") { c.helpRepository.offer(requestId) }
    fun withdraw(o: VolunteerOffer) = act("Offer withdrawn") { c.helpRepository.withdraw(o.id) }
    fun accept(o: VolunteerOffer) =
        act("${o.volunteerName} is now assigned") { c.helpRepository.accept(o.id, user.value?.associationId) }
    fun cancel() = act("Request cancelled") { c.requestRepository.cancel(requestId) }
    fun start(i: Intervention) = act("Mission started") { c.helpRepository.updateStatus(i.id, "IN_PROGRESS") }
    fun complete(i: Intervention) = act("Mission completed ✔") { c.helpRepository.updateStatus(i.id, "COMPLETED") }
    fun confirm(i: Intervention, rating: Int, comment: String) =
        act("Thank you for your rating!") { c.helpRepository.confirm(i.id, rating, comment) }

    fun report(reason: String, details: String) = viewModelScope.launch {
        if (details.isBlank()) { _message.tryEmit("Please explain the problem."); return@launch }
        val r = c.authRepository.report(requestId, reason, details)
        _message.tryEmit(if (r is ApiResult.Error) r.message else "Report sent to the admin. Thank you.")
    }

    fun delete() = viewModelScope.launch {
        _busy.value = true
        val r = c.requestRepository.delete(requestId, user.value?.associationId)
        _busy.value = false
        if (r is ApiResult.Error) _message.tryEmit(r.message)
        else { changed = true; _message.tryEmit("Request deleted"); _closed.value = true }
    }

    fun markChanged() { changed = true }
}
