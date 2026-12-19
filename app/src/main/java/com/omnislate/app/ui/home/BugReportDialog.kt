package com.omnislate.app.ui.home

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.omnislate.app.BuildConfig

private const val ISSUE_URL = "https://github.com/Pete-19/OmniSlate/issues/new"

internal fun bugReportTemplate(version: String, edition: String, androidVersion: String) = """
    What happened?

    How can we reproduce it?

    What did you expect?

    OmniSlate $version ($edition) • Android $androidVersion
""".trimIndent()

@Composable
internal fun BugReportDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var draft by remember {
        mutableStateOf(bugReportTemplate(BuildConfig.VERSION_NAME,
            if (BuildConfig.ADS_ENABLED) "Google Play" else "GitHub", Build.VERSION.RELEASE))
    }
    var status by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report a bug") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("GitHub issues are public. Leave out friend codes, room codes and personal details.",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it; status = "" },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Report draft") },
                    minLines = 4, maxLines = 9,
                    textStyle = MaterialTheme.typography.bodyMedium
                )
                Text("Copy the draft, then paste it into a new issue on GitHub. You choose when to post.",
                    style = MaterialTheme.typography.bodySmall)
                TextButton(
                    enabled = draft.isNotBlank(),
                    onClick = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        status = if (clipboard == null) {
                            "Clipboard unavailable. Select and copy the text manually."
                        } else {
                            try {
                                clipboard.setPrimaryClip(ClipData.newPlainText("OmniSlate bug report", draft))
                                "Report copied"
                            } catch (_: SecurityException) {
                                "Copy blocked. Select and copy the text manually."
                            }
                        }
                    }
                ) { Text("Copy report") }
                if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.labelMedium)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                // No draft content in URLs, browser history, or server logs.
                try {
                    uriHandler.openUri(ISSUE_URL)
                } catch (_: IllegalArgumentException) {
                    status = "Open $ISSUE_URL in your browser."
                }
            }) { Text("Open GitHub") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
