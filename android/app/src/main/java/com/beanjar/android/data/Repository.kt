package com.beanjar.android.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlinx.serialization.json.contentOrNull

enum class StopMode { Graceful, Force, Unplug }

/** Simulated "is the TV on" state in demo mode — the demo remote drives the demo screen. */
data class DemoTvState(
    val powerOn: Boolean = true,
    val selected: Int = 0,
    val channel: Int = 7,
    val volume: Int = 32,
    val muted: Boolean = false,
    val openApp: String? = null,
    val lastKeyName: String? = null,
    val lastCode: Int? = null,
    val overlay: String? = null, // "volume" | "channel" | "media"
)

/** The webOS-style home tiles the demo screen shows (also used for focus movement). */
val DemoApps = listOf("YouTube", "Netflix", "Disney+", "Prime Video", "Apple TV", "Gallery", "Browser", "Live TV")
const val DemoGridColumns = 4

class BeanjarRepository(context: Context) {
    private val appContext = context.applicationContext

    // --- demo data -----------------------------------------------------------
    private val _demoVms = MutableStateFlow(demoVms())
    val demoVms: StateFlow<List<VmRow>> = _demoVms.asStateFlow()

    private val _demoTv = MutableStateFlow(DemoTvState())
    val demoTv: StateFlow<DemoTvState> = _demoTv.asStateFlow()

    private val layoutCache = mutableMapOf<String, RemoteLayout>()

    fun demoLayout(kind: String): RemoteLayout {
        layoutCache[kind]?.let { return it }
        val asset = "demo_layout_${kind.ifBlank { "normal" }}.json"
        val text = appContext.assets.open(asset).bufferedReader().use { it.readText() }
        val layout = Network.json.decodeFromString(RemoteLayout.serializer(), text)
        layoutCache[kind] = layout
        return layout
    }

    private fun demoVms(): List<VmRow> = listOf(
        VmRow(
            name = "living-room", host = "local", state = "Running", detail = "OLED55C4",
            platform = "webOS 24", firmware = "03.12.45", display = "3840×2160",
            mem = "4 GB", smp = 4, uptime = "3d 14h", vnc = true, viewer = true,
            gpu = "virtio-gpu · accelerated", tags = listOf("home", "main"),
        ).apply { demoLayoutKind = "normal" },
        VmRow(
            name = "bedroom", host = "local", state = "Off",
            platform = "webOS 23", firmware = "02.10.18", display = "1920×1080",
            mem = "2 GB", smp = 2, uptime = null, tags = listOf("home"),
        ).apply { demoLayoutKind = "normal" },
        VmRow(
            name = "grandma-netcast", host = "local", state = "Off",
            platform = "NetCast", firmware = "05.01.04", display = "1366×768",
            mem = "512 MB", smp = 1, tags = listOf("legacy"),
        ).apply { demoLayoutKind = "netcast" },
        VmRow(
            name = "signage-vertical", host = "local", state = "Running", detail = "Portrait · touch",
            platform = "webOS 22", firmware = "01.80.60", display = "1080×1920",
            mem = "3 GB", smp = 4, uptime = "26d 2h", vnc = true, portrait = true, touch = true,
            tags = listOf("work", "portrait"),
        ).apply { demoLayoutKind = "simplesmart" },
        VmRow(
            name = "jp-broadcast", host = "local", state = "Running",
            platform = "webOS 6", firmware = "04.55.12", display = "2560×1440",
            mem = "3 GB", smp = 4, uptime = "5h 41m", vnc = true, mitm = true,
            tags = listOf("arib", "work"),
        ).apply { demoLayoutKind = "japan" },
    )

    private fun demoUpdate(spec: String, transform: (VmRow) -> VmRow) {
        _demoVms.value = _demoVms.value.map { vm ->
            if (vm.spec != spec) vm
            else transform(vm).also { it.demoLayoutKind = vm.demoLayoutKind } // copy() drops body properties
        }
    }

    suspend fun demoStart(spec: String) {
        withContext(Dispatchers.IO) {
            demoUpdate(spec) { it.copy(operation = Operation("start", "pending", "Starting…")) }
            delay(1_600)
            demoUpdate(spec) {
                it.copy(state = "Running", uptime = "0m", operation = Operation("start", "succeeded", "Started"), detail = it.detail)
            }
            delay(1_200)
            demoUpdate(spec) { it.copy(operation = null) }
        }
    }

    suspend fun demoStop(spec: String, mode: StopMode) {
        withContext(Dispatchers.IO) {
            val msg = if (mode == StopMode.Unplug) "Unplugging…" else "Stopping…"
            demoUpdate(spec) { it.copy(operation = Operation("stop", "pending", msg)) }
            delay(if (mode == StopMode.Unplug) 700 else 1_400)
            demoUpdate(spec) { it.copy(state = "Off", uptime = null, vnc = false, viewer = false, operation = Operation("stop", "succeeded", "Stopped")) }
            delay(1_200)
            demoUpdate(spec) { it.copy(operation = null) }
        }
    }

    /** Apply one demo remote line ("down CODE") to the simulated TV. */
    fun applyDemoKey(code: Int?, keyName: String?) {
        if (code == null || keyName == null) return
        val s = _demoTv.value
        val next = when (keyName) {
            "POWER" -> if (s.powerOn) s.copy(powerOn = false, openApp = null, overlay = null)
                       else s.copy(powerOn = true, overlay = null)
            else -> {
                if (!s.powerOn) s
                else when (keyName) {
                    "HOME" -> s.copy(openApp = null, overlay = null)
                    "BACK", "EXIT" -> s.copy(openApp = null, overlay = null)
                    "UP" -> if (s.openApp == null) s.copy(selected = (s.selected - DemoGridColumns).coerceAtLeast(0), overlay = null) else s
                    "DOWN" -> if (s.openApp == null) s.copy(selected = (s.selected + DemoGridColumns).coerceAtMost(DemoApps.lastIndex), overlay = null) else s
                    "LEFT" -> if (s.openApp == null) s.copy(selected = (s.selected - 1).coerceAtLeast(0), overlay = null) else s
                    "RIGHT" -> if (s.openApp == null) s.copy(selected = (s.selected + 1).coerceAtMost(DemoApps.lastIndex), overlay = null) else s
                    "ENTER", "OK" -> s.copy(openApp = DemoApps.getOrElse(s.selected) { "App" }, overlay = null)
                    "VOLUMEUP", "VOL_UP", "PLUS" -> s.copy(volume = (s.volume + 2).coerceAtMost(100), muted = false, overlay = "volume")
                    "VOLUMEDOWN", "VOL_DOWN", "MINUS" -> s.copy(volume = (s.volume - 2).coerceAtLeast(0), overlay = "volume")
                    "MUTE" -> s.copy(muted = !s.muted, overlay = "volume")
                    "CHANNELUP", "CH_UP" -> s.copy(channel = s.channel + 1, overlay = "channel")
                    "CHANNELDOWN", "CH_DOWN" -> s.copy(channel = (s.channel - 1).coerceAtLeast(1), overlay = "channel")
                    "PLAY", "PAUSE", "STOP", "REWIND", "FORWARD", "FASTFORWARD" -> s.copy(overlay = "media")
                    else -> if (keyName.length == 1 && keyName[0].isDigit()) {
                        s.copy(channel = keyName[0].digitToInt().coerceAtLeast(1), overlay = "channel")
                    } else s
                }
            }
        }
        _demoTv.value = next.copy(lastKeyName = keyName, lastCode = code)
    }

    fun demoRemoteTransport(keyNamesByCode: Map<Int, String>): RemoteTransport =
        DemoRemoteTransport(keyNamesByCode) { code, name -> applyDemoKey(code, name) }

    // --- live host -------------------------------------------------------------
    suspend fun fetchVms(conn: HostConnection): Result<List<VmRow>> = withContext(Dispatchers.IO) {
        Network.ensureSession(conn)?.let { return@withContext Result.failure(IOException(it)) }
        try {
            Result.success(Network.api(conn.baseUrl).vms())
        } catch (e: retrofit2.HttpException) {
            Result.failure(IOException(httpErrorMessage(e)))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchLayout(conn: HostConnection, vm: VmRow): Result<RemoteLayout> = withContext(Dispatchers.IO) {
        Network.ensureSession(conn)?.let { return@withContext Result.failure(IOException(it)) }
        try {
            Result.success(Network.api(conn.baseUrl).layout(vm.specHost, vm.name))
        } catch (e: retrofit2.HttpException) {
            Result.failure(IOException(httpErrorMessage(e)))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun startVm(conn: HostConnection, vm: VmRow): Result<Unit> = withContext(Dispatchers.IO) {
        Network.ensureSession(conn)?.let { return@withContext Result.failure(IOException(it)) }
        try {
            val resp = Network.api(conn.baseUrl).start(vm.specHost, vm.name)
            if (resp.isSuccessful || resp.code() == 202) Result.success(Unit)
            else Result.failure(IOException("Start refused (HTTP ${resp.code()})"))
        } catch (e: Exception) { Result.failure(e) }
    }

    suspend fun stopVm(conn: HostConnection, vm: VmRow, mode: StopMode): Result<Unit> = withContext(Dispatchers.IO) {
        Network.ensureSession(conn)?.let { return@withContext Result.failure(IOException(it)) }
        try {
            val (force, unplug) = when (mode) {
                StopMode.Graceful -> null to null
                StopMode.Force -> 1 to null
                StopMode.Unplug -> null to 1
            }
            val resp = Network.api(conn.baseUrl).stop(vm.specHost, vm.name, force, unplug)
            if (resp.isSuccessful || resp.code() == 202) Result.success(Unit)
            else Result.failure(IOException("Stop refused (HTTP ${resp.code()})"))
        } catch (e: Exception) { Result.failure(e) }
    }

    suspend fun startVnc(conn: HostConnection, vm: VmRow): Result<Unit> = withContext(Dispatchers.IO) {
        Network.ensureSession(conn)?.let { return@withContext Result.failure(IOException(it)) }
        try {
            val resp = Network.api(conn.baseUrl).startVnc(vm.specHost, vm.name)
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(IOException(resp.errorBody()?.string() ?: "VNC start refused (HTTP ${resp.code()})"))
        } catch (e: Exception) { Result.failure(e) }
    }

    /** beanjar-web error bodies are {"error": "..."} — surface that text instead of "HTTP 502". */
    private fun httpErrorMessage(e: retrofit2.HttpException): String {
        val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
        if (!body.isNullOrBlank()) {
            val parsed = runCatching {
                kotlinx.serialization.json.Json.parseToJsonElement(body)
                    .let {
                    (it as? kotlinx.serialization.json.JsonObject)?.get("error")
                        ?.let { el -> (el as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull }
                }
            }.getOrNull()
            if (!parsed.isNullOrBlank()) return parsed
            return body.take(200)
        }
        return "HTTP ${e.code()}"
    }

    suspend fun testConnection(conn: HostConnection): String? = withContext(Dispatchers.IO) {
        Network.testConnection(normalizeConnection(conn))
    }

    fun liveRemoteTransport(conn: HostConnection, vm: VmRow): RemoteTransport = LiveRemoteSocket(conn, vm)
}

/** Demo remote: connected instantly; every "down CODE" drives [DemoTvState] through [onKey]. */
class DemoRemoteTransport(
    private val keyNamesByCode: Map<Int, String>,
    private val onKey: (code: Int, name: String) -> Unit,
) : RemoteTransport {
    private val _state = MutableStateFlow(RemoteConnState(RemoteStatus.Connected))
    override val state: StateFlow<RemoteConnState> = _state.asStateFlow()

    override fun send(line: String) {
        _state.value = _state.value.copy(lastSent = line)
        val parts = line.trim().split(Regex("\\s+"))
        if (parts.size == 2 && parts[0] == "down") {
            val code = parts[1].toIntOrNull()
            val name = code?.let { keyNamesByCode[it] }
            if (code != null && name != null) onKey(code, name)
        }
    }

    override fun close() {
        _state.value = RemoteConnState(RemoteStatus.Disconnected, lastSent = _state.value.lastSent)
    }
}
