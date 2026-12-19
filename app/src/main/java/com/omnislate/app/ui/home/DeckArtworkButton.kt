package com.omnislate.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omnislate.app.domain.deck.DeckParseResult
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.deck.DeckArtworkCache
import com.omnislate.app.ui.deck.artworkUrls

@Composable
internal fun DeckArtworkButton(name: String, deck: DeckParseResult?, cache: DeckArtworkCache) {
    val urls = remember(deck) { deck?.artworkUrls().orEmpty() }
    var confirm by remember(name, urls) { mutableStateOf(false) }
    val progress by cache.progress.collectAsStateWithLifecycle()
    val clearing by cache.clearing.collectAsStateWithLifecycle()
    val status = progress
    val isRunning = status != null && status.running

    if (!isRunning && urls.isEmpty()) return

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f),
        border = BorderStroke(
            1.dp,
            if (isRunning) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = ArenaIcons.Download,
                        contentDescription = null,
                        tint = if (isRunning) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(17.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isRunning) {
                                "Downloading Art (${status.checked}/${status.total})"
                            } else {
                                "Offline Deck Art"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val detailText = when {
                            isRunning -> status.deck
                            status != null && status.deck == name && status.cancelled ->
                                "Stopped • ${status.saved} of ${status.total} cached"
                            status != null && status.deck == name ->
                                "${status.saved} of ${status.total} images cached"
                            else -> "Cache ${urls.size} unique card images"
                        }
                        Text(
                            text = detailText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isRunning) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isRunning) {
                    TextButton(
                        onClick = { cache.cancel() },
                        enabled = !clearing,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelSmall)
                    }
                } else {
                    val retry = status != null && status.deck == name && status.saved < status.total
                    FilledTonalButton(
                        onClick = { confirm = true },
                        enabled = !clearing,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text(
                            text = if (retry) "Retry" else "Download",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            if (isRunning && status.total > 0) {
                LinearProgressIndicator(
                    progress = { status.checked.toFloat() / status.total },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }
    }

    if (confirm && !clearing) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Download art for $name?") },
            text = {
                Text(
                    "Check ${urls.size} unique card images, including reverse faces and sideboard cards. " +
                        "Missing images download from Scryfall using your data connection. " +
                        "Cards without a supported image use local details.\n\n" +
                        "Keep the app open. The shared 250 MB image cache can be cleared or evicted."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirm = false; cache.start(name, urls) }) { Text("Download") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}
