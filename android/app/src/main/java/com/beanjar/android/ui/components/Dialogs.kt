package com.beanjar.android.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.beanjar.android.R
import com.beanjar.android.data.StopMode
import com.beanjar.android.data.VmRow

/** Graceful power-off vs unplug, mirroring beanjar-web's stop modes (plain / ?unplug=1). */
@Composable
fun ConfirmStopDialog(
    vm: VmRow,
    onDismiss: () -> Unit,
    onConfirm: (StopMode) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Text("⏻", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.error)
        },
        title = { Text(stringResource(R.string.confirm_stop_title)) },
        text = { Text("${vm.name} — ${stringResource(R.string.confirm_stop_body)}") },
        confirmButton = {
            TextButton(onClick = { onConfirm(StopMode.Graceful) }) {
                Text(stringResource(R.string.power_off))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
                TextButton(onClick = { onConfirm(StopMode.Unplug) }) {
                    Text(stringResource(R.string.unplug), color = MaterialTheme.colorScheme.error)
                }
            }
        },
    )
}
