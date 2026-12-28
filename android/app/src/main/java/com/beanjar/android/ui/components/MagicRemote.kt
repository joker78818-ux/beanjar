package com.beanjar.android.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beanjar.android.data.RemoteKey
import com.beanjar.android.data.RemoteLayout
import com.beanjar.android.data.RemoteTransport
import com.beanjar.android.data.hexColor
import kotlin.math.max
import kotlin.math.min

/** Bootstrap-Icon glyph names (remote-draw.js) mapped to Material icons. */
private fun glyphIcon(glyph: String?): ImageVector? = when (glyph) {
    "POWER" -> Icons.Filled.PowerSettingsNew
    "INPUT" -> Icons.AutoMirrored.Filled.Login
    "SEARCH" -> Icons.Filled.Search
    "MUTE" -> Icons.Filled.VolumeOff
    "HOME" -> Icons.Filled.Home
    "GEAR" -> Icons.Filled.Settings
    "PLUS" -> Icons.Filled.Add
    "MINUS" -> Icons.Filled.Remove
    "CH_UP", "UP" -> Icons.Filled.KeyboardArrowUp
    "CH_DOWN", "DOWN" -> Icons.Filled.KeyboardArrowDown
    "LEFT" -> Icons.Filled.KeyboardArrowLeft
    "RIGHT" -> Icons.Filled.KeyboardArrowRight
    "PLAY" -> Icons.Filled.PlayArrow
    "PAUSE" -> Icons.Filled.Pause
    "STOP" -> Icons.Filled.Stop
    "REWIND" -> Icons.Filled.FastRewind
    "FORWARD" -> Icons.Filled.FastForward
    "PREV" -> Icons.Filled.SkipPrevious
    "NEXT" -> Icons.Filled.SkipNext
    else -> null
}

/** Place a child so its centre sits at (x, y) — the CSS `.print { transform: translate(-50%,-50%) }`. */
private fun Modifier.centeredAt(x: Dp, y: Dp): Modifier = this.layout { measurable, constraints ->
    val placeable = measurable.measure(
        androidx.compose.ui.unit.Constraints(maxWidth = constraints.maxWidth, maxHeight = constraints.maxHeight),
    )
    layout(0, 0) {
        placeable.placeRelative(x.roundToPx() - placeable.width / 2, y.roundToPx() - placeable.height / 2)
    }
}

/**
 * The LG Magic Remote, drawn natively from a `layout.json` (the same data the web viewer paints
 * in remote-draw.js). Keys send "down CODE" on press and "up CODE" on release — holding a key is
 * a long press, exactly like the web remote. Keys with no IR code are dimmed and inert.
 */
@Composable
fun MagicRemote(
    layout: RemoteLayout,
    transport: RemoteTransport?,
    modifier: Modifier = Modifier,
    onKeySent: ((name: String, code: Int?) -> Unit)? = null,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val scale = maxWidth.value / layout.width.coerceAtLeast(1)
        val panelHeight = (layout.height * scale).dp
        val bodyFallback = Color(0xFF1A1A1E)
        val rim = hexColor(layout.rim, Color(0xFF3A3A40))
        val printCol = hexColor(layout.printColor, Color(0xFF9A9AA2))

        Box(modifier = Modifier.fillMaxWidth().height(panelHeight)) {
            // Body shell
            val b = layout.body
            val bodyShape = RoundedCornerShape(
                topStart = (b.topRadius * scale).dp, topEnd = (b.topRadius * scale).dp,
                bottomEnd = (b.bottomRadius * scale).dp, bottomStart = (b.bottomRadius * scale).dp,
            )
            Box(
                modifier = Modifier
                    .offset((b.x * scale).dp, (b.y * scale).dp)
                    .size((b.w * scale).dp, (b.h * scale).dp)
                    .shadow((6 * scale).dp, bodyShape)
                    .clip(bodyShape)
                    .background(hexColor(layout.face, bodyFallback))
                    .border(max(0.6f, scale).dp, rim, bodyShape),
            )

            // Decorative insets (the D-pad well etc.)
            layout.decor.forEach { d ->
                val shape = RoundedCornerShape((d.radius * scale).dp)
                Box(
                    modifier = Modifier
                        .offset((d.x * scale).dp, (d.y * scale).dp)
                        .size((d.w * scale).dp, (d.h * scale).dp)
                        .clip(shape)
                        .background(hexColor(d.face, Color.Transparent))
                        .then(if (d.border != null) Modifier.border(max(0.6f, scale).dp, hexColor(d.border, rim), shape) else Modifier),
                )
            }

            // Keys
            layout.keys.forEach { key ->
                RemoteKeyView(
                    key = key,
                    layout = layout,
                    scale = scale,
                    transport = transport,
                    onKeySent = onKeySent,
                )
            }

            // Printed labels + chin text, centred on their anchor points.
            layout.labels.forEach { l ->
                Box(modifier = Modifier.centeredAt((l.x * scale).dp, (l.y * scale).dp)) {
                    Text(
                        text = l.text,
                        color = printCol,
                        fontWeight = FontWeight.Bold,
                        fontSize = max(3f, 4.5f / 0.73f * scale).sp,
                        lineHeight = max(3f, 4.5f / 0.73f * scale).sp,
                        maxLines = 1,
                    )
                }
            }
            layout.chin.forEach { c ->
                val cap = c.cap ?: 4.5f
                Box(modifier = Modifier.centeredAt((c.x * scale).dp, (c.y * scale).dp)) {
                    Text(
                        text = c.text,
                        color = printCol,
                        fontWeight = FontWeight.Bold,
                        fontSize = max(3f, cap / 0.73f * scale).sp,
                        lineHeight = max(3f, cap / 0.73f * scale).sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun RemoteKeyView(
    key: RemoteKey,
    layout: RemoteLayout,
    scale: Float,
    transport: RemoteTransport?,
    onKeySent: ((String, Int?) -> Unit)?,
) {
    val haptics = LocalHapticFeedback.current
    var pressed by remember(key.name) { mutableStateOf(false) }
    val pressScale by animateFloatAsState(if (pressed) 0.94f else 1f, label = "keyPress")
    val ink = hexColor(key.ink, Color(0xFFEEEEEE))
    val face = hexColor(key.face, Color(0xFF2C2C31))
    val radii = (key.radii + listOf(6f, 6f, 6f, 6f)).take(4) // tl tr br bl
    val shape: Shape = RoundedCornerShape(
        topStart = (radii[0] * scale).dp, topEnd = (radii[1] * scale).dp,
        bottomEnd = (radii[2] * scale).dp, bottomStart = (radii[3] * scale).dp,
    )
    val icon = glyphIcon(key.glyph)
    val label = key.glyph?.let { layout.glyphs[it] ?: it } ?: key.text.orEmpty()
    val code = key.code

    Box(
        modifier = Modifier
            .offset((key.x * scale).dp, (key.y * scale).dp)
            .size((key.w * scale).dp, (key.h * scale).dp)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .shadow(max(0.8f, 1.6f * scale).dp, shape, clip = false)
            .clip(shape)
            .background(face)
            .alpha(if (code == null) 0.32f else 1f)
            .then(
                if (key.ring != null) Modifier.border(max(0.7f, 0.9f * scale).dp, hexColor(key.ring, ink), shape)
                else Modifier,
            )
            .semantics { contentDescription = key.name.replace("_", " ") }
            .then(
                if (code != null) Modifier.pointerInput(code) {
                    detectTapGestures(onPress = {
                        pressed = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        transport?.send("down $code")
                        onKeySent?.invoke(key.name, code)
                        tryAwaitRelease()
                        pressed = false
                        transport?.send("up $code")
                    })
                } else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (pressed) {
            Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.22f)))
        }
        if (icon != null) {
            val iconSize = (min(key.w, key.h) * 0.62f * scale).dp.coerceAtLeast(8.dp)
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(iconSize),
            )
        } else if (label.isNotBlank()) {
            val lines = label.split("\n")
            val longest = max(1, lines.maxOf { it.length })
            val cap = when {
                key.glyph == null -> key.cap ?: (min(key.w, key.h) * 0.45f)
                label.length > 2 -> 4.5f
                else -> (min(key.w, key.h) * 0.45f) / 0.73f
            }
            val px = max(
                3.5f,
                min(cap / 0.73f, min((key.w - 3f) / (0.68f * longest), (key.h - 2f) / (1.05f * lines.size))),
            )
            Text(
                text = label,
                color = ink,
                fontWeight = FontWeight.Bold,
                fontSize = (px * scale).sp,
                lineHeight = (px * scale).sp,
                textAlign = TextAlign.Center,
                maxLines = lines.size,
            )
        }
    }
}
