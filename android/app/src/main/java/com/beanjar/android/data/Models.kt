package com.beanjar.android.data

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ---------------------------------------------------------------------------
// Wire models. Field names mirror beanjar-web exactly:
//   GET /api/vms            (host/web/beanjar_web/server.py: vms())
//   GET /vm/{host}/{name}/layout.json  (host/core/beanjar/devices/remote_layouts.py: as_json())
// ---------------------------------------------------------------------------

@Serializable
data class Operation(
    val action: String? = null,
    val status: String? = null, // "pending" | "succeeded" | "failed"
    val message: String? = null,
    val error: String? = null,
    val force: Boolean? = null,
    val unplug: Boolean? = null,
) {
    val isPending: Boolean get() = status == "pending"
}

@Serializable
data class VmRow(
    val name: String = "",
    val host: String? = null,
    val state: String? = null, // "Running" | "Off" | ...
    val detail: String? = null,
    val platform: String? = null,
    val firmware: String? = null,
    val display: String? = null,
    val mem: String? = null,
    val smp: Int? = null,
    val uptime: String? = null,
    val viewer: Boolean = false,
    val vnc: Boolean = false,
    val gpu: String? = null,
    val mitm: Boolean = false,
    val touch: Boolean = false,
    val portrait: Boolean = false,
    val reason: String? = null,
    val tags: List<String> = emptyList(),
    val operation: Operation? = null,
) {
    /** HOST/NAME as every /vm/HOST/NAME/… route expects it ("local" when the host is the server's own). */
    val specHost: String get() = host?.takeIf { it.isNotBlank() } ?: "local"
    val spec: String get() = "$specHost/$name"

    val isRunning: Boolean get() = state.equals("Running", ignoreCase = true)
    val isOff: Boolean get() = !isRunning && !operation.isPendingAction()
    val stateLabel: String get() = when {
        operation?.isPending == true -> if (operation.action == "stop") "Stopping" else "Starting"
        isRunning -> "Running"
        state.isNullOrBlank() -> "Off"
        else -> state
    }

    /** Which demo layout.json this VM pretends to use (demo mode only; ignored for live hosts). */
    @kotlinx.serialization.Transient
    var demoLayoutKind: String = "normal"
}

fun Operation?.isPendingAction(): Boolean = this?.isPending == true

@Serializable
data class SessionInfo(val auth: String? = null)

@Serializable
data class VncStart(val started: Boolean? = null, val error: String? = null)

// --- layout.json ----------------------------------------------------------

@Serializable
data class RemoteLayout(
    val name: String = "normal",
    val title: String = "webOS Remote",
    val width: Int = 188,
    val height: Int = 652,
    val body: LayoutBody = LayoutBody(),
    val face: String? = null,
    val rim: String? = null,
    @SerialName("print") val printColor: String? = null,
    val keys: List<RemoteKey> = emptyList(),
    val labels: List<RemoteLabel> = emptyList(),
    val decor: List<RemoteDecor> = emptyList(),
    val chin: List<ChinLabel> = emptyList(),
    val glyphs: Map<String, String> = emptyMap(),
)

@Serializable
data class LayoutBody(
    val x: Float = 4f,
    val y: Float = 4f,
    val w: Float = 180f,
    val h: Float = 644f,
    @SerialName("top_radius") val topRadius: Float = 16f,
    @SerialName("bottom_radius") val bottomRadius: Float = 10f,
)

@Serializable
data class RemoteKey(
    val name: String = "",
    val x: Float = 0f,
    val y: Float = 0f,
    val w: Float = 0f,
    val h: Float = 0f,
    val face: String? = null,
    val radii: List<Float> = listOf(6f, 6f, 6f, 6f), // tl, tr, br, bl (CSS px)
    val glyph: String? = null,
    val text: String? = null,
    val cap: Float? = null,
    val ink: String? = null,
    val code: Int? = null, // LG IR data code; null = decorative, sends nothing
    val ring: String? = null,
)

@Serializable
data class RemoteLabel(val x: Float = 0f, val y: Float = 0f, val text: String = "")

@Serializable
data class RemoteDecor(
    val x: Float = 0f,
    val y: Float = 0f,
    val w: Float = 0f,
    val h: Float = 0f,
    val radius: Float = 0f,
    val face: String? = null,
    val border: String? = null,
)

@Serializable
data class ChinLabel(
    val x: Float = 0f,
    val y: Float = 0f,
    val text: String = "",
    val cap: Float? = null,
)

/** "#rrggbb" (remote_layouts._colour) → Compose Color, with a safe fallback. */
fun hexColor(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        val v = hex.removePrefix("#").toLong(16)
        Color(red = ((v shr 16) and 0xFF) / 255f, green = ((v shr 8) and 0xFF) / 255f, blue = (v and 0xFF) / 255f)
    } catch (_: Exception) {
        fallback
    }
}
