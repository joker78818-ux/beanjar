package com.beanjar.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.beanjar.android.R
import com.beanjar.android.data.BeanjarRepository
import com.beanjar.android.data.HostConnection
import com.beanjar.android.data.RemoteConnState
import com.beanjar.android.data.RemoteLayout
import com.beanjar.android.data.RemoteStatus
import com.beanjar.android.data.RemoteTransport
import com.beanjar.android.data.VmRow
import com.beanjar.android.ui.components.MagicRemote
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class RemoteSessionState(
    val layout: RemoteLayout? = null,
    val transport: RemoteTransport? = null,
    val error: String? = null,
    val loading: Boolean = true,
)

/**
 * Loads a VM's layout.json (demo asset or live endpoint) and opens its remote transport.
 * Shared by the full remote screen and the viewer's remote sheet. Disposed with the composition.
 */
@Composable
fun rememberRemoteSession(
    vm: VmRow,
    demoMode: Boolean,
    connection: HostConnection?,
    repository: BeanjarRepository,
    retry: Int = 0,
): RemoteSessionState {
    var layout by remember(vm.spec) { mutableStateOf<RemoteLayout?>(null) }
    var transport by remember(vm.spec) { mutableStateOf<RemoteTransport?>(null) }
    var error by remember(vm.spec) { mutableStateOf<String?>(null) }
    var loading by remember(vm.spec) { mutableStateOf(true) }

    LaunchedEffect(vm.spec, demoMode, connection?.baseUrl, retry) {
        loading = true
        error = null
        transport?.close()
        transport = null
        layout = null
        if (demoMode) {
            val demoLayout = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                repository.demoLayout(vm.demoLayoutKind)
            }
            layout = demoLayout
            val byCode = demoLayout.keys.mapNotNull { k -> k.code?.let { it to k.name } }.toMap()
            transport = repository.demoRemoteTransport(byCode)
            loading = false
        } else if (connection != null) {
            val result = repository.fetchLayout(connection, vm)
            result.onSuccess { fetched ->
                layout = fetched
                transport = repository.liveRemoteTransport(connection, vm)
            }.onFailure { e ->
                error = e.message ?: "Could not load this TV's remote layout"
                transport = repository.liveRemoteTransport(connection, vm)
            }
            loading = false
        } else {
            error = "No host connected"
            loading = false
        }
    }

    DisposableEffect(vm.spec) {
        onDispose { transport?.close() }
    }

    return RemoteSessionState(layout, transport, error, loading)
}

/** A short tap: down, a beat, up — for the quick-action buttons. */
private fun tapKey(transport: RemoteTransport?, code: Int?, scope: kotlinx.coroutines.CoroutineScope) {
    if (transport == null || code == null) return
    transport.send("down $code")
    scope.launch {
        delay(140)
        transport.send("up $code")
    }
}

@Composable
fun RemoteStatusChip(state: RemoteConnState, demoMode: Boolean) {
    val (label, dotColor) = when (state.status) {
        RemoteStatus.Connected -> ("Remote connected" to MaterialTheme.colorScheme.primary)
        RemoteStatus.Connecting -> ("Connecting…" to MaterialTheme.colorScheme.tertiary)
        RemoteStatus.Disconnected -> ("Remote disconnected" to MaterialTheme.colorScheme.outline)
        RemoteStatus.Error -> ("Remote unavailable" to MaterialTheme.colorScheme.error)
    }
    Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (state.status == RemoteStatus.Connecting) {
                CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = dotColor)
            } else {
                Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
            }
            Text(
                if (demoMode && state.status == RemoteStatus.Connected) "Demo remote connected" else label,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteScreen(
    vm: VmRow,
    demoMode: Boolean,
    connection: HostConnection?,
    repository: BeanjarRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var retry by remember { mutableIntStateOf(0) }
    val session = rememberRemoteSession(vm, demoMode, connection, repository, retry)
    val connState by session.transport?.state?.collectAsState(initial = RemoteConnState(RemoteStatus.Connecting))
        ?: remember { mutableStateOf(RemoteConnState(RemoteStatus.Disconnected)) }
    val scope = rememberCoroutineScope()
    val layout = session.layout

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(vm.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        layout?.title ?: stringResource(R.string.remote),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
            },
            actions = {
                IconButton(onClick = { retry++ }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Reconnect remote")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        )

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RemoteStatusChip(connState, demoMode)
            if (connState.message != null && connState.status != RemoteStatus.Connected) {
                Spacer(Modifier.height(8.dp))
                Text(connState.message!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            connState.lastSent?.let { last ->
                Spacer(Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                    Text(
                        last, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Quick actions (tap = down+up) for the keys people reach for most.
            if (layout != null) {
                val byName = remember(layout) { layout.keys.associateBy { it.name } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { tapKey(session.transport, byName["POWER"]?.code, scope) }) {
                        Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  Power")
                    }
                    OutlinedButton(onClick = { tapKey(session.transport, byName["HOME"]?.code, scope) }) {
                        Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  Home")
                    }
                    OutlinedButton(onClick = { tapKey(session.transport, byName["BACK"]?.code, scope) }) {
                        Icon(Icons.Filled.SettingsBackupRestore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  Back")
                    }
                    OutlinedButton(onClick = { tapKey(session.transport, byName["VOLUMEUP"]?.code ?: byName["VOL_UP"]?.code ?: byName["PLUS"]?.code, scope) }) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  Vol+")
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            when {
                session.loading && layout == null -> {
                    Spacer(Modifier.height(80.dp))
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("Loading ${vm.name}'s remote…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                layout == null -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No remote layout", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                session.error ?: "This TV's layout.json could not be loaded.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Spacer(Modifier.height(14.dp))
                            Button(onClick = { retry++ }) { Text("Retry") }
                        }
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 14.dp, vertical = 18.dp),
                    ) {
                        MagicRemote(layout = layout, transport = session.transport, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                if (demoMode)
                    "Demo remote: POWER, arrows, OK, VOL, CH and media keys drive the simulated TV in the viewer."
                else
                    "Drawn live from this TV's layout.json. Keys send real LG IR codes — hold a key for a long press.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 24.dp),
            )
        }
    }
}
