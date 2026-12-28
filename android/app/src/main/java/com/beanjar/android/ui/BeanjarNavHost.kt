package com.beanjar.android.ui

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.beanjar.android.R
import com.beanjar.android.data.Network
import com.beanjar.android.data.VmRow
import com.beanjar.android.ui.screens.DashboardScreen
import com.beanjar.android.ui.screens.RemoteScreen
import com.beanjar.android.ui.screens.SettingsScreen
import com.beanjar.android.ui.screens.ViewerScreen
import com.beanjar.android.ui.theme.BeanjarTheme
import com.beanjar.android.viewmodel.MainViewModel
import kotlinx.coroutines.delay

private fun vmRoute(prefix: String, vm: VmRow): String =
    "$prefix/${Uri.encode(vm.specHost)}/${Uri.encode(vm.name)}"

private fun decodeArg(raw: String?): String = raw?.let { Uri.decode(it) }.orEmpty()

@Composable
fun BeanjarAppRoot(viewModel: MainViewModel) {
    val ui by viewModel.ui.collectAsState()
    val demoTv by viewModel.demoTv.collectAsState()

    BeanjarTheme(themeMode = ui.themeMode, dynamicColor = ui.dynamicColor) {
        val navController = rememberNavController()
        val snackbarHostState = remember { SnackbarHostState() }
        val backStackEntry by navController.currentBackStackEntryAsState()
        val route = backStackEntry?.destination?.route.orEmpty()
        val immersive = route.startsWith("viewer/") || route.startsWith("remote/")

        LaunchedEffect(ui.message) {
            val message = ui.message
            if (!message.isNullOrBlank()) {
                snackbarHostState.showSnackbar(message)
                viewModel.clearMessage()
            }
        }

        // Keep the library (states, operations, live thumbnails) fresh while it is on screen.
        LaunchedEffect(ui.demoMode, ui.activeId) {
            if (!ui.demoMode) {
                while (true) {
                    delay(20_000)
                    viewModel.refresh(silent = true)
                }
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!immersive) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = route == "library",
                            onClick = {
                                navController.navigate("library") {
                                    popUpTo("library") { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            icon = { Icon(Icons.Filled.Tv, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_dashboard)) },
                        )
                        NavigationBarItem(
                            selected = route == "settings",
                            onClick = {
                                navController.navigate("settings") {
                                    popUpTo("library") { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            icon = { Icon(Icons.Filled.Dns, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_settings)) },
                        )
                    }
                }
            },
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = "library",
                modifier = Modifier.padding(padding),
            ) {
                composable("library") {
                    DashboardScreen(
                        vms = ui.vms,
                        loading = ui.loading,
                        error = ui.error,
                        demoMode = ui.demoMode,
                        activeConnection = ui.activeConnection,
                        lastRefreshMs = ui.lastRefreshMs,
                        demoTv = demoTv,
                        thumbnailUrl = { vm, bust ->
                            ui.activeConnection?.let { Network.thumbnailUrl(it, vm, bust) }
                        },
                        onOpenVm = { vm ->
                            viewModel.ensureVnc(vm) {
                                navController.navigate(vmRoute("viewer", vm))
                            }
                        },
                        onOpenRemote = { vm -> navController.navigate(vmRoute("remote", vm)) },
                        onStart = { vm -> viewModel.startVm(vm) },
                        onStop = { vm, mode -> viewModel.stopVm(vm, mode) },
                        onRefresh = { viewModel.refresh() },
                        onAddHost = { navController.navigate("settings") },
                        onExploreDemo = { viewModel.setDemoMode(true) },
                    )
                }

                composable("settings") {
                    SettingsScreen(
                        connections = ui.connections,
                        activeId = ui.activeId,
                        demoMode = ui.demoMode,
                        themeMode = ui.themeMode,
                        dynamicColor = ui.dynamicColor,
                        onSetActive = { viewModel.setActiveConnection(it) },
                        onAddConnection = { viewModel.addConnection(it) },
                        onUpdateConnection = { viewModel.updateConnection(it) },
                        onDeleteConnection = { viewModel.deleteConnection(it) },
                        onSetDemoMode = { viewModel.setDemoMode(it) },
                        onSetThemeMode = { viewModel.setThemeMode(it) },
                        onSetDynamicColor = { viewModel.setDynamicColor(it) },
                        testConnection = { viewModel.repository.testConnection(it) },
                    )
                }

                composable(
                    route = "viewer/{host}/{name}",
                    arguments = listOf(
                        navArgument("host") { type = NavType.StringType },
                        navArgument("name") { type = NavType.StringType },
                    ),
                ) { entry ->
                    val host = decodeArg(entry.arguments?.getString("host"))
                    val name = decodeArg(entry.arguments?.getString("name"))
                    val vm = ui.vms.firstOrNull { it.specHost == host && it.name == name }
                    if (vm == null) {
                        VmNotFound(onBack = { navController.popBackStack() })
                    } else {
                        ViewerScreen(
                            vm = vm,
                            demoMode = ui.demoMode,
                            connection = ui.activeConnection,
                            repository = viewModel.repository,
                            demoTv = demoTv,
                            onBack = { navController.popBackStack() },
                            onStart = { viewModel.startVm(vm) },
                            onStop = { mode -> viewModel.stopVm(vm, mode) },
                            onOpenFullRemote = { navController.navigate(vmRoute("remote", vm)) },
                        )
                    }
                }

                composable(
                    route = "remote/{host}/{name}",
                    arguments = listOf(
                        navArgument("host") { type = NavType.StringType },
                        navArgument("name") { type = NavType.StringType },
                    ),
                ) { entry ->
                    val host = decodeArg(entry.arguments?.getString("host"))
                    val name = decodeArg(entry.arguments?.getString("name"))
                    val vm = ui.vms.firstOrNull { it.specHost == host && it.name == name }
                    if (vm == null) {
                        VmNotFound(onBack = { navController.popBackStack() })
                    } else {
                        RemoteScreen(
                            vm = vm,
                            demoMode = ui.demoMode,
                            connection = ui.activeConnection,
                            repository = viewModel.repository,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VmNotFound(onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("TV not found", style = MaterialTheme.typography.titleLarge)
        Text(
            "It is no longer in the library — it may have stopped, or the host changed.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onBack, modifier = Modifier.padding(top = 16.dp)) {
            Text(stringResource(R.string.back))
        }
    }
}
