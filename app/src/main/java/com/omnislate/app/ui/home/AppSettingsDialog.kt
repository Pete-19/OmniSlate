package com.omnislate.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnislate.app.BuildConfig
import com.omnislate.app.ads.OmniSlateAdPrivacySettingsRow
import com.omnislate.app.data.persistence.BackupFolderInfo
import com.omnislate.app.data.remote.SyncProgress
import com.omnislate.app.ui.statusLabel
import com.omnislate.app.domain.deck.PlayFormat
import com.omnislate.app.ui.AppSettings
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaSegmentedSelector
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.ArenaTouchFeedbackPreviewPad
import com.omnislate.app.ui.OpenSourceLicensesDialog
import com.omnislate.app.ui.TapRippleStyle
import com.omnislate.app.ui.performArenaClickHaptic
import com.omnislate.app.ui.theme.AppThemeId
import com.omnislate.app.ui.theme.CardSleeveId
import com.omnislate.app.ui.theme.CustomThemeEditorTarget
import com.omnislate.app.ui.theme.CustomThemePaletteConfig
import com.omnislate.app.ui.theme.PlaymatPattern
import com.omnislate.app.ui.theme.TabletopThemeId
import com.omnislate.app.ui.theme.ThemeAppearanceSelectorSection
import com.omnislate.app.ui.verticalScrollWithIndicator
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
internal fun AppSettingsDialog(
    appSettings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onUpdateCustomThemeColors: (CustomThemeEditorTarget, CustomThemePaletteConfig) -> Unit,
    onSaveCustomThemeSlot: (String, CustomThemePaletteConfig) -> Unit,
    onDeleteCustomThemeSlot: (String) -> Unit,
    commanderBackdropUri: String?,
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    friendCode: String,
    onCopyFriendCode: () -> Unit,
    cardCount: Int,
    syncProgress: SyncProgress,
    onStartOracleSync: () -> Unit,
    onOpenOracleTools: () -> Unit,
    backupFolderInfo: BackupFolderInfo,
    backupStatusMessage: String?,
    isSyncingBackup: Boolean,
    onPickBackupFolder: () -> Unit,
    onRestoreFromLinkedFolder: () -> Unit,
    onClearBackupStatus: () -> Unit,
    onClearImageCache: ((String) -> Unit) -> Unit,
    playmatStatusMessage: String?,
    onPickCustomPlaymatPhoto: () -> Unit,
    onClearCustomPlaymatPhoto: () -> Unit,
    onOpenHelpGuide: () -> Unit,
    onReplayIntro: () -> Unit,
    onDismiss: () -> Unit
) {
    var copiedFriendCode by remember { mutableStateOf(false) }
    var cacheStatusMessage by remember { mutableStateOf<String?>(null) }
    var showReport by remember { mutableStateOf(false) }
    var showClearCacheConfirm by remember { mutableStateOf(false) }

    var backupExpanded by rememberSaveable { mutableStateOf(false) }
    var profileExpanded by rememberSaveable { mutableStateOf(false) }
    var oracleExpanded by rememberSaveable { mutableStateOf(false) }
    var themesExpanded by rememberSaveable { mutableStateOf(false) }
    var matchPrefsExpanded by rememberSaveable { mutableStateOf(false) }
    var cacheExpanded by rememberSaveable { mutableStateOf(false) }
    var legalExpanded by rememberSaveable { mutableStateOf(false) }
    var showLicensesDialog by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(copiedFriendCode) {
        if (copiedFriendCode) {
            delay(1_800L)
            copiedFriendCode = false
        }
    }

    val isSyncingOracle = syncProgress.isSyncing

    val selectedMenuTheme = AppThemeId.fromStoredName(appSettings.appThemeId)
    val selectedTabletopTheme = TabletopThemeId.fromStoredName(appSettings.tabletopThemeId)
    val selectedDefaultFormat = remember(appSettings.defaultDeckFormat) {
        PlayFormat.fromStoredName(appSettings.defaultDeckFormat)
    }
    val allExpanded = backupExpanded && profileExpanded && oracleExpanded &&
        themesExpanded && matchPrefsExpanded && cacheExpanded && legalExpanded

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Settings",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Tap any section below to expand or collapse",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                val next = !allExpanded
                                backupExpanded = next
                                profileExpanded = next
                                oracleExpanded = next
                                themesExpanded = next
                                matchPrefsExpanded = next
                                cacheExpanded = next
                                legalExpanded = next
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(
                                text = if (allExpanded) "Collapse All" else "Expand All",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Button(
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("Done", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScrollWithIndicator(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Deck Sync & Backup Folder
                    CollapsibleSettingsSection(
                        title = "Deck Backup & Sync Folder",
                        summary = if (backupFolderInfo.isCustomLinkedFolder) {
                            "Synced User Folder • ${backupFolderInfo.displayPath}"
                        } else {
                            "Automatic User-Space Backup Folder"
                        },
                        icon = ArenaIcons.Folder,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        expanded = backupExpanded,
                        onToggle = { backupExpanded = !backupExpanded }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = backupFolderInfo.displayPath,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }

                        Text(
                            text = "Every saved deck is mirrored to this folder as .cod/.txt files so decks survive uninstalls and different builds.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (backupFolderInfo.isCustomLinkedFolder) {
                                FilledTonalButton(
                                    onClick = onRestoreFromLinkedFolder,
                                    enabled = !isSyncingBackup,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                ) {
                                    Text(
                                        text = if (isSyncingBackup) "Syncing..." else "Sync / Restore Now",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onPickBackupFolder,
                                enabled = !isSyncingBackup,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                            ) {
                                Text(
                                    text = if (backupFolderInfo.isCustomLinkedFolder) {
                                        "Change Folder"
                                    } else {
                                        "Link / Restore Folder"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (!backupStatusMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = backupStatusMessage,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = onClearBackupStatus,
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(
                                            imageVector = ArenaIcons.Close,
                                            contentDescription = "Dismiss",
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Player Profile & Friend Code
                    CollapsibleSettingsSection(
                        title = "Player Profile & Multiplayer Identity",
                        summary = buildString {
                            append(displayName.ifBlank { "Unnamed Player" })
                            if (friendCode.isNotBlank()) {
                                append(" • ")
                                append(friendCode)
                            }
                        },
                        icon = ArenaIcons.People,
                        iconTint = MaterialTheme.colorScheme.primary,
                        expanded = profileExpanded,
                        onToggle = { profileExpanded = !profileExpanded }
                    ) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = onDisplayNameChange,
                            label = { Text("Display Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Your Friend Code",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Share this code so friends can add and invite you",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ArenaStatusPill(
                                text = if (copiedFriendCode) "Copied!" else friendCode.ifEmpty { "..." },
                                color = MaterialTheme.colorScheme.secondary,
                                icon = ArenaIcons.Copy,
                                monospace = true,
                                onClick = {
                                    if (friendCode.isNotEmpty()) {
                                        onCopyFriendCode()
                                        copiedFriendCode = true
                                    }
                                }
                            )
                        }
                    }

                    // 3. Scryfall Oracle Card Database
                    CollapsibleSettingsSection(
                        title = "Scryfall Oracle Database",
                        summary = when {
                            isSyncingOracle -> "Syncing Oracle card database..."
                            cardCount > 0 -> "${String.format(Locale.US, "%,d", cardCount)} cards stored offline"
                            else -> "Not synced yet"
                        },
                        icon = ArenaIcons.Database,
                        iconTint = MaterialTheme.colorScheme.tertiary,
                        expanded = oracleExpanded || isSyncingOracle,
                        onToggle = { oracleExpanded = !oracleExpanded }
                    ) {
                        if (isSyncingOracle) {
                            val progressFraction = (syncProgress as? SyncProgress.Downloading)?.fraction
                            if (progressFraction != null) {
                                LinearProgressIndicator(
                                    progress = { progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                            Text(
                                text = syncProgress.statusLabel(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (syncProgress is SyncProgress.Error) {
                            Text(
                                text = "Sync error: ${syncProgress.message}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onStartOracleSync,
                                enabled = !isSyncingOracle,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                            ) {
                                Text(
                                    text = if (isSyncingOracle) "Syncing..." else "Sync Oracle DB",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenOracleTools,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                            ) {
                                Text(
                                    text = "Open Cards & DB",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // 4. Appearance & Themes (Menu + In-Match Playmat)
                    CollapsibleSettingsSection(
                        title = "Appearance & Themes",
                        summary = buildString {
                            append(selectedMenuTheme.displayName)
                            append(" • ")
                            append(selectedTabletopTheme.displayName)
                            if (
                                (selectedTabletopTheme == TabletopThemeId.COMMANDER_ART ||
                                    selectedTabletopTheme == TabletopThemeId.CUSTOM_IMAGE) &&
                                appSettings.useCustomColorsOnImagePlaymat
                            ) {
                                append(" (Custom HUD)")
                            }
                        },
                        icon = ArenaIcons.Sparkles,
                        iconTint = MaterialTheme.colorScheme.primary,
                        expanded = themesExpanded,
                        onToggle = { themesExpanded = !themesExpanded }
                    ) {
                        Text(
                            text = "Customize menu colors, in-match playmats, and Commander Art HUD accents independently.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ThemeAppearanceSelectorSection(
                            selectedMenuTheme = selectedMenuTheme,
                            selectedTabletopTheme = selectedTabletopTheme,
                            customPlaymatPath = appSettings.customPlaymatPath,
                            playmatDimAlpha = appSettings.playmatDimAlpha,
                            playmatStatusMessage = playmatStatusMessage,
                            customThemeColors = appSettings.toCustomThemePaletteConfig(),
                            commanderBackdropUri = commanderBackdropUri,
                            selectedCardSleeve = CardSleeveId.fromStoredName(appSettings.cardSleeveId),
                            onSelectCardSleeve = { sleeve ->
                                onUpdateSettings { it.copy(cardSleeveId = sleeve.name) }
                            },
                            playmatPatternOverride = PlaymatPattern.fromNullableStoredName(
                                appSettings.playmatPatternOverride
                            ),
                            onSelectPlaymatPattern = { pattern ->
                                onUpdateSettings { it.copy(playmatPatternOverride = pattern?.name) }
                            },
                            playmatPatternIntensity = appSettings.playmatPatternIntensity,
                            onPlaymatPatternIntensityChange = { intensity ->
                                onUpdateSettings {
                                    it.copy(playmatPatternIntensity = intensity.coerceIn(0.25f, 2.0f))
                                }
                            },
                            savedCustomThemes = appSettings.savedCustomThemes,
                            onSaveCustomThemeSlot = onSaveCustomThemeSlot,
                            onDeleteCustomThemeSlot = onDeleteCustomThemeSlot,
                            onSelectMenuTheme = { theme ->
                                onUpdateSettings { it.copy(appThemeId = theme.name) }
                            },
                            onSelectTabletopTheme = { theme ->
                                onUpdateSettings { it.copy(tabletopThemeId = theme.name) }
                            },
                            onUpdateCustomThemeColors = onUpdateCustomThemeColors,
                            onPickCustomPlaymatPhoto = onPickCustomPlaymatPhoto,
                            onClearCustomPlaymatPhoto = onClearCustomPlaymatPhoto,
                            onPlaymatDimAlphaChange = { alpha ->
                                onUpdateSettings { it.copy(playmatDimAlpha = alpha) }
                            }
                        )
                    }

                    // 5. Match & Tabletop Defaults
                    CollapsibleSettingsSection(
                        title = "Match & Tabletop Preferences",
                        summary = "${selectedDefaultFormat.shortLabel} • ${appSettings.defaultStartingLife} Life • ${appSettings.defaultSoloPodSize}P Pod",
                        icon = ArenaIcons.Swords,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        expanded = matchPrefsExpanded,
                        onToggle = { matchPrefsExpanded = !matchPrefsExpanded }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Default Deck Builder Format",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            var defaultFormatExpanded by remember { mutableStateOf(false) }
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { defaultFormatExpanded = true }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = selectedDefaultFormat.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Icon(
                                            imageVector = ArenaIcons.ChevronDown,
                                            contentDescription = "Select default deck format",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = defaultFormatExpanded,
                                    onDismissRequest = { defaultFormatExpanded = false }
                                ) {
                                    PlayFormat.entries.forEach { format ->
                                        val isChosen = format == selectedDefaultFormat
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = format.displayName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isChosen) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    }
                                                )
                                            },
                                            trailingIcon = if (isChosen) {
                                                {
                                                    Icon(
                                                        imageVector = ArenaIcons.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                            onClick = {
                                                onUpdateSettings {
                                                    it.copy(defaultDeckFormat = format.name)
                                                }
                                                defaultFormatExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Default Starting Life / Format",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            ArenaSegmentedSelector(
                                options = listOf("Commander • 40 Life", "Constructed • 20 Life"),
                                selectedIndex = if (appSettings.defaultStartingLife == 20) 1 else 0,
                                onSelect = { idx ->
                                    onUpdateSettings {
                                        it.copy(defaultStartingLife = if (idx == 1) 20 else 40)
                                    }
                                }
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Default Solo Goldfish Pod Size",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            ArenaSegmentedSelector(
                                options = listOf("1v1 (2P)", "3P Pod", "4P Pod"),
                                selectedIndex = (appSettings.defaultSoloPodSize - 2).coerceIn(0, 2),
                                onSelect = { idx ->
                                    onUpdateSettings {
                                        it.copy(defaultSoloPodSize = idx + 2)
                                    }
                                }
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingsToggleRow(
                            title = "Keep Screen Awake During Matches",
                            subtitle = "Prevent your screen from dimming or locking on the tabletop",
                            checked = appSettings.keepScreenOnTabletop,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(keepScreenOnTabletop = enabled) }
                            }
                        )

                        SettingsToggleRow(
                            title = "Show Live Action Ticker on Tabletop",
                            subtitle = "Display the latest game action on the center battle divider",
                            checked = appSettings.showActionTickerOnTabletop,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(showActionTickerOnTabletop = enabled) }
                            }
                        )

                        val settingsView = LocalView.current
                        val selectedRippleStyle = remember(appSettings.tapRippleStyle) {
                            TapRippleStyle.fromStoredName(appSettings.tapRippleStyle)
                        }

                        SettingsToggleRow(
                            title = "Haptic Touch Feedback",
                            subtitle = "Vibration confirmation on taps & incoming chat popups",
                            checked = appSettings.hapticFeedbackEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(hapticFeedbackEnabled = enabled) }
                                if (enabled) {
                                    performArenaClickHaptic(
                                        settingsView,
                                        strengthOverride = appSettings.hapticStrength
                                    )
                                }
                            }
                        )

                        AnimatedVisibility(visible = appSettings.hapticFeedbackEnabled) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 6.dp, end = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Haptic Strength",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${(appSettings.hapticStrength * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = appSettings.hapticStrength.coerceIn(0.15f, 1.0f),
                                    onValueChange = { strength ->
                                        onUpdateSettings { it.copy(hapticStrength = strength.coerceIn(0.15f, 1.0f)) }
                                    },
                                    onValueChangeFinished = {
                                        performArenaClickHaptic(
                                            settingsView,
                                            strengthOverride = appSettings.hapticStrength
                                        )
                                    },
                                    valueRange = 0.15f..1.0f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary,
                                        activeTrackColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        SettingsToggleRow(
                            title = "Visual Tap Ripple Flash",
                            subtitle = "Show an animated touch ripple wherever you tap",
                            checked = appSettings.tapFlashEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(tapFlashEnabled = enabled) }
                            }
                        )

                        AnimatedVisibility(visible = appSettings.tapFlashEnabled) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 6.dp, end = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Tap Ripple Intensity",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${(appSettings.tapRippleIntensity * 100f).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Slider(
                                        value = appSettings.tapRippleIntensity.coerceIn(0.20f, 1.50f),
                                        onValueChange = { intensity ->
                                            onUpdateSettings {
                                                it.copy(tapRippleIntensity = intensity.coerceIn(0.20f, 1.50f))
                                            }
                                        },
                                        valueRange = 0.20f..1.50f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = MaterialTheme.colorScheme.secondary,
                                            activeTrackColor = MaterialTheme.colorScheme.secondary
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Text(
                                    text = "Ripple Style",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(TapRippleStyle.entries, key = { it.name }) { style ->
                                        val isSelected = style == selectedRippleStyle
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                onUpdateSettings { it.copy(tapRippleStyle = style.name) }
                                            },
                                            label = {
                                                Text(
                                                    text = style.displayName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = appSettings.hapticFeedbackEnabled || appSettings.tapFlashEnabled
                        ) {
                            ArenaTouchFeedbackPreviewPad(
                                enableHapticFeedback = appSettings.hapticFeedbackEnabled,
                                hapticStrength = appSettings.hapticStrength,
                                enableVisualTapFlash = appSettings.tapFlashEnabled,
                                tapRippleIntensity = appSettings.tapRippleIntensity,
                                tapRippleStyle = selectedRippleStyle,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }

                    // 6. Storage & Cache Maintenance
                    CollapsibleSettingsSection(
                        title = "Storage & Cache",
                        summary = cacheStatusMessage ?: "Offline card image cache (up to 250 MB)",
                        icon = ArenaIcons.Trash,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        expanded = cacheExpanded,
                        onToggle = { cacheExpanded = !cacheExpanded }
                    ) {
                        Text(
                            text = "Card images are cached offline (up to 250 MB) for fast loading during matches.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { showClearCacheConfirm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Trash,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Clear Card Image Cache",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!cacheStatusMessage.isNullOrBlank()) {
                            Text(
                                text = cacheStatusMessage!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    OutlinedButton(onClick = { showReport = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(ArenaIcons.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Report a bug")
                    }

                    // 7. About, Privacy & Open-Source Licenses
                    val editionLabel = if (BuildConfig.ADS_ENABLED) {
                        "Play Store Edition"
                    } else {
                        "GitHub Edition (Ad-Free)"
                    }
                    CollapsibleSettingsSection(
                        title = "About, Privacy & Licenses",
                        summary = "v${BuildConfig.VERSION_NAME} • $editionLabel",
                        icon = ArenaIcons.Shield,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        expanded = legalExpanded,
                        onToggle = { legalExpanded = !legalExpanded }
                    ) {
                        Text(
                            text = "OmniSlate v${BuildConfig.VERSION_NAME} ($editionLabel). Copyright (c) 2026 Pete-19. All Rights Reserved.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenHelpGuide,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Help,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Controls & Help",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = onReplayIntro,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Play,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Replay Quick Tour",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showLicensesDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    text = "Open-Source Licenses",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        uriHandler.openUri(
                                            "https://github.com/Pete-19/OmniSlate/blob/master/PRIVACY.md"
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Link,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Privacy Policy",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        OmniSlateAdPrivacySettingsRow()
                    }
                }
            }
        }
    }

    if (showLicensesDialog) {
        OpenSourceLicensesDialog(onDismiss = { showLicensesDialog = false })
    }

    if (showReport) BugReportDialog { showReport = false }

    if (showClearCacheConfirm) {
        AlertDialog(
            onDismissRequest = { showClearCacheConfirm = false },
            title = {
                Text(
                    text = "Clear Card Image Cache?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Stop any deck download and remove cached card art? Card images will need to be re-downloaded when viewed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearCacheConfirm = false
                        onClearImageCache { msg -> cacheStatusMessage = msg }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Clear Cache", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CollapsibleSettingsSection(
    title: String,
    summary: String,
    icon: ImageVector,
    iconTint: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = iconTint.copy(alpha = 0.14f),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) ArenaIcons.ChevronUp else ArenaIcons.ChevronDown,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = if (expanded) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    content()
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
