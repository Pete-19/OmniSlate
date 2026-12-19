package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark
import com.omnislate.app.ui.theme.LocalTabletopPalette

@Composable
internal fun ArenaConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    confirmColor: Color = ArenaCrimson,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val tabletopPalette = LocalTabletopPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tabletopPalette.hudSurface,
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFE2E8F0)
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = confirmColor)
            ) {
                Text(
                    text = confirmLabel,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (confirmColor == ArenaGold) Color(0xFF1E1300) else Color.White
                )
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel", color = Color.White)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScryCountPromptDialog(
    librarySize: Int,
    onConfirmCount: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var customCount by remember { mutableStateOf("3") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArenaSurfaceDark,
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = {
            Text(
                text = "How many cards to Scry / Look at?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose X before revealing cards (${librarySize} in Library). Looking at top X will be logged.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ArenaOnSurfaceVariantDark
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 2, 3, 4, 5, 7).forEach { count ->
                        InspectorChipButton(
                            label = "Scry $count",
                            accent = ArenaCyan,
                            filled = count == 1 || count == 2 || count == 3,
                            onClick = { onConfirmCount(count.coerceAtMost(librarySize.coerceAtLeast(1))) }
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customCount,
                        onValueChange = { customCount = it.filter(Char::isDigit) },
                        label = { Text("Custom X") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val x = (customCount.toIntOrNull() ?: 1)
                                .coerceIn(1, librarySize.coerceAtLeast(1))
                            onConfirmCount(x)
                        }
                    ) {
                        Text("Look at X", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
