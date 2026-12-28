package com.beanjar.android.data

import android.content.Context
import android.net.Uri
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * One beanjar-web server the user can talk to. [authMode] mirrors `beanjar-web --auth`:
 * "token" (default), "password" or "none" (loopback-only servers).
 */
@kotlinx.serialization.Serializable
data class HostConnection(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val baseUrl: String = "",
    val authMode: String = "token",
    val secret: String = "",
) {
    val displayName: String get() = name.ifBlank { baseUrl }
}

/**
 * Normalise whatever the user pasted:
 *  - adds https:// when no scheme is present (http:// works too, e.g. a LAN address),
 *  - lifts a `?token=…` out of a pasted beanjar-web URL and switches that connection to token auth,
 *  - drops trailing slashes / stray paths the server does not need.
 * Returns the cleaned connection.
 */
fun normalizeConnection(input: HostConnection): HostConnection {
    var url = input.baseUrl.trim()
    var token: String? = null
    var mode = input.authMode
    // A pasted beanjar-web URL carries its scheme; a bare host[:port] is almost always a LAN/tunnel address.
    var scheme = when {
        url.startsWith("https://", ignoreCase = true) -> "https"
        else -> "http"
    }
    val bare = url.substringAfter("://", url)
    val uri = Uri.parse("$scheme://$bare")
    token = uri.getQueryParameter("token")
    val host = uri.host.orEmpty().let { if (it.contains(':')) "[$it]" else it }
    val port = if (uri.port > 0) ":${uri.port}" else ""
    val clean = if (host.isBlank()) url.trimEnd('/') else "$scheme://$host$port"
    val secret = when {
        !token.isNullOrBlank() -> { mode = "token"; token }
        else -> input.secret.trim()
    }
    return input.copy(baseUrl = clean, authMode = mode, secret = secret)
}

/** Tiny SharedPreferences-backed store (connections, theme, demo flag). No account, no analytics. */
class AppStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("beanjar", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun connections(): List<HostConnection> {
        val raw = prefs.getString(KEY_CONNECTIONS, null) ?: return emptyList()
        return try {
            json.decodeFromString(ListSerializer(HostConnection.serializer()), raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveConnections(list: List<HostConnection>) {
        val raw = json.encodeToString(ListSerializer(HostConnection.serializer()), list)
        prefs.edit().putString(KEY_CONNECTIONS, raw).apply()
    }

    fun activeId(): String? = prefs.getString(KEY_ACTIVE, null)
    fun setActiveId(id: String?) {
        prefs.edit().putString(KEY_ACTIVE, id).apply()
    }

    /** null = never asked (first launch: demo on when there are no connections). */
    fun demoModeOrNull(): Boolean? =
        if (prefs.contains(KEY_DEMO)) prefs.getBoolean(KEY_DEMO, false) else null

    fun setDemoMode(on: Boolean) = prefs.edit().putBoolean(KEY_DEMO, on).apply()

    fun themeMode(): String = prefs.getString(KEY_THEME, "system") ?: "system"
    fun setThemeMode(mode: String) = prefs.edit().putString(KEY_THEME, mode).apply()

    fun dynamicColor(): Boolean = prefs.getBoolean(KEY_DYNAMIC, true)
    fun setDynamicColor(on: Boolean) = prefs.edit().putBoolean(KEY_DYNAMIC, on).apply()

    companion object {
        private const val KEY_CONNECTIONS = "connections"
        private const val KEY_ACTIVE = "active_connection"
        private const val KEY_DEMO = "demo_mode"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_DYNAMIC = "dynamic_color"
    }
}
