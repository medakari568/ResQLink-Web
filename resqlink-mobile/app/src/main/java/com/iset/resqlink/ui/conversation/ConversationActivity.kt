package com.iset.resqlink.ui.conversation

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iset.resqlink.AppContainer
import com.iset.resqlink.data.model.ConversationMessage
import com.iset.resqlink.ui.components.BackTopBar
import com.iset.resqlink.ui.components.StateContent
import com.iset.resqlink.ui.container
import com.iset.resqlink.ui.theme.ResQLinkTheme
import com.iset.resqlink.ui.toast
import com.iset.resqlink.util.ApiResult
import com.iset.resqlink.util.UiState
import com.iset.resqlink.util.formatDateTime
import com.iset.resqlink.util.toListState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ConversationViewModel(private val c: AppContainer, private val interventionId: String) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<ConversationMessage>>>(UiState.Loading)
    val state: StateFlow<UiState<List<ConversationMessage>>> = _state
    /** The backend hides senderKey: my messages are the ones sent with my role. */
    val myRole = c.sessionStore.session.map { it?.user?.role }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending
    private val _error = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val error: SharedFlow<String> = _error

    init {
        // Simple "live" chat: reload the messages every 5 seconds.
        viewModelScope.launch {
            while (isActive) {
                val r = c.helpRepository.messages(interventionId)
                // Keep the old list on a temporary network error.
                if (r is ApiResult.Success || _state.value !is UiState.Success) _state.value = r.toListState()
                delay(5_000)
            }
        }
    }

    fun send(text: String, onSent: () -> Unit) = viewModelScope.launch {
        if (text.isBlank()) return@launch
        _sending.value = true
        when (val r = c.helpRepository.send(interventionId, text)) {
            is ApiResult.Success -> {
                onSent()
                _state.value = c.helpRepository.messages(interventionId).toListState()
            }
            is ApiResult.Error -> _error.tryEmit(r.message)
        }
        _sending.value = false
    }
}

/** Chat between the beneficiary and the volunteer. Extras: intervention id and title. */
class ConversationActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        val interventionId = intent.getStringExtra(EXTRA_INTERVENTION_ID) ?: run { finish(); return }
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Conversation"

        setContent {
            val dark by container.sessionStore.darkTheme.collectAsStateWithLifecycle(false)
            ResQLinkTheme(darkTheme = dark) {
                val vm: ConversationViewModel = viewModel { ConversationViewModel(container, interventionId) }
                ChatScreen(vm, title, onBack = { finish() })
            }
        }
    }

    companion object {
        const val EXTRA_INTERVENTION_ID = "extra_intervention_id"
        const val EXTRA_TITLE = "extra_title"

        fun intent(context: Context, interventionId: String, title: String) =
            Intent(context, ConversationActivity::class.java)
                .putExtra(EXTRA_INTERVENTION_ID, interventionId)
                .putExtra(EXTRA_TITLE, title)
    }
}

@Composable
private fun ChatScreen(vm: ConversationViewModel, title: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val myRole by vm.myRole.collectAsStateWithLifecycle()
    val sending by vm.sending.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { vm.error.collect { context.toast(it) } }

    Scaffold(
        topBar = { BackTopBar("💬 $title", onBack) },
        bottomBar = {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    Modifier.fillMaxWidth()
                        .navigationBarsPadding().imePadding().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        text, { text = it },
                        placeholder = { Text("Write a message…") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(50),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        maxLines = 4
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledIconButton(
                        onClick = { vm.send(text) { text = "" } },
                        enabled = !sending && text.isNotBlank(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) { Icon(Icons.AutoMirrored.Filled.Send, "Send") }
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            StateContent(
                state, onRetry = {}, emptyTitle = "No messages yet",
                emptyText = "Say hello and agree on the details of the help.", emptyEmoji = "👋"
            ) { messages ->
                LaunchedEffect(messages.size) { listState.animateScrollToItem(messages.lastIndex.coerceAtLeast(0)) }
                LazyColumn(state = listState, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(messages, key = { it.id }) { m ->
                        val mine = m.senderRole == myRole
                        val bubbleBg = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                        val bodyColor = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        val timeColor = if (mine) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                            Column(
                                Modifier.widthIn(max = 280.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(bubbleBg)
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Text(m.body, color = bodyColor)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    formatDateTime(m.sentAt),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = timeColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
