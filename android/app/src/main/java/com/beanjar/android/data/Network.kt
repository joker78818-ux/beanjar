package com.beanjar.android.data

import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

// ---------------------------------------------------------------------------
// beanjar-web REST surface (docs/dev/architecture/web-viewer.md).
// ---------------------------------------------------------------------------

interface BeanjarApi {
    @GET("api/vms")
    suspend fun vms(): List<VmRow>

    @GET("api/session")
    suspend fun session(): SessionInfo

    @POST("vm/{host}/{name}/start")
    suspend fun start(@Path("host") host: String, @Path("name") name: String): retrofit2.Response<Operation>

    /** stop: ?force=1 (--force) / ?unplug=1 (--unplug) select the harsher stops. */
    @POST("vm/{host}/{name}/stop")
    suspend fun stop(
        @Path("host") host: String,
        @Path("name") name: String,
        @Query("force") force: Int? = null,
        @Query("unplug") unplug: Int? = null,
    ): retrofit2.Response<Operation>

    @GET("vm/{host}/{name}/operation")
    suspend fun operation(@Path("host") host: String, @Path("name") name: String): retrofit2.Response<Operation>

    @POST("vm/{host}/{name}/vnc")
    suspend fun startVnc(@Path("host") host: String, @Path("name") name: String): retrofit2.Response<VncStart>

    @GET("vm/{host}/{name}/layout.json")
    suspend fun layout(@Path("host") host: String, @Path("name") name: String): RemoteLayout
}

/** In-memory cookie jar shared by Retrofit, Coil, the WebViews and the remote socket. */
class SimpleCookieJar : CookieJar {
    private val store = CopyOnWriteArrayList<Cookie>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        store.removeAll { old -> cookies.any { it.name == old.name && it.domain == old.domain && it.path == old.path } }
        store.addAll(cookies)
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> =
        store.filter { it.matches(url) && !it.expiresAt.let { e -> e != Long.MAX_VALUE && e < System.currentTimeMillis() } }

    fun headerFor(url: HttpUrl): String =
        loadForRequest(url).joinToString("; ") { "${it.name}=${it.value}" }

    fun cookiesFor(url: HttpUrl): List<Cookie> = loadForRequest(url)
}

object Network {
    val cookieJar = SimpleCookieJar()

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @OptIn(ExperimentalSerializationApi::class)
    fun api(baseUrl: String): BeanjarApi {
        val base = baseUrl.trim().trimEnd('/') + "/"
        return Retrofit.Builder()
            .baseUrl(base)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(BeanjarApi::class.java)
    }

    fun httpUrl(conn: HostConnection, path: String): String =
        conn.baseUrl.trimEnd('/') + "/" + path.trimStart('/')

    fun vmPath(vm: VmRow, suffix: String): String =
        "vm/${Uri.encode(vm.specHost)}/${Uri.encode(vm.name)}$suffix"

    fun thumbnailUrl(conn: HostConnection, vm: VmRow, bust: Long): String =
        httpUrl(conn, vmPath(vm, "/screenshot.png?thumbnail=1&_=$bust"))

    fun screenshotUrl(conn: HostConnection, vm: VmRow): String =
        httpUrl(conn, vmPath(vm, "/screenshot.png"))

    /** The server's own viewer page — full noVNC/H.264/audio in a WebView, exactly as in a browser. */
    fun viewerUrl(conn: HostConnection, vm: VmRow): String =
        httpUrl(conn, vmPath(vm, "/"))

    fun webSocketUrl(conn: HostConnection, path: String): String {
        val http = httpUrl(conn, path)
        return when {
            http.startsWith("https://") -> "wss://" + http.removePrefix("https://")
            http.startsWith("http://") -> "ws://" + http.removePrefix("http://")
            else -> http
        }
    }

    /**
     * Establish the beanjar-web session the way a browser would, then let the cookie jar carry it:
     *  - token mode: GET /?token=… once (the server answers 302 + Set-Cookie and strips the token),
     *  - password mode: POST the login form (302 + Set-Cookie),
     *  - none mode: nothing to do (loopback-only servers).
     * Returns null on success, or a human-readable error.
     */
    fun ensureSession(conn: HostConnection): String? {
        val base = conn.baseUrl.trim().trimEnd('/')
        if (base.isBlank()) return "Server URL is empty"
        val call: Call = when (conn.authMode) {
            "token" -> {
                if (conn.secret.isBlank()) return null // try anyway; the server may be in "none" mode
                client.newCall(Request.Builder().url("$base/?token=${Uri.encode(conn.secret)}").build())
            }
            "password" -> {
                val body = FormBody.Builder().add("password", conn.secret).build()
                client.newCall(Request.Builder().url("$base/login").post(body).build())
            }
            else -> client.newCall(Request.Builder().url("$base/api/session").build())
        }
        return try {
            call.execute().use { resp ->
                when {
                    resp.isSuccessful -> null
                    resp.code == 403 -> "The server refused the credentials. Check the token or password."
                    resp.code == 404 -> "Nothing answering at $base — is that a beanjar-web URL?"
                    else -> "Server answered HTTP ${resp.code}"
                }
            }
        } catch (e: IOException) {
            "Could not reach $base (${e.message ?: "network error"})"
        } catch (e: Exception) {
            e.message ?: "Network error"
        }
    }

    /** Quick reachability + auth check used by the connection form. Null = OK. */
    fun testConnection(conn: HostConnection): String? {
        ensureSession(conn)?.let { return it }
        return try {
            val url = httpUrl(conn, "api/session").toHttpUrl()
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (resp.isSuccessful) null else "Server answered HTTP ${resp.code}"
            }
        } catch (e: Exception) {
            e.message ?: "Network error"
        }
    }
}

// ---------------------------------------------------------------------------
// Remote transport: WS /vm/{host}/{name}/remote, text lines "down CODE"/"up CODE".
// ---------------------------------------------------------------------------

enum class RemoteStatus { Connecting, Connected, Disconnected, Error }

data class RemoteConnState(
    val status: RemoteStatus = RemoteStatus.Disconnected,
    val message: String? = null,
    val lastSent: String? = null,
    val lastReceived: String? = null,
)

interface RemoteTransport {
    val state: StateFlow<RemoteConnState>
    fun send(line: String)
    fun close()
}

/** Live remote socket with offline queueing and exponential-backoff reconnect. */
class LiveRemoteSocket(
    private val conn: HostConnection,
    private val vm: VmRow,
) : RemoteTransport {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(RemoteConnState(RemoteStatus.Connecting))
    override val state: StateFlow<RemoteConnState> = _state.asStateFlow()

    private val queue = ArrayDeque<String>()
    @Volatile private var socket: WebSocket? = null
    @Volatile private var open = false
    @Volatile private var closed = false
    private var job: Job? = null

    init {
        job = scope.launch { connectLoop() }
    }

    private suspend fun connectLoop() {
        var backoffMs = 1_000L
        while (!closed) {
            _state.value = RemoteConnState(RemoteStatus.Connecting, lastSent = _state.value.lastSent)
            val authError = kotlinx.coroutines.withContext(Dispatchers.IO) { Network.ensureSession(conn) }
            if (authError != null) {
                _state.value = RemoteConnState(RemoteStatus.Error, authError)
                delay(backoffMs); backoffMs = (backoffMs * 2).coerceAtMost(8_000L); continue
            }
            val url = Network.webSocketUrl(conn, Network.vmPath(vm, "/remote"))
            val httpUrl = url.replaceFirst("wss://", "https://").replaceFirst("ws://", "http://").toHttpUrl()
            val builder = Request.Builder().url(httpUrl)
            val cookie = Network.cookieJar.headerFor(httpUrl)
            if (cookie.isNotBlank()) builder.header("Cookie", cookie)
            val ended = kotlinx.coroutines.CompletableDeferred<Unit>()
            val ws = Network.client.newWebSocket(builder.build(), object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: okhttp3.Response) {
                    open = true
                    _state.value = RemoteConnState(RemoteStatus.Connected, lastSent = _state.value.lastSent)
                    synchronized(queue) {
                        while (queue.isNotEmpty()) webSocket.send(queue.removeFirst())
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    _state.value = _state.value.copy(lastReceived = text, message = text.takeIf { it.startsWith("error") })
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    open = false
                    if (!ended.isCompleted) ended.complete(Unit)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: okhttp3.Response?) {
                    open = false
                    if (!ended.isCompleted) ended.complete(Unit)
                }
            })
            socket = ws
            try {
                ended.await()
            } catch (_: kotlinx.coroutines.CancellationException) {
                break
            }
            try { ws.close(1000, "reconnect") } catch (_: Exception) { }
            if (closed) break
            _state.value = RemoteConnState(RemoteStatus.Disconnected, "Reconnecting…", _state.value.lastSent)
            delay(backoffMs); backoffMs = (backoffMs * 2).coerceAtMost(8_000L)
        }
        _state.value = RemoteConnState(RemoteStatus.Disconnected, lastSent = _state.value.lastSent)
    }

    override fun send(line: String) {
        _state.value = _state.value.copy(lastSent = line)
        synchronized(queue) {
            val ws = socket
            if (open && ws != null && ws.send(line)) return
            queue.addLast(line)
        }
    }

    override fun close() {
        closed = true
        open = false
        try { socket?.close(1000, "client closing") } catch (_: Exception) { }
        job?.cancel()
        scope.cancel()
    }
}
