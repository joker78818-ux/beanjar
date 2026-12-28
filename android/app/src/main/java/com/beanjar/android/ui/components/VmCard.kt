package com.beanjar.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.TvOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.beanjar.android.data.DemoTvState
import com.beanjar.android.data.VmRow

@Composable
fun StatePill(vm: VmRow, modifier: Modifier = Modifier) {
    val pending = vm.operation?.isPending == true
    val (container, content, dot) = when {
        pending -> Triple(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, MaterialTheme.colorScheme.tertiary)
        vm.isRunning -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, MaterialTheme.colorScheme.primary)
        else -> Triple(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.outline)
    }
    Surface(modifier = modifier, shape = RoundedCornerShape(999.dp), color = container.copy(alpha = 0.94f), contentColor = content) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (pending) {
                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = dot)
            } else {
                Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
            }
            Text(vm.stateLabel, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VmCard(
    vm: VmRow,
    demoMode: Boolean,
    demoTv: DemoTvState,
    thumbnailUrl: String?,
    onOpen: () -> Unit,
    onStart: () -> Unit,
    onStopRequest: () -> Unit,
    onOpenRemote: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val imageRequest = remember(thumbnailUrl) {
        thumbnailUrl?.let {
            ImageRequest.Builder(context)
                .data(it)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.DISABLED) // thumbnails are "no-store" live pictures
                .build()
        }
    }
    Card(
        onClick = onOpen,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column {
            // Picture
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.surfaceVariant,
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            ),
                        ),
                    ),
            ) {
                if (demoMode) {
                    DemoTvScreen(
                        state = if (vm.isRunning) demoTv else demoTv.copy(powerOn = false),
                        modifier = Modifier.fillMaxSize(),
                        compact = true,
                    )
                } else if (vm.isRunning && imageRequest != null) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = "Live picture of ${vm.name}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        // sits behind the image once it loads; a soft placeholder until then
                    }
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            if (vm.isRunning) Icons.Filled.Tv else Icons.Filled.TvOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(44.dp),
                        )
                    }
                }
                StatePill(vm, modifier = Modifier.align(Alignment.TopStart).padding(10.dp))
                Row(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (vm.mitm) SmallBadge { Text("MITM", style = MaterialTheme.typography.labelSmall) }
                    if (vm.touch) SmallBadge { Icon(Icons.Filled.TouchApp, contentDescription = "Touch screen", modifier = Modifier.size(14.dp)) }
                    if (vm.portrait) SmallBadge { Text("Portrait", style = MaterialTheme.typography.labelSmall) }
                }
            }

            Column(modifier = Modifier.padding(14.dp)) {
                Text(vm.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val subtitle = listOfNotNull(vm.platform, vm.detail?.takeIf { vm.platform == null || !it.contains(vm.platform!!) })
                    .joinToString(" · ")
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                val specs = listOfNotNull(
                    vm.display,
                    vm.mem,
                    vm.smp?.let { "$it CPU" },
                    vm.firmware?.let { "fw $it" },
                    vm.uptime?.let { "up $it" },
                    vm.gpu?.takeIf { vm.isRunning },
                ).joinToString(" · ")
                if (specs.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        specs, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (vm.tags.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        vm.tags.take(4).forEach { tag ->
                            Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                Text(
                                    tag, style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                val pending = vm.operation?.isPending == true
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    when {
                        pending -> {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                vm.operation?.message ?: "Working…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        vm.isRunning -> {
                            Button(onClick = onOpen, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("  Open")
                            }
                            OutlinedButton(onClick = onOpenRemote) {
                                Icon(Icons.Filled.SettingsRemote, contentDescription = "Remote", modifier = Modifier.size(18.dp))
                            }
                            OutlinedButton(onClick = onStopRequest) {
                                Icon(Icons.Filled.Stop, contentDescription = "Stop", modifier = Modifier.size(18.dp))
                            }
                        }
                        else -> {
                            Button(onClick = onStart, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("  Start")
                            }
                            OutlinedButton(onClick = onOpenRemote) {
                                Icon(Icons.Filled.SettingsRemote, contentDescription = "Remote", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallBadge(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color.Black.copy(alpha = 0.55f),
        contentColor = Color.White,
    ) {
        Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), contentAlignment = Alignment.Center) { content() }
    }
}

/** Small "traffic inspection on" affordance reused on the viewer toolbar. */
@Composable
fun MitmBadge(modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Filled.GppGood, contentDescription = null, modifier = Modifier.size(14.dp))
            Text("Inspector", style = MaterialTheme.typography.labelSmall)
        }
    }
}
