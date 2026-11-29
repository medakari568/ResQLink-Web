package com.iset.resqlink.ui.main

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iset.resqlink.data.model.Categories
import com.iset.resqlink.data.model.UserProfile
import com.iset.resqlink.ui.appContainer
import com.iset.resqlink.ui.auth.AppTextField
import com.iset.resqlink.ui.auth.PrimaryButton
import com.iset.resqlink.ui.components.*
import com.iset.resqlink.ui.conversation.ConversationActivity
import com.iset.resqlink.ui.request.RequestDetailActivity
import com.iset.resqlink.ui.toast
import com.iset.resqlink.util.UiState
import com.iset.resqlink.util.formatDateTime
import com.iset.resqlink.util.prettyEnum

/** Opens RequestDetailActivity (explicit intent + request id) and calls onChanged if something changed there. */
@Composable
fun rememberDetailOpener(onChanged: () -> Unit): (String) -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) onChanged()
    }
    return { id -> launcher.launch(RequestDetailActivity.intent(context, id)) }
}

// ============================ EXPLORE ============================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(modifier: Modifier, refreshKey: Int) {
    val c = appContainer()
    val vm: ExploreViewModel = viewModel { ExploreViewModel(c) }
    val state by vm.state.collectAsStateWithLifecycle()
    val category by vm.category.collectAsStateWithLifecycle()
    val city by vm.city.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val open = rememberDetailOpener { vm.load() }
    LaunchedEffect(refreshKey) { if (refreshKey > 0) vm.load() }

    Column(modifier.fillMaxSize()) {
        // Search by city
        OutlinedTextField(
            value = city,
            onValueChange = { vm.city.value = it },
            placeholder = { Text("Search by city…") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                if (city.isNotEmpty()) IconButton(onClick = { vm.city.value = ""; vm.load() }) {
                    Icon(Icons.Default.Clear, "Clear")
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.load() }),
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )
        // Category chips (LazyRow)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(selected = category == null, onClick = { vm.selectCategory(null) }, label = { Text("All") })
            }
            items(Categories.all) { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { vm.selectCategory(cat) },
                    label = { Text("${categoryEmoji(cat)} ${prettyEnum(cat)}") }
                )
            }
        }
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = { vm.load(pullToRefresh = true) }, modifier = Modifier.weight(1f)) {
            StateContent(
                state, onRetry = { vm.load() },
                emptyTitle = "No open requests", emptyText = "Try another category or city, or come back later.",
                emptyEmoji = "🔎"
            ) { list ->
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { Text("${list.size} open request(s) near you", style = MaterialTheme.typography.bodyMedium) }
                    items(list, key = { it.id }) { r -> RequestCard(r, onClick = { open(r.id) }) }
                }
            }
        }
    }
}

// ============================ MY REQUESTS (beneficiary) ============================

@Composable
fun MyRequestsScreen(modifier: Modifier, refreshKey: Int) {
    val c = appContainer()
    val vm: MyRequestsViewModel = viewModel { MyRequestsViewModel(c) }
    val state by vm.state.collectAsStateWithLifecycle()
    val open = rememberDetailOpener { vm.load() }
    LaunchedEffect(refreshKey) { vm.load() }

    Box(modifier.fillMaxSize()) {
        StateContent(
            state, onRetry = { vm.load() },
            emptyTitle = "No requests yet", emptyText = "Tap “Ask for help” to post your first request.", emptyEmoji = "📝"
        ) { list ->
            LazyColumn(
                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("${list.count { it.status == "OPEN" }}", "Open", Modifier.weight(1f))
                        StatTile("${list.count { it.status == "ASSIGNED" || it.status == "IN_PROGRESS" }}", "In progress", Modifier.weight(1f))
                        StatTile("${list.count { it.status == "COMPLETED" }}", "Done", Modifier.weight(1f))
                    }
                }
                items(list, key = { it.id }) { r ->
                    RequestCard(r, onClick = { open(r.id) }) {
                        if (r.status == "OPEN") Text(
                            "Tap to see the offers →", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

// ============================ MISSIONS (volunteer) ============================

@Composable
fun MissionsScreen(modifier: Modifier, refreshKey: Int) {
    val c = appContainer()
    val context = LocalContext.current
    val vm: MissionsViewModel = viewModel { MissionsViewModel(c) }
    val state by vm.state.collectAsStateWithLifecycle()
    val rating by vm.rating.collectAsStateWithLifecycle()
    val open = rememberDetailOpener { vm.load() }
    LaunchedEffect(refreshKey) { vm.load() }

    Column(modifier.fillMaxSize()) {
        rating?.let {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(if (it.count == 0) "–" else "%.1f ★".format(it.average), "My rating", Modifier.weight(1f))
                StatTile("${it.count}", "Ratings received", Modifier.weight(1f))
            }
        }
        StateContent(
            state, onRetry = { vm.load() },
            emptyTitle = "No missions yet", emptyText = "Go to Explore and offer your help on a request.", emptyEmoji = "🙌"
        ) { list ->
            LazyColumn(
                contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(list, key = { it.first.id }) { (intervention, request) ->
                    Card(Modifier.fillMaxWidth().clickable { open(intervention.requestId) }, shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CategoryIcon(request?.category ?: "OTHER")
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(request?.title ?: "Request", style = MaterialTheme.typography.titleMedium)
                                    Text(request?.location ?: "", style = MaterialTheme.typography.bodyMedium)
                                }
                                StatusBadge(intervention.status)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Assigned ${formatDateTime(intervention.createdAt)}", style = MaterialTheme.typography.bodyMedium)
                            intervention.rating?.let { Text("Rated ${"★".repeat(it)}", color = MaterialTheme.colorScheme.tertiary) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                                OutlinedButton(onClick = { open(intervention.requestId) }) { Text("Details") }
                                OutlinedButton(onClick = {
                                    context.startActivity(
                                        ConversationActivity.intent(context, intervention.id, request?.title ?: "Conversation")
                                    )
                                }) { Text("Chat") }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================ ASSOCIATION (coordinator) ============================

@Composable
fun AssociationScreen(modifier: Modifier, refreshKey: Int, user: UserProfile?) {
    val c = appContainer()
    val vm: AssociationViewModel = viewModel { AssociationViewModel(c) }
    val state by vm.state.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val open = rememberDetailOpener { vm.load() }
    LaunchedEffect(refreshKey) { vm.load() }

    if (user != null && !user.isVerifiedCoordinator) {
        EmptyView(
            title = "Waiting for verification",
            text = "Your association “${user.associationName ?: ""}” is ${prettyEnum(user.associationVerificationStatus).lowercase()}. " +
                "An admin must approve it before you can publish requests.",
            emoji = "⏳", modifier = modifier
        )
        return
    }

    Column(modifier.fillMaxSize()) {
        Text(
            user?.associationName ?: "My association",
            style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 0.dp)
        )
        stats?.let { s ->
            LazyRow(contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { StatTile("${s.totalRequests}", "Requests") }
                item { StatTile("${s.pendingRequests}", "Waiting") }
                item { StatTile("${s.ongoingInterventions}", "Ongoing") }
                item { StatTile("${s.completedRequests}", "Completed") }
                item { StatTile("${s.volunteersInvolved}", "Volunteers") }
            }
        }
        StateContent(
            state, onRetry = { vm.load() },
            emptyTitle = "No requests yet", emptyText = "Publish a request for your association with “Ask for help”.", emptyEmoji = "🏠"
        ) { list ->
            LazyColumn(
                contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(list, key = { it.id }) { r -> RequestCard(r, onClick = { open(r.id) }) }
            }
        }
    }
}

// ============================ NOTIFICATIONS ============================

@Composable
fun NotificationsScreen(modifier: Modifier, refreshKey: Int, onChanged: () -> Unit) {
    val c = appContainer()
    val vm: NotificationsViewModel = viewModel { NotificationsViewModel(c) }
    val state by vm.state.collectAsStateWithLifecycle()
    val open = rememberDetailOpener { vm.load() }
    LaunchedEffect(refreshKey) { vm.load() }

    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Notifications", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { vm.markAllRead(); onChanged() }) { Text("Mark all as read") }
        }
        StateContent(
            state, onRetry = { vm.load() },
            emptyTitle = "All quiet", emptyText = "You will see new offers, status changes and messages here.", emptyEmoji = "🔔"
        ) { list ->
            LazyColumn(
                contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(list, key = { it.id }) { n ->
                    Card(
                        Modifier.fillMaxWidth().clickable {
                            vm.markRead(n); onChanged()
                            n.requestId?.let { open(it) }
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (n.read) MaterialTheme.colorScheme.surface
                            else MaterialTheme.colorScheme.secondaryContainer
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(Modifier.padding(14.dp)) {
                            Icon(
                                Icons.Default.Notifications, null,
                                tint = if (n.read) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(n.title, fontWeight = if (n.read) FontWeight.Normal else FontWeight.Bold)
                                Text(n.message, style = MaterialTheme.typography.bodyMedium)
                                Text(formatDateTime(n.createdAt), style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================ PROFILE ============================

@Composable
fun ProfileScreen(modifier: Modifier) {
    val c = appContainer()
    val context = LocalContext.current
    val vm: ProfileViewModel = viewModel { ProfileViewModel(c) }
    val user by vm.user.collectAsStateWithLifecycle()
    val reports by vm.reports.collectAsStateWithLifecycle()
    val saving by vm.saving.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadReports() }
    LaunchedEffect(Unit) { vm.message.collect { context.toast(it) } }

    val u = user ?: run { LoadingView(modifier); return }
    var fullName by remember(u.id) { mutableStateOf(u.fullName) }
    var phone by remember(u.id) { mutableStateOf(u.phone ?: "") }
    var location by remember(u.id) { mutableStateOf(u.location ?: "") }
    var bio by remember(u.id) { mutableStateOf(u.bio ?: "") }
    var currentPw by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).imePadding()) {
        Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(u.fullName, style = MaterialTheme.typography.titleLarge)
                Text(u.email, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusBadge(u.role)
                    u.accountStatus?.let { StatusBadge(it) }
                }
                u.associationName?.let {
                    Spacer(Modifier.height(8.dp))
                    Text("Association: $it (${prettyEnum(u.associationVerificationStatus)})")
                }
            }
        }
        SectionTitle("Edit my profile", Modifier.padding(top = 12.dp))
        AppTextField(fullName, { fullName = it }, "Full name", Icons.Default.Person)
        AppTextField(phone, { phone = it }, "Phone", Icons.Default.Phone)
        AppTextField(location, { location = it }, "City", Icons.Default.LocationOn)
        AppTextField(bio, { bio = it }, "About me", null, singleLine = false)
        SectionTitle("Change password (optional)")
        AppTextField(currentPw, { currentPw = it }, "Current password", Icons.Default.Lock, isPassword = true)
        AppTextField(newPw, { newPw = it }, "New password", Icons.Default.Lock, isPassword = true)
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Save", saving) {
            vm.save(fullName, phone, location, bio, currentPw, newPw)
            currentPw = ""; newPw = ""
        }

        if (reports.isNotEmpty()) {
            SectionTitle("My abuse reports", Modifier.padding(top = 16.dp))
            reports.forEach { r ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(prettyEnum(r.reason), fontWeight = FontWeight.Bold)
                            Text(r.details ?: "", style = MaterialTheme.typography.bodyMedium)
                        }
                        StatusBadge(r.status)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ============================ ADMIN ============================

@Composable
fun AdminScreen(modifier: Modifier, refreshKey: Int) {
    val c = appContainer()
    val context = LocalContext.current
    val vm: AdminViewModel = viewModel { AdminViewModel(c) }
    var tab by remember { mutableIntStateOf(0) }
    LaunchedEffect(refreshKey) { vm.loadAll() }
    LaunchedEffect(Unit) { vm.message.collect { context.toast(it) } }
    val open = rememberDetailOpener { vm.loadReports() }

    // Dialog state for approve/reject or resolve with a note
    var noteDialog by remember { mutableStateOf<Pair<String, (String) -> Unit>?>(null) }

    Column(modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            listOf("Associations", "Reports", "Users").forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
            }
        }
        when (tab) {
            0 -> {
                val state by vm.associations.collectAsStateWithLifecycle()
                StateContent(state, { vm.loadAssociations() }, "No associations", "New associations will appear here.") { list ->
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(list, key = { it.id }) { a ->
                            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(a.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                        StatusBadge(a.verificationStatus)
                                    }
                                    Text("Coordinator: ${a.coordinatorName ?: "-"} · ${a.coordinatorEmail ?: ""}", style = MaterialTheme.typography.bodyMedium)
                                    a.registrationNumber?.let { Text("Registration: $it", style = MaterialTheme.typography.bodyMedium) }
                                    a.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                                    if (a.verificationStatus == "PENDING") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                                            Button(onClick = { noteDialog = "Approve ${a.name}" to { n -> vm.verify(a, true, n) } }) { Text("Approve") }
                                            OutlinedButton(onClick = { noteDialog = "Reject ${a.name}" to { n -> vm.verify(a, false, n) } }) { Text("Reject") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                val state by vm.reports.collectAsStateWithLifecycle()
                StateContent(state, { vm.loadReports() }, "No reports", "Nobody reported abuse. 👍", "🛡") { list ->
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(list, key = { it.id }) { r ->
                            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(prettyEnum(r.reason), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                        StatusBadge(r.status)
                                    }
                                    Text("By ${r.reporterName ?: "?"} · ${formatDateTime(r.createdAt)}", style = MaterialTheme.typography.bodyMedium)
                                    Text(r.details ?: "", style = MaterialTheme.typography.bodyMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                                        if (r.targetType == "REQUEST") OutlinedButton(onClick = { open(r.targetId) }) { Text("See request") }
                                        if (r.status == "OPEN" || r.status == "UNDER_REVIEW") {
                                            if (r.targetType == "REQUEST") Button(onClick = { noteDialog = "Remove the request" to { n -> vm.resolve(r, true, n) } }) { Text("Remove") }
                                            OutlinedButton(onClick = { noteDialog = "Dismiss the report" to { n -> vm.resolve(r, false, n) } }) { Text("Dismiss") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                val state by vm.users.collectAsStateWithLifecycle()
                val search by vm.search.collectAsStateWithLifecycle()
                OutlinedTextField(
                    search, { vm.search.value = it },
                    placeholder = { Text("Search name or email") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { vm.loadUsers() }),
                    modifier = Modifier.fillMaxWidth().padding(16.dp, 8.dp)
                )
                StateContent(state, { vm.loadUsers() }, "No users", "No user matches this search.") { list ->
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(list, key = { it.id }) { u ->
                            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(u.fullName, style = MaterialTheme.typography.titleMedium)
                                        Text(u.email, style = MaterialTheme.typography.bodyMedium)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                            StatusBadge(u.role); u.accountStatus?.let { StatusBadge(it) }
                                        }
                                    }
                                    if (!u.isAdmin && u.accountStatus != "DELETED") {
                                        TextButton(onClick = { vm.toggleSuspend(u) }) {
                                            Text(if (u.accountStatus == "SUSPENDED") "Activate" else "Suspend")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    noteDialog?.let { (title, action) ->
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { noteDialog = null },
            title = { Text(title) },
            text = { OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }) },
            confirmButton = { TextButton(onClick = { action(note); noteDialog = null }) { Text("Confirm") } },
            dismissButton = { TextButton(onClick = { noteDialog = null }) { Text("Cancel") } }
        )
    }
}
