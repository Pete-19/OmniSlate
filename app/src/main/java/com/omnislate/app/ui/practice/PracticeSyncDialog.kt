package com.omnislate.app.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.omnislate.app.data.remote.SyncProgress
import com.omnislate.app.ui.statusLabel

@Composable
internal fun PracticeSyncDialog(
    checking: Boolean,
    progress: SyncProgress,
    onSync: () -> Unit,
    onDismiss: () -> Unit
) {
    val busy = checking || progress.isSyncing
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Practice needs the card database") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Practice uses cards from your Oracle database. Keep this open to start automatically when the cards are ready.")
                when {
                    busy -> {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(if (checking) "Checking local cards…" else progress.statusLabel())
                    }
                    progress is SyncProgress.Error -> Text(progress.message)
                    progress is SyncProgress.Completed -> Text("Some practice cards are missing. Sync again to refresh the database.")
                }
            }
        },
        confirmButton = {
            if (!busy) TextButton(onClick = onSync) {
                Text(if (progress is SyncProgress.Error) "Retry sync" else "Sync cards")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Back to home") } }
    )
}
