package com.beanjar.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TvOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.beanjar.android.R
import com.beanjar.android.data.DemoTvState
import com.beanjar.android.data.HostConnection
import com.beanjar.android.data.StopMode
import com.beanjar.android.data.VmRow
import com.beanjar.android.ui.components.ConfirmStopDialog
import com.beanjar.android.ui.components.VmCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class VmFilter { All, Running, Off }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    vms: List<VmRow>,
    loading: Boolean,
    error: String?,
    demoMode: Boolean,
    activeConnection: HostConnection?,
    lastRefreshMs: Long,
    demoTv: DemoTvState,
    thumbnailUrl: (VmRow, Long) -> String?,
    onOpenVm: (VmRow) -> Unit,
    onOpenRemote: (VmRow) -> Unit,
    onStart: (VmRow) -> Unit,
    onStop: (VmRow, StopMode) -> Unit,
    onRefresh: () -> Unit,
    onAddHost: () -> Unit,
    onExploreDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(VmFilter.All) }
    var runningFirst by remember { mutableStateOf(true) }
    var stopTarget by remember { mutableStateOf<VmRow?>(null) }
    var bannerDismissed by remember { mutableStateOf(false) }

    val filtered = remember(vms, query, filter, runningFirst) {
        val q = query.trim().lowercase()
        val base = vms.filter { vm ->
            val matchesFilter = when (filter) {
                VmFilter.All -> true
                VmFilter.Running -> vm.isRunning || vm.operation?.isPending == true
                VmFilter.Off -> !vm.isRunning && vm.operation?.isPending != true
            }
            val matchesQuery = q.isEmpty() || listOfNotNull(
                vm.name, vm.specHost, vm.platform, vm.detail, vm.firmware,
            ).any { it.lowercase().contains(q) } || vm.tags.any { it.lowercase().contains(q) }
            matchesFilter && matchesQuery
        }
        if (runningFirst) base.sortedByDescending { it.isRunning || it.operation?.isPending == true } else base
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text("Beanjar", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = when {
                            demoMode -> stringResource(R.string.app_tagline)
                            activeConnection != null -> activeConnection.displayName
                            else -> "No host connected"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            actions = {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp).padding(end = 4.dp), strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh library")
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        )

        if (demoMode && !bannerDismissed) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(
                        "Demo library — every screen and the Magic Remote work. Add your host in Connections to go live.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onAddHost) { Text("Add host") }
                    IconButton(onClick = { bannerDismissed = true }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Search
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(999.dp),
        )

        // Filters
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = filter == VmFilter.All,
                onClick = { filter = VmFilter.All },
                label = { Text(stringResource(R.string.filter_all)) },
            )
            FilterChip(
                selected = filter == VmFilter.Running,
                onClick = { filter = VmFilter.Running },
                label = { Text(stringResource(R.string.filter_running)) },
                leadingIcon = if (filter == VmFilter.Running) { { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) } } else null,
            )
            FilterChip(
                selected = filter == VmFilter.Off,
                onClick = { filter = VmFilter.Off },
                label = { Text(stringResource(R.string.filter_off)) },
                leadingIcon = if (filter == VmFilter.Off) { { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) } } else null,
            )
            Spacer(Modifier.weight(1f))
            FilterChip(
                selected = runningFirst,
                onClick = { runningFirst = !runningFirst },
                label = { Text(stringResource(R.string.running_first)) },
                leadingIcon = if (runningFirst) { { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) } } else null,
            )
        }
        Spacer(Modifier.height(8.dp))

        PullToRefreshBox(
            isRefreshing = loading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                loading && vms.isEmpty() -> SkeletonGrid()
                error != null && vms.isEmpty() -> EmptyState(
                    icon = Icons.Filled.CloudOff,
                    title = "Can't reach your host",
                    body = error,
                    primaryText = "Try again",
                    onPrimary = onRefresh,
                    secondaryText = if (demoMode) null else "Explore demo",
                    onSecondary = if (demoMode) null else onExploreDemo,
                )
                vms.isEmpty() -> EmptyState(
                    icon = Icons.Filled.TvOff,
                    title = stringResource(R.string.empty_title),
                    body = stringResource(R.string.empty_body),
                    primaryText = stringResource(R.string.add_host),
                    onPrimary = onAddHost,
                    secondaryText = stringResource(R.string.try_demo),
                    onSecondary = onExploreDemo,
                )
                filtered.isEmpty() -> Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("No matches", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text("Nothing matches “$query” with this filter.", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = { query = ""; filter = VmFilter.All }) { Text("Clear search & filters") }
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 270.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(filtered, key = { it.spec }) { vm ->
                        VmCard(
                            vm = vm,
                            demoMode = demoMode,
                            demoTv = demoTv,
                            thumbnailUrl = if (demoMode) null else thumbnailUrl(vm, lastRefreshMs),
                            onOpen = { onOpenVm(vm) },
                            onStart = { onStart(vm) },
                            onStopRequest = { stopTarget = vm },
                            onOpenRemote = { onOpenRemote(vm) },
                        )
                    }
                    if (!demoMode && lastRefreshMs > 0) {
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                            Text(
                                "Updated ${SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(lastRefreshMs))} · pull to refresh",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    stopTarget?.let { vm ->
        ConfirmStopDialog(
            vm = vm,
            onDismiss = { stopTarget = null },
            onConfirm = { mode -> stopTarget = null; onStop(vm, mode) },
        )
    }
}

@Composable
private fun SkeletonGrid() {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 270.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(4) {
            Column(
                modifier = Modifier.clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(14.dp),
            ) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant))
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth(0.6f).height(16.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant))
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth(0.85f).height(12.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant).alpha(0.7f))
            }
        }
    }
}

@Composable
private fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    primaryText: String,
    onPrimary: () -> Unit,
    secondaryText: String?,
    onSecondary: (() -> Unit)?,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Icon(icon, contentDescription = null, modifier = Modifier.padding(20.dp).size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(18.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Button(onClick = onPrimary) { Text(primaryText) }
        if (secondaryText != null && onSecondary != null) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onSecondary) { Text(secondaryText) }
        }
    }
}
