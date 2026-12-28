package com.beanjar.android.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beanjar.android.data.DemoApps
import com.beanjar.android.data.DemoTvState
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class AppStyle(val a: Color, val b: Color, val icon: ImageVector)

private val AppStyles = listOf(
    AppStyle(Color(0xFFFF4E45), Color(0xFFC4001D), Icons.Filled.PlayArrow),        // YouTube
    AppStyle(Color(0xFF3A3A3A), Color(0xFF0A0A0A), Icons.Filled.PlayArrow),        // Netflix
    AppStyle(Color(0xFF2E7CF6), Color(0xFF0B2A6B), Icons.Filled.PlayArrow),        // Disney+
    AppStyle(Color(0xFF22B8F0), Color(0xFF005A8A), Icons.Filled.PlayArrow),        // Prime Video
    AppStyle(Color(0xFF5A5A60), Color(0xFF17171C), Icons.Filled.PlayArrow),        // Apple TV
    AppStyle(Color(0xFF36D1B2), Color(0xFF0B6B5B), Icons.Filled.Image),            // Gallery
    AppStyle(Color(0xFF7AB8FF), Color(0xFF1B4F9C), Icons.Filled.Explore),          // Browser
    AppStyle(Color(0xFFB388FF), Color(0xFF5E35B1), Icons.Filled.Tv),               // Live TV
)

private fun mediaIcon(name: String?): ImageVector = when (name) {
    "PAUSE" -> Icons.Filled.Pause
    "STOP" -> Icons.Filled.Stop
    "REWIND" -> Icons.Filled.Replay
    "FORWARD" -> Icons.Filled.FastForward
    else -> Icons.Filled.PlayArrow
}

/**
 * A webOS-home-style picture for demo mode (and as the card placeholder art everywhere):
 * launcher tiles, a live clock, channel/volume/media overlays — all driven by [DemoTvState],
 * which the demo remote steers. Pure Compose, no images needed.
 */
@Composable
fun DemoTvScreen(
    state: DemoTvState,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(
                if (state.powerOn) Brush.linearGradient(
                    colors = listOf(Color(0xFF101E3C), Color(0xFF173A4A), Color(0xFF251544), Color(0xFF0C2B22)),
                ) else Brush.linearGradient(listOf(Color(0xFF050607), Color(0xFF090B0D))),
            ),
    ) {
        val u = (maxWidth.value / 360f).coerceIn(0.4f, 1.6f) // unit scale for type/padding
        if (!state.powerOn) {
            Box(
                modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                    .size((7 * u).dp.coerceAtLeast(4.dp)).clip(CircleShape)
                    .background(Color(0xFFD23B30)),
            )
            return@BoxWithConstraints
        }

        var now by remember { mutableStateOf(Date()) }
        LaunchedEffect(Unit) {
            while (true) {
                now = Date()
                delay(20_000)
            }
        }
        val clock = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(now) }
        val day = remember(now) { SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(now) }

        // Wallpaper glow blobs
        Box(
            Modifier.align(Alignment.TopEnd).size((170 * u).dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFF2E86FF).copy(alpha = 0.35f), Color.Transparent))),
        )
        Box(
            Modifier.align(Alignment.BottomStart).size((200 * u).dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFF00C2A8).copy(alpha = 0.28f), Color.Transparent))),
        )

        Column(modifier = Modifier.fillMaxSize().padding(horizontal = (16 * u).dp, vertical = (12 * u).dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size((8 * u).dp.coerceAtLeast(4.dp)).clip(CircleShape).background(Color(0xFFFF5A4E)))
                    Spacer(Modifier.width((6 * u).dp))
                    Text("webOS", color = Color.White.copy(alpha = 0.92f), fontSize = max(7f, 13f * u).sp, fontWeight = FontWeight.SemiBold)
                }
                if (!compact) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(clock, color = Color.White, fontSize = min(30f, 20f * u).sp, fontWeight = FontWeight.Light)
                        Text(day, color = Color.White.copy(alpha = 0.75f), fontSize = max(7f, 10f * u).sp)
                    }
                }
            }

            Spacer(Modifier.height((10 * u).dp))

            val openApp = state.openApp
            if (openApp != null) {
                val idx = DemoApps.indexOf(openApp).coerceAtLeast(0)
                val style = AppStyles.getOrElse(idx) { AppStyles[0] }
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier.size((92 * u).dp).clip(RoundedCornerShape((18 * u).dp))
                                .background(Brush.linearGradient(listOf(style.a, style.b))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(style.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size((44 * u).dp))
                        }
                        Spacer(Modifier.height((10 * u).dp))
                        Text(openApp, color = Color.White, fontSize = min(28f, 20f * u).sp, fontWeight = FontWeight.SemiBold)
                        if (!compact) {
                            Text(
                                "Now playing · press BACK on the remote to return home",
                                color = Color.White.copy(alpha = 0.7f), fontSize = max(8f, 11f * u).sp,
                            )
                        }
                        if (state.overlay == "media") {
                            Spacer(Modifier.height((8 * u).dp))
                            Icon(mediaIcon(state.lastKeyName), contentDescription = null, tint = Color.White, modifier = Modifier.size((30 * u).dp))
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy((10 * u).dp),
                ) {
                    DemoApps.chunked(4).forEachIndexed { row, names ->
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy((10 * u).dp),
                        ) {
                            names.forEachIndexed { col, name ->
                                val index = row * 4 + col
                                val selected = index == state.selected
                                val style = AppStyles.getOrElse(index) { AppStyles[0] }
                                val scale by animateFloatAsState(if (selected) 1.06f else 1f, label = "tile")
                                Box(
                                    modifier = Modifier.weight(1f).fillMaxHeight().scale(scale)
                                        .shadow(if (selected) (10 * u).dp else (2 * u).dp, RoundedCornerShape((12 * u).dp))
                                        .clip(RoundedCornerShape((12 * u).dp))
                                        .background(Brush.linearGradient(listOf(style.a, style.b)))
                                        .then(
                                            if (selected) Modifier.border((2.5 * u).dp.coerceAtLeast(1.dp), Color.White, RoundedCornerShape((12 * u).dp))
                                            else Modifier,
                                        )
                                        .padding((8 * u).dp),
                                ) {
                                    Icon(
                                        style.icon, contentDescription = null, tint = Color.White.copy(alpha = 0.95f),
                                        modifier = Modifier.align(Alignment.Center).size((26 * u).dp.coerceAtLeast(12.dp)),
                                    )
                                    if (!compact || selected) {
                                        Text(
                                            name, color = Color.White, fontWeight = FontWeight.SemiBold,
                                            fontSize = (11f * u).coerceIn(7f, 14f).sp,
                                            modifier = Modifier.align(Alignment.BottomStart),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (openApp == null) "HDMI 1 · ${DemoApps.getOrElse(state.selected) { "" }}" else openApp,
                    color = Color.White.copy(alpha = 0.8f), fontSize = max(8f, 11f * u).sp,
                )
                Text("CH ${state.channel}", color = Color.White.copy(alpha = 0.8f), fontSize = max(8f, 11f * u).sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Volume overlay
        AnimatedVisibility(
            visible = state.overlay == "volume",
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = (30 * u).dp.coerceAtLeast(18.dp)),
        ) {
            Row(
                modifier = Modifier.clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = (14 * u).dp, vertical = (9 * u).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (state.muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                    contentDescription = null, tint = if (state.muted) Color(0xFFFF8A80) else Color.White,
                    modifier = Modifier.size((20 * u).dp),
                )
                Spacer(Modifier.width((10 * u).dp))
                Box(Modifier.width((130 * u).dp).height((5 * u).dp.coerceAtLeast(3.dp)).clip(RoundedCornerShape(999.dp)).background(Color.White.copy(alpha = 0.3f))) {
                    Box(
                        Modifier.fillMaxHeight().fillMaxWidth(fraction = if (state.muted) 0f else state.volume / 100f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (state.muted) Color(0xFFFF8A80) else Color.White),
                    )
                }
                Spacer(Modifier.width((10 * u).dp))
                Text(if (state.muted) "Muted" else "${state.volume}", color = Color.White, fontSize = max(9f, 13f * u).sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Channel overlay
        AnimatedVisibility(
            visible = state.overlay == "channel",
            modifier = Modifier.align(Alignment.TopCenter).padding(top = (44 * u).dp.coerceAtLeast(30.dp)),
        ) {
            Column(
                modifier = Modifier.clip(RoundedCornerShape((14 * u).dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = (16 * u).dp, vertical = (10 * u).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("CH ${state.channel}", color = Color.White, fontSize = min(26f, 20f * u).sp, fontWeight = FontWeight.Light)
                if (!compact) {
                    Text("Live TV · Antenne", color = Color.White.copy(alpha = 0.75f), fontSize = max(7f, 10f * u).sp)
                }
            }
        }
        }
}
