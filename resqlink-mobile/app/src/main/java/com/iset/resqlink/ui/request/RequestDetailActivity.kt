package com.iset.resqlink.ui.request

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iset.resqlink.data.model.Intervention
import com.iset.resqlink.data.model.UserProfile
import com.iset.resqlink.ui.auth.PrimaryButton
import com.iset.resqlink.ui.components.*
import com.iset.resqlink.ui.container
import com.iset.resqlink.ui.conversation.ConversationActivity
import com.iset.resqlink.ui.theme.ResQLinkTheme
import com.iset.resqlink.ui.theme.Sun
import com.iset.resqlink.ui.toast
import com.iset.resqlink.util.UiState
import com.iset.resqlink.util.formatDateTime
import com.iset.resqlink.util.formatDay
import com.iset.resqlink.util.prettyEnum

/**
 * Shows one request. Receives the request id as an Intent extra (explicit intent).
 * The actions depend on the role of the user.
 */
class RequestDetailActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        val requestId = intent.getStringExtra(EXTRA_REQUEST_ID)
        if (requestId == null) { finish(); return }

        setContent {
            val dark by container.sessionStore.darkTheme.collectAsStateWithLifecycle(false)
            ResQLinkTheme(darkTheme = dark) {
                val vm: RequestDetailViewModel = viewModel { RequestDetailViewModel(container, requestId) }
                val closeWithResult = {
                    setResult(if (vm.changed) Activity.RESULT_OK else Activity.RESULT_CANCELED)
                    finish()
                }
                BackHandler { closeWithResult() }
                DetailScreen(vm, onBack = closeWithResult)
            }
        }
    }

    companion object {
        const val EXTRA_REQUEST_ID = "extra_request_id"

        fun intent(context: Context, requestId: String) =
            Intent(context, RequestDetailActivity::class.java).putExtra(EXTRA_REQUEST_ID, requestId)
    }
}

private val reportReasons = listOf("SPAM", "FRAUD", "HARASSMENT", "INAPPROPRIATE_CONTENT", "FAKE_ACCOUNT", "OTHER")

@Composable
private fun DetailScreen(vm: RequestDetailViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val user by vm.user.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val closed by vm.closed.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }
    var confirmDialog by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    LaunchedEffect(Unit) { vm.message.collect { context.toast(it) } }
    LaunchedEffect(closed) { if (closed) onBack() }

    // Edit = open RequestFormActivity with the id, then reload when it returns OK.
    val editLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) { vm.markChanged(); vm.load() }
    }

    val detail = (state as? UiState.Success)?.data
    Scaffold(
        topBar = {
            BackTopBar(detail?.request?.title ?: "Request", onBack) {
                if (detail != null) {
                    // Implicit intent: share the request with any app (WhatsApp, SMS, Messenger…)
                    IconButton(onClick = {
                        val r = detail.request
                        val text = "🤝 Help needed on ResQLink: ${r.title}\n📍 ${r.location} · 📅 ${formatDay(r.preferredDate)}\n${r.description}"
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                        context.startActivity(Intent.createChooser(send, "Share this request"))
                    }) { Icon(Icons.Default.Share, "Share") }
                    // Implicit intent: show the place in a maps app
                    IconButton(onClick = {
                        val geo = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(detail.request.location)))
                        runCatching { context.startActivity(geo) }.onFailure { context.toast("No maps app found") }
                    }) { Icon(Icons.Default.LocationOn, "Open in maps") }
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "More") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Refresh") }, leadingIcon = { Icon(Icons.Default.Refresh, null) },
                            onClick = { menuOpen = false; vm.load() })
                        DropdownMenuItem(text = { Text("Report abuse") }, leadingIcon = { Icon(Icons.Default.Warning, null) },
                            onClick = { menuOpen = false; showReport = true })
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            StateContent(state, onRetry = { vm.load() }, emptyTitle = "", emptyText = "") { d ->
                val u = user
                val r = d.request
                val isOwner = u != null && (
                    u.isAdmin ||
                        (u.isBeneficiary && d.isMine) ||
                        (u.isCoordinator && r.associationId != null && r.associationId == u.associationId))
                // The backend hides volunteerKey: the offer is mine if it carries my name (set from my JWT).
                val myOffer = d.offers.firstOrNull { it.volunteerName == u?.fullName && it.status == "PENDING" }
                val iAmAssignedVolunteer = d.isMyMission
                val iAmBeneficiary = d.isMine

                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // ---------- Request card ----------
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(18.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CategoryIcon(r.category)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(r.title, style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            prettyEnum(r.category),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusBadge(r.status)
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(r.description, style = MaterialTheme.typography.bodyLarge)
                                Spacer(Modifier.height(14.dp))
                                IconLine(Icons.Default.LocationOn, r.location)
                                Spacer(Modifier.height(4.dp))
                                IconLine(Icons.Default.DateRange, "Preferred date: ${formatDay(r.preferredDate)}")
                                Spacer(Modifier.height(4.dp))
                                IconLine(Icons.Default.Info, "Posted ${formatDateTime(r.createdAt)}")
                                r.associationName?.let {
                                    Spacer(Modifier.height(4.dp))
                                    IconLine(Icons.Default.Home, "Association: $it")
                                }
                            }
                        }
                    }

                    // ---------- Volunteer actions ----------
                    if (u?.isVolunteer == true && r.status == "OPEN") {
                        item {
                            if (myOffer == null) PrimaryButton("Offer my help", busy) { vm.offerHelp() }
                            else OutlinedButton(
                                onClick = { vm.withdraw(myOffer) },
                                enabled = !busy,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.fillMaxWidth().height(52.dp)
                            ) { Text("Withdraw my offer (waiting for an answer)") }
                        }
                    }

                    // ---------- Owner actions ----------
                    if (isOwner && r.status == "OPEN") {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { editLauncher.launch(RequestFormActivity.intent(context, r.id)) },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Edit, null); Spacer(Modifier.width(6.dp)); Text("Edit")
                                }
                                if (u?.isCoordinator == true || u?.isAdmin == true) {
                                    OutlinedButton(
                                        onClick = { confirmDialog = "Delete this request?" to { vm.delete() } },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Delete, null); Spacer(Modifier.width(6.dp)); Text("Delete")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { confirmDialog = "Cancel this request?" to { vm.cancel() } },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Close, null); Spacer(Modifier.width(6.dp)); Text("Cancel")
                                    }
                                }
                            }
                        }
                        item { SectionTitle("Offers received (${d.offers.count { it.status == "PENDING" }})") }
                        val pending = d.offers.filter { it.status == "PENDING" }
                        if (pending.isEmpty()) item {
                            Text(
                                "No offer yet. Volunteers will see your request in Explore.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(pending, key = { it.id }) { o ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(o.volunteerName, fontWeight = FontWeight.Bold)
                                        Text(
                                            "Offered ${formatDateTime(o.offeredAt)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            confirmDialog = "Choose ${o.volunteerName}? Other offers will be closed." to { vm.accept(o) }
                                        },
                                        enabled = !busy,
                                        shape = RoundedCornerShape(50)
                                    ) { Text("Accept") }
                                }
                            }
                        }
                    }

                    // ---------- Intervention ----------
                    d.intervention?.let { i ->
                        item { SectionTitle("Mission") }
                        item {
                            InterventionCard(
                                i, busy, u,
                                canChat = iAmAssignedVolunteer || iAmBeneficiary,
                                canUpdate = iAmAssignedVolunteer,
                                canConfirm = isOwner && !i.beneficiaryConfirmed && i.status == "COMPLETED",
                                onChat = { context.startActivity(ConversationActivity.intent(context, i.id, r.title)) },
                                onStart = { vm.start(i) },
                                onComplete = { confirmDialog = "Mark this mission as completed?" to { vm.complete(i) } },
                                onConfirm = { rating, comment -> vm.confirm(i, rating, comment) }
                            )
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }

    confirmDialog?.let { (question, action) ->
        AlertDialog(
            onDismissRequest = { confirmDialog = null },
            title = { Text("Please confirm") },
            text = { Text(question) },
            confirmButton = { TextButton(onClick = { action(); confirmDialog = null }) { Text("Yes") } },
            dismissButton = { TextButton(onClick = { confirmDialog = null }) { Text("No") } }
        )
    }

    if (showReport) {
        var reason by remember { mutableStateOf("SPAM") }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReport = false },
            title = { Text("Report this request") },
            text = {
                Column {
                    reportReasons.forEach { value ->
                        Row(Modifier.fillMaxWidth().clickable { reason = value }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = reason == value, onClick = { reason = value })
                            Text(prettyEnum(value))
                        }
                    }
                    OutlinedTextField(
                        details, { details = it },
                        shape = RoundedCornerShape(14.dp),
                        label = { Text("What is the problem?") },
                        minLines = 2
                    )
                }
            },
            confirmButton = { TextButton(onClick = { vm.report(reason, details); showReport = false }) { Text("Send") } },
            dismissButton = { TextButton(onClick = { showReport = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun InterventionCard(
    i: Intervention,
    busy: Boolean,
    user: UserProfile?,
    canChat: Boolean,
    canUpdate: Boolean,
    canConfirm: Boolean,
    onChat: () -> Unit,
    onStart: () -> Unit,
    onComplete: () -> Unit,
    onConfirm: (Int, String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (canUpdate) "You are the volunteer" else "Volunteer: ${i.volunteerName}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    i.startedAt?.let {
                        Text(
                            "Started ${formatDateTime(it)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    i.completedAt?.let {
                        Text(
                            "Completed ${formatDateTime(it)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                StatusBadge(i.status)
            }
            // Progress: Pending -> In progress -> Completed
            val step = when (i.status) { "PENDING" -> 1; "IN_PROGRESS" -> 2; else -> 3 }
            LinearProgressIndicator(
                progress = { step / 3f },
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            if (i.beneficiaryConfirmed) {
                Text(
                    "Help confirmed · ${"★".repeat(i.rating ?: 0)}",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                i.ratingComment?.let { Text("“$it”", style = MaterialTheme.typography.bodyMedium) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                if (canChat) OutlinedButton(onClick = onChat, shape = RoundedCornerShape(50)) { Text("💬 Chat") }
                if (canUpdate && i.status == "PENDING") {
                    Button(onClick = onStart, enabled = !busy, shape = RoundedCornerShape(50)) { Text("Start") }
                }
                if (canUpdate && i.status == "IN_PROGRESS") {
                    Button(onClick = onComplete, enabled = !busy, shape = RoundedCornerShape(50)) { Text("Finish") }
                }
            }
            if (canConfirm) {
                var rating by remember { mutableIntStateOf(5) }
                var comment by remember { mutableStateOf("") }
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Text("Did you receive the help? Rate the volunteer:", style = MaterialTheme.typography.titleMedium)
                Row {
                    (1..5).forEach { n ->
                        IconButton(onClick = { rating = n }) {
                            Icon(
                                Icons.Default.Star, "$n stars",
                                tint = if (n <= rating) Sun else MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }
                OutlinedTextField(
                    comment, { comment = it },
                    label = { Text("Comment (optional)") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                PrimaryButton("Confirm and rate", busy) { onConfirm(rating, comment) }
            }
        }
    }
}
