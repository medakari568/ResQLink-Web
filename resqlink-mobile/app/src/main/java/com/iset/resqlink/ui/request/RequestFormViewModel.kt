package com.iset.resqlink.ui.request

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iset.resqlink.AppContainer
import com.iset.resqlink.data.model.RequestPayload
import com.iset.resqlink.util.ApiResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class RequestForm(
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val preferredDate: LocalDate = LocalDate.now().plusDays(1),
    val category: String = "GROCERIES",
    val loading: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
    /** Id of the saved request: the activity closes with RESULT_OK. */
    val savedId: String? = null
)

/** Create a new request, or edit one when an id is given. */
class RequestFormViewModel(private val c: AppContainer, private val editId: String?) : ViewModel() {

    private val _form = MutableStateFlow(RequestForm(loading = editId != null))
    val form: StateFlow<RequestForm> = _form
    val isEdit = editId != null

    init {
        if (editId != null) viewModelScope.launch {
            when (val r = c.requestRepository.get(editId)) {
                is ApiResult.Success -> _form.update {
                    it.copy(
                        title = r.data.title, description = r.data.description, location = r.data.location,
                        preferredDate = runCatching { LocalDate.parse(r.data.preferredDate) }.getOrDefault(it.preferredDate),
                        category = r.data.category, loading = false
                    )
                }
                is ApiResult.Error -> _form.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun update(transform: (RequestForm) -> RequestForm) = _form.update { transform(it).copy(error = null) }

    fun save() {
        val f = _form.value
        val error = when {
            f.title.isBlank() -> "Please write a short title."
            f.title.length > 150 -> "The title is too long (150 characters max)."
            f.description.isBlank() -> "Please describe what you need."
            f.location.isBlank() -> "Please give a place (city or address)."
            f.preferredDate.isBefore(LocalDate.now()) -> "The date cannot be in the past."
            else -> null
        }
        if (error != null) { _form.update { it.copy(error = error) }; return }

        viewModelScope.launch {
            _form.update { it.copy(saving = true) }
            val user = c.sessionStore.currentUser()
            val isCoordinatorWithAssociation = user?.isCoordinator == true &&
                user.associationId != null &&
                user.associationName != null
            val payload = RequestPayload(
                title = f.title.trim(),
                description = f.description.trim(),
                location = f.location.trim(),
                preferredDate = f.preferredDate.toString(),
                category = f.category,
                associationId = if (isCoordinatorWithAssociation) user?.associationId else null,
                associationName = if (isCoordinatorWithAssociation) user?.associationName else null
            )
            val r = if (editId == null) c.requestRepository.create(payload) else c.requestRepository.update(editId, payload)
            _form.update {
                when (r) {
                    is ApiResult.Success -> it.copy(saving = false, savedId = r.data.id)
                    is ApiResult.Error -> it.copy(saving = false, error = r.message)
                }
            }
        }
    }
}
