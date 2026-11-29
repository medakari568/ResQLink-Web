package com.iset.resqlink.ui.main

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iset.resqlink.data.model.Roles
import com.iset.resqlink.ui.auth.AuthActivity
import com.iset.resqlink.ui.auth.ServerDialog
import com.iset.resqlink.ui.container
import com.iset.resqlink.ui.request.RequestFormActivity
import com.iset.resqlink.ui.theme.Ink
import com.iset.resqlink.ui.theme.PeachLight
import com.iset.resqlink.ui.theme.ResQLinkTheme
import com.iset.resqlink.ui.theme.Teal
import com.iset.resqlink.util.NotificationHelper
import com.iset.resqlink.util.prettyEnum
import kotlinx.coroutines.launch

/** The 5 possible tabs. Each role sees 4 of them. */
enum class MainTab(val label: String, val icon: ImageVector) {
    EXPLORE("Explore", Icons.Default.Search),
    MY_REQUESTS("My requests", Icons.AutoMirrored.Filled.List),
    MISSIONS("Missions", Icons.Default.ThumbUp),
    ASSOCIATION("Association", Icons.Default.Home),
    ADMIN("Admin", Icons.Default.Lock),
    NOTIFICATIONS("Alerts", Icons.Default.Notifications),
    PROFILE("Profile", Icons.Default.Person)
}

fun tabsFor(role: String): List<MainTab> = when (role) {
    Roles.BENEFICIARY -> listOf(MainTab.EXPLORE, MainTab.MY_REQUESTS, MainTab.NOTIFICATIONS, MainTab.PROFILE)
    Roles.VOLUNTEER -> listOf(MainTab.EXPLORE, MainTab.MISSIONS, MainTab.NOTIFICATIONS, MainTab.PROFILE)
    Roles.COORDINATOR -> listOf(MainTab.EXPLORE, MainTab.ASSOCIATION, MainTab.NOTIFICATIONS, MainTab.PROFILE)
    Roles.ADMIN -> listOf(MainTab.EXPLORE, MainTab.ADMIN, MainTab.NOTIFICATIONS, MainTab.PROFILE)
    else -> listOf(MainTab.EXPLORE, MainTab.PROFILE)
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))

        // Parameters received from AuthActivity (explicit intent extras).
        val nameFromIntent = intent.getStringExtra(EXTRA_USER_NAME) ?: ""
        val roleFromIntent = intent.getStringExtra(EXTRA_USER_ROLE) ?: Roles.BENEFICIARY

        // If any call answers 401, the JWT is no longer valid: back to login.
        lifecycleScope.launch {
            container.apiClient.sessionExpired.collect {
                container.sessionStore.clearSession()
                startActivity(AuthActivity.intent(this@MainActivity, sessionExpired = true))
            }
        }

        setContent {
            val vm: MainViewModel = viewModel { MainViewModel(container) }
            val dark by vm.darkTheme.collectAsStateWithLifecycle()
            ResQLinkTheme(darkTheme = dark) {
                MainScreen(vm, nameFromIntent, roleFromIntent)
            }
        }
    }

    companion object {
        const val EXTRA_USER_NAME = "extra_user_name"
        const val EXTRA_USER_ROLE = "extra_user_role"

        fun intent(context: Context, name: String, role: String) =
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_USER_NAME, name)
                .putExtra(EXTRA_USER_ROLE, role)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(vm: MainViewModel, nameFromIntent: String, roleFromIntent: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val user by vm.user.collectAsStateWithLifecycle()
    val unread by vm.unread.collectAsStateWithLifecycle()
    val dark by vm.darkTheme.collectAsStateWithLifecycle()

    val role = user?.role ?: roleFromIntent
    val name = user?.fullName ?: nameFromIntent
    val tabs = tabsFor(role)
    var tab by rememberSaveable { mutableStateOf(MainTab.EXPLORE) }
    if (tab !in tabs) tab = tabs.first()

    // Increased after a request is created/edited, so lists reload.
    var refreshKey by remember { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var showServer by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

    // Open RequestFormActivity and wait for its result.
    val formLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == android.app.Activity.RESULT_OK) refreshKey++
    }

    // Ask for the notification permission (Android 13+), then show new notifications.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.canNotify(context)) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        vm.newNotifications.collect { list -> list.forEach { NotificationHelper.show(context, it) } }
    }

    val topBarBg = if (dark) MaterialTheme.colorScheme.surface else Teal
    val topBarFg = if (dark) MaterialTheme.colorScheme.onSurface else Color.White
    val topBarSub = if (dark) MaterialTheme.colorScheme.onSurfaceVariant else Color.White.copy(alpha = 0.86f)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("ResQLink")
                        Text(
                            "Hello, ${name.substringBefore(' ')} · ${prettyEnum(role)}",
                            style = MaterialTheme.typography.bodyMedium, color = topBarSub
                        )
                    }
                },
                actions = {
                    // Bell with a badge -> notifications tab
                    IconButton(onClick = { tab = MainTab.NOTIFICATIONS }) {
                        BadgedBox(badge = {
                            if (unread > 0) {
                                Badge(containerColor = PeachLight, contentColor = Ink) { Text("$unread") }
                            }
                        }) {
                            Icon(Icons.Default.Notifications, "Notifications")
                        }
                    }
                    // Overflow menu
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "Menu") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Refresh") },
                            leadingIcon = { Icon(Icons.Default.Refresh, null) },
                            onClick = { menuOpen = false; refreshKey++; scope.launch { vm.checkNotifications() } }
                        )
                        DropdownMenuItem(
                            text = { Text("My profile") },
                            leadingIcon = { Icon(Icons.Default.Person, null) },
                            onClick = { menuOpen = false; tab = MainTab.PROFILE }
                        )
                        DropdownMenuItem(
                            text = { Text(if (dark) "Light theme" else "Dark theme") },
                            leadingIcon = { Icon(Icons.Default.Star, null) },
                            onClick = { menuOpen = false; vm.setDarkTheme(!dark) }
                        )
                        DropdownMenuItem(
                            text = { Text("Server address") },
                            leadingIcon = { Icon(Icons.Default.Settings, null) },
                            onClick = { menuOpen = false; showServer = true }
                        )
                        DropdownMenuItem(
                            text = { Text("Contact support") },
                            leadingIcon = { Icon(Icons.Default.Email, null) },
                            onClick = {
                                menuOpen = false
                                // Implicit intent: open the email app.
                                val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@resqlink.tn"))
                                    .putExtra(Intent.EXTRA_SUBJECT, "ResQLink – help needed")
                                runCatching { context.startActivity(mail) }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("About") },
                            leadingIcon = { Icon(Icons.Default.Info, null) },
                            onClick = { menuOpen = false; showAbout = true }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Log out") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, null) },
                            onClick = {
                                menuOpen = false
                                scope.launch {
                                    vm.logout()
                                    context.startActivity(AuthActivity.intent(context))
                                }
                            }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = topBarBg, titleContentColor = topBarFg, actionIconContentColor = topBarFg
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        icon = {
                            if (t == MainTab.NOTIFICATIONS && unread > 0)
                                BadgedBox(badge = {
                                    Badge(containerColor = PeachLight, contentColor = Ink) { Text("$unread") }
                                }) { Icon(t.icon, null) }
                            else Icon(t.icon, null)
                        },
                        label = { Text(t.label) }
                    )
                }
            }
        },
        floatingActionButton = {
            val canCreate = user?.canCreateRequests == true
            if (canCreate && (tab == MainTab.EXPLORE || tab == MainTab.MY_REQUESTS || tab == MainTab.ASSOCIATION)) {
                ExtendedFloatingActionButton(
                    onClick = { formLauncher.launch(RequestFormActivity.intent(context, requestId = null)) },
                    shape = RoundedCornerShape(50),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Default.Add, null) },
                    text = { Text("Ask for help") }
                )
            }
        }
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (tab) {
            MainTab.EXPLORE -> ExploreScreen(modifier, refreshKey)
            MainTab.MY_REQUESTS -> MyRequestsScreen(modifier, refreshKey)
            MainTab.MISSIONS -> MissionsScreen(modifier, refreshKey)
            MainTab.ASSOCIATION -> AssociationScreen(modifier, refreshKey, user)
            MainTab.ADMIN -> AdminScreen(modifier, refreshKey)
            MainTab.NOTIFICATIONS -> NotificationsScreen(modifier, refreshKey, onChanged = { scope.launch { vm.checkNotifications() } })
            MainTab.PROFILE -> ProfileScreen(modifier)
        }
    }

    if (showServer) {
        val current by vm.baseUrl.collectAsStateWithLifecycle()
        ServerDialog(current, onSave = { vm.setBaseUrl(it); showServer = false; refreshKey++ }, onDismiss = { showServer = false })
    }
    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("About ResQLink") },
            text = {
                Text(
                    "ResQLink connects people who need help with volunteers and associations.\n\n" +
                        "Android app: Kotlin, Jetpack Compose, MVVM, Retrofit, DataStore.\n" +
                        "Backend: Spring Boot microservices (ISET Bizerte integration project)."
                )
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("OK") } }
        )
    }
}
