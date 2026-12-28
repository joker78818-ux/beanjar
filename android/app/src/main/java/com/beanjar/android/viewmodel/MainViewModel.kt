package com.beanjar.android.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.beanjar.android.data.AppStore
import com.beanjar.android.data.BeanjarRepository
import com.beanjar.android.data.DemoTvState
import com.beanjar.android.data.HostConnection
import com.beanjar.android.data.StopMode
import com.beanjar.android.data.VmRow
import com.beanjar.android.data.normalizeConnection
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class UiState(
    val connections: List<HostConnection> = emptyList(),
    val activeId: String? = null,
    val demoMode: Boolean = true,
    val vms: List<VmRow> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val error: String? = null,
    val lastRefreshMs: Long = 0L,
    val themeMode: String = "system",
    val dynamicColor: Boolean = true,
    val message: String? = null,
) {
    val activeConnection: HostConnection? get() = connections.firstOrNull { it.id == activeId } ?: connections.firstOrNull()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val store = AppStore(application)
    val repository = BeanjarRepository(application)

    /** Simulated TV in demo mode; the viewer and demo remote share it (press POWER, watch the screen). */
    val demoTv: StateFlow<DemoTvState> = repository.demoTv

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    init {
        val connections = store.connections()
        val activeId = store.activeId()?.takeIf { id -> connections.any { it.id == id } }
            ?: connections.firstOrNull()?.id
        val demo = store.demoModeOrNull() ?: connections.isEmpty()
        _ui.value = UiState(
            connections = connections,
            activeId = activeId,
            demoMode = demo,
            vms = if (demo) repository.demoVms.value else emptyList(),
            themeMode = store.themeMode(),
            dynamicColor = store.dynamicColor(),
        )
        if (!demo && activeId != null) refresh()
        // In demo mode the repository's list is the source of truth (start/stop animations).
        viewModelScope.launch {
            repository.demoVms.collect { rows ->
                if (_ui.value.demoMode) _ui.value = _ui.value.copy(vms = rows)
            }
        }
    }

    fun activeConnection(): HostConnection? = _ui.value.activeConnection

    fun refresh(silent: Boolean = false) {
        val state = _ui.value
        if (state.demoMode) {
            _ui.value = state.copy(vms = repository.demoVms.value, loading = false, refreshing = false, error = null, lastRefreshMs = System.currentTimeMillis())
            return
        }
        val conn = state.activeConnection ?: run {
            _ui.value = state.copy(error = "No host yet — add one in Connections, or explore the demo library.")
            return
        }
        viewModelScope.launch {
            _ui.value = _ui.value.copy(loading = !silent, refreshing = silent, error = null)
            val result = repository.fetchVms(conn)
            result.onSuccess { rows ->
                _ui.value = _ui.value.copy(vms = rows, loading = false, refreshing = false, error = null, lastRefreshMs = System.currentTimeMillis())
            }.onFailure { e ->
                _ui.value = _ui.value.copy(
                    loading = false, refreshing = false,
                    error = friendlyError(e, conn),
                )
            }
        }
    }

    /** Poll while any start/stop is in flight (server-side operation), then settle. */
    private fun pollUntilSettled() {
        viewModelScope.launch {
            repeat(40) {
                delay(2_500)
                if (_ui.value.demoMode) return@launch
                refresh(silent = true)
                if (_ui.value.vms.none { it.operation?.isPending == true }) return@launch
            }
        }
    }

    fun startVm(vm: VmRow) {
        val state = _ui.value
        viewModelScope.launch {
            if (state.demoMode) {
                _ui.value = _ui.value.copy(message = "Starting ${vm.name}…")
                repository.demoStart(vm.spec)
                _ui.value = _ui.value.copy(vms = repository.demoVms.value, message = "${vm.name} is running")
            } else {
                val conn = state.activeConnection ?: return@launch
                val result = repository.startVm(conn, vm)
                result.onSuccess {
                    _ui.value = _ui.value.copy(message = "Starting ${vm.name}…")
                    pollUntilSettled()
                }.onFailure { _ui.value = _ui.value.copy(message = friendlyError(it, conn)) }
            }
        }
    }

    fun stopVm(vm: VmRow, mode: StopMode = StopMode.Graceful) {
        val state = _ui.value
        viewModelScope.launch {
            if (state.demoMode) {
                _ui.value = _ui.value.copy(message = if (mode == StopMode.Unplug) "Unplugging ${vm.name}…" else "Stopping ${vm.name}…")
                repository.demoStop(vm.spec, mode)
                _ui.value = _ui.value.copy(vms = repository.demoVms.value, message = "${vm.name} stopped")
            } else {
                val conn = state.activeConnection ?: return@launch
                val result = repository.stopVm(conn, vm, mode)
                result.onSuccess {
                    _ui.value = _ui.value.copy(message = "Stopping ${vm.name}…")
                    pollUntilSettled()
                }.onFailure { _ui.value = _ui.value.copy(message = friendlyError(it, conn)) }
            }
        }
    }

    /** Make sure beanjar-vnc is serving before the viewer opens (no-op-ish when it already runs). */
    fun ensureVnc(vm: VmRow, onReady: () -> Unit) {
        val state = _ui.value
        if (state.demoMode || !vm.isRunning) { onReady(); return }
        val conn = state.activeConnection ?: run { onReady(); return }
        viewModelScope.launch {
            repository.startVnc(conn, vm)
                .onFailure { _ui.value = _ui.value.copy(message = "VNC: ${it.message}") }
            onReady()
        }
    }

    // --- connections ---------------------------------------------------------

    fun addConnection(conn: HostConnection) {
        val clean = normalizeConnection(conn)
        val list = _ui.value.connections + clean
        store.saveConnections(list)
        store.setActiveId(clean.id)
        store.setDemoMode(false)
        _ui.value = _ui.value.copy(connections = list, activeId = clean.id, demoMode = false, message = "Connected to ${clean.displayName}")
        refresh()
    }

    fun updateConnection(conn: HostConnection) {
        val clean = normalizeConnection(conn)
        val list = _ui.value.connections.map { if (it.id == clean.id) clean else it }
        store.saveConnections(list)
        store.setActiveId(clean.id)
        store.setDemoMode(false)
        _ui.value = _ui.value.copy(connections = list, activeId = clean.id, demoMode = false, message = "Saved ${clean.displayName}")
        refresh()
    }

    fun deleteConnection(id: String) {
        val list = _ui.value.connections.filterNot { it.id == id }
        store.saveConnections(list)
        val active = if (_ui.value.activeId == id) list.firstOrNull()?.id else _ui.value.activeId
        store.setActiveId(active)
        if (list.isEmpty()) {
            store.setDemoMode(true)
            _ui.value = _ui.value.copy(connections = list, activeId = null, demoMode = true, vms = repository.demoVms.value, error = null)
        } else {
            _ui.value = _ui.value.copy(connections = list, activeId = active)
            refresh()
        }
    }

    fun setActiveConnection(id: String) {
        store.setActiveId(id)
        store.setDemoMode(false)
        _ui.value = _ui.value.copy(activeId = id, demoMode = false)
        refresh()
    }

    fun setDemoMode(on: Boolean) {
        store.setDemoMode(on)
        _ui.value = _ui.value.copy(demoMode = on, error = null)
        if (on) {
            _ui.value = _ui.value.copy(vms = repository.demoVms.value, loading = false)
        } else {
            refresh()
        }
    }

    // --- appearance ------------------------------------------------------------

    fun setThemeMode(mode: String) {
        store.setThemeMode(mode)
        _ui.value = _ui.value.copy(themeMode = mode)
    }

    fun setDynamicColor(on: Boolean) {
        store.setDynamicColor(on)
        _ui.value = _ui.value.copy(dynamicColor = on)
    }

    fun clearMessage() {
        _ui.value = _ui.value.copy(message = null)
    }

    private fun friendlyError(e: Throwable, conn: HostConnection?): String {
        val raw = e.message ?: "Network error"
        return when {
            raw.contains("refused", true) || raw.contains("Unable to resolve", true) ->
                "Could not reach ${conn?.baseUrl ?: "the server"}. Is beanjar-web running there? " +
                    "On the host, `beanjar-web status` prints the URL to paste here."
            raw.contains("403") || raw.contains("credentials", true) ->
                "The server refused the credentials — check the token or password for ${conn?.displayName ?: "this host"}."
            else -> raw
        }
    }
}
