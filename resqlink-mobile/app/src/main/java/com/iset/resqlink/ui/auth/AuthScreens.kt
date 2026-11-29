package com.iset.resqlink.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iset.resqlink.data.model.Roles
import com.iset.resqlink.ui.components.BackTopBar
import com.iset.resqlink.ui.theme.Cream
import com.iset.resqlink.ui.theme.Navy
import com.iset.resqlink.ui.theme.Orange
import com.iset.resqlink.util.prettyEnum

@Composable
fun LoginScreen(vm: AuthViewModel, info: String?, onRegister: () -> Unit, onForgot: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val lastEmail by vm.lastEmail.collectAsStateWithLifecycle()
    var email by remember(lastEmail) { mutableStateOf(lastEmail) }
    var password by remember { mutableStateOf("") }
    var showServer by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        // Header
        Box(
            Modifier.fillMaxWidth().background(Navy).statusBarsPadding().padding(24.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("❤", color = Orange, style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.width(8.dp))
                    Text("ResQLink", color = Cream, style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { showServer = true }) {
                        Icon(Icons.Default.Settings, "Server settings", tint = Cream)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Ask for a hand. Offer one.", color = Cream, style = MaterialTheme.typography.titleLarge)
                Text(
                    "Connect people who need help with volunteers and associations.",
                    color = Cream.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Column(Modifier.padding(24.dp).navigationBarsPadding().imePadding()) {
            Text("Sign in", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            MessageBox(error = state.error, info = info ?: state.info)
            AppTextField(email, { email = it }, "Email", Icons.Default.Email, keyboardType = KeyboardType.Email)
            AppTextField(password, { password = it }, "Password", Icons.Default.Lock, isPassword = true)
            Spacer(Modifier.height(8.dp))
            PrimaryButton("Sign in", state.loading) { vm.login(email, password) }
            TextButton(onClick = onForgot, modifier = Modifier.align(Alignment.End)) { Text("Forgot password?") }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            OutlinedButton(onClick = onRegister, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Create an account")
            }
        }
    }

    if (showServer) {
        val current by vm.baseUrl.collectAsStateWithLifecycle()
        ServerDialog(current, onSave = { vm.saveBaseUrl(it); vm.clearMessages(); showServer = false }, onDismiss = { showServer = false })
    }
}

@Composable
fun RegisterScreen(vm: AuthViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(Roles.BENEFICIARY) }
    var assoName by remember { mutableStateOf("") }
    var assoNumber by remember { mutableStateOf("") }
    var assoDescription by remember { mutableStateOf("") }

    Scaffold(topBar = { BackTopBar("Create an account", onBack) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(20.dp).imePadding()
        ) {
            Text("I want to…", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            val roles = listOf(
                Roles.BENEFICIARY to "Ask for help",
                Roles.VOLUNTEER to "Offer help",
                Roles.COORDINATOR to "Lead an association"
            )
            roles.forEach { (value, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = role == value, onClick = { role = value })
                    Text("$label  (${prettyEnum(value)})")
                }
            }
            Spacer(Modifier.height(12.dp))
            MessageBox(error = state.error, info = null)
            AppTextField(fullName, { fullName = it }, "Full name", Icons.Default.Person)
            AppTextField(email, { email = it }, "Email", Icons.Default.Email, keyboardType = KeyboardType.Email)
            AppTextField(password, { password = it }, "Password (6+ characters)", Icons.Default.Lock, isPassword = true)
            AppTextField(phone, { phone = it }, "Phone (optional)", null, keyboardType = KeyboardType.Phone)
            AppTextField(location, { location = it }, "City (optional)", null)
            if (role == Roles.COORDINATOR) {
                Text("Your association", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                Text(
                    "An admin will check your association before you can publish requests.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AppTextField(assoName, { assoName = it }, "Association name", null)
                AppTextField(assoNumber, { assoNumber = it }, "Registration number (optional)", null)
                AppTextField(assoDescription, { assoDescription = it }, "Description (optional)", null, singleLine = false)
            }
            Spacer(Modifier.height(8.dp))
            PrimaryButton("Create my account", state.loading) {
                vm.register(fullName, email, password, role, phone, location, assoName, assoNumber, assoDescription)
            }
        }
    }
}

@Composable
fun ForgotPasswordScreen(vm: AuthViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var email by remember { mutableStateOf("") }
    var code by remember(state.resetToken) { mutableStateOf(state.resetToken ?: "") }
    var newPassword by remember { mutableStateOf("") }

    Scaffold(topBar = { BackTopBar("Forgot password", onBack) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            MessageBox(error = state.error, info = state.info)
            Text("1. Ask for a reset code", style = MaterialTheme.typography.titleMedium)
            AppTextField(email, { email = it }, "Email", Icons.Default.Email, keyboardType = KeyboardType.Email)
            PrimaryButton("Send me a code", state.loading) { vm.forgotPassword(email) }
            Spacer(Modifier.height(24.dp))
            Text("2. Choose a new password", style = MaterialTheme.typography.titleMedium)
            AppTextField(code, { code = it }, "Reset code", null)
            AppTextField(newPassword, { newPassword = it }, "New password", Icons.Default.Lock, isPassword = true)
            PrimaryButton("Change password", state.loading) { vm.resetPassword(code, newPassword) }
        }
    }
}

@Composable
fun ServerDialog(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var url by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Server address") },
        text = {
            Column {
                Text(
                    "Emulator: http://10.0.2.2:4200/\nReal phone: http://<your PC IP>:4200/",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(url, { url = it }, singleLine = true, label = { Text("URL") })
            }
        },
        confirmButton = { TextButton(onClick = { if (url.startsWith("http")) onSave(url) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ---------- Shared form widgets ----------

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector?,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = icon?.let { { Icon(it, null) } },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        visualTransformation = if (isPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (isPassword) KeyboardType.Password else keyboardType),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp)
    )
}

@Composable
fun PrimaryButton(text: String, loading: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !loading,
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Orange, contentColor = Navy)
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = Navy, strokeWidth = 2.dp)
        else Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun MessageBox(error: String?, info: String?) {
    val text = error ?: info ?: return
    val isError = error != null
    Surface(
        color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
    ) {
        Text(
            text, Modifier.padding(12.dp),
            color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}
