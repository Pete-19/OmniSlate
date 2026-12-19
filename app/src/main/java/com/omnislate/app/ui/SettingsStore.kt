package com.omnislate.app.ui

import android.app.Application
import android.content.SharedPreferences
import android.net.Uri
import com.omnislate.app.data.persistence.MatchPersistenceRepository
import com.omnislate.app.domain.deck.PlayFormat
import com.omnislate.app.ui.theme.AppThemeId
import com.omnislate.app.ui.theme.CardSleeveId
import com.omnislate.app.ui.theme.CustomThemeEditorTarget
import com.omnislate.app.ui.theme.CustomThemePaletteConfig
import com.omnislate.app.ui.theme.PlaymatPattern
import com.omnislate.app.ui.theme.SavedCustomThemeSlot
import com.omnislate.app.ui.theme.TabletopThemeId
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer

internal class SettingsStore(
    private val application: Application,
    private val scope: CoroutineScope,
    private val appPrefs: SharedPreferences,
    private val onStartingLifeChanged: (Int) -> Unit
) {
    private fun decodeSavedThemeSlots(rawJson: String?): List<SavedCustomThemeSlot> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            MatchPersistenceRepository.defaultJson.decodeFromString(
                ListSerializer(SavedCustomThemeSlot.serializer()),
                rawJson
            )
        }.getOrDefault(emptyList())
    }

    private val _appSettings = MutableStateFlow(
        AppSettings(
            defaultStartingLife = appPrefs.getInt("default_starting_life", 40).let { if (it == 20) 20 else 40 },
            defaultSoloPodSize = appPrefs.getInt("default_solo_pod_size", 2).coerceIn(2, 4),
            defaultDeckFormat = PlayFormat.fromStoredName(
                appPrefs.getString("default_deck_format", PlayFormat.COMMANDER.name)
            ).name,
            keepScreenOnTabletop = appPrefs.getBoolean("keep_screen_on_tabletop", true),
            hapticFeedbackEnabled = appPrefs.getBoolean("haptic_feedback_enabled", true),
            hapticStrength = appPrefs.getFloat("haptic_strength", 0.65f).coerceIn(0.15f, 1.0f),
            tapFlashEnabled = appPrefs.getBoolean("tap_flash_enabled", true),
            tapRippleIntensity = appPrefs.getFloat("tap_ripple_intensity", 0.75f).coerceIn(0.20f, 1.50f),
            tapRippleStyle = TapRippleStyle.fromStoredName(
                appPrefs.getString("tap_ripple_style", TapRippleStyle.GLOW_RING.name)
            ).name,
            showActionTickerOnTabletop = appPrefs.getBoolean("show_action_ticker", true),
            appThemeId = AppThemeId.fromStoredName(
                appPrefs.getString("app_theme_id", AppThemeId.ARENA_GOLD.name)
            ).name,
            tabletopThemeId = run {
                val stored = appPrefs.getString("tabletop_theme_id", null)
                val migrated = appPrefs.getBoolean("migrated_default_commander_backdrop_v1", false)
                if (!migrated && (stored.isNullOrBlank() || stored == TabletopThemeId.FOLLOW_MENU.name)) {
                    appPrefs.edit()
                        .putString("tabletop_theme_id", TabletopThemeId.COMMANDER_ART.name)
                        .putBoolean("migrated_default_commander_backdrop_v1", true)
                        .apply()
                    TabletopThemeId.COMMANDER_ART.name
                } else {
                    if (!migrated) {
                        appPrefs.edit()
                            .putBoolean("migrated_default_commander_backdrop_v1", true)
                            .apply()
                    }
                    TabletopThemeId.fromStoredName(stored).name
                }
            },
            customPlaymatPath = appPrefs.getString("custom_playmat_path", null)
                ?.takeIf { path -> File(path).exists() },
            playmatDimAlpha = appPrefs.getFloat("playmat_dim_alpha", 0.62f).coerceIn(0.25f, 0.88f),
            customMenuPrimaryHex = appPrefs.getLong("custom_menu_primary_hex", 0xFFF5B041L),
            customMenuSecondaryHex = appPrefs.getLong("custom_menu_secondary_hex", 0xFF38BDF8L),
            customMenuBackgroundHex = appPrefs.getLong("custom_menu_bg_hex", 0xFF0B0F17L),
            customTabletopBgHex = appPrefs.getLong("custom_tabletop_bg_hex", 0xFF102A22L),
            customTabletopAccentHex = appPrefs.getLong("custom_tabletop_accent_hex", 0xFFF5B041L),
            customTabletopSecondaryHex = appPrefs.getLong("custom_tabletop_secondary_hex", 0xFF38BDF8L),
            useCustomColorsOnImagePlaymat = appPrefs.getBoolean("custom_colors_on_image_playmat", false),
            playmatPatternOverride = PlaymatPattern.fromNullableStoredName(
                appPrefs.getString("playmat_pattern_override", null)
            )?.name,
            playmatPatternIntensity = appPrefs.getFloat("playmat_pattern_intensity", 1.0f).coerceIn(0.25f, 2.0f),
            cardSleeveId = CardSleeveId.fromStoredName(
                appPrefs.getString("card_sleeve_id", CardSleeveId.CLASSIC_ARCANE.name)
            ).name,
            savedCustomThemes = decodeSavedThemeSlots(
                appPrefs.getString("saved_custom_theme_slots", null)
            ),
            hasSeenIntroGuide = appPrefs.getBoolean("has_seen_intro_guide", false),
            hasDismissedGettingStarted = appPrefs.getBoolean("has_dismissed_getting_started", false),
            hasCompletedPractice = appPrefs.getBoolean("has_completed_practice", false),
            hasStartedFirstMatch = appPrefs.getBoolean("has_started_first_match", false),
            hasDismissedTabletopTip = appPrefs.getBoolean("has_dismissed_tabletop_tip", false)
        )
    )
    val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()

    fun updateAppSettings(transform: (AppSettings) -> AppSettings) {
        val previous = _appSettings.value
        val updated = transform(previous).let { s ->
            s.copy(
                hapticStrength = s.hapticStrength.coerceIn(0.15f, 1.0f),
                tapRippleIntensity = s.tapRippleIntensity.coerceIn(0.20f, 1.50f),
                tapRippleStyle = TapRippleStyle.fromStoredName(s.tapRippleStyle).name,
                playmatDimAlpha = s.playmatDimAlpha.coerceIn(0.25f, 0.88f),
                savedCustomThemes = s.savedCustomThemes.take(8)
            )
        }
        _appSettings.value = updated
        val serializedSlots = runCatching {
            MatchPersistenceRepository.defaultJson.encodeToString(
                ListSerializer(SavedCustomThemeSlot.serializer()),
                updated.savedCustomThemes
            )
        }.getOrNull()
        appPrefs.edit()
            .putInt("default_starting_life", updated.defaultStartingLife)
            .putInt("default_solo_pod_size", updated.defaultSoloPodSize)
            .putString("default_deck_format", updated.defaultDeckFormat)
            .putBoolean("keep_screen_on_tabletop", updated.keepScreenOnTabletop)
            .putBoolean("haptic_feedback_enabled", updated.hapticFeedbackEnabled)
            .putFloat("haptic_strength", updated.hapticStrength)
            .putBoolean("tap_flash_enabled", updated.tapFlashEnabled)
            .putFloat("tap_ripple_intensity", updated.tapRippleIntensity)
            .putString("tap_ripple_style", updated.tapRippleStyle)
            .putBoolean("show_action_ticker", updated.showActionTickerOnTabletop)
            .putString("app_theme_id", updated.appThemeId)
            .putString("tabletop_theme_id", updated.tabletopThemeId)
            .putString("custom_playmat_path", updated.customPlaymatPath)
            .putFloat("playmat_dim_alpha", updated.playmatDimAlpha)
            .putLong("custom_menu_primary_hex", updated.customMenuPrimaryHex)
            .putLong("custom_menu_secondary_hex", updated.customMenuSecondaryHex)
            .putLong("custom_menu_bg_hex", updated.customMenuBackgroundHex)
            .putLong("custom_tabletop_bg_hex", updated.customTabletopBgHex)
            .putLong("custom_tabletop_accent_hex", updated.customTabletopAccentHex)
            .putLong("custom_tabletop_secondary_hex", updated.customTabletopSecondaryHex)
            .putBoolean("custom_colors_on_image_playmat", updated.useCustomColorsOnImagePlaymat)
            .putString("playmat_pattern_override", updated.playmatPatternOverride)
            .putFloat("playmat_pattern_intensity", updated.playmatPatternIntensity.coerceIn(0.25f, 2.0f))
            .putString("card_sleeve_id", updated.cardSleeveId)
            .putString("saved_custom_theme_slots", serializedSlots)
            .putBoolean("has_seen_intro_guide", updated.hasSeenIntroGuide)
            .putBoolean("has_dismissed_getting_started", updated.hasDismissedGettingStarted)
            .putBoolean("has_completed_practice", updated.hasCompletedPractice)
            .putBoolean("has_started_first_match", updated.hasStartedFirstMatch)
            .putBoolean("has_dismissed_tabletop_tip", updated.hasDismissedTabletopTip)
            .apply()
        if (previous.defaultStartingLife != updated.defaultStartingLife) {
            onStartingLifeChanged(updated.defaultStartingLife)
        }
    }

    fun applyCustomThemeColors(
        target: CustomThemeEditorTarget,
        config: CustomThemePaletteConfig
    ) {
        updateAppSettings { current ->
            current.copy(
                appThemeId = if (target == CustomThemeEditorTarget.MENU) {
                    AppThemeId.CUSTOM.name
                } else {
                    current.appThemeId
                },
                tabletopThemeId = when (target) {
                    CustomThemeEditorTarget.PLAYMAT -> TabletopThemeId.CUSTOM_COLOR.name
                    CustomThemeEditorTarget.COMMANDER_BACKDROP -> TabletopThemeId.COMMANDER_ART.name
                    CustomThemeEditorTarget.MENU -> current.tabletopThemeId
                },
                customMenuPrimaryHex = config.menuPrimaryHex,
                customMenuSecondaryHex = config.menuSecondaryHex,
                customMenuBackgroundHex = config.menuBackgroundHex,
                customTabletopBgHex = config.tabletopBgHex,
                customTabletopAccentHex = config.tabletopAccentHex,
                customTabletopSecondaryHex = config.tabletopSecondaryHex,
                useCustomColorsOnImagePlaymat = config.useCustomColorsOnImagePlaymat,
                playmatPatternOverride = config.playmatPatternOverride,
                playmatPatternIntensity = config.playmatPatternIntensity.coerceIn(0.25f, 2.0f)
            )
        }
    }

    fun saveCustomThemeSlot(name: String, config: CustomThemePaletteConfig) {
        val cleanName = name.trim().take(24)
        if (cleanName.isEmpty()) return
        updateAppSettings { current ->
            val existingIdx = current.savedCustomThemes.indexOfFirst {
                it.name.equals(cleanName, ignoreCase = true)
            }
            val updatedList = current.savedCustomThemes.toMutableList()
            if (existingIdx >= 0) {
                updatedList[existingIdx] = updatedList[existingIdx].copy(
                    name = cleanName,
                    config = config
                )
            } else {
                updatedList.add(
                    SavedCustomThemeSlot(
                        id = UUID.randomUUID().toString().take(8),
                        name = cleanName,
                        config = config
                    )
                )
            }
            current.copy(savedCustomThemes = updatedList.take(8))
        }
    }

    fun deleteCustomThemeSlot(slotId: String) {
        updateAppSettings { current ->
            current.copy(
                savedCustomThemes = current.savedCustomThemes.filterNot { it.id == slotId }
            )
        }
    }

    fun importCustomPlaymatFromUri(uri: Uri, onDone: (String) -> Unit = {}) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val app = application
                    val playmatDir = File(app.filesDir, "playmats").apply { mkdirs() }
                    playmatDir.listFiles()?.forEach { it.delete() }
                    val destFile = File(playmatDir, "custom_playmat_${System.currentTimeMillis()}.img")
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    } ?: error("Unable to open selected image.")
                    destFile.absolutePath
                }
            }
            result.onSuccess { savedPath ->
                updateAppSettings {
                    it.copy(
                        tabletopThemeId = TabletopThemeId.CUSTOM_IMAGE.name,
                        customPlaymatPath = savedPath
                    )
                }
                onDone("Custom playmat applied.")
            }.onFailure { err ->
                onDone("Could not import image: ${err.message ?: "unknown error"}")
            }
        }
    }

    fun clearCustomPlaymat(onDone: (String) -> Unit = {}) {
        scope.launch {
            withContext(Dispatchers.IO) {
                val playmatDir = File(application.filesDir, "playmats")
                playmatDir.listFiles()?.forEach { it.delete() }
            }
            updateAppSettings {
                it.copy(
                    customPlaymatPath = null,
                    tabletopThemeId = if (it.tabletopThemeId == TabletopThemeId.CUSTOM_IMAGE.name) {
                        TabletopThemeId.COMMANDER_ART.name
                    } else {
                        it.tabletopThemeId
                    }
                )
            }
            onDone("Custom playmat cleared.")
        }
    }
}
