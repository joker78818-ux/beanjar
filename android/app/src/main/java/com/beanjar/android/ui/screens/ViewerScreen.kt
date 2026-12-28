package com.beanjar.android.ui.screens

import android.app.Activity
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TvOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.beanjar.android.R
import com.beanjar.android.data.BeanjarRepository
import com.beanjar.android.data.DemoTvState
import com.beanjar.android.data.HostConnection
import com.beanjar.android.data.Network
import com.beanjar.android.data.RemoteConnState
import com.beanjar.android.data.RemoteStatus
import com.beanjar.android.data.StopMode
import com.beanjar.android.data.VmRow
import com.beanjar.android.ui.components.ConfirmStopDialog
import com.beanjar.android.ui.components.DemoTvScreen
import com.beanjar.android.ui.components.MagicRemote
import com.beanjar.android.ui.components.MitmBadge
import com.beanjar.android.ui.components.StatePill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl

private enum class ViewerMode { Live, Frames }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ViewerScreen(
    vm: VmRow,
    demoMode: Boolean,
    connection: HostConnection?,
    repository: BeanjarRepository,
    demoTv: DemoTvState,
    onBack: () -> Unit,
    onStart: () -> Unit,
    onStop: (StopMode) -> Unit,
    onOpenFullRemote: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var mode by remember(vm.spec) { mutableStateOf(ViewerMode.Live) }
    var fullscreen by remember(vm.spec) { mutableStateOf(false) }
    var showRemote by remember { mutableStateOf(false) }
    var showScreenshot by remember { mutableStateOf(false) }
    var showStop by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    FullscreenEffect(fullscreen)

    if (fullscreen) {
        Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
            ViewerPicture(vm, demoMode, connection, demoTv, mode, Modifier.fillMaxSize())
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FloatingIconButton(onClick = { showRemote = true }) {
                    Icon(Icons.Filled.SettingsRemote, contentDescription = stringResource(R.string.remote))
                }
                FloatingIconButton(onClick = { fullscreen = false }) {
                    Icon(Icons.Filled.FullscreenExit, contentDescription = "Exit fullscreen")
                }
            }
        }
    } else {
        Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            TopAppBar(
                title = {
                    Column {
                        Text(vm.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(vm.platform, vm.display).joinToString(" · ").ifBlank { vm.spec },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (vm.mitm) MitmBadge(Modifier.padding(end = 4.dp))
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Open full remote") },
                                leadingIcon = { Icon(Icons.Filled.SettingsRemote, contentDescription = null) },
                                onClick = { menuOpen = false; onOpenFullRemote() },
                            )
                            DropdownMenuItem(
                                text = { Text("Take screenshot") },
                                leadingIcon = { Icon(Icons.Filled.CameraAlt, contentDescription = null) },
                                onClick = { menuOpen = false; showScreenshot = true },
                            )
                            if (vm.isRunning) {
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.stop_vm), color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Filled.Stop, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = { menuOpen = false; showStop = true },
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )

            // Picture
            Box(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .aspectRatio(if (vm.portrait) 9f / 16f else 16f / 9f),
            ) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    ViewerPicture(vm, demoMode, connection, demoTv, mode, Modifier.fillMaxSize())
                }
            }

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    StatePill(vm)
                    listOfNotNull(
                        vm.mem?.let { "$it RAM" },
                        vm.smp?.let { "$it CPU" },
                        vm.firmware?.let { "fw $it" },
                        vm.uptime?.let { "up $it" },
                        vm.gpu,
                        if (vm.touch) "Touch screen" else null,
                        if (vm.portrait) "Portrait" else null,
                        vm.reason?.let { "Run by $it" },
                    ).forEach { label ->
                        Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Text(
                                label, style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (!vm.isRunning && vm.operation?.isPending != true) {
                    Text(
                        if (demoMode) "This TV is off. Start it, then open the remote and press POWER."
                        else "This TV is off. Start it to see its picture — the remote's POWER key works too.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  Start TV")
                    }
                    Spacer(Modifier.height(12.dp))
                }

                // Primary controls
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = { showRemote = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.SettingsRemote, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text("  ${stringResource(R.string.remote)}")
                    }
                    IconButton(onClick = { showScreenshot = true }) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = stringResource(R.string.screenshot))
                    }
                    if (vm.isRunning) {
                        IconButton(onClick = { fullscreen = true }) {
                            Icon(Icons.Filled.Fullscreen, contentDescription = stringResource(R.string.fullscreen))
                        }
                    }
                }

                if (!demoMode && vm.isRunning) {
                    Spacer(Modifier.height(12.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = mode == ViewerMode.Live,
                            onClick = { mode = ViewerMode.Live },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            label = { Text("Live (noVNC)") },
                        )
                        SegmentedButton(
                            selected = mode == ViewerMode.Frames,
                            onClick = { mode = ViewerMode.Frames },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            label = { Text("Frames") },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (mode == ViewerMode.Live)
                            "Live picture from the host's viewer (H.264 / VNC). The remote floats over full-screen too."
                        else
                            "Screenshot polling (≈ every 3 s). Handy when the live stream can't play.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (demoMode) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Demo screen: open the remote and try POWER, arrows, OK, VOL±, CH± — the TV reacts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showRemote) {
        ModalBottomSheet(
            onDismissRequest = { showRemote = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            RemoteSheetContent(
                vm = vm,
                demoMode = demoMode,
                connection = connection,
                repository = repository,
                onClose = { showRemote = false },
                onOpenFull = { showRemote = false; onOpenFullRemote() },
            )
        }
    }

    if (showScreenshot) {
        Dialog(onDismissRequest = { showScreenshot = false }) {
            Card(shape = MaterialTheme.shapes.large) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("${vm.name} — screenshot", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    if (demoMode) {
                        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                            DemoTvScreen(if (vm.isRunning) demoTv else demoTv.copy(powerOn = false), Modifier.fillMaxSize())
                        }
                    } else if (connection != null) {
                        val context = LocalContext.current
                        val request = remember(connection.baseUrl, vm.spec) {
                            ImageRequest.Builder(context)
                                .data(Network.screenshotUrl(connection, vm) + "?_=${System.currentTimeMillis()}")
                                .diskCachePolicy(CachePolicy.DISABLED)
                                .memoryCachePolicy(CachePolicy.DISABLED)
                                .crossfade(true)
                                .build()
                        }
                        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)) {
                            AsyncImage(
                                model = request, contentDescription = "Screenshot of ${vm.name}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { showScreenshot = false }, modifier = Modifier.align(Alignment.End)) {
                        Text(stringResource(R.string.cancel).replace("Cancel", "Close"))
                    }
                }
            }
        }
    }

    if (showStop) {
        ConfirmStopDialog(
            vm = vm,
            onDismiss = { showStop = false },
            onConfirm = { mode -> showStop = false; onStop(mode) },
        )
    }
}

@Composable
private fun FloatingIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.55f),
        contentColor = Color.White,
        modifier = Modifier.size(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun FullscreenEffect(active: Boolean) {
    val view = LocalView.current
    val context = LocalContext.current
    DisposableEffect(active) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowInsetsControllerCompat(it, view) }
        if (active) {
            controller?.hide(WindowInsetsCompat.Type.systemBars())
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Composable
private fun ViewerPicture(
    vm: VmRow,
    demoMode: Boolean,
    connection: HostConnection?,
    demoTv: DemoTvState,
    mode: ViewerMode,
    modifier: Modifier = Modifier,
) {
    when {
        demoMode -> DemoTvScreen(
            state = if (vm.isRunning) demoTv else demoTv.copy(powerOn = false),
            modifier = modifier.background(Color.Black),
        )
        !vm.isRunning -> Box(modifier.background(Color(0xFF0A0D0C)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.TvOff, contentDescription = null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(44.dp))
                Spacer(Modifier.height(8.dp))
                Text(
                    if (vm.operation?.isPending == true) (vm.operation?.message ?: "Working…") else "TV is off",
                    color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        connection == null -> Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        mode == ViewerMode.Live -> BeanjarWebViewer(
            url = Network.viewerUrl(connection, vm),
            connection = connection,
            modifier = modifier,
        )
        else -> FrameViewer(connection = connection, vm = vm, modifier = modifier)
    }
}

/** The host's own viewer page (its noVNC/H.264/audio page) inside a WebView, session cookies synced. */
@Composable
private fun BeanjarWebViewer(url: String, connection: HostConnection?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var progress by remember(url) { mutableIntStateOf(0) }
    val webView = remember(url) {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.setSupportZoom(true)
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            setBackgroundColor(android.graphics.Color.BLACK)
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, finishedUrl: String?) { progress = 100 }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) { progress = newProgress }
            }
        }
    }
    LaunchedEffect(url) {
        if (connection != null) withContext(Dispatchers.IO) { Network.ensureSession(connection) }
        try {
            val manager = CookieManager.getInstance()
            val httpUrl = url.toHttpUrl()
            Network.cookieJar.cookiesFor(httpUrl).forEach { cookie ->
                manager.setCookie(url, "${cookie.name}=${cookie.value}; path=${cookie.path}")
            }
            manager.flush()
        } catch (_: Exception) { /* the page will report auth trouble itself */ }
        webView.loadUrl(url)
    }
    DisposableEffect(url) {
        onDispose { webView.stopLoading() }
    }
    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun FrameViewer(connection: HostConnection, vm: VmRow, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var tick by remember(vm.spec) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(vm.spec) {
        while (true) {
            delay(3_000)
            tick = System.currentTimeMillis()
        }
    }
    val request = remember(connection.baseUrl, vm.spec, tick) {
        ImageRequest.Builder(context)
            .data(Network.thumbnailUrl(connection, vm, tick))
            .diskCachePolicy(CachePolicy.DISABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .build()
    }
    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = request,
            contentDescription = "Live frame of ${vm.name}",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RemoteSheetContent(
    vm: VmRow,
    demoMode: Boolean,
    connection: HostConnection?,
    repository: BeanjarRepository,
    onClose: () -> Unit,
    onOpenFull: () -> Unit,
) {
    var retry by remember { mutableIntStateOf(0) }
    val session = rememberRemoteSession(vm, demoMode, connection, repository, retry)
    val transport = session.transport
    val connState by transport?.state?.collectAsState(RemoteConnState(RemoteStatus.Connecting))
        ?: remember { mutableStateOf(RemoteConnState(RemoteStatus.Disconnected)) }

    Column(
        modifier = Modifier.fillMaxWidth().fillMaxHeight(0.94f).padding(horizontal = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(session.layout?.title ?: stringResource(R.string.remote), style = MaterialTheme.typography.titleMedium)
                Text("Magic Remote · ${vm.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            RemoteStatusChip(connState, demoMode)
            IconButton(onClick = onOpenFull) {
                Icon(Icons.Filled.OpenInFull, contentDescription = "Open full remote")
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close remote")
            }
        }
        Spacer(Modifier.height(12.dp))

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            when {
                session.layout != null -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 14.dp, vertical = 16.dp),
                    ) {
                        MagicRemote(layout = session.layout!!, transport = transport, modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Hold a key = long press" + (connState.lastSent?.let { " · last: $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                }
                session.error != null -> Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(session.error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { retry++ }) { Text("Retry") }
                }
                else -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
        }
    }
}
