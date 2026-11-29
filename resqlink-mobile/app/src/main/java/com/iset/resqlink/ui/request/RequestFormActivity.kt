package com.iset.resqlink.ui.request

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iset.resqlink.data.model.Categories
import com.iset.resqlink.ui.auth.AppTextField
import com.iset.resqlink.ui.auth.MessageBox
import com.iset.resqlink.ui.auth.PrimaryButton
import com.iset.resqlink.ui.components.BackTopBar
import com.iset.resqlink.ui.components.LoadingView
import com.iset.resqlink.ui.components.categoryEmoji
import com.iset.resqlink.ui.container
import com.iset.resqlink.ui.theme.ResQLinkTheme
import com.iset.resqlink.ui.toast
import com.iset.resqlink.util.LocationHelper
import com.iset.resqlink.util.formatDay
import com.iset.resqlink.util.prettyEnum
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Create or edit a request.
 * Extra EXTRA_REQUEST_ID (optional): if present, the form is in "edit" mode.
 * Returns RESULT_OK + the saved id to the calling activity.
 */
class RequestFormActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        val editId = intent.getStringExtra(EXTRA_REQUEST_ID)

        setContent {
            val dark by container.sessionStore.darkTheme.collectAsStateWithLifecycle(false)
            ResQLinkTheme(darkTheme = dark) {
                val vm: RequestFormViewModel = viewModel { RequestFormViewModel(container, editId) }
                val form by vm.form.collectAsStateWithLifecycle()
                LaunchedEffect(form.savedId) {
                    form.savedId?.let { id ->
                        toast(if (vm.isEdit) "Request updated ✔" else "Request published ✔")
                        setResult(Activity.RESULT_OK, Intent().putExtra(RESULT_REQUEST_ID, id))
                        finish()
                    }
                }
                FormScreen(vm, onBack = { finish() })
            }
        }
    }

    companion object {
        const val EXTRA_REQUEST_ID = "extra_request_id"
        const val RESULT_REQUEST_ID = "result_request_id"

        fun intent(context: Context, requestId: String?) =
            Intent(context, RequestFormActivity::class.java).apply {
                if (requestId != null) putExtra(EXTRA_REQUEST_ID, requestId)
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormScreen(vm: RequestFormViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val form by vm.form.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }

    // Location permission, then GPS -> address
    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) {
            scope.launch {
                locating = true
                val loc = LocationHelper.currentLocation(context)
                if (loc == null) {
                    context.toast("Position not available. Turn on location and try again.")
                } else {
                    val address = LocationHelper.address(context, loc)
                    vm.update { it.copy(location = address) }
                }
                locating = false
            }
        } else context.toast("Location permission refused")
    }

    Scaffold(topBar = { BackTopBar(if (vm.isEdit) "Edit request" else "Ask for help", onBack) }) { padding ->
        if (form.loading) { LoadingView(Modifier.padding(padding)); return@Scaffold }
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(20.dp).imePadding()
        ) {
            MessageBox(error = form.error, info = null)

            Text("What do you need?", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Categories.all) { cat ->
                    val selected = form.category == cat
                    FilterChip(
                        selected = selected,
                        onClick = { vm.update { it.copy(category = cat) } },
                        label = { Text("${categoryEmoji(cat)} ${prettyEnum(cat)}") },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
            AppTextField(form.title, { v -> vm.update { it.copy(title = v) } }, "Title (e.g. Groceries for my grandmother)", null)
            AppTextField(form.description, { v -> vm.update { it.copy(description = v) } }, "Describe your need", null, singleLine = false)

            AppTextField(form.location, { v -> vm.update { it.copy(location = v) } }, "Place (city or address)", Icons.Default.LocationOn)
            TextButton(
                onClick = {
                    locationPermission.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                    )
                },
                enabled = !locating
            ) {
                if (locating) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.LocationOn, null)
                Spacer(Modifier.width(6.dp))
                Text(if (locating) "Finding your position…" else "Use my current location")
            }

            OutlinedCard(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DateRange, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            "Preferred date",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(formatDay(form.preferredDate.toString()), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(if (vm.isEdit) "Save changes" else "Publish my request", form.saving) { vm.save() }
        }
    }

    if (showDatePicker) {
        val today = LocalDate.now().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = form.preferredDate.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= today
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        vm.update { it.copy(preferredDate = date) }
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = pickerState) }
    }
}
