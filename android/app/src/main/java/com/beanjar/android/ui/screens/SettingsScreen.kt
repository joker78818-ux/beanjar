package com.beanjar.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.beanjar.android.R
import com.beanjar.android.data.HostConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    connections: List<HostConnection>,
    activeId: String?,
    demoMode: Boolean,
    themeMode: String,
    dynamicColor: Boolean,
    onSetActive: (String) -> Unit,
    onAddConnection: (HostConnection) -> Unit,
    onUpdateConnection: (HostConnection) -> Unit,
    onDeleteConnection: (String) -> Unit,
    onSetDemoMode: (Boolean) -> Unit,
    onSetThemeMode: (String) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    testConnection: suspend (HostConnection) -> String?,
    modifier: Modifier = Modifier,
    focusAddForm: Boolean = false,
) {
    var editing by remember { mutableStateOf<HostConnection?>(null) }
    var showForm by remember { mutableStateOf(focusAddForm) }
    var deleteTarget by remember { mutableStateOf<HostConnection?>(null) }

    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopAppBar(
            title = { Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {

            // --- Demo library ---------------------------------------------------
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Science, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                        Text("Demo library", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Five simulated webOS TVs with a working Magic Remote. No server needed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = demoMode, onCheckedChange = onSetDemoMode)
                }
            }

            // --- Hosts ------------------------------------------------------------
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.hosts), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { editing = null; showForm = !showForm }) {
                    Text(if (showForm && editing == null) "Close" else stringResource(R.string.add_connection))
                }
            }

            if (connections.isEmpty() && !demoMode) {
                Text(
                    "No hosts yet. Run beanjar-web on your PC (`beanjar-web status` prints the URL, token included), paste that URL here, and your TVs appear in the library.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            connections.forEach { conn ->
                val active = conn.id == activeId && !demoMode
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = active,
                            onClick = { onSetActive(conn.id) },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(conn.displayName, style = MaterialTheme.typography.titleSmall)
                                if (active) {
                                    AssistChip(
                                        onClick = { onSetActive(conn.id) },
                                        label = { Text("Active") },
                                        leadingIcon = { Icon(Icons.Filled.Check, contentDescription = null) },
                                    )
                                }
                            }
                            Text(conn.baseUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                when (conn.authMode) {
                                    "password" -> "Password sign-in"
                                    "none" -> "No sign-in (loopback)"
                                    else -> "Access token" + if (conn.secret.isBlank()) " (none stored)" else " ••••"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { editing = conn; showForm = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit connection")
                        }
                        IconButton(onClick = { deleteTarget = conn }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete_connection), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            if (showForm) {
                ConnectionForm(
                    initial = editing,
                    onCancel = { showForm = false; editing = null },
                    onSave = { conn ->
                        if (editing == null) onAddConnection(conn) else onUpdateConnection(conn)
                        showForm = false; editing = null
                    },
                    testConnection = testConnection,
                )
            }

            // --- Appearance ---------------------------------------------------------
            Text(stringResource(R.string.theme), style = MaterialTheme.typography.titleMedium)
            SettingsCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val modes = listOf("system" to "System", "light" to "Light", "dark" to "Dark")
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        modes.forEachIndexed { index, (value, label) ->
                            SegmentedButton(
                                selected = themeMode == value,
                                onClick = { onSetThemeMode(value) },
                                shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                                label = { Text(label) },
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.dynamic_color), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Use colours from your wallpaper (Android 12+).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = dynamicColor, onCheckedChange = onSetDynamicColor)
                    }
                }
            }

            // --- About ----------------------------------------------------------------
            Text(stringResource(R.string.about), style = MaterialTheme.typography.titleMedium)
            SettingsCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Beanjar for Android", style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.about_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.disclaimer_firmware), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = {}, label = { Text("GPL-2.0-or-later") })
                        AssistChip(onClick = {}, label = { Text("Unofficial client") })
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    deleteTarget?.let { conn ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete this host?") },
            text = { Text("${conn.displayName} (${conn.baseUrl}) will be removed from this phone. The host itself is untouched.") },
            confirmButton = {
                TextButton(onClick = { onDeleteConnection(conn.id); deleteTarget = null }) {
                    Text(stringResource(R.string.delete_connection), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.padding(16.dp)) { content() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConnectionForm(
    initial: HostConnection?,
    onCancel: () -> Unit,
    onSave: (HostConnection) -> Unit,
    testConnection: suspend (HostConnection) -> String?,
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var url by remember(initial?.id) { mutableStateOf(initial?.baseUrl.orEmpty()) }
    var authMode by remember(initial?.id) { mutableStateOf(initial?.authMode ?: "token") }
    var secret by remember(initial?.id) { mutableStateOf(initial?.secret.orEmpty()) }
    var secretVisible by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testOk by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(url, authMode, secret) {
        testResult = null
        testOk = false
    }

    fun build(): HostConnection = HostConnection(
        id = initial?.id ?: java.util.UUID.randomUUID().toString(),
        name = name.trim(),
        baseUrl = url.trim(),
        authMode = authMode,
        secret = secret.trim(),
    )

    fun runTest() {
        testing = true
        testResult = null
        scope.launch {
            val error = withContext(Dispatchers.IO) { testConnection(build()) }
            testing = false
            testOk = error == null
            testResult = error ?: "Connected — this host answers and accepts these credentials."
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                if (initial == null) stringResource(R.string.add_connection) else stringResource(R.string.edit_connection),
                style = MaterialTheme.typography.titleMedium,
            )
            if (initial == null) {
                Text(
                    "Paste the URL beanjar-web printed on your PC (it usually ends with ?token=…). You can also type host:port and a token yourself.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.connection_name)) },
                placeholder = { Text("Living room PC") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            )
            OutlinedTextField(
                value = url,
                onValueChange = { url = it; authMode = if (it.contains("token=")) "token" else authMode },
                label = { Text(stringResource(R.string.connection_url)) },
                placeholder = { Text(stringResource(R.string.connection_url_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            )

            Text(stringResource(R.string.connection_auth), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = authMode == "token", onClick = { authMode = "token" }, label = { Text(stringResource(R.string.auth_token)) })
                FilterChip(selected = authMode == "password", onClick = { authMode = "password" }, label = { Text(stringResource(R.string.auth_password)) })
                FilterChip(selected = authMode == "none", onClick = { authMode = "none" }, label = { Text(stringResource(R.string.auth_none)) })
            }

            if (authMode != "none") {
                OutlinedTextField(
                    value = secret,
                    onValueChange = { secret = it },
                    label = { Text(if (authMode == "password") "Password" else "Access token") },
                    singleLine = true,
                    visualTransformation = if (secretVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { secretVisible = !secretVisible }) {
                            Icon(
                                if (secretVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (secretVisible) "Hide" else "Show",
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )
                Text(
                    if (authMode == "password")
                        "The password from your host's web.password file."
                    else
                        "From the host's token file — or paste the full ?token= URL above and it is lifted out for you.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    "Only for a beanjar-web running with --auth none on loopback, reached via LAN/VPN/Tailscale.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (testResult != null) {
                Text(
                    testResult!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (testOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = ::runTest, enabled = url.isNotBlank() && !testing, modifier = Modifier.weight(1f)) {
                    if (testing) CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp).height(16.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                    Text("Test connection")
                }
                Button(onClick = { onSave(build()) }, enabled = url.isNotBlank(), modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.save))
                }
            }
            TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.cancel))
            }
        }
    }
}
