package com.omnislate.app.ui

import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.domain.deck.PlayFormat
import com.omnislate.app.ui.theme.AppThemeId
import com.omnislate.app.ui.theme.CardSleeveId
import com.omnislate.app.ui.theme.CustomThemePaletteConfig
import com.omnislate.app.ui.theme.SavedCustomThemeSlot
import com.omnislate.app.ui.theme.TabletopThemeId

data class AppSettings(
    val defaultStartingLife: Int = 40,
    val defaultSoloPodSize: Int = 2,
    val defaultDeckFormat: String = PlayFormat.COMMANDER.name,
    val keepScreenOnTabletop: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val hapticStrength: Float = 0.65f,
    val tapFlashEnabled: Boolean = true,
    val tapRippleIntensity: Float = 0.75f,
    val tapRippleStyle: String = TapRippleStyle.GLOW_RING.name,
    val showActionTickerOnTabletop: Boolean = true,
    val appThemeId: String = AppThemeId.ARENA_GOLD.name,
    val tabletopThemeId: String = TabletopThemeId.COMMANDER_ART.name,
    val customPlaymatPath: String? = null,
    val playmatDimAlpha: Float = 0.62f,
    val customMenuPrimaryHex: Long = 0xFFF5B041L,
    val customMenuSecondaryHex: Long = 0xFF38BDF8L,
    val customMenuBackgroundHex: Long = 0xFF0B0F17L,
    val customTabletopBgHex: Long = 0xFF102A22L,
    val customTabletopAccentHex: Long = 0xFFF5B041L,
    val customTabletopSecondaryHex: Long = 0xFF38BDF8L,
    val useCustomColorsOnImagePlaymat: Boolean = false,
    val playmatPatternOverride: String? = null,
    val playmatPatternIntensity: Float = 1.0f,
    val cardSleeveId: String = CardSleeveId.CLASSIC_ARCANE.name,
    val savedCustomThemes: List<SavedCustomThemeSlot> = emptyList(),
    val hasSeenIntroGuide: Boolean = false,
    val hasDismissedGettingStarted: Boolean = false,
    val hasCompletedPractice: Boolean = false,
    val hasStartedFirstMatch: Boolean = false,
    val hasDismissedTabletopTip: Boolean = false
) {
    fun toCustomThemePaletteConfig(): CustomThemePaletteConfig = CustomThemePaletteConfig(
        menuPrimaryHex = customMenuPrimaryHex,
        menuSecondaryHex = customMenuSecondaryHex,
        menuBackgroundHex = customMenuBackgroundHex,
        tabletopBgHex = customTabletopBgHex,
        tabletopAccentHex = customTabletopAccentHex,
        tabletopSecondaryHex = customTabletopSecondaryHex,
        useCustomColorsOnImagePlaymat = useCustomColorsOnImagePlaymat,
        playmatPatternOverride = playmatPatternOverride,
        playmatPatternIntensity = playmatPatternIntensity
    )
}

data class EffectiveThemeState(
    val menuThemeId: AppThemeId,
    val tabletopThemeId: TabletopThemeId,
    val cardSleeveId: CardSleeveId,
    val customColors: CustomThemePaletteConfig,
    val activeDeckProfileName: String? = null
)

fun resolveEffectiveThemeState(
    appSettings: AppSettings,
    activeDeck: SavedDeck?
): EffectiveThemeState {
    val menuTheme = AppThemeId.fromStoredName(appSettings.appThemeId)
    val baseConfig = appSettings.toCustomThemePaletteConfig()
    if (activeDeck == null || !activeDeck.hasCustomThemeProfile) {
        return EffectiveThemeState(
            menuThemeId = menuTheme,
            tabletopThemeId = TabletopThemeId.fromStoredName(appSettings.tabletopThemeId),
            cardSleeveId = CardSleeveId.fromStoredName(appSettings.cardSleeveId),
            customColors = baseConfig,
            activeDeckProfileName = null
        )
    }

    val matchedSlot = activeDeck.preferredCustomThemeSlotId?.let { slotId ->
        appSettings.savedCustomThemes.firstOrNull { it.id == slotId }
    }
    val resolvedTabletop = activeDeck.preferredTabletopThemeId
        ?.takeIf { it.isNotBlank() }
        ?.let { TabletopThemeId.fromStoredName(it) }
        ?: if (matchedSlot != null) {
            TabletopThemeId.CUSTOM_COLOR
        } else {
            TabletopThemeId.fromStoredName(appSettings.tabletopThemeId)
        }
    val resolvedSleeve = CardSleeveId.fromNullableStoredName(activeDeck.preferredCardSleeveId)
        ?: CardSleeveId.fromStoredName(appSettings.cardSleeveId)
    val resolvedPattern = activeDeck.preferredPlaymatPattern
        ?.takeIf { it.isNotBlank() }
        ?: matchedSlot?.config?.playmatPatternOverride
        ?: baseConfig.playmatPatternOverride

    val resolvedColors = if (matchedSlot != null) {
        baseConfig.copy(
            tabletopBgHex = matchedSlot.config.tabletopBgHex,
            tabletopAccentHex = matchedSlot.config.tabletopAccentHex,
            tabletopSecondaryHex = matchedSlot.config.tabletopSecondaryHex,
            useCustomColorsOnImagePlaymat = if (resolvedTabletop.usesImageBackdrop) {
                true
            } else {
                matchedSlot.config.useCustomColorsOnImagePlaymat
            },
            playmatPatternOverride = resolvedPattern
        )
    } else {
        baseConfig.copy(playmatPatternOverride = resolvedPattern)
    }

    return EffectiveThemeState(
        menuThemeId = menuTheme,
        tabletopThemeId = resolvedTabletop,
        cardSleeveId = resolvedSleeve,
        customColors = resolvedColors,
        activeDeckProfileName = activeDeck.name
    )
}
