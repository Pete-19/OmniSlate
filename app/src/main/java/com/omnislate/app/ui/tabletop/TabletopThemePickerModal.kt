package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.theme.AppThemeId
import com.omnislate.app.ui.theme.CardSleeveId
import com.omnislate.app.ui.theme.CustomThemeEditorTarget
import com.omnislate.app.ui.theme.CustomThemePaletteConfig
import com.omnislate.app.ui.theme.LocalTabletopPalette
import com.omnislate.app.ui.theme.PlaymatPattern
import com.omnislate.app.ui.theme.SavedCustomThemeSlot
import com.omnislate.app.ui.theme.TabletopThemeId
import com.omnislate.app.ui.theme.ThemeAppearanceSelectorSection
import com.omnislate.app.ui.verticalScrollWithIndicator

@Composable
internal fun TabletopThemePickerModal(
    selectedMenuTheme: AppThemeId,
    selectedTabletopTheme: TabletopThemeId,
    customThemeColors: CustomThemePaletteConfig,
    selectedCardSleeve: CardSleeveId = CardSleeveId.CLASSIC_ARCANE,
    savedCustomThemes: List<SavedCustomThemeSlot> = emptyList(),
    activeDeckThemeNotice: String? = null,
    customPlaymatPath: String?,
    playmatDimAlpha: Float,
    playmatStatusMessage: String?,
    commanderBackdropUri: String? = null,
    onSelectMenuTheme: (AppThemeId) -> Unit,
    onSelectTabletopTheme: (TabletopThemeId) -> Unit,
    onSelectPlaymatPattern: (PlaymatPattern?) -> Unit = {},
    onPlaymatPatternIntensityChange: (Float) -> Unit = {},
    onSelectCardSleeve: (CardSleeveId) -> Unit = {},
    onUpdateCustomThemeColors: (CustomThemeEditorTarget, CustomThemePaletteConfig) -> Unit,
    onSaveCustomThemeSlot: (String, CustomThemePaletteConfig) -> Unit = { _, _ -> },
    onDeleteCustomThemeSlot: (String) -> Unit = {},
    onPickCustomPlaymatPhoto: () -> Unit,
    onClearCustomPlaymatPhoto: () -> Unit,
    onPlaymatDimAlphaChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val tabletopPalette = LocalTabletopPalette.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = tabletopPalette.hudSurface.copy(alpha = 0.96f),
            border = BorderStroke(1.5.dp, tabletopPalette.accentPrimary.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 680.dp)
                .fillMaxHeight(0.88f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Sparkles,
                            contentDescription = null,
                            tint = tabletopPalette.accentPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Playmat, Sleeves & Theme",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "Changes preview live on the battlefield behind this window",
                                fontSize = 11.sp,
                                color = tabletopPalette.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Close,
                            contentDescription = "Close",
                            tint = tabletopPalette.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = tabletopPalette.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScrollWithIndicator(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ThemeAppearanceSelectorSection(
                        selectedMenuTheme = selectedMenuTheme,
                        selectedTabletopTheme = selectedTabletopTheme,
                        customPlaymatPath = customPlaymatPath,
                        playmatDimAlpha = playmatDimAlpha,
                        playmatStatusMessage = playmatStatusMessage,
                        customThemeColors = customThemeColors,
                        commanderBackdropUri = commanderBackdropUri,
                        selectedCardSleeve = selectedCardSleeve,
                        onSelectCardSleeve = onSelectCardSleeve,
                        playmatPatternOverride = PlaymatPattern.fromNullableStoredName(
                            customThemeColors.playmatPatternOverride
                        ),
                        onSelectPlaymatPattern = onSelectPlaymatPattern,
                        playmatPatternIntensity = customThemeColors.playmatPatternIntensity,
                        onPlaymatPatternIntensityChange = onPlaymatPatternIntensityChange,
                        savedCustomThemes = savedCustomThemes,
                        onSaveCustomThemeSlot = onSaveCustomThemeSlot,
                        onDeleteCustomThemeSlot = onDeleteCustomThemeSlot,
                        activeDeckThemeNotice = activeDeckThemeNotice,
                        onSelectMenuTheme = onSelectMenuTheme,
                        onSelectTabletopTheme = onSelectTabletopTheme,
                        onUpdateCustomThemeColors = onUpdateCustomThemeColors,
                        onPickCustomPlaymatPhoto = onPickCustomPlaymatPhoto,
                        onClearCustomPlaymatPhoto = onClearCustomPlaymatPhoto,
                        onPlaymatDimAlphaChange = onPlaymatDimAlphaChange,
                        compact = true
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tabletopPalette.accentPrimary,
                            contentColor = Color(0xFF140E00)
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Done",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
