package com.iset.resqlink.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iset.resqlink.data.model.AssistanceRequest
import com.iset.resqlink.ui.theme.*
import com.iset.resqlink.util.UiState
import com.iset.resqlink.util.formatDay
import com.iset.resqlink.util.prettyEnum

// ---------------- States: loading / empty / error ----------------

@Composable
fun LoadingView(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun EmptyView(title: String, text: String, emoji: String = "🤝", modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(emoji, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            text, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ErrorView(message: String, onRetry: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(12.dp))
        Text(message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        if (onRetry != null) {
            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = onRetry, shape = RoundedCornerShape(50)) {
                Icon(Icons.Default.Refresh, null)
                Spacer(Modifier.width(8.dp))
                Text("Try again")
            }
        }
    }
}

/** Shows the right view for each state of a screen. */
@Composable
fun <T> StateContent(
    state: UiState<T>,
    onRetry: () -> Unit,
    emptyTitle: String,
    emptyText: String,
    emptyEmoji: String = "🤝",
    content: @Composable (T) -> Unit
) {
    when (state) {
        is UiState.Loading -> LoadingView()
        is UiState.Empty -> EmptyView(emptyTitle, emptyText, emptyEmoji)
        is UiState.Error -> ErrorView(state.message, onRetry)
        is UiState.Success -> content(state.data)
    }
}

// ---------------- Small building blocks ----------------

/** Returns (background, foreground) colors matching resqlink-frontend/src/styles.css badges. */
fun statusBadgeColors(status: String): Pair<Color, Color> = when (status) {
    "OPEN", "PENDING", "UNDER_REVIEW" -> SunTint to SunInk
    "IN_PROGRESS" -> TealTint to TealDark
    "ASSIGNED", "ACCEPTED", "COMPLETED", "APPROVED", "ACTION_TAKEN", "ACTIVE" -> OkTint to OkGreen
    "SUSPENDED", "DELETED" -> RedTint to RedDark
    "CANCELLED", "REJECTED", "WITHDRAWN", "DISMISSED" -> NeutralBadgeBg to NeutralBadgeInk
    "ADMIN" -> Ink to SurfaceWhite
    "COORDINATOR" -> TealTint to TealDark
    "VOLUNTEER" -> Color(0xFFDFF0F5) to Color(0xFF15566B)
    "BENEFICIARY" -> PeachLight to Color(0xFF6E3726)
    else -> NeutralBadgeBg to NeutralBadgeInk
}

fun statusColor(status: String): Color = statusBadgeColors(status).second

@Composable
fun StatusBadge(status: String, modifier: Modifier = Modifier) {
    val (bg, fg) = statusBadgeColors(status)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(fg)
        )
        Text(
            prettyEnum(status),
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1
        )
    }
}

fun categoryEmoji(category: String): String = when (category) {
    "GROCERIES" -> "🛒"
    "CLOTHING" -> "🧥"
    "TUTORING" -> "📚"
    else -> "🤝"
}

@Composable
fun CategoryIcon(category: String, modifier: Modifier = Modifier) {
    val tint = categoryTint(category)
    val accent = categoryAccent(category)
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(tint)
            .border(1.dp, accent.copy(alpha = 0.16f), CircleShape),
        contentAlignment = Alignment.Center
    ) { Text(categoryEmoji(category), style = MaterialTheme.typography.titleLarge) }
}

@Composable
fun IconLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(
            text, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

/** Custom editorial list card used in every list of requests. */
@Composable
fun RequestCard(
    request: AssistanceRequest,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    extra: (@Composable () -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            CategoryIcon(request.category)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        request.title, style = MaterialTheme.typography.titleMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusBadge(request.status)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    request.description, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    IconLine(Icons.Default.LocationOn, request.location)
                    IconLine(Icons.Default.DateRange, formatDay(request.preferredDate))
                }
                request.associationName?.let {
                    Spacer(Modifier.height(4.dp))
                    Text("By $it", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                extra?.invoke()
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier.padding(top = 8.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.8.sp),
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold
    )
}

@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Simple top bar with a back arrow, used by the secondary activities. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    val isDark = LocalResQLinkDark.current
    val container = if (isDark) MaterialTheme.colorScheme.surface else Teal
    val content = if (isDark) MaterialTheme.colorScheme.onSurface else Color.White
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = container,
            titleContentColor = content,
            navigationIconContentColor = content,
            actionIconContentColor = content
        )
    )
}
