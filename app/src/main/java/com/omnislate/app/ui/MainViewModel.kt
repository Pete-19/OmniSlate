package com.omnislate.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.omnislate.app.data.local.ArenaDatabase
import com.omnislate.app.data.local.CardDao
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.data.network.FriendOnlineStatus
import com.omnislate.app.data.network.IncomingGuestSeatResolution
import com.omnislate.app.data.network.IncomingMatchInvite
import com.omnislate.app.data.network.LobbyRoomState
import com.omnislate.app.data.network.LocalSeatResolution
import com.omnislate.app.data.network.MatchResumeCoordinator
import com.omnislate.app.data.network.MultiplayerRole
import com.omnislate.app.data.network.NetworkEnvelope
import com.omnislate.app.data.network.PeerSeatState
import com.omnislate.app.data.network.PeerSeatStatus
import com.omnislate.app.data.network.PublicDeckSummary
import com.omnislate.app.data.network.ResumeSeatVerification
import com.omnislate.app.data.network.RoomChatMessage
import com.omnislate.app.data.network.RoomPhase
import com.omnislate.app.data.network.RoomSeatInfo
import com.omnislate.app.data.network.SmartResumeLocalAction
import com.omnislate.app.data.network.StartingPlayerRule
import com.omnislate.app.data.network.WebRtcMultiplayerManager
import com.omnislate.app.data.persistence.FriendRelationStatus
import com.omnislate.app.data.persistence.FriendsRepository
import com.omnislate.app.data.persistence.LocalFriendProfile
import com.omnislate.app.data.persistence.BackupFolderInfo
import com.omnislate.app.data.persistence.MatchPersistenceRepository
import com.omnislate.app.data.persistence.MatchSummary
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.data.persistence.SavedFriend
import com.omnislate.app.data.persistence.UserDeckBackupManager
import com.omnislate.app.data.remote.CardPrintingOption
import com.omnislate.app.data.remote.LoadedPreconDeck
import com.omnislate.app.data.remote.MtgjsonPreconRepository
import com.omnislate.app.data.remote.PreconDeckSummary
import com.omnislate.app.data.remote.ScryfallBulkDataDto
import com.omnislate.app.data.remote.ScryfallOracleSyncer
import com.omnislate.app.data.remote.SyncProgress
import com.omnislate.app.domain.deck.CardSearchFilter
import com.omnislate.app.domain.deck.DeckEditorEntry
import com.omnislate.app.domain.deck.DeckExportFormat
import com.omnislate.app.domain.deck.DeckParseResult
import com.omnislate.app.domain.deck.DeckParser
import com.omnislate.app.domain.deck.DeckSerializer
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.domain.deck.OracleSqlQueryBuilder
import com.omnislate.app.domain.deck.PlayFormat
import com.omnislate.app.game.model.BattlefieldRow
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameLogEntry
import com.omnislate.app.game.model.GameReducer
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.LinkedCardPartDto
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.theme.AppThemeId
import com.omnislate.app.ui.theme.CardSleeveId
import com.omnislate.app.ui.theme.CustomThemeEditorTarget
import com.omnislate.app.ui.theme.CustomThemePaletteConfig
import com.omnislate.app.ui.theme.PlaymatPattern
import com.omnislate.app.ui.theme.SavedCustomThemeSlot
import com.omnislate.app.ui.theme.TabletopThemeId
import kotlinx.serialization.builtins.ListSerializer
import java.io.File
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

enum class AppDestination {
    HOME,
    TABLETOP,
    ORACLE_TOOLS,
    MULTIPLAYER_LOBBY,
    GAME_ROOM
}

data class CoverCardOption(
    val name: String,
    val imageUri: String,
    val subtitle: String
)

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

@OptIn(FlowPreview::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database: ArenaDatabase = ArenaDatabase.getInstance(application)
    private val cardDao: CardDao = database.cardDao()
    private val oracleSyncer: ScryfallOracleSyncer = ScryfallOracleSyncer(cardDao)
    private val deckParser: DeckParser = DeckParser(cardDao)
    private val persistenceRepository: MatchPersistenceRepository =
        MatchPersistenceRepository(application.filesDir)
    private val userDeckBackupManager: UserDeckBackupManager =
        UserDeckBackupManager(application, application.filesDir)
    private val friendsRepository: FriendsRepository =
        FriendsRepository(application.filesDir)
    private val preconRepository: MtgjsonPreconRepository =
        MtgjsonPreconRepository(application.filesDir, application.cacheDir)
    private val httpClient: HttpClient = HttpClient(OkHttp)
    private val appPrefs = application.getSharedPreferences(
        "omnislate_app_settings",
        android.content.Context.MODE_PRIVATE
    )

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
            hasStartedFirstMatch = appPrefs.getBoolean("has_started_first_match", false),
            hasDismissedTabletopTip = appPrefs.getBoolean("has_dismissed_tabletop_tip", false)
        )
    )
    val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()

    fun updateAppSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_appSettings.value).let { s ->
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
            .putBoolean("has_started_first_match", updated.hasStartedFirstMatch)
            .putBoolean("has_dismissed_tabletop_tip", updated.hasDismissedTabletopTip)
            .apply()
        _lobbyStartingLife.value = updated.defaultStartingLife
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

    fun selectTabletopThemeFromMatch(theme: TabletopThemeId) {
        val activeDeck = currentActiveSavedDeck()
        if (activeDeck != null && activeDeck.hasCustomThemeProfile && activeDeck.preferredTabletopThemeId != null) {
            updateSavedDeckThemeProfile(
                deckId = activeDeck.deckId,
                preferredTabletopThemeId = theme.name,
                preferredPlaymatPattern = activeDeck.preferredPlaymatPattern,
                preferredCardSleeveId = activeDeck.preferredCardSleeveId,
                preferredCustomThemeSlotId = activeDeck.preferredCustomThemeSlotId
            )
        } else {
            updateAppSettings { it.copy(tabletopThemeId = theme.name) }
        }
    }

    fun selectPlaymatPatternFromMatch(pattern: PlaymatPattern?) {
        val activeDeck = currentActiveSavedDeck()
        if (activeDeck != null && activeDeck.hasCustomThemeProfile && activeDeck.preferredPlaymatPattern != null) {
            updateSavedDeckThemeProfile(
                deckId = activeDeck.deckId,
                preferredTabletopThemeId = activeDeck.preferredTabletopThemeId,
                preferredPlaymatPattern = pattern?.name,
                preferredCardSleeveId = activeDeck.preferredCardSleeveId,
                preferredCustomThemeSlotId = activeDeck.preferredCustomThemeSlotId
            )
        } else {
            updateAppSettings { it.copy(playmatPatternOverride = pattern?.name) }
        }
    }

    fun selectCardSleeveFromMatch(sleeve: CardSleeveId) {
        val activeDeck = currentActiveSavedDeck()
        if (activeDeck != null && activeDeck.hasCustomThemeProfile && activeDeck.preferredCardSleeveId != null) {
            updateSavedDeckThemeProfile(
                deckId = activeDeck.deckId,
                preferredTabletopThemeId = activeDeck.preferredTabletopThemeId,
                preferredPlaymatPattern = activeDeck.preferredPlaymatPattern,
                preferredCardSleeveId = sleeve.name,
                preferredCustomThemeSlotId = activeDeck.preferredCustomThemeSlotId
            )
        } else {
            updateAppSettings { it.copy(cardSleeveId = sleeve.name) }
        }
    }

    fun applyCustomThemeColorsFromMatch(
        target: CustomThemeEditorTarget,
        config: CustomThemePaletteConfig
    ) {
        applyCustomThemeColors(target, config)
        val activeDeck = currentActiveSavedDeck()
        if (activeDeck != null && activeDeck.hasCustomThemeProfile && target != CustomThemeEditorTarget.MENU) {
            val newThemeName = if (target == CustomThemeEditorTarget.PLAYMAT) {
                TabletopThemeId.CUSTOM_COLOR.name
            } else {
                TabletopThemeId.COMMANDER_ART.name
            }
            updateSavedDeckThemeProfile(
                deckId = activeDeck.deckId,
                preferredTabletopThemeId = if (activeDeck.preferredTabletopThemeId != null) newThemeName else null,
                preferredPlaymatPattern = if (activeDeck.preferredPlaymatPattern != null) config.playmatPatternOverride else null,
                preferredCardSleeveId = activeDeck.preferredCardSleeveId,
                preferredCustomThemeSlotId = null
            )
        }
    }

    private fun currentActiveSavedDeck(): SavedDeck? {
        val activeName = _deckNameInput.value.trim()
        if (activeName.isEmpty()) return null
        return _savedDecks.value.firstOrNull { it.name.equals(activeName, ignoreCase = true) }
    }

    fun importCustomPlaymatFromUri(uri: Uri, onDone: (String) -> Unit = {}) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val app = getApplication<Application>()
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
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val playmatDir = File(getApplication<Application>().filesDir, "playmats")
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

    fun clearCardImageCache(onDone: (String) -> Unit) {
        viewModelScope.launch {
            val message = withContext(Dispatchers.IO) {
                val cacheDir = getApplication<Application>().cacheDir.resolve("scryfall_card_image_cache")
                if (!cacheDir.exists()) {
                    return@withContext "Image cache is already empty."
                }
                val bytesBefore = cacheDir.walkTopDown()
                    .filter { it.isFile }
                    .sumOf { it.length() }
                cacheDir.deleteRecursively()
                val mb = bytesBefore / (1024.0 * 1024.0)
                if (bytesBefore > 0L) {
                    String.format(java.util.Locale.US, "Cleared %.1f MB of cached card art.", mb)
                } else {
                    "Image cache cleared."
                }
            }
            onDone(message)
        }
    }

    private val pendingGuestJoinActions = ConcurrentHashMap<String, GameAction.JoinSeat>()
    private val guestRoomDecks = ConcurrentHashMap<String, List<CardInstance>>()
    private val guestRoomSeatMeta = ConcurrentHashMap<String, RoomSeatInfo>()
    private val resumeSeatVerifications = ConcurrentHashMap<String, ResumeSeatVerification>()
    private val resumeSeatReportedMeta = ConcurrentHashMap<String, Triple<Long?, Int?, Long?>>()
    private var resumeConflictMessage: String? = null
    private var activeResumeTargetMatchId: String? = null
    private var sentResumeHandshakeForRoomId: String? = null

    private val _pendingResumeSeatSelectionMatch = MutableStateFlow<MatchState?>(null)
    val pendingResumeSeatSelectionMatch: StateFlow<MatchState?> = _pendingResumeSeatSelectionMatch.asStateFlow()

    // Low-latency sync bookkeeping:
    // - Guest tracks in-flight local actions to prevent optimistic rubber-banding on rapid taps
    // - Host tracks latest acked clientActionId per seat and debounces SQLite writes after broadcasts
    private val pendingGuestActions = ArrayDeque<Pair<String, GameAction>>()
    private var guestAuthoritativeState: MatchState? = null
    private val hostLastAckedClientActionIds = ConcurrentHashMap<String, String>()
    private val hostProcessedClientActionIds = LinkedHashSet<String>()
    private var debouncedSaveJob: Job? = null
    private var debouncedSaveMatchId: String? = null

    // Seats (in the currently hosted match) whose library already holds the Guest's real deck,
    // so repeated JoinSeat packets never reshuffle / redeal that Guest's cards.
    private val seatsWithRealDeck = mutableSetOf<String>()

    private val _savedFriends = MutableStateFlow<List<SavedFriend>>(emptyList())
    val savedFriends: StateFlow<List<SavedFriend>> = _savedFriends.asStateFlow()

    private val _lobbyRoomState = MutableStateFlow<LobbyRoomState?>(null)
    val lobbyRoomState: StateFlow<LobbyRoomState?> = _lobbyRoomState.asStateFlow()

    private val _soloChatMessages = MutableStateFlow<List<RoomChatMessage>>(emptyList())
    val matchChatMessages: StateFlow<List<RoomChatMessage>> = combine(
        _lobbyRoomState,
        _soloChatMessages
    ) { room, soloMsgs ->
        room?.chatLog ?: soloMsgs
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isLocalGuestReady = MutableStateFlow(false)
    val isLocalGuestReady: StateFlow<Boolean> = _isLocalGuestReady.asStateFlow()

    private val _localPublicDeckSummary = MutableStateFlow<PublicDeckSummary?>(null)
    val localPublicDeckSummary: StateFlow<PublicDeckSummary?> = _localPublicDeckSummary.asStateFlow()

    private val _sessionSideboardEntries = MutableStateFlow<List<DeckEditorEntry>>(emptyList())
    val sessionSideboardEntries: StateFlow<List<DeckEditorEntry>> = _sessionSideboardEntries.asStateFlow()

    private val _hasSessionSideboardSwaps = MutableStateFlow(false)
    val hasSessionSideboardSwaps: StateFlow<Boolean> = _hasSessionSideboardSwaps.asStateFlow()

    private val _incomingRoomMessagePopup = MutableStateFlow<RoomChatMessage?>(null)
    val incomingRoomMessagePopup: StateFlow<RoomChatMessage?> = _incomingRoomMessagePopup.asStateFlow()
    private val seenRoomMessageIds = mutableSetOf<String>()
    private var roomMessagePopupDismissJob: Job? = null

    private val _matchElapsedSeconds = MutableStateFlow(0L)
    val matchElapsedSeconds: StateFlow<Long> = _matchElapsedSeconds.asStateFlow()
    private var lastSyncedMatchIdForClock: String? = null

    private var hostHighRollResult: Int? = null
    private var returnToRoomFromDeckBuilder: Boolean = false
    private var roomEverHadConnectedGuests: Boolean = false

    fun dismissIncomingRoomMessagePopup() {
        roomMessagePopupDismissJob?.cancel()
        _incomingRoomMessagePopup.value = null
    }

    private fun triggerIncomingRoomMessagePopup(message: RoomChatMessage) {
        _incomingRoomMessagePopup.value = message
        roomMessagePopupDismissJob?.cancel()
        roomMessagePopupDismissJob = viewModelScope.launch {
            delay(4_500L)
            if (_incomingRoomMessagePopup.value?.id == message.id) {
                _incomingRoomMessagePopup.value = null
            }
        }
    }

    private val multiplayerManager: WebRtcMultiplayerManager = WebRtcMultiplayerManager(
        context = application,
        onFriendDiscoveredOrUpdated = { friendCode, displayName, lanIp ->
            viewModelScope.launch {
                _savedFriends.value = friendsRepository.updateExistingFriendProfile(
                    friendCode = friendCode,
                    displayName = displayName,
                    lastKnownLanIp = lanIp
                )
            }
        },
        onFriendRequestReceived = { friendCode, displayName, lanIp ->
            viewModelScope.launch {
                val (updated, autoAccepted) = friendsRepository.receiveIncomingFriendRequest(
                    friendCode = friendCode,
                    displayName = displayName,
                    lastKnownLanIp = lanIp
                )
                _savedFriends.value = updated
                if (autoAccepted) {
                    multiplayerManager.sendFriendAccept(friendCode)
                }
            }
        },
        onFriendRequestAccepted = { friendCode, displayName, lanIp ->
            viewModelScope.launch {
                _savedFriends.value = friendsRepository.confirmFriend(
                    friendCode = friendCode,
                    displayName = displayName,
                    lastKnownLanIp = lanIp
                )
            }
        },
        onFriendRequestDenied = { friendCode ->
            viewModelScope.launch {
                _savedFriends.value = friendsRepository.removeFriend(friendCode)
            }
        },
        onHostReceivedActionRequest = { senderPlayerId, action, clientActionId ->
            handleIncomingGuestActionOnHost(senderPlayerId, action, clientActionId)
        },
        onHostReceivedUndoRequest = { senderPlayerId ->
            viewModelScope.launch {
                performHostUndo(requestedByPlayerId = senderPlayerId)
            }
        },
        onHostReceivedGuestRoomUpdate = { senderPlayerId, senderFriendCode, update ->
            handleIncomingGuestRoomUpdateOnHost(senderPlayerId, senderFriendCode, update)
        },
        onHostPeerConnected = { seatId ->
            viewModelScope.launch {
                roomEverHadConnectedGuests = true
                val active = _activeMatchState.value
                if (multiplayerManager.role.value == MultiplayerRole.HOST) {
                    if (active != null && _lobbyRoomState.value?.phase == RoomPhase.IN_MATCH) {
                        val target = seatId.takeIf { it != localSeatPlayerId.value }
                        multiplayerManager.broadcastStateSnapshot(
                            matchState = active,
                            lastAckedClientActionIds = hostLastAckedClientActionIds.toMap(),
                            targetSeatIdOnly = target,
                            undoDepth = currentUndoDepth()
                        )
                    } else {
                        rebuildAndBroadcastHostRoomState()
                        if (_currentDestination.value == AppDestination.MULTIPLAYER_LOBBY) {
                            _currentDestination.value = AppDestination.GAME_ROOM
                        }
                    }
                }
            }
        },
        onGuestReceivedStateSnapshot = { snapshot, lastAckedClientActionIds, undoDepth, clearPendingActions ->
            viewModelScope.launch {
                clearUndoHistory()
                _canUndo.value = undoDepth > 0
                val matchChanged = lastSyncedMatchIdForClock != snapshot.matchId
                lastSyncedMatchIdForClock = snapshot.matchId
                val resolvedElapsed = if (matchChanged) {
                    snapshot.elapsedMatchSeconds
                } else {
                    maxOf(_matchElapsedSeconds.value, snapshot.elapsedMatchSeconds)
                }
                _matchElapsedSeconds.value = resolvedElapsed
                multiplayerManager.updateLocalMatchElapsedSeconds(resolvedElapsed)

                val authoritative = snapshot.copy(elapsedMatchSeconds = resolvedElapsed)
                guestAuthoritativeState = authoritative
                if (matchChanged || clearPendingActions) {
                    pendingGuestActions.clear()
                } else {
                    val myAcked = lastAckedClientActionIds[localSeatPlayerId.value]
                    pruneAcknowledgedGuestActions(myAcked)
                    if (pendingGuestActions.isNotEmpty()) {
                        resendPendingGuestActions()
                    }
                }
                _activeMatchState.value = applyPendingGuestActions(authoritative)
                _isResumingMultiplayerMatch.value = false
                activeResumeTargetMatchId = null
                clearGuestSyncLoadingToken()
                _lobbyRoomState.update {
                    it?.copy(
                        phase = RoomPhase.IN_MATCH,
                        resumedMatchId = authoritative.matchId,
                        resumedStateVersion = authoritative.stateVersion,
                        resumedTurnNumber = authoritative.turnNumber,
                        resumedLastUpdatedTimestamp = authoritative.lastUpdatedTimestamp
                    )
                }
                // Every player in a 2–4P pod saves an authoritative local copy so ANY player can host a future resume!
                scheduleDebouncedSaveMatch(authoritative, immediate = true)
                if (_currentDestination.value != AppDestination.TABLETOP) {
                    _currentDestination.value = AppDestination.TABLETOP
                }
            }
        },
        onGuestReceivedAppliedAction = { applied ->
            viewModelScope.launch {
                val base = guestAuthoritativeState ?: _activeMatchState.value
                if (base == null || base.matchId != applied.matchId) {
                    multiplayerManager.requestFullSyncFromHost()
                    return@launch
                }
                val resolvedElapsed = maxOf(_matchElapsedSeconds.value, applied.elapsedMatchSeconds)
                if (resolvedElapsed > _matchElapsedSeconds.value) {
                    _matchElapsedSeconds.value = resolvedElapsed
                    multiplayerManager.updateLocalMatchElapsedSeconds(resolvedElapsed)
                }
                val nextAuth = GameReducer.reduce(
                    base.copy(elapsedMatchSeconds = resolvedElapsed),
                    applied.action
                )
                guestAuthoritativeState = nextAuth
                _canUndo.value = applied.undoDepth > 0
                if (applied.actorPlayerId == localSeatPlayerId.value && applied.clientActionId != null) {
                    pruneAcknowledgedGuestActions(applied.clientActionId)
                }
                _activeMatchState.value = applyPendingGuestActions(nextAuth)
                val flushNow = applied.action is GameAction.ConcedePlayer ||
                    (applied.action is GameAction.AdvancePhase && applied.action.passTurn)
                scheduleDebouncedSaveMatch(nextAuth, immediate = flushNow)
            }
        },
        onGuestReceivedRoomSnapshot = { roomSnapshot, returnToRoomScreen, roomClosed ->
            viewModelScope.launch {
                if (roomClosed) {
                    closeLocalRoomAndReturnToLobby()
                    return@launch
                }
                val isInitialRoomSnapshot = _lobbyRoomState.value == null && seenRoomMessageIds.isEmpty()
                val mySeatId = localSeatPlayerId.value
                val myName = _localPlayerDisplayName.value.trim()
                var newestPeerMessage: RoomChatMessage? = null
                roomSnapshot.chatLog.forEach { msg ->
                    val isNew = seenRoomMessageIds.add(msg.id)
                    if (isNew) {
                        val isRoomSystemMsg = msg.senderName.equals("Room", ignoreCase = true)
                        val isFromOtherPlayer = if (msg.senderSeatId != null) {
                            msg.senderSeatId != mySeatId
                        } else {
                            myName.isEmpty() || !msg.senderName.equals(myName, ignoreCase = true)
                        }
                        val isRecentIfInitial = !isInitialRoomSnapshot ||
                            (System.currentTimeMillis() - msg.timestamp) <= 8_000L
                        if (!isRoomSystemMsg && isFromOtherPlayer && isRecentIfInitial) {
                            newestPeerMessage = msg
                        }
                    }
                }
                if (newestPeerMessage != null) {
                    triggerIncomingRoomMessagePopup(newestPeerMessage)
                }
                val resumedId = roomSnapshot.resumedMatchId
                if (!resumedId.isNullOrBlank() && roomSnapshot.phase != RoomPhase.IN_MATCH) {
                    _isResumingMultiplayerMatch.value = true
                    activeResumeTargetMatchId = resumedId
                    _isLocalGuestReady.value = true
                }
                _lobbyRoomState.value = roomSnapshot
                _lobbyStartingLife.value = roomSnapshot.startingLife
                if (!resumedId.isNullOrBlank() &&
                    roomSnapshot.phase != RoomPhase.IN_MATCH &&
                    sentResumeHandshakeForRoomId != roomSnapshot.roomId
                ) {
                    sentResumeHandshakeForRoomId = roomSnapshot.roomId
                    sendLocalGuestDeckAndRoomStatusToHost(updateDeck = false)
                }
                if (returnToRoomScreen) {
                    _isLocalGuestReady.value = false
                    _isResumingMultiplayerMatch.value = false
                    activeResumeTargetMatchId = null
                    sentResumeHandshakeForRoomId = null
                    pendingGuestActions.clear()
                    guestAuthoritativeState = null
                    updateLocalTabletopPresence(false)
                    _currentDestination.value = AppDestination.GAME_ROOM
                } else if (roomSnapshot.phase != RoomPhase.IN_MATCH &&
                    _currentDestination.value == AppDestination.MULTIPLAYER_LOBBY
                ) {
                    _currentDestination.value = AppDestination.GAME_ROOM
                }
            }
        },
        onGuestConnectedToHost = { assignedSeatPlayerId ->
            viewModelScope.launch {
                val isResumingRoom = _isResumingMultiplayerMatch.value ||
                    !activeResumeTargetMatchId.isNullOrBlank() ||
                    !_lobbyRoomState.value?.resumedMatchId.isNullOrBlank()
                if (isResumingRoom) {
                    _isLocalGuestReady.value = true
                    sendLocalGuestDeckAndRoomStatusToHost(updateDeck = false)
                    if (_currentDestination.value == AppDestination.MULTIPLAYER_LOBBY) {
                        _currentDestination.value = AppDestination.GAME_ROOM
                    }
                    return@launch
                }
                sendLocalGuestDeckAndRoomStatusToHost(updateDeck = true)
                val active = _activeMatchState.value
                if (active != null && _lobbyRoomState.value?.phase == RoomPhase.IN_MATCH) {
                    val guestCards = buildLocalSessionCardPool(assignedSeatPlayerId)
                    val joinAction = GameAction.JoinSeat(
                        playerId = assignedSeatPlayerId,
                        playerName = _localPlayerDisplayName.value.trim().ifEmpty { "Guest" },
                        deckCards = guestCards,
                        startingLife = _lobbyStartingLife.value,
                        startingHandSize = _lobbyRoomState.value?.startingHandSize ?: 7,
                        replaceDeckIfFreshSeat = true,
                        friendCode = localFriendCode.value.takeIf { it.isNotEmpty() }
                    )
                    multiplayerManager.sendActionRequestToHost(joinAction)
                } else if (_currentDestination.value == AppDestination.MULTIPLAYER_LOBBY) {
                    _currentDestination.value = AppDestination.GAME_ROOM
                }
            }
        },
        onPeerElapsedTimeSynced = { elapsedSeconds ->
            viewModelScope.launch {
                if (elapsedSeconds > _matchElapsedSeconds.value) {
                    _matchElapsedSeconds.value = elapsedSeconds
                    _activeMatchState.update { current ->
                        current?.copy(elapsedMatchSeconds = maxOf(current.elapsedMatchSeconds, elapsedSeconds))
                    }
                }
            }
        },
        onAutoYieldedResumeHostToPeer = { invite ->
            viewModelScope.launch {
                acceptIncomingInvite(invite)
            }
        },
        onHostResumeJoinRequested = { friendCode, displayName, matchId ->
            handleHostResumeJoinRequest(friendCode, displayName, matchId)
        },
        onSupersededHostLaunchMatch = { supersededMatchId ->
            viewModelScope.launch {
                if (debouncedSaveMatchId == supersededMatchId) {
                    debouncedSaveJob?.cancel()
                    debouncedSaveJob = null
                    debouncedSaveMatchId = null
                }
                persistenceRepository.deleteMatch(supersededMatchId)
                _savedMatches.value = persistenceRepository.listSavedMatches()
            }
        }
    )

    val localFriendCode: StateFlow<String> = multiplayerManager.localFriendCode
    val onlineFriends: StateFlow<Map<String, FriendOnlineStatus>> = multiplayerManager.onlineFriends
    val incomingInvite: StateFlow<IncomingMatchInvite?> = multiplayerManager.incomingInvite
    val waitingToJoinResumedMatchId: StateFlow<String?> = multiplayerManager.waitingToJoinResumedMatchId

    val multiplayerRole: StateFlow<MultiplayerRole> = multiplayerManager.role
    val localSeatPlayerId: StateFlow<String> = multiplayerManager.localSeatPlayerId
    val hostSeats: StateFlow<List<PeerSeatState>> = multiplayerManager.hostSeats
    val guestStatus: StateFlow<PeerSeatStatus> = multiplayerManager.guestStatus
    val guestAnswerCode: StateFlow<String?> = multiplayerManager.guestAnswerCode
    val guestError: StateFlow<String?> = multiplayerManager.guestError
    val multiplayerTransportLabel: StateFlow<String> = multiplayerManager.transportLabel
    val presentTabletopPlayerIds: StateFlow<Set<String>> = multiplayerManager.presentTabletopPlayerIds

    /** Guest: ask the Host to re-send the full current board. */
    fun requestBoardSyncFromHost() {
        if (multiplayerRole.value == MultiplayerRole.GUEST && pendingGuestActions.isNotEmpty()) {
            resendPendingGuestActions()
        }
        multiplayerManager.requestFullSyncFromHost()
    }

    fun updateLocalTabletopPresence(isPresent: Boolean) {
        if (isPresent && !_appSettings.value.hasStartedFirstMatch) {
            updateAppSettings { it.copy(hasStartedFirstMatch = true) }
        }
        if (!isPresent) {
            val isLeavingLiveTabletop = _currentDestination.value == AppDestination.TABLETOP ||
                (multiplayerRole.value != MultiplayerRole.SOLO &&
                    _lobbyRoomState.value?.phase == RoomPhase.IN_MATCH)
            if (isLeavingLiveTabletop) {
                val active = if (multiplayerRole.value == MultiplayerRole.GUEST) {
                    guestAuthoritativeState ?: _activeMatchState.value
                } else {
                    _activeMatchState.value
                }
                if (active != null) {
                    scheduleDebouncedSaveMatch(active, immediate = true)
                }
            }
        }
        multiplayerManager.updateLocalTabletopPresence(
            matchId = _activeMatchState.value?.matchId,
            isPresent = isPresent
        )
    }

    private val _localPlayerDisplayName = MutableStateFlow("Player 1")
    val localPlayerDisplayName: StateFlow<String> = _localPlayerDisplayName.asStateFlow()

    private val _lobbyStartingLife = MutableStateFlow(_appSettings.value.defaultStartingLife)
    val lobbyStartingLife: StateFlow<Int> = _lobbyStartingLife.asStateFlow()

    private val _isResumingMultiplayerMatch = MutableStateFlow(false)
    val isResumingMultiplayerMatch: StateFlow<Boolean> = _isResumingMultiplayerMatch.asStateFlow()

    private val _currentDestination = MutableStateFlow(AppDestination.HOME)
    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    val cardCount: StateFlow<Int> = cardDao.observeCardCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _syncProgress = MutableStateFlow<SyncProgress>(SyncProgress.Idle)
    val syncProgress: StateFlow<SyncProgress> = _syncProgress.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<OracleCard>>(emptyList())
    val searchResults: StateFlow<List<OracleCard>> = _searchResults.asStateFlow()

    private val _selectedCard = MutableStateFlow<OracleCard?>(null)
    val selectedCard: StateFlow<OracleCard?> = _selectedCard.asStateFlow()

    private val _deckInput = MutableStateFlow("")
    val deckInput: StateFlow<String> = _deckInput.asStateFlow()

    private val _deckNameInput = MutableStateFlow("")
    val deckNameInput: StateFlow<String> = _deckNameInput.asStateFlow()

    private val _deckParseResult = MutableStateFlow<DeckParseResult?>(null)
    val deckParseResult: StateFlow<DeckParseResult?> = _deckParseResult.asStateFlow()

    private val _selectedCommanderName = MutableStateFlow<String?>(null)
    val selectedCommanderName: StateFlow<String?> = _selectedCommanderName.asStateFlow()

    private val _savedDecks = MutableStateFlow<List<SavedDeck>>(emptyList())
    val savedDecks: StateFlow<List<SavedDeck>> = _savedDecks.asStateFlow()

    private val _backupFolderInfo = MutableStateFlow(userDeckBackupManager.getBackupFolderInfo())
    val backupFolderInfo: StateFlow<BackupFolderInfo> = _backupFolderInfo.asStateFlow()

    private val _deckBackupStatus = MutableStateFlow<String?>(null)
    val deckBackupStatus: StateFlow<String?> = _deckBackupStatus.asStateFlow()

    private val _isSyncingBackupFolder = MutableStateFlow(false)
    val isSyncingBackupFolder: StateFlow<Boolean> = _isSyncingBackupFolder.asStateFlow()

    private val _selectedOpponentDeckId = MutableStateFlow<String?>(null)
    val selectedOpponentDeckId: StateFlow<String?> = _selectedOpponentDeckId.asStateFlow()

    private val _deckImportStatus = MutableStateFlow<String?>(null)
    val deckImportStatus: StateFlow<String?> = _deckImportStatus.asStateFlow()

    private val _isImportingDeck = MutableStateFlow(false)
    val isImportingDeck: StateFlow<Boolean> = _isImportingDeck.asStateFlow()

    private val _preconCatalog = MutableStateFlow<List<PreconDeckSummary>>(emptyList())
    val preconCatalog: StateFlow<List<PreconDeckSummary>> = _preconCatalog.asStateFlow()

    private val _preconCatalogDate = MutableStateFlow<String?>(null)
    val preconCatalogDate: StateFlow<String?> = _preconCatalogDate.asStateFlow()

    private val _isLoadingPreconCatalog = MutableStateFlow(false)
    val isLoadingPreconCatalog: StateFlow<Boolean> = _isLoadingPreconCatalog.asStateFlow()

    private val _preconCatalogError = MutableStateFlow<String?>(null)
    val preconCatalogError: StateFlow<String?> = _preconCatalogError.asStateFlow()

    private val _preconSetNames = MutableStateFlow<Map<String, String>>(emptyMap())
    val preconSetNames: StateFlow<Map<String, String>> = _preconSetNames.asStateFlow()

    private val _cachedPreconDecks = MutableStateFlow<Map<String, LoadedPreconDeck>>(emptyMap())
    val cachedPreconDecks: StateFlow<Map<String, LoadedPreconDeck>> = _cachedPreconDecks.asStateFlow()

    private var preconCatalogJob: Job? = null
    private var preconSetNamesJob: Job? = null
    private val preconPrefetchSemaphore = kotlinx.coroutines.sync.Semaphore(permits = 3)
    private val preconPrefetchInFlight = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val preconPrefetchFailed = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    private val _isStartupDeckLoading = MutableStateFlow(true)
    val isStartupDeckLoading: StateFlow<Boolean> = _isStartupDeckLoading.asStateFlow()

    private val loadingTokensLock = Any()
    private val activeLoadingTokens = LinkedHashMap<Long, AppLoadingState>()
    private var nextLoadingTokenId = 1L
    private var guestSyncLoadingToken: Long? = null
    private var deckParseJob: Job? = null
    private var deckEditorLoadJob: Job? = null
    private var matchLaunchJob: Job? = null

    private val _activeLoadingState = MutableStateFlow<AppLoadingState?>(null)
    val activeLoadingState: StateFlow<AppLoadingState?> = _activeLoadingState.asStateFlow()

    private fun publishActiveLoadingStateLocked() {
        val values = activeLoadingTokens.values
        _activeLoadingState.value = values.lastOrNull { it.kind == AppLoadingKind.MATCH }
            ?: values.lastOrNull()
    }

    private fun beginLoading(
        kind: AppLoadingKind,
        title: String,
        subtitle: String? = null,
        blocksInput: Boolean = true
    ): Long = synchronized(loadingTokensLock) {
        val token = nextLoadingTokenId++
        activeLoadingTokens[token] = AppLoadingState(
            kind = kind,
            title = title,
            subtitle = subtitle,
            blocksInput = blocksInput
        )
        publishActiveLoadingStateLocked()
        token
    }

    private fun updateLoading(
        token: Long,
        title: String? = null,
        subtitle: String? = null
    ) = synchronized(loadingTokensLock) {
        val existing = activeLoadingTokens[token] ?: return
        activeLoadingTokens[token] = existing.copy(
            title = title ?: existing.title,
            subtitle = subtitle ?: existing.subtitle
        )
        publishActiveLoadingStateLocked()
    }

    private fun endLoading(token: Long) = synchronized(loadingTokensLock) {
        if (activeLoadingTokens.remove(token) != null) {
            publishActiveLoadingStateLocked()
        }
    }

    private fun clearGuestSyncLoadingToken() {
        val token = guestSyncLoadingToken ?: return
        guestSyncLoadingToken = null
        endLoading(token)
    }

    private val _savedMatches = MutableStateFlow<List<MatchSummary>>(emptyList())
    val savedMatches: StateFlow<List<MatchSummary>> = _savedMatches.asStateFlow()

    private val _activeMatchState = MutableStateFlow<MatchState?>(null)
    val activeMatchState: StateFlow<MatchState?> = _activeMatchState.asStateFlow()

    val areAllPlayersPresent: StateFlow<Boolean> = combine(
        _activeMatchState,
        multiplayerRole,
        presentTabletopPlayerIds
    ) { match, role, presentIds ->
        isEveryMatchPlayerPresent(match, role, presentIds)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private fun isEveryMatchPlayerPresent(
        match: MatchState?,
        role: MultiplayerRole = multiplayerRole.value,
        presentIds: Set<String> = presentTabletopPlayerIds.value
    ): Boolean {
        if (match == null) return false
        val isMultiplayerSession = role != MultiplayerRole.SOLO || match.isMultiplayerMatch
        if (!isMultiplayerSession) return true
        if (match.players.isEmpty()) return false
        // Only active, non-conceded, non-exempt seats lock the tabletop when away
        val requiredPlayers = match.players.filter {
            it.playerId !in match.concededPlayerIds && it.playerId !in match.absentExemptPlayerIds
        }
        if (requiredPlayers.isEmpty()) return true
        return requiredPlayers.all { it.playerId in presentIds }
    }

    private fun pruneAcknowledgedGuestActions(ackedClientActionId: String?) {
        if (ackedClientActionId == null) return
        val idx = pendingGuestActions.indexOfFirst { it.first == ackedClientActionId }
        if (idx >= 0) {
            repeat(idx + 1) { pendingGuestActions.removeFirst() }
        }
    }

    private fun applyPendingGuestActions(authoritative: MatchState): MatchState {
        var state = authoritative
        for ((_, pendingAction) in pendingGuestActions) {
            state = GameReducer.reduce(state, pendingAction)
        }
        return state
    }

    private fun resendPendingGuestActions() {
        if (multiplayerRole.value != MultiplayerRole.GUEST) return
        for ((clientActionId, pendingAction) in pendingGuestActions.toList()) {
            multiplayerManager.sendActionRequestToHost(pendingAction, clientActionId)
        }
    }

    private fun scheduleDebouncedSaveMatch(state: MatchState, immediate: Boolean = false) {
        debouncedSaveJob?.cancel()
        debouncedSaveMatchId = state.matchId
        debouncedSaveJob = viewModelScope.launch {
            if (!immediate) {
                delay(1_200L)
            }
            persistenceRepository.saveMatch(state)
            if (debouncedSaveMatchId == state.matchId) {
                debouncedSaveMatchId = null
            }
            if (immediate) {
                _savedMatches.value = persistenceRepository.listSavedMatches()
            }
        }
    }

    private val undoHistory = ArrayDeque<MatchState>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private fun currentUndoDepth(): Int = synchronized(undoHistory) { undoHistory.size }

    private fun pushUndoSnapshot(snapshot: MatchState) {
        synchronized(undoHistory) {
            undoHistory.addLast(snapshot)
            _canUndo.value = undoHistory.isNotEmpty()
        }
    }

    private fun clearUndoHistory() {
        synchronized(undoHistory) {
            undoHistory.clear()
            _canUndo.value = false
        }
    }

    // Full Cockatrice-style DB Filter & Search Results
    private val _dbSearchFilter = MutableStateFlow(CardSearchFilter())
    val dbSearchFilter: StateFlow<CardSearchFilter> = _dbSearchFilter.asStateFlow()

    private val _dbFilteredResults = MutableStateFlow<List<OracleCard>>(emptyList())
    val dbFilteredResults: StateFlow<List<OracleCard>> = _dbFilteredResults.asStateFlow()

    private val _dbFilteredTotalCount = MutableStateFlow(0)
    val dbFilteredTotalCount: StateFlow<Int> = _dbFilteredTotalCount.asStateFlow()

    private val _isDbSearching = MutableStateFlow(false)
    val isDbSearching: StateFlow<Boolean> = _isDbSearching.asStateFlow()

    // Interactive Deck Builder / Editor State
    private val _deckEditorName = MutableStateFlow("New Custom Deck")
    val deckEditorName: StateFlow<String> = _deckEditorName.asStateFlow()

    private val _deckEditorFormat = MutableStateFlow(
        PlayFormat.fromStoredName(_appSettings.value.defaultDeckFormat)
    )
    val deckEditorFormat: StateFlow<PlayFormat> = _deckEditorFormat.asStateFlow()

    private val _deckEditorEntries = MutableStateFlow<List<DeckEditorEntry>>(emptyList())
    val deckEditorEntries: StateFlow<List<DeckEditorEntry>> = _deckEditorEntries.asStateFlow()

    private val _deckEditorStatus = MutableStateFlow<String?>(null)
    val deckEditorStatus: StateFlow<String?> = _deckEditorStatus.asStateFlow()

    private val _oracleInitialTab = MutableStateFlow(0)
    val oracleInitialTab: StateFlow<Int> = _oracleInitialTab.asStateFlow()

    private var syncJob: Job? = null
    private var oracleUpdateCheckJob: Job? = null
    private var lastOracleUpdateCheckMs: Long = 0L

    init {
        refreshSavedMatches()
        restoreLastUsedDeckOnStartup()
        initializeFriendsSystem()
        checkOracleDatabaseUpToDateOnAppOpen()
        viewModelScope.launch {
            _searchQuery
                .debounce(150L)
                .distinctUntilChanged()
                .collectLatest { query ->
                    performSearch(query)
                }
        }
        viewModelScope.launch {
            _dbSearchFilter
                .debounce(160L)
                .distinctUntilChanged()
                .collectLatest { filter ->
                    performFilteredDbSearch(filter)
                }
        }
        viewModelScope.launch {
            hostSeats.collectLatest { seats ->
                val currentRoom = _lobbyRoomState.value
                if (multiplayerRole.value == MultiplayerRole.HOST && currentRoom != null) {
                    val connectedCount = seats.count { it.status == PeerSeatStatus.CONNECTED }
                    val preserveHostRoom = MatchResumeCoordinator.shouldPreserveHostRoomOnGuestDisconnect(
                        roomPhase = currentRoom.phase,
                        isResumingMatch = _isResumingMultiplayerMatch.value
                    )
                    if (connectedCount > 0) {
                        roomEverHadConnectedGuests = true
                        rebuildAndBroadcastHostRoomState()
                    } else if (!preserveHostRoom &&
                        roomEverHadConnectedGuests &&
                        seats.none {
                            it.status == PeerSeatStatus.GATHERING_ICE ||
                                it.status == PeerSeatStatus.OFFER_READY ||
                                it.status == PeerSeatStatus.CONNECTING
                        }
                    ) {
                        closeLocalRoomAndReturnToLobby()
                    } else {
                        rebuildAndBroadcastHostRoomState()
                    }
                }
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val active = _activeMatchState.value
                if (_currentDestination.value == AppDestination.TABLETOP && active != null) {
                    val nextElapsed = _matchElapsedSeconds.value + 1L
                    _matchElapsedSeconds.value = nextElapsed
                    multiplayerManager.updateLocalMatchElapsedSeconds(nextElapsed)
                    _activeMatchState.update { current ->
                        current?.copy(elapsedMatchSeconds = nextElapsed)
                    }
                }
            }
        }
    }

    private fun initializeFriendsSystem() {
        viewModelScope.launch {
            val profile = friendsRepository.getOrCreateLocalProfile(defaultName = "Player 1")
            val friends = friendsRepository.listFriends()
            _localPlayerDisplayName.value = profile.displayName
            _savedFriends.value = friends
            multiplayerManager.initializeFriendIdentity(
                friendCode = profile.friendCode,
                displayName = profile.displayName,
                savedFriends = friends
            )
        }
    }

    fun navigateTo(destination: AppDestination) {
        if (destination != AppDestination.TABLETOP) {
            updateLocalTabletopPresence(false)
        }
        if (destination == AppDestination.HOME) {
            refreshSavedMatches()
            refreshSavedDecks()
        }
        _currentDestination.value = destination
    }

    fun refreshSavedMatches() {
        viewModelScope.launch {
            _savedMatches.value = persistenceRepository.listSavedMatches()
        }
    }

    fun refreshSavedDecks() {
        viewModelScope.launch {
            val loaded = persistenceRepository.listSavedDecks()
            _savedDecks.value = enrichSavedDecksIfNeeded(loaded)
        }
    }

    private suspend fun enrichSavedDecksIfNeeded(decks: List<SavedDeck>): List<SavedDeck> {
        return decks.map { deck ->
            if (deck.mainboardCount > 0 || deck.commanderImageUri != null || deck.colorIdentity.isNotEmpty()) {
                deck
            } else {
                val parsed = runCatching { deckParser.parse(deck.rawContent) }.getOrNull()
                if (parsed == null || parsed.totalResolvedCount == 0) {
                    deck
                } else {
                    val entries = DeckSerializer.fromParseResult(parsed)
                    val summary = PublicDeckSummary.fromEditorEntries(
                        deckName = deck.name,
                        formatLabel = deck.formatLabel,
                        entries = entries
                    )
                    val spotlightUri = summary.commanderImageUri
                        ?: entries.firstOrNull { it.card?.imageUriNormal != null }?.card?.imageUriNormal
                    val enriched = deck.copy(
                        commanderImageUri = spotlightUri,
                        colorIdentity = summary.colorIdentity,
                        averageCmc = summary.averageCmc,
                        mainboardCount = summary.mainboardCount,
                        sideboardCount = summary.sideboardCount,
                        creatureCount = summary.creatureCount,
                        spellCount = summary.spellCount,
                        artifactEnchantmentCount = summary.artifactEnchantmentCount,
                        landCount = summary.landCount
                    )
                    runCatching { persistenceRepository.saveDeck(enriched) }
                    enriched
                }
            }
        }
    }

    private fun restoreLastUsedDeckOnStartup() {
        viewModelScope.launch {
            _isStartupDeckLoading.value = true
            try {
                val rawDecks = persistenceRepository.listSavedDecks()
                val decks = enrichSavedDecksIfNeeded(rawDecks)
                _savedDecks.value = decks
                _backupFolderInfo.value = userDeckBackupManager.getBackupFolderInfo()
                val lastDeckId = persistenceRepository.loadLastUsedDeckId()
                val deckToLoad = decks.firstOrNull { it.deckId == lastDeckId } ?: decks.firstOrNull()
                if (deckToLoad != null) {
                    persistenceRepository.saveLastUsedDeckId(deckToLoad.deckId)
                    _deckNameInput.value = deckToLoad.name
                    _deckInput.value = deckToLoad.rawContent
                    _selectedCommanderName.value = deckToLoad.commanderName
                    parseDeckInputInternal(showOverlay = false)
                } else {
                    _deckNameInput.value = ""
                    _deckInput.value = ""
                    _deckParseResult.value = null
                    _selectedCommanderName.value = null
                }

                // Automatically ensure all existing decks have a user-space backup copy
                if (decks.isNotEmpty()) {
                    launch {
                        userDeckBackupManager.syncAllDecks(decks)
                    }
                }
            } finally {
                _isStartupDeckLoading.value = false
            }
        }
    }

    /**
     * Checks Scryfall's Oracle bulk metadata whenever the app opens and automatically starts a
     * background sync if the local database is empty or older than the latest bulk catalog.
     * Fails silently if offline so users can continue using their cached database uninterrupted.
     */
    fun checkOracleDatabaseUpToDateOnAppOpen(force: Boolean = false) {
        if (syncJob?.isActive == true || oracleUpdateCheckJob?.isActive == true) return
        oracleUpdateCheckJob = viewModelScope.launch {
            val localCount = withContext(Dispatchers.IO) { cardDao.getCardCount() }
            val now = System.currentTimeMillis()
            if (!force && localCount > 0 && (now - lastOracleUpdateCheckMs) < ORACLE_CHECK_COOLDOWN_MS) {
                return@launch
            }
            // Don't saturate bandwidth mid-match if the local database is already populated
            if (!force && localCount > 0 && _currentDestination.value == AppDestination.TABLETOP) {
                return@launch
            }

            val remoteMetadata = runCatching { oracleSyncer.fetchBulkMetadata() }.getOrNull()
                ?: return@launch
            lastOracleUpdateCheckMs = System.currentTimeMillis()

            val lastUpdatedAt = appPrefs.getString(PREF_ORACLE_LAST_UPDATED_AT, null)
            val lastDownloadUri = appPrefs.getString(PREF_ORACLE_LAST_DOWNLOAD_URI, null)
            val upToDate = ScryfallOracleSyncer.isLocalDatabaseUpToDate(
                localCardCount = localCount,
                lastSyncedUpdatedAt = lastUpdatedAt,
                lastSyncedDownloadUri = lastDownloadUri,
                remoteMetadata = remoteMetadata
            )
            if (!upToDate) {
                startOracleSyncInternal(prefetchedMetadata = remoteMetadata)
            }
        }
    }

    fun startOracleSync() {
        startOracleSyncInternal(prefetchedMetadata = null)
    }

    private fun startOracleSyncInternal(prefetchedMetadata: ScryfallBulkDataDto? = null) {
        if (syncJob?.isActive == true) return
        syncJob = viewModelScope.launch {
            oracleSyncer.syncOracleCards(prefetchedMetadata = prefetchedMetadata).collect { progress ->
                _syncProgress.value = progress
                if (progress is SyncProgress.Completed) {
                    appPrefs.edit()
                        .apply {
                            if (!progress.updatedAt.isNullOrBlank()) {
                                putString(PREF_ORACLE_LAST_UPDATED_AT, progress.updatedAt)
                            }
                            if (!progress.downloadUri.isNullOrBlank()) {
                                putString(PREF_ORACLE_LAST_DOWNLOAD_URI, progress.downloadUri)
                            }
                        }
                        .apply()
                    lastOracleUpdateCheckMs = System.currentTimeMillis()
                    parseDeckInput()
                    refreshSavedDecks()
                    if (_searchQuery.value.isNotBlank()) {
                        performSearch(_searchQuery.value)
                    }
                    performFilteredDbSearch(_dbSearchFilter.value)
                }
            }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun selectCard(card: OracleCard) {
        _selectedCard.value = card
    }

    fun updateDbSearchFilter(transform: (CardSearchFilter) -> CardSearchFilter) {
        _dbSearchFilter.value = transform(_dbSearchFilter.value)
    }

    fun resetDbSearchFilter() {
        _dbSearchFilter.value = CardSearchFilter()
    }

    fun onDeckEditorNameChange(newName: String) {
        _deckEditorName.value = newName
    }

    fun onDeckEditorFormatChange(format: PlayFormat) {
        _deckEditorFormat.value = format
    }

    fun clearDeckEditorStatus() {
        _deckEditorStatus.value = null
    }

    fun startNewBlankDeckInEditor(name: String = "New Custom Deck") {
        _deckEditorName.value = name
        _deckEditorFormat.value = PlayFormat.fromStoredName(_appSettings.value.defaultDeckFormat)
        _deckEditorEntries.value = emptyList()
        _deckEditorStatus.value = "Started blank deck \"$name\" (${_deckEditorFormat.value.shortLabel})"
    }

    fun loadSavedDeckIntoEditor(deck: SavedDeck) {
        deckEditorLoadJob?.cancel()
        deckEditorLoadJob = viewModelScope.launch {
            val token = beginLoading(
                kind = AppLoadingKind.DECK,
                title = "Opening Deck",
                subtitle = deck.name
            )
            try {
                val parsed = deckParser.parse(deck.rawContent)
                val entries = DeckSerializer.fromParseResult(parsed)
                _deckEditorName.value = deck.name
                _deckEditorEntries.value = entries
                _deckEditorFormat.value = PlayFormat.resolve(
                    formatLabel = deck.formatLabel,
                    entries = entries,
                    defaultFallback = PlayFormat.fromStoredName(_appSettings.value.defaultDeckFormat)
                )
                _deckEditorStatus.value = "Loaded \"${deck.name}\" into Deck Builder"
            } finally {
                endLoading(token)
            }
        }
    }

    fun openDeckBuilderWithActiveDeck() {
        if (_currentDestination.value == AppDestination.GAME_ROOM) {
            leaveGameRoomToLobby()
        }
        returnToRoomFromDeckBuilder = false
        _oracleInitialTab.value = 1
        _currentDestination.value = AppDestination.ORACLE_TOOLS
    }

    fun openDeckBuilderWithSavedDeck(deck: SavedDeck) {
        if (_currentDestination.value == AppDestination.GAME_ROOM) {
            leaveGameRoomToLobby()
        }
        returnToRoomFromDeckBuilder = false
        loadSavedDeckIntoEditor(deck)
        _oracleInitialTab.value = 1
        _currentDestination.value = AppDestination.ORACLE_TOOLS
    }

    fun navigateBackFromOracleTools() {
        if (returnToRoomFromDeckBuilder && multiplayerRole.value != MultiplayerRole.SOLO) {
            returnToRoomFromDeckBuilder = false
            _currentDestination.value = AppDestination.GAME_ROOM
        } else {
            returnToRoomFromDeckBuilder = false
            selectTabDestination(AppDestination.HOME)
        }
    }

    fun setOracleTab(tabIndex: Int) {
        _oracleInitialTab.value = tabIndex.coerceIn(0, 1)
    }

    fun addCardToDeckEditor(
        card: OracleCard,
        zone: DeckZone = DeckZone.MAIN,
        quantityDelta: Int = 1
    ) {
        val current = _deckEditorEntries.value.toMutableList()
        if (zone == DeckZone.COMMANDER) {
            // If this card already exists in Maindeck (Library) or Sideboard, remove 1 copy from where it was before
            val priorIdx = current.indexOfFirst {
                it.zone != DeckZone.COMMANDER && it.name.equals(card.name, ignoreCase = true)
            }
            if (priorIdx >= 0) {
                val prior = current[priorIdx]
                if (prior.quantity <= 1) {
                    current.removeAt(priorIdx)
                } else {
                    current[priorIdx] = prior.copy(quantity = prior.quantity - 1)
                }
            }

            // Ensure card isn't duplicated in commander zone
            val existingIdx = current.indexOfFirst {
                it.zone == DeckZone.COMMANDER && it.name.equals(card.name, ignoreCase = true)
            }
            if (existingIdx >= 0) {
                current[existingIdx] = current[existingIdx].copy(quantity = 1, card = card)
            } else {
                current.add(0, DeckEditorEntry(name = card.name, quantity = 1, zone = DeckZone.COMMANDER, card = card))
            }
        } else {
            val idx = current.indexOfFirst {
                it.zone == zone && it.name.equals(card.name, ignoreCase = true)
            }
            if (idx >= 0) {
                val updatedQty = (current[idx].quantity + quantityDelta).coerceAtLeast(0)
                if (updatedQty == 0) {
                    current.removeAt(idx)
                } else {
                    current[idx] = current[idx].copy(quantity = updatedQty, card = card)
                }
            } else if (quantityDelta > 0) {
                current.add(
                    DeckEditorEntry(
                        name = card.name,
                        quantity = quantityDelta,
                        zone = zone,
                        card = card
                    )
                )
            }
        }
        _deckEditorEntries.value = current
        _deckEditorStatus.value = "Added ${card.name} to ${zone.name.lowercase().replaceFirstChar { it.uppercase() }}"
    }

    fun addCardByNameToDeckEditor(
        rawName: String,
        zone: DeckZone = DeckZone.MAIN,
        quantity: Int = 1
    ) {
        val cleanName = rawName.trim()
        if (cleanName.isEmpty() || quantity <= 0) return
        viewModelScope.launch {
            val resolved = withContext(Dispatchers.IO) { cardDao.findCardByName(cleanName) }
            if (resolved != null) {
                addCardToDeckEditor(resolved, zone = zone, quantityDelta = quantity)
            } else {
                val current = _deckEditorEntries.value.toMutableList()
                if (zone == DeckZone.COMMANDER) {
                    val priorIdx = current.indexOfFirst {
                        it.zone != DeckZone.COMMANDER && it.name.equals(cleanName, ignoreCase = true)
                    }
                    if (priorIdx >= 0) {
                        val prior = current[priorIdx]
                        if (prior.quantity <= 1) {
                            current.removeAt(priorIdx)
                        } else {
                            current[priorIdx] = prior.copy(quantity = prior.quantity - 1)
                        }
                    }
                    val existingIdx = current.indexOfFirst {
                        it.zone == DeckZone.COMMANDER && it.name.equals(cleanName, ignoreCase = true)
                    }
                    if (existingIdx >= 0) {
                        current[existingIdx] = current[existingIdx].copy(quantity = 1)
                    } else {
                        current.add(0, DeckEditorEntry(name = cleanName, quantity = 1, zone = DeckZone.COMMANDER, card = null))
                    }
                } else {
                    val idx = current.indexOfFirst {
                        it.zone == zone && it.name.equals(cleanName, ignoreCase = true)
                    }
                    if (idx >= 0) {
                        current[idx] = current[idx].copy(quantity = current[idx].quantity + quantity)
                    } else {
                        current.add(DeckEditorEntry(name = cleanName, quantity = quantity, zone = zone, card = null))
                    }
                }
                _deckEditorEntries.value = current
                _deckEditorStatus.value = "Added ${if (zone == DeckZone.COMMANDER) 1 else quantity}x $cleanName (${zone.name})"
            }
        }
    }

    fun updateDeckEditorEntryQuantity(entry: DeckEditorEntry, newQuantity: Int) {
        val current = _deckEditorEntries.value.toMutableList()
        val idx = current.indexOfFirst {
            it.zone == entry.zone && it.name.equals(entry.name, ignoreCase = true)
        }
        if (idx < 0) return
        if (newQuantity <= 0) {
            current.removeAt(idx)
        } else {
            current[idx] = current[idx].copy(quantity = newQuantity)
        }
        _deckEditorEntries.value = current
    }

    fun moveDeckEditorEntryToZone(entry: DeckEditorEntry, targetZone: DeckZone) {
        if (entry.zone == targetZone) return
        val current = _deckEditorEntries.value.toMutableList()
        current.removeAll { it.zone == entry.zone && it.name.equals(entry.name, ignoreCase = true) }

        val targetQty = if (targetZone == DeckZone.COMMANDER) 1 else entry.quantity
        val existingIdx = current.indexOfFirst {
            it.zone == targetZone && it.name.equals(entry.name, ignoreCase = true)
        }
        if (existingIdx >= 0) {
            val combined = if (targetZone == DeckZone.COMMANDER) 1 else current[existingIdx].quantity + targetQty
            current[existingIdx] = current[existingIdx].copy(
                quantity = combined,
                card = current[existingIdx].card ?: entry.card
            )
        } else {
            if (targetZone == DeckZone.COMMANDER) {
                current.add(0, entry.copy(zone = targetZone, quantity = 1))
            } else {
                current.add(entry.copy(zone = targetZone, quantity = targetQty))
            }
        }

        // If moving multiple copies to Commander, keep remaining copies in original zone
        if (targetZone == DeckZone.COMMANDER && entry.quantity > 1) {
            current.add(entry.copy(quantity = entry.quantity - 1))
        }
        _deckEditorEntries.value = current
    }

    suspend fun fetchCardPrintings(
        cardName: String,
        oracleId: String? = null
    ): List<CardPrintingOption> {
        return oracleSyncer.fetchPrintingsForCard(cardName = cardName, oracleId = oracleId)
    }

    fun applyPrintingVersionToDeckEditorCard(
        cardName: String,
        printing: CardPrintingOption
    ) {
        val current = _deckEditorEntries.value.toMutableList()
        var updatedCount = 0
        for (i in current.indices) {
            val entry = current[i]
            if (entry.name.equals(cardName, ignoreCase = true)) {
                val updatedCard = entry.card?.copy(
                    imageUriNormal = printing.imageUriNormal,
                    backImageUri = printing.backImageUri ?: entry.card.backImageUri
                )
                current[i] = entry.copy(
                    card = updatedCard,
                    setCode = printing.setCode.uppercase(),
                    collectorNumber = printing.collectorNumber,
                    setName = printing.setName,
                    customImageUri = printing.imageUriNormal,
                    customBackImageUri = printing.backImageUri
                )
                updatedCount++
            }
        }
        if (updatedCount > 0) {
            _deckEditorEntries.value = current
            _deckEditorStatus.value =
                "Selected ${printing.shortBadgeLabel} (${printing.setName}) for $cardName"

            // If this deck is already saved or currently equipped, automatically persist & sync the new version
            val editorDeckName = _deckEditorName.value.trim()
            val matchesSavedOrActive = editorDeckName.equals(_deckNameInput.value.trim(), ignoreCase = true) ||
                _savedDecks.value.any { it.name.equals(editorDeckName, ignoreCase = true) }
            if (matchesSavedOrActive && current.any { it.quantity > 0 }) {
                viewModelScope.launch {
                    val serialized = DeckSerializer.toPlaintext(
                        deckName = editorDeckName.ifEmpty { "Custom Deck" },
                        entries = current.filter { it.quantity > 0 }
                    )
                    applyAndPersistImportedDeck(
                        rawContent = serialized,
                        fallbackDeckName = editorDeckName.ifEmpty { "Custom Deck" },
                        sourceLabel = "Deck Builder Version Picker"
                    )
                }
            }
        }
    }

    fun saveEditorDeck() {
        val entries = _deckEditorEntries.value.filter { it.quantity > 0 }
        val cleanName = _deckEditorName.value.trim().ifEmpty { "Custom Deck" }
        val chosenFormat = _deckEditorFormat.value
        if (entries.isEmpty()) {
            _deckEditorStatus.value = "Add at least 1 card before saving."
            return
        }
        viewModelScope.launch {
            val serialized = DeckSerializer.toPlaintext(deckName = cleanName, entries = entries)
            val parsed = deckParser.parse(serialized)
            val totalCount = parsed.totalResolvedCount + parsed.unrecognizedCards.sumOf { it.quantity }
            if (totalCount == 0) {
                _deckEditorStatus.value = "Add at least 1 valid card before saving."
                return@launch
            }

            val explicitCommanders = (
                parsed.commanderCards.map { it.card.name } +
                    parsed.unrecognizedCards.filter { it.zone == DeckZone.COMMANDER }.map { it.name }
                ).distinctBy { it.lowercase() }
            val chosenCommander = when {
                explicitCommanders.isNotEmpty() -> explicitCommanders.joinToString(" & ")
                else -> parsed.resolvedCards.firstOrNull {
                    it.card.typeLine.contains("Legendary", ignoreCase = true)
                }?.card?.name
            }

            val existingDeck = _savedDecks.value
                .firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
            val existingId = existingDeck?.deckId
                ?: UUID.randomUUID().toString().take(8)

            val editorList = DeckSerializer.fromParseResult(parsed)
            val summary = PublicDeckSummary.fromEditorEntries(
                deckName = cleanName,
                formatLabel = chosenFormat.shortLabel,
                entries = editorList
            )
            val spotlightUri = summary.commanderImageUri
                ?: editorList.firstOrNull { it.card?.imageUriNormal != null }?.card?.imageUriNormal
            val (embeddedCoverName, embeddedCoverUri) =
                UserDeckBackupManager.extractCoverCardMetadata(serialized)

            val savedDeck = SavedDeck(
                deckId = existingId,
                name = cleanName,
                commanderName = chosenCommander,
                rawContent = serialized,
                formatLabel = chosenFormat.shortLabel,
                cardCount = totalCount,
                commanderImageUri = spotlightUri,
                colorIdentity = summary.colorIdentity,
                averageCmc = summary.averageCmc,
                mainboardCount = summary.mainboardCount,
                sideboardCount = summary.sideboardCount,
                creatureCount = summary.creatureCount,
                spellCount = summary.spellCount,
                artifactEnchantmentCount = summary.artifactEnchantmentCount,
                landCount = summary.landCount,
                coverCardName = existingDeck?.coverCardName ?: embeddedCoverName,
                coverCardImageUri = existingDeck?.coverCardImageUri ?: embeddedCoverUri,
                preferredTabletopThemeId = existingDeck?.preferredTabletopThemeId,
                preferredPlaymatPattern = existingDeck?.preferredPlaymatPattern,
                preferredCardSleeveId = existingDeck?.preferredCardSleeveId,
                preferredCustomThemeSlotId = existingDeck?.preferredCustomThemeSlotId
            )
            persistenceRepository.saveDeck(savedDeck)
            _savedDecks.value = persistenceRepository.listSavedDecks()
            viewModelScope.launch {
                userDeckBackupManager.backupDeck(savedDeck)
            }
            _deckEditorName.value = cleanName
            _deckEditorFormat.value = chosenFormat
            _deckEditorEntries.value = editorList

            // If this deck is already the currently equipped deck, keep the equipped copy up to date too
            if (_deckNameInput.value.equals(cleanName, ignoreCase = true)) {
                _deckInput.value = serialized
                _deckParseResult.value = parsed
                _selectedCommanderName.value = chosenCommander
                _sessionSideboardEntries.value = editorList
                _hasSessionSideboardSwaps.value = false
                refreshLocalDeckSummaryAndSyncRoom(deckChanged = true)
            }
            _deckEditorStatus.value =
                "Saved \"$cleanName\" ($totalCount cards • ${chosenFormat.shortLabel}) to Deck Library"
        }
    }

    fun equipEditorDeck() {
        val entries = _deckEditorEntries.value.filter { it.quantity > 0 }
        val cleanName = _deckEditorName.value.trim().ifEmpty { "Custom Deck" }
        val chosenFormat = _deckEditorFormat.value
        if (entries.isEmpty()) {
            _deckEditorStatus.value = "Add at least 1 card before equipping."
            return
        }
        viewModelScope.launch {
            val serialized = DeckSerializer.toPlaintext(deckName = cleanName, entries = entries)
            val parsed = deckParser.parse(serialized)
            val totalCount = parsed.totalResolvedCount + parsed.unrecognizedCards.sumOf { it.quantity }
            if (totalCount == 0) {
                _deckEditorStatus.value = "Add at least 1 valid card before equipping."
                return@launch
            }

            val explicitCommanders = (
                parsed.commanderCards.map { it.card.name } +
                    parsed.unrecognizedCards.filter { it.zone == DeckZone.COMMANDER }.map { it.name }
                ).distinctBy { it.lowercase() }
            val chosenCommander = when {
                explicitCommanders.isNotEmpty() -> explicitCommanders.joinToString(" & ")
                else -> parsed.resolvedCards.firstOrNull {
                    it.card.typeLine.contains("Legendary", ignoreCase = true)
                }?.card?.name
            }

            val editorList = DeckSerializer.fromParseResult(parsed)
            _deckInput.value = serialized
            _deckParseResult.value = parsed
            _deckNameInput.value = cleanName
            _selectedCommanderName.value = chosenCommander
            if (_selectedCard.value == null) {
                _selectedCard.value = parsed.resolvedCards.firstOrNull()?.card
            }
            _sessionSideboardEntries.value = editorList
            _hasSessionSideboardSwaps.value = false

            _savedDecks.value
                .firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
                ?.let { persistenceRepository.saveLastUsedDeckId(it.deckId) }

            refreshLocalDeckSummaryAndSyncRoom(deckChanged = true)
            _deckEditorStatus.value =
                "Equipped \"$cleanName\" for Solo & Multiplayer ($totalCount cards • ${chosenFormat.shortLabel})"
        }
    }

    fun exportEditorDeck(format: DeckExportFormat): String {
        return DeckSerializer.export(
            format = format,
            deckName = _deckEditorName.value,
            entries = _deckEditorEntries.value
        )
    }

    fun exportEditorDeckAsPlaintext(): String {
        return DeckSerializer.toPlaintext(
            deckName = _deckEditorName.value,
            entries = _deckEditorEntries.value
        )
    }

    fun exportEditorDeckAsCockatriceXml(): String {
        return DeckSerializer.toCockatriceXml(
            deckName = _deckEditorName.value,
            entries = _deckEditorEntries.value
        )
    }

    fun setDeckEditorStatus(message: String) {
        _deckEditorStatus.value = message
    }

    fun onDeckInputChange(newInput: String) {
        _deckInput.value = newInput
    }



    fun selectCommanderName(name: String?) {
        _selectedCommanderName.value = name
        viewModelScope.launch {
            refreshLocalDeckSummaryAndSyncRoom(deckChanged = true)
        }
    }

    fun selectOpponentDeckId(deckId: String?) {
        _selectedOpponentDeckId.value = deckId
    }

    fun clearDeckImportStatus() {
        _deckImportStatus.value = null
    }

    fun importDeckFromUri(uri: Uri, fallbackFileName: String? = null) {
        viewModelScope.launch {
            _isImportingDeck.value = true
            val token = beginLoading(
                kind = AppLoadingKind.DECK,
                title = "Importing Deck",
                subtitle = fallbackFileName ?: "Reading deck file..."
            )
            try {
                val content = withContext(Dispatchers.IO) {
                    runCatching {
                        getApplication<Application>().contentResolver.openInputStream(uri)
                            ?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() }
                    }.getOrNull()
                }
                if (!content.isNullOrBlank()) {
                    updateLoading(token, subtitle = "Resolving Oracle cards...")
                    val suggestedName = fallbackFileName
                        ?.substringBeforeLast(".")
                        ?.takeIf { it.isNotBlank() }
                    applyAndPersistImportedDeck(
                        rawContent = content,
                        fallbackDeckName = suggestedName ?: "Imported File Deck",
                        sourceLabel = fallbackFileName ?: "file"
                    )
                } else {
                    _deckImportStatus.value = "Could not read deck file."
                }
            } finally {
                _isImportingDeck.value = false
                endLoading(token)
            }
        }
    }

    fun importDeckFromClipboardText(clipboardText: String, customDeckName: String? = null) {
        val trimmed = clipboardText.trim()
        if (trimmed.isEmpty()) {
            _deckImportStatus.value = "Clipboard is empty."
            return
        }
        viewModelScope.launch {
            _isImportingDeck.value = true
            val token = beginLoading(
                kind = AppLoadingKind.DECK,
                title = "Importing Deck",
                subtitle = customDeckName?.trim()?.takeIf { it.isNotEmpty() } ?: "Resolving clipboard decklist..."
            )
            try {
                applyAndPersistImportedDeck(
                    rawContent = trimmed,
                    fallbackDeckName = customDeckName?.trim()?.takeIf { it.isNotEmpty() } ?: "Clipboard Deck",
                    sourceLabel = "clipboard"
                )
            } finally {
                _isImportingDeck.value = false
                endLoading(token)
            }
        }
    }

    fun importDeckFromUrl(rawUrl: String, customDeckName: String? = null) {
        val trimmedUrl = rawUrl.trim()
        if (trimmedUrl.isEmpty()) {
            _deckImportStatus.value = "Please enter a valid deck URL."
            return
        }
        viewModelScope.launch {
            _isImportingDeck.value = true
            _deckImportStatus.value = "Fetching deck from URL..."
            val token = beginLoading(
                kind = AppLoadingKind.DECK,
                title = "Importing Deck",
                subtitle = "Fetching decklist from URL..."
            )
            try {
                val resolvedUrl = resolveDeckDownloadUrl(trimmedUrl)
                val fetchResult = withContext(Dispatchers.IO) {
                    runCatching {
                        val response = httpClient.get(resolvedUrl) {
                            header(HttpHeaders.UserAgent, "OmniSlate/1.0 (Android; Cockatrice-compatible)")
                            header(HttpHeaders.Accept, "application/json, text/plain, application/xml, */*")
                        }
                        if (!response.status.isSuccess()) {
                            error("HTTP ${response.status.value} from server")
                        }
                        response.bodyAsText()
                    }
                }
                fetchResult.onSuccess { body ->
                    if (body.isBlank()) {
                        _deckImportStatus.value = "Server returned an empty deck response."
                    } else {
                        updateLoading(token, subtitle = "Resolving Oracle cards...")
                        applyAndPersistImportedDeck(
                            rawContent = body,
                            fallbackDeckName = customDeckName?.trim()?.takeIf { it.isNotEmpty() }
                                ?: guessDeckNameFromUrl(trimmedUrl),
                            sourceLabel = "URL"
                        )
                    }
                }.onFailure { err ->
                    _deckImportStatus.value = "Failed to import from URL: ${err.message ?: "Network error"}"
                }
            } finally {
                _isImportingDeck.value = false
                endLoading(token)
            }
        }
    }

    fun loadPreconCatalog(forceRefresh: Boolean = false) {
        if (forceRefresh) {
            preconPrefetchFailed.clear()
        }
        if (_cachedPreconDecks.value.isEmpty()) {
            viewModelScope.launch {
                val diskDecks = preconRepository.readCachedDecksMap()
                if (diskDecks.isNotEmpty()) {
                    _cachedPreconDecks.value = diskDecks + _cachedPreconDecks.value
                }
            }
        }
        loadPreconSetNames(forceRefresh = forceRefresh)
        if (preconCatalogJob?.isActive == true && !forceRefresh) return
        if (forceRefresh) preconCatalogJob?.cancel()
        preconCatalogJob = viewModelScope.launch {
            _preconCatalogError.value = null
            var hasDisplayedData = _preconCatalog.value.isNotEmpty()
            var needsRemoteFetch = forceRefresh || !hasDisplayedData

            if (!forceRefresh && !hasDisplayedData) {
                val cached = preconRepository.readCachedCatalog()
                if (cached != null) {
                    _preconCatalog.value = cached.decks
                    _preconCatalogDate.value = cached.catalogDate
                    hasDisplayedData = true
                    needsRemoteFetch = cached.isStale
                }
            }

            if (!needsRemoteFetch) return@launch

            _isLoadingPreconCatalog.value = true
            try {
                val result = runCatching { preconRepository.fetchCatalog(forceRefresh = true) }
                result.onSuccess { fresh ->
                    _preconCatalog.value = fresh.decks
                    _preconCatalogDate.value = fresh.catalogDate
                    _preconCatalogError.value = null
                }.onFailure { err ->
                    if (err is kotlinx.coroutines.CancellationException) throw err
                    if (!hasDisplayedData || forceRefresh) {
                        _preconCatalogError.value =
                            "Could not reach MTGJSON catalog: ${err.message ?: "Check your connection"}"
                    }
                }
            } finally {
                _isLoadingPreconCatalog.value = false
            }
        }
    }

    private fun loadPreconSetNames(forceRefresh: Boolean = false) {
        if (preconSetNamesJob?.isActive == true && !forceRefresh) return
        if (forceRefresh) preconSetNamesJob?.cancel()
        preconSetNamesJob = viewModelScope.launch {
            var needsRemote = forceRefresh || _preconSetNames.value.isEmpty()
            if (!forceRefresh && _preconSetNames.value.isEmpty()) {
                val cached = preconRepository.readCachedSetNames()
                if (cached != null) {
                    _preconSetNames.value = cached.first
                    needsRemote = cached.second
                }
            }
            if (!needsRemote) return@launch
            runCatching { preconRepository.fetchSetNames(forceRefresh = true) }
                .onSuccess { map ->
                    if (map.isNotEmpty()) {
                        _preconSetNames.value = map
                    }
                }
                .onFailure { err ->
                    if (err is kotlinx.coroutines.CancellationException) throw err
                }
        }
    }

    fun prefetchPreconDeckMetadata(summary: PreconDeckSummary) {
        val key = summary.fileName
        if (key.isBlank()) return
        val existing = _cachedPreconDecks.value[key]
        if (existing != null && existing.schemaVersion >= LoadedPreconDeck.CURRENT_SCHEMA_VERSION) {
            return
        }
        if (key in preconPrefetchFailed || !preconPrefetchInFlight.add(key)) return
        viewModelScope.launch {
            try {
                preconPrefetchSemaphore.acquire()
                try {
                    val current = _cachedPreconDecks.value[key]
                    if (current != null && current.schemaVersion >= LoadedPreconDeck.CURRENT_SCHEMA_VERSION) {
                        return@launch
                    }
                    val loaded = preconRepository.loadPreconDeck(summary)
                    _cachedPreconDecks.value = _cachedPreconDecks.value + (key to loaded)
                } finally {
                    preconPrefetchSemaphore.release()
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: Throwable) {
                preconPrefetchFailed.add(key)
            } finally {
                preconPrefetchInFlight.remove(key)
            }
        }
    }

    suspend fun previewPreconDeck(summary: PreconDeckSummary): Result<LoadedPreconDeck> =
        runCatching { preconRepository.loadPreconDeck(summary) }
            .onSuccess { loaded ->
                _cachedPreconDecks.value = _cachedPreconDecks.value + (summary.fileName to loaded)
            }

    fun importPreconDeck(
        summary: PreconDeckSummary,
        preloaded: LoadedPreconDeck? = null,
        onComplete: ((success: Boolean, message: String) -> Unit)? = null
    ) {
        if (_isImportingDeck.value) return
        viewModelScope.launch {
            _isImportingDeck.value = true
            _deckImportStatus.value = "Importing precon \"${summary.name}\"..."
            val token = beginLoading(
                kind = AppLoadingKind.DECK,
                title = "Importing Precon",
                subtitle = if (preloaded != null) {
                    "Resolving Oracle cards for ${summary.name}..."
                } else {
                    "Downloading ${summary.name}..."
                }
            )
            try {
                val loadResult = if (preloaded != null) {
                    Result.success(preloaded)
                } else {
                    runCatching { preconRepository.loadPreconDeck(summary) }
                }
                loadResult.onSuccess { loaded ->
                    _cachedPreconDecks.value = _cachedPreconDecks.value + (summary.fileName to loaded)
                    updateLoading(token, subtitle = "Resolving Oracle cards...")
                    applyAndPersistImportedDeck(
                        rawContent = loaded.rawPlaintext,
                        fallbackDeckName = loaded.summary.name,
                        sourceLabel = "MTGJSON Precon",
                        explicitFormatOverride = loaded.playFormat
                    )
                    val msg = _deckImportStatus.value
                        ?: "Loaded \"${loaded.summary.name}\" (${loaded.totalCardCount} cards)"
                    onComplete?.invoke(true, msg)
                }.onFailure { err ->
                    val errMsg = "Failed to import precon: ${err.message ?: "Network error"}"
                    _deckImportStatus.value = errMsg
                    onComplete?.invoke(false, errMsg)
                }
            } finally {
                _isImportingDeck.value = false
                endLoading(token)
            }
        }
    }

    private suspend fun applyAndPersistImportedDeck(
        rawContent: String,
        fallbackDeckName: String,
        sourceLabel: String,
        explicitFormatOverride: PlayFormat? = null
    ) {
        _deckInput.value = rawContent
        val parsed = deckParser.parse(rawContent)
        _deckParseResult.value = parsed

        val totalCount = parsed.totalResolvedCount + parsed.unrecognizedCards.sumOf { it.quantity }
        if (totalCount == 0) {
            _deckImportStatus.value = "No recognizable deck entries found in $sourceLabel."
            return
        }

        val finalDeckName = parsed.deckName?.takeIf { it.isNotBlank() } ?: fallbackDeckName
        _deckNameInput.value = finalDeckName

        val explicitCommanders = (
            parsed.commanderCards.map { it.card.name } +
                parsed.unrecognizedCards.filter { it.zone == DeckZone.COMMANDER }.map { it.name }
            ).distinctBy { it.lowercase() }
        val chosenCommander = when {
            explicitCommanders.isNotEmpty() -> explicitCommanders.joinToString(" & ")
            else -> parsed.resolvedCards.firstOrNull {
                it.card.typeLine.contains("Legendary", ignoreCase = true)
            }?.card?.name
        }
        _selectedCommanderName.value = chosenCommander

        if (_selectedCard.value == null) {
            _selectedCard.value = parsed.resolvedCards.firstOrNull()?.card
        }

        val existingDeck = _savedDecks.value
            .firstOrNull { it.name.equals(finalDeckName, ignoreCase = true) }
        val existingId = existingDeck?.deckId
            ?: UUID.randomUUID().toString().take(8)

        val editorList = DeckSerializer.fromParseResult(parsed)
        val resolvedPlayFormat = explicitFormatOverride ?: PlayFormat.resolve(
            formatLabel = existingDeck?.formatLabel ?: parsed.detectedFormat.displayName,
            entries = editorList,
            defaultFallback = PlayFormat.fromStoredName(_appSettings.value.defaultDeckFormat)
        )
        val summary = PublicDeckSummary.fromEditorEntries(
            deckName = finalDeckName,
            formatLabel = resolvedPlayFormat.shortLabel,
            entries = editorList
        )
        val spotlightUri = summary.commanderImageUri
            ?: editorList.firstOrNull { it.card?.imageUriNormal != null }?.card?.imageUriNormal

        val (embeddedCoverName, embeddedCoverUri) =
            UserDeckBackupManager.extractCoverCardMetadata(rawContent)

        val savedDeck = SavedDeck(
            deckId = existingId,
            name = finalDeckName,
            commanderName = chosenCommander,
            rawContent = rawContent,
            formatLabel = resolvedPlayFormat.shortLabel,
            cardCount = totalCount,
            commanderImageUri = spotlightUri,
            colorIdentity = summary.colorIdentity,
            averageCmc = summary.averageCmc,
            mainboardCount = summary.mainboardCount,
            sideboardCount = summary.sideboardCount,
            creatureCount = summary.creatureCount,
            spellCount = summary.spellCount,
            artifactEnchantmentCount = summary.artifactEnchantmentCount,
            landCount = summary.landCount,
            coverCardName = existingDeck?.coverCardName ?: embeddedCoverName,
            coverCardImageUri = existingDeck?.coverCardImageUri ?: embeddedCoverUri,
            preferredTabletopThemeId = existingDeck?.preferredTabletopThemeId,
            preferredPlaymatPattern = existingDeck?.preferredPlaymatPattern,
            preferredCardSleeveId = existingDeck?.preferredCardSleeveId,
            preferredCustomThemeSlotId = existingDeck?.preferredCustomThemeSlotId
        )
        persistenceRepository.saveDeck(savedDeck)
        persistenceRepository.saveLastUsedDeckId(savedDeck.deckId)
        _savedDecks.value = persistenceRepository.listSavedDecks()
        viewModelScope.launch {
            userDeckBackupManager.backupDeck(savedDeck)
        }
        _deckEditorName.value = finalDeckName
        _deckEditorFormat.value = resolvedPlayFormat
        _deckEditorEntries.value = editorList
        _sessionSideboardEntries.value = editorList
        _hasSessionSideboardSwaps.value = false
        _deckImportStatus.value =
            "Loaded \"$finalDeckName\" ($totalCount cards • ${resolvedPlayFormat.shortLabel})"
        refreshLocalDeckSummaryAndSyncRoom(deckChanged = true)
    }

    internal fun resolveDeckDownloadUrl(rawUrl: String): String {
        val url = rawUrl.trim()
        // Archidekt: https://archidekt.com/decks/123456/... -> https://archidekt.com/api/decks/123456/
        val archidektMatch = Regex("""archidekt\.com/decks/(\d+)""", RegexOption.IGNORE_CASE).find(url)
        if (archidektMatch != null) {
            return "https://archidekt.com/api/decks/${archidektMatch.groupValues[1]}/"
        }
        // MTGGoldfish: https://www.mtggoldfish.com/deck/123456#paper -> https://www.mtggoldfish.com/deck/download/123456
        val goldfishMatch = Regex("""mtggoldfish\.com/deck/(\d+)""", RegexOption.IGNORE_CASE).find(url)
        if (goldfishMatch != null) {
            return "https://www.mtggoldfish.com/deck/download/${goldfishMatch.groupValues[1]}"
        }
        // TappedOut: https://tappedout.net/mtg-decks/my-deck/ -> https://tappedout.net/mtg-decks/my-deck/?fmt=txt
        val tappedOutMatch = Regex("""tappedout\.net/mtg-decks/([^/?#]+)""", RegexOption.IGNORE_CASE).find(url)
        if (tappedOutMatch != null && !url.contains("fmt=")) {
            return "https://tappedout.net/mtg-decks/${tappedOutMatch.groupValues[1]}/?fmt=txt"
        }
        // Deckstats: https://deckstats.net/decks/12345/67890-my-deck -> append ?include_comments=1&export_dec=1
        if (url.contains("deckstats.net/decks/", ignoreCase = true) && !url.contains("export_")) {
            val separator = if (url.contains("?")) "&" else "?"
            return "${url}${separator}include_comments=1&export_txt=1"
        }
        // Moxfield: https://www.moxfield.com/decks/<publicId> -> https://api2.moxfield.com/v3/decks/all/<publicId>
        val moxfieldMatch = Regex("""moxfield\.com/decks/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE).find(url)
        if (moxfieldMatch != null) {
            return "https://api2.moxfield.com/v3/decks/all/${moxfieldMatch.groupValues[1]}"
        }
        return url
    }

    private fun guessDeckNameFromUrl(url: String): String {
        val lastSegment = url.substringBefore("?").substringBefore("#").trimEnd('/').substringAfterLast('/')
        return lastSegment
            .substringBeforeLast(".")
            .replace('-', ' ')
            .replace('_', ' ')
            .trim()
            .takeIf { it.isNotEmpty() }
            ?: "Online Imported Deck"
    }



    fun loadSavedDeck(deck: SavedDeck) {
        _deckNameInput.value = deck.name
        _deckInput.value = deck.rawContent
        _selectedCommanderName.value = deck.commanderName
        _deckImportStatus.value = "Loaded \"${deck.name}\" (${deck.cardCount} cards)"
        viewModelScope.launch {
            persistenceRepository.saveLastUsedDeckId(deck.deckId)
        }
        parseDeckInput(showOverlay = true, loadingDeckName = deck.name)
    }

    fun deleteSavedDeck(deckId: String) {
        viewModelScope.launch {
            val deletingDeck = _savedDecks.value.firstOrNull { it.deckId == deckId }
            val wasActive = deletingDeck != null &&
                _deckNameInput.value.equals(deletingDeck.name, ignoreCase = true)
            persistenceRepository.deleteDeck(deckId)
            if (deletingDeck != null) {
                userDeckBackupManager.deleteDeckBackup(deletingDeck)
            }
            if (_selectedOpponentDeckId.value == deckId) {
                _selectedOpponentDeckId.value = null
            }
            val remaining = persistenceRepository.listSavedDecks()
            _savedDecks.value = remaining
            if (wasActive) {
                val nextDeck = remaining.firstOrNull()
                if (nextDeck != null) {
                    loadSavedDeck(nextDeck)
                } else {
                    _deckNameInput.value = ""
                    _deckInput.value = ""
                    _deckParseResult.value = null
                    _selectedCommanderName.value = null
                }
            }
        }
    }

    fun renameSavedDeck(deckId: String, newName: String) {
        val trimmedName = newName.trim()
        if (trimmedName.isEmpty()) return
        viewModelScope.launch {
            val existing = _savedDecks.value.firstOrNull { it.deckId == deckId } ?: return@launch
            if (existing.name == trimmedName) return@launch

            val updatedRawContent = rewriteDeckNameInRawContent(existing.rawContent, trimmedName)
            val renamed = existing.copy(
                name = trimmedName,
                rawContent = updatedRawContent,
                lastUpdatedTimestamp = System.currentTimeMillis()
            )
            persistenceRepository.saveDeck(renamed)
            _savedDecks.value = persistenceRepository.listSavedDecks()
            userDeckBackupManager.renameDeckBackup(existing, renamed)

            val wasActive = _deckNameInput.value.equals(existing.name, ignoreCase = true)
            if (wasActive) {
                _deckNameInput.value = trimmedName
                _deckInput.value = updatedRawContent
                parseDeckInput()
                refreshLocalDeckSummaryAndSyncRoom(deckChanged = false)
            }
            if (_deckEditorName.value.equals(existing.name, ignoreCase = true)) {
                _deckEditorName.value = trimmedName
                _deckEditorStatus.value = "Renamed deck to \"$trimmedName\""
            }
        }
    }

    private fun rewriteDeckNameInRawContent(rawContent: String, newName: String): String {
        val trimmed = rawContent.trimStart()
        return when {
            trimmed.startsWith("About", ignoreCase = true) -> {
                rawContent.replaceFirst(
                    Regex("""(?m)^Name\s+.*$"""),
                    "Name ${Regex.escapeReplacement(newName)}"
                )
            }
            trimmed.contains("<deckname>", ignoreCase = true) -> {
                val escaped = newName
                    .replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;")
                rawContent.replaceFirst(
                    Regex("""<deckname>.*?</deckname>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)),
                    "<deckname>${Regex.escapeReplacement(escaped)}</deckname>"
                )
            }
            else -> rawContent
        }
    }

    fun updateSavedDeckCoverCard(
        deckId: String,
        coverCardName: String?,
        coverCardImageUri: String?
    ) {
        viewModelScope.launch {
            val existing = _savedDecks.value.firstOrNull { it.deckId == deckId } ?: return@launch
            val updated = existing.copy(
                coverCardName = coverCardName?.trim()?.takeIf { it.isNotEmpty() },
                coverCardImageUri = coverCardImageUri?.trim()?.takeIf { it.isNotEmpty() },
                lastUpdatedTimestamp = System.currentTimeMillis()
            )
            persistenceRepository.saveDeck(updated)
            _savedDecks.value = persistenceRepository.listSavedDecks()
            userDeckBackupManager.backupDeck(updated)
            if (_deckEditorName.value.equals(existing.name, ignoreCase = true)) {
                _deckEditorStatus.value = if (updated.coverCardName != null) {
                    "Updated cover card for \"${updated.name}\" to ${updated.coverCardName}"
                } else {
                    "Reset cover card for \"${updated.name}\" to default"
                }
            }
        }
    }

    fun updateSavedDeckThemeProfile(
        deckId: String,
        preferredTabletopThemeId: String?,
        preferredPlaymatPattern: String?,
        preferredCardSleeveId: String?,
        preferredCustomThemeSlotId: String?
    ) {
        viewModelScope.launch {
            val existing = _savedDecks.value.firstOrNull { it.deckId == deckId } ?: return@launch
            val updated = existing.copy(
                preferredTabletopThemeId = preferredTabletopThemeId?.trim()?.takeIf { it.isNotEmpty() },
                preferredPlaymatPattern = preferredPlaymatPattern?.trim()?.takeIf { it.isNotEmpty() },
                preferredCardSleeveId = preferredCardSleeveId?.trim()?.takeIf { it.isNotEmpty() },
                preferredCustomThemeSlotId = preferredCustomThemeSlotId?.trim()?.takeIf { it.isNotEmpty() },
                lastUpdatedTimestamp = System.currentTimeMillis()
            )
            persistenceRepository.saveDeck(updated)
            _savedDecks.value = persistenceRepository.listSavedDecks()
            userDeckBackupManager.backupDeck(updated)
        }
    }

    fun clearDeckBackupStatus() {
        _deckBackupStatus.value = null
    }

    fun linkAndSyncBackupFolder(treeUri: Uri) {
        viewModelScope.launch {
            _isSyncingBackupFolder.value = true
            try {
                val info = userDeckBackupManager.setLinkedTreeUri(treeUri)
                _backupFolderInfo.value = info
                val restoredCount = restoreFromTreeUriInternal(treeUri)
                val allDecks = persistenceRepository.listSavedDecks()
                _savedDecks.value = allDecks
                val backedUpCount = userDeckBackupManager.syncAllDecks(allDecks)
                _deckBackupStatus.value = buildString {
                    append("Linked ${info.displayPath}")
                    if (restoredCount > 0) append(" • Restored $restoredCount deck(s)")
                    append(" • Synced $backedUpCount deck(s)")
                }
            } finally {
                _isSyncingBackupFolder.value = false
            }
        }
    }

    fun restoreDecksFromLinkedFolder() {
        val treeUri = userDeckBackupManager.getLinkedTreeUri()
        if (treeUri == null) {
            _deckBackupStatus.value = "Choose your backup folder (e.g. Documents/OmniSlate/Decks) to restore decks."
            return
        }
        viewModelScope.launch {
            _isSyncingBackupFolder.value = true
            val token = beginLoading(
                kind = AppLoadingKind.DECK,
                title = "Restoring Decks",
                subtitle = "Reading linked backup folder..."
            )
            try {
                val restoredCount = restoreFromTreeUriInternal(treeUri)
                val allDecks = persistenceRepository.listSavedDecks()
                _savedDecks.value = allDecks
                val backedUpCount = userDeckBackupManager.syncAllDecks(allDecks)
                _deckBackupStatus.value = if (restoredCount > 0) {
                    "Restored $restoredCount deck(s) • Synced $backedUpCount deck(s)"
                } else {
                    "All $backedUpCount deck(s) are already up to date in ${_backupFolderInfo.value.displayPath}"
                }
            } finally {
                _isSyncingBackupFolder.value = false
                endLoading(token)
            }
        }
    }

    private suspend fun restoreFromTreeUriInternal(treeUri: Uri): Int {
        val files = userDeckBackupManager.readDecksFromTreeUri(treeUri)
        if (files.isEmpty()) return 0

        val existingByName = persistenceRepository.listSavedDecks()
            .associateBy { it.name.lowercase() }
            .toMutableMap()
        var restoredCount = 0
        var firstRestored: SavedDeck? = null

        for (file in files) {
            val parsed = runCatching { deckParser.parse(file.content) }.getOrNull() ?: continue
            val totalCount = parsed.totalResolvedCount + parsed.unrecognizedCards.sumOf { it.quantity }
            if (totalCount <= 0) continue

            val fallbackName = file.fileName.substringBeforeLast('.').trim().ifEmpty { "Restored Deck" }
            val finalDeckName = parsed.deckName?.takeIf { it.isNotBlank() } ?: fallbackName
            if (existingByName.containsKey(finalDeckName.lowercase())) continue

            val explicitCommanders = (
                parsed.commanderCards.map { it.card.name } +
                    parsed.unrecognizedCards.filter { it.zone == DeckZone.COMMANDER }.map { it.name }
                ).distinct()
            val chosenCommander = when {
                explicitCommanders.isNotEmpty() -> explicitCommanders.joinToString(" & ")
                else -> parsed.resolvedCards.firstOrNull {
                    it.card.typeLine.contains("Legendary", ignoreCase = true)
                }?.card?.name
            }

            val editorList = DeckSerializer.fromParseResult(parsed)
            val resolvedPlayFormat = PlayFormat.resolve(
                formatLabel = parsed.detectedFormat.displayName,
                entries = editorList,
                defaultFallback = PlayFormat.fromStoredName(_appSettings.value.defaultDeckFormat)
            )
            val summary = PublicDeckSummary.fromEditorEntries(
                deckName = finalDeckName,
                formatLabel = resolvedPlayFormat.displayName,
                entries = editorList
            )
            val spotlightUri = summary.commanderImageUri
                ?: editorList.firstOrNull { it.card?.imageUriNormal != null }?.card?.imageUriNormal

            val savedDeck = SavedDeck(
                deckId = UUID.randomUUID().toString().take(8),
                name = finalDeckName,
                commanderName = chosenCommander,
                rawContent = file.content,
                formatLabel = resolvedPlayFormat.displayName,
                cardCount = totalCount,
                commanderImageUri = spotlightUri,
                colorIdentity = summary.colorIdentity,
                averageCmc = summary.averageCmc,
                mainboardCount = summary.mainboardCount,
                sideboardCount = summary.sideboardCount,
                creatureCount = summary.creatureCount,
                spellCount = summary.spellCount,
                artifactEnchantmentCount = summary.artifactEnchantmentCount,
                landCount = summary.landCount,
                coverCardName = file.coverCardName,
                coverCardImageUri = file.coverCardImageUri
            )
            persistenceRepository.saveDeck(savedDeck)
            existingByName[finalDeckName.lowercase()] = savedDeck
            if (firstRestored == null) {
                firstRestored = savedDeck
            }
            restoredCount++
        }

        if (firstRestored != null && _deckInput.value.isBlank()) {
            loadSavedDeck(firstRestored)
        }
        return restoredCount
    }

    suspend fun loadCoverCardOptionsForDeck(deck: SavedDeck): List<CoverCardOption> {
        val parsed = runCatching { deckParser.parse(deck.rawContent) }.getOrNull() ?: return emptyList()
        val zonePriority = mapOf(
            DeckZone.COMMANDER to 0,
            DeckZone.MAIN to 1,
            DeckZone.SIDEBOARD to 2
        )
        return parsed.resolvedCards
            .mapNotNull { resolved ->
                val uri = resolved.customImageUri ?: resolved.card.imageUriNormal ?: return@mapNotNull null
                val zoneLabel = when (resolved.zone) {
                    DeckZone.COMMANDER -> "Commander"
                    DeckZone.MAIN -> "Mainboard"
                    DeckZone.SIDEBOARD -> "Sideboard"
                }
                Triple(
                    zonePriority[resolved.zone] ?: 3,
                    resolved.card.name.lowercase(),
                    CoverCardOption(
                        name = resolved.card.name,
                        imageUri = uri,
                        subtitle = "$zoneLabel • ${resolved.card.typeLine.substringBefore("—").trim()}"
                    )
                )
            }
            .sortedWith(compareBy<Triple<Int, String, CoverCardOption>> { it.first }.thenBy { it.second })
            .map { it.third }
            .distinctBy { it.name.lowercase() }
    }

    suspend fun searchCoverCardOptionsInDb(rawQuery: String): List<CoverCardOption> {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return emptyList()
        val matches = withContext(Dispatchers.IO) {
            val ftsQuery = buildFtsPrefixQuery(trimmed)
            val ftsMatches = if (ftsQuery != null) {
                runCatching {
                    cardDao.searchCardsFts(ftsQuery = ftsQuery, rawQuery = trimmed, limit = 40)
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            ftsMatches.ifEmpty {
                cardDao.searchCardsByNameOrType(query = trimmed, limit = 40)
            }
        }
        return matches
            .mapNotNull { card ->
                val uri = card.imageUriNormal ?: return@mapNotNull null
                CoverCardOption(
                    name = card.name,
                    imageUri = uri,
                    subtitle = card.typeLine.substringBefore("—").trim()
                )
            }
            .distinctBy { it.name.lowercase() }
    }



    fun parseDeckInput(
        showOverlay: Boolean = false,
        loadingDeckName: String? = null
    ) {
        deckParseJob?.cancel()
        deckParseJob = viewModelScope.launch {
            parseDeckInputInternal(
                showOverlay = showOverlay,
                loadingDeckName = loadingDeckName
            )
        }
    }

    private suspend fun parseDeckInputInternal(
        showOverlay: Boolean,
        loadingDeckName: String? = null
    ) {
        val raw = _deckInput.value
        if (raw.isBlank()) {
            _deckParseResult.value = null
            return
        }
        val token = if (showOverlay) {
            beginLoading(
                kind = AppLoadingKind.DECK,
                title = "Loading Deck",
                subtitle = loadingDeckName?.takeIf { it.isNotBlank() }
                    ?: _deckNameInput.value.trim().takeIf { it.isNotEmpty() }
                    ?: "Resolving Oracle cards..."
            )
        } else {
            null
        }
        try {
            val result = deckParser.parse(raw)
            val totalCount = result.totalResolvedCount + result.unrecognizedCards.sumOf { it.quantity }
            if (totalCount == 0) {
                _deckParseResult.value = null
                return
            }
            _deckParseResult.value = result
            val resolvedName = result.deckName?.takeIf { it.isNotBlank() } ?: _deckNameInput.value
            if (!result.deckName.isNullOrBlank()) {
                _deckNameInput.value = result.deckName
            }
            _deckEditorName.value = resolvedName.ifBlank { "Custom Deck" }
            val editorList = DeckSerializer.fromParseResult(result)
            _deckEditorEntries.value = editorList
            _sessionSideboardEntries.value = editorList
            _hasSessionSideboardSwaps.value = false
            val explicitCommanders = (
                result.commanderCards.map { it.card.name } +
                    result.unrecognizedCards.filter { it.zone == DeckZone.COMMANDER }.map { it.name }
                ).distinctBy { it.lowercase() }
            if (explicitCommanders.isNotEmpty()) {
                _selectedCommanderName.value = explicitCommanders.joinToString(" & ")
            } else if (_selectedCommanderName.value == null) {
                val legendaryCandidate = result.resolvedCards.firstOrNull {
                    it.card.typeLine.contains("Legendary", ignoreCase = true)
                }?.card?.name
                _selectedCommanderName.value = legendaryCandidate
            }
            val matchingSaved = _savedDecks.value.firstOrNull {
                it.name.equals(resolvedName, ignoreCase = true)
            }
            _deckEditorFormat.value = PlayFormat.resolve(
                formatLabel = matchingSaved?.formatLabel,
                entries = editorList,
                defaultFallback = PlayFormat.fromStoredName(_appSettings.value.defaultDeckFormat)
            )
            if (_selectedCard.value == null) {
                _selectedCard.value = result.resolvedCards.firstOrNull()?.card
            }
            refreshLocalDeckSummaryAndSyncRoom(deckChanged = true)
        } finally {
            if (token != null) {
                endLoading(token)
            }
        }
    }

    fun swapSessionSideboardCard(
        cardName: String,
        fromZone: DeckZone,
        toZone: DeckZone
    ) {
        if (fromZone == toZone) return
        val current = _sessionSideboardEntries.value.toMutableList()
        val srcIdx = current.indexOfFirst { it.zone == fromZone && it.name.equals(cardName, ignoreCase = true) }
        if (srcIdx < 0) return

        val srcEntry = current[srcIdx]
        if (srcEntry.quantity <= 1) {
            current.removeAt(srcIdx)
        } else {
            current[srcIdx] = srcEntry.copy(quantity = srcEntry.quantity - 1)
        }

        val dstIdx = current.indexOfFirst { it.zone == toZone && it.name.equals(cardName, ignoreCase = true) }
        if (dstIdx >= 0) {
            val dst = current[dstIdx]
            current[dstIdx] = dst.copy(quantity = dst.quantity + 1)
        } else {
            current.add(srcEntry.copy(quantity = 1, zone = toZone))
        }

        _sessionSideboardEntries.value = current
        _hasSessionSideboardSwaps.value = true
        if (fromZone == DeckZone.COMMANDER && toZone != DeckZone.COMMANDER) {
            _selectedCommanderName.value = current.firstOrNull { it.zone == DeckZone.COMMANDER }?.name
        } else if (toZone == DeckZone.COMMANDER) {
            _selectedCommanderName.value = srcEntry.name
        }
        viewModelScope.launch {
            refreshLocalDeckSummaryAndSyncRoom(deckChanged = true)
        }
    }

    fun resetSessionSideboardSwaps() {
        val parsed = _deckParseResult.value ?: return
        _sessionSideboardEntries.value = DeckSerializer.fromParseResult(parsed)
        _hasSessionSideboardSwaps.value = false
        viewModelScope.launch {
            refreshLocalDeckSummaryAndSyncRoom(deckChanged = true)
        }
    }

    fun onLocalPlayerDisplayNameChange(newName: String) {
        _localPlayerDisplayName.value = newName
        viewModelScope.launch {
            val code = localFriendCode.value
            if (code.isNotEmpty()) {
                friendsRepository.saveLocalProfile(
                    LocalFriendProfile(friendCode = code, displayName = newName)
                )
                multiplayerManager.updateLocalDisplayName(newName, _savedFriends.value)
            }
            when (multiplayerRole.value) {
                MultiplayerRole.HOST -> rebuildAndBroadcastHostRoomState()
                MultiplayerRole.GUEST -> sendLocalGuestDeckAndRoomStatusToHost(updateDeck = false)
                MultiplayerRole.SOLO -> Unit
            }
        }
    }

    fun addFriendByCode(rawCode: String) {
        val code = FriendsRepository.normalizeFriendCode(rawCode)
        if (code.length < 4 || code.equals(localFriendCode.value, ignoreCase = true)) return
        viewModelScope.launch {
            val existing = _savedFriends.value.firstOrNull {
                it.friendCode.equals(code, ignoreCase = true)
            }
            val discoveredName = onlineFriends.value[code]?.displayName?.trim()?.takeIf { it.isNotEmpty() }
            if (existing?.status == FriendRelationStatus.INCOMING_REQUEST) {
                // If they already sent us a request, adding their code confirms the friendship!
                _savedFriends.value = friendsRepository.confirmFriend(
                    friendCode = code,
                    displayName = discoveredName ?: existing.displayName
                )
                multiplayerManager.sendFriendAccept(code)
            } else {
                val targetStatus = if (existing?.status == FriendRelationStatus.CONFIRMED) {
                    FriendRelationStatus.CONFIRMED
                } else {
                    FriendRelationStatus.SENT
                }
                val updated = friendsRepository.addOrUpdateFriend(
                    friendCode = code,
                    displayName = discoveredName ?: existing?.displayName ?: "Player ($code)",
                    status = targetStatus
                )
                _savedFriends.value = updated
                multiplayerManager.sendFriendRequestAndPing(code)
            }
        }
    }

    fun confirmFriendRequest(friendCode: String) {
        val code = FriendsRepository.normalizeFriendCode(friendCode)
        if (code.length < 4) return
        viewModelScope.launch {
            val discoveredName = onlineFriends.value[code]?.displayName?.trim()?.takeIf { it.isNotEmpty() }
            _savedFriends.value = friendsRepository.confirmFriend(
                friendCode = code,
                displayName = discoveredName
            )
            multiplayerManager.sendFriendAccept(code)
        }
    }

    fun denyOrCancelFriendRequest(friendCode: String) {
        val code = FriendsRepository.normalizeFriendCode(friendCode)
        if (code.length < 4) return
        viewModelScope.launch {
            _savedFriends.value = friendsRepository.removeFriend(code)
            multiplayerManager.sendFriendDeny(code)
        }
    }

    fun removeSavedFriend(friendCode: String) {
        val code = FriendsRepository.normalizeFriendCode(friendCode)
        viewModelScope.launch {
            _savedFriends.value = friendsRepository.removeFriend(code)
            multiplayerManager.sendFriendDeny(code)
        }
    }

    fun refreshFriendsOnlineStatus() {
        multiplayerManager.pingSavedFriends(_savedFriends.value)
    }

    fun inviteAndConnectFriend(friend: SavedFriend) {
        if (multiplayerRole.value == MultiplayerRole.SOLO || _lobbyRoomState.value == null) {
            openHostRoom(startingLife = _lobbyStartingLife.value)
        } else if (_currentDestination.value != AppDestination.GAME_ROOM &&
            _currentDestination.value != AppDestination.TABLETOP
        ) {
            _currentDestination.value = AppDestination.GAME_ROOM
        }
        multiplayerManager.inviteAndConnectFriend(
            friendCode = friend.friendCode,
            friendName = friend.displayName,
            matchId = _activeMatchState.value?.matchId
        )
    }

    fun acceptIncomingInvite(invite: IncomingMatchInvite) {
        pendingGuestJoinActions.clear()
        guestRoomDecks.clear()
        guestRoomSeatMeta.clear()
        resumeSeatVerifications.clear()
        resumeSeatReportedMeta.clear()
        resumeConflictMessage = null
        seatsWithRealDeck.clear()
        sentResumeHandshakeForRoomId = null
        val isResumingInvite = !invite.resumedMatchId.isNullOrBlank()
        _isResumingMultiplayerMatch.value = isResumingInvite && !invite.hostIsLiveInMatch
        activeResumeTargetMatchId = invite.resumedMatchId
        _isLocalGuestReady.value = isResumingInvite

        if (isResumingInvite) {
            if (!invite.hostIsLiveInMatch) {
                // Host is in PRE_MATCH Resume Room — clear stale local preview and show Resume Room
                _activeMatchState.value = null
            } else if (_activeMatchState.value?.matchId != invite.resumedMatchId) {
                _activeMatchState.value = null
            }
            _lobbyRoomState.value = LobbyRoomState(
                roomId = invite.roomId,
                phase = if (invite.hostIsLiveInMatch) RoomPhase.IN_MATCH else RoomPhase.PRE_MATCH,
                hostSeatPlayerId = invite.hostSeatPlayerId,
                resumedMatchId = invite.resumedMatchId,
                resumedStateVersion = invite.resumedStateVersion,
                resumedTurnNumber = invite.resumedTurnNumber,
                resumedLastUpdatedTimestamp = invite.resumedLastUpdatedMs
            )
        }

        if (invite.hostIsLiveInMatch) {
            // Host is already live on the tabletop — show syncing spinner and request fresh board snapshot
            clearGuestSyncLoadingToken()
            val syncToken = beginLoading(
                kind = AppLoadingKind.MATCH,
                title = "Reconnecting to Match",
                subtitle = "Syncing live board from ${invite.hostDisplayName}..."
            )
            guestSyncLoadingToken = syncToken
            if (_activeMatchState.value == null) {
                _currentDestination.value = AppDestination.GAME_ROOM
            }
            viewModelScope.launch {
                delay(1_500L)
                if (guestSyncLoadingToken == syncToken && multiplayerRole.value == MultiplayerRole.GUEST) {
                    multiplayerManager.requestFullSyncFromHost()
                }
                delay(2_000L)
                if (guestSyncLoadingToken == syncToken && multiplayerRole.value == MultiplayerRole.GUEST) {
                    multiplayerManager.requestFullSyncFromHost()
                }
                delay(6_500L)
                if (guestSyncLoadingToken == syncToken) {
                    clearGuestSyncLoadingToken()
                }
            }
        } else if (isResumingInvite || _currentDestination.value != AppDestination.TABLETOP) {
            _currentDestination.value = AppDestination.GAME_ROOM
        }

        multiplayerManager.acceptIncomingFriendInvite(invite)
    }

    fun dismissIncomingInvite() {
        multiplayerManager.dismissIncomingInvite()
    }

    fun onLobbyStartingLifeChange(startingLife: Int) {
        updateRoomStartingLife(startingLife)
    }

    fun updateRoomStartingLife(startingLife: Int) {
        val clamped = startingLife.coerceIn(1, 999)
        _lobbyStartingLife.value = clamped
        if (multiplayerRole.value == MultiplayerRole.HOST) {
            _lobbyRoomState.update { current ->
                current?.copy(startingLife = clamped, updatedTimestamp = System.currentTimeMillis())
            }
            viewModelScope.launch { rebuildAndBroadcastHostRoomState() }
        }
    }

    fun updateRoomStartingHandSize(handSize: Int) {
        val clamped = handSize.coerceIn(0, 15)
        if (multiplayerRole.value == MultiplayerRole.HOST) {
            _lobbyRoomState.update { current ->
                current?.copy(startingHandSize = clamped, updatedTimestamp = System.currentTimeMillis())
            }
            viewModelScope.launch { rebuildAndBroadcastHostRoomState() }
        }
    }

    fun updateRoomStartingPlayer(
        rule: StartingPlayerRule,
        designatedSeatId: String? = null
    ) {
        if (multiplayerRole.value == MultiplayerRole.HOST) {
            _lobbyRoomState.update { current ->
                current?.copy(
                    startingPlayerRule = rule,
                    designatedFirstPlayerId = designatedSeatId,
                    updatedTimestamp = System.currentTimeMillis()
                )
            }
            viewModelScope.launch { rebuildAndBroadcastHostRoomState() }
        }
    }

    fun toggleRoomOpenDecklists() {
        if (multiplayerRole.value == MultiplayerRole.HOST) {
            _lobbyRoomState.update { current ->
                current?.copy(
                    openDecklists = !current.openDecklists,
                    updatedTimestamp = System.currentTimeMillis()
                )
            }
            viewModelScope.launch { rebuildAndBroadcastHostRoomState() }
        }
    }

    fun toggleRoomAllowUndo() {
        if (multiplayerRole.value == MultiplayerRole.HOST) {
            _lobbyRoomState.update { current ->
                current?.copy(
                    allowUndo = !current.allowUndo,
                    updatedTimestamp = System.currentTimeMillis()
                )
            }
            viewModelScope.launch { rebuildAndBroadcastHostRoomState() }
        }
    }

    fun toggleRoomAllowUndoDuringOtherTurns() {
        if (multiplayerRole.value == MultiplayerRole.HOST) {
            _lobbyRoomState.update { current ->
                current?.copy(
                    allowUndoDuringOtherTurns = !current.allowUndoDuringOtherTurns,
                    updatedTimestamp = System.currentTimeMillis()
                )
            }
            viewModelScope.launch { rebuildAndBroadcastHostRoomState() }
        }
    }

    fun toggleLocalGuestReady() {
        if (multiplayerRole.value != MultiplayerRole.GUEST) return
        val nextReady = !_isLocalGuestReady.value
        _isLocalGuestReady.value = nextReady
        viewModelScope.launch {
            sendLocalGuestDeckAndRoomStatusToHost(updateDeck = false)
        }
    }

    fun rollHighDieInRoom() {
        val roll = Random.nextInt(1, 21)
        when (multiplayerRole.value) {
            MultiplayerRole.HOST -> {
                hostHighRollResult = roll
                val sender = _localPlayerDisplayName.value.trim().ifEmpty { "Host" }
                appendRoomChatOnHost(
                    senderName = sender,
                    text = "🎲 Rolled d20 → $roll",
                    isSystemEvent = true,
                    senderSeatId = localSeatPlayerId.value
                )
                viewModelScope.launch { rebuildAndBroadcastHostRoomState() }
            }
            MultiplayerRole.GUEST -> {
                viewModelScope.launch {
                    sendLocalGuestDeckAndRoomStatusToHost(
                        updateDeck = false,
                        rollResult = roll
                    )
                }
            }
            MultiplayerRole.SOLO -> Unit
        }
    }

    fun sendRoomChatMessage(rawText: String) {
        val trimmed = rawText.trim().take(180)
        if (trimmed.isEmpty()) return
        when (multiplayerRole.value) {
            MultiplayerRole.HOST -> {
                val sender = _localPlayerDisplayName.value.trim().ifEmpty { "Host" }
                appendRoomChatOnHost(
                    senderName = sender,
                    text = trimmed,
                    isSystemEvent = false,
                    senderSeatId = localSeatPlayerId.value
                )
                viewModelScope.launch { rebuildAndBroadcastHostRoomState() }
            }
            MultiplayerRole.GUEST -> {
                viewModelScope.launch {
                    sendLocalGuestDeckAndRoomStatusToHost(
                        updateDeck = false,
                        chatMessage = trimmed
                    )
                }
            }
            MultiplayerRole.SOLO -> {
                val sender = _activeMatchState.value?.playerById(localSeatPlayerId.value)?.name
                    ?: _localPlayerDisplayName.value.trim().ifEmpty { "You" }
                val entry = RoomChatMessage(
                    id = UUID.randomUUID().toString(),
                    senderName = sender,
                    text = trimmed,
                    isSystemEvent = false,
                    senderSeatId = localSeatPlayerId.value,
                    matchElapsedSeconds = _matchElapsedSeconds.value
                )
                _soloChatMessages.update { (it + entry).takeLast(60) }
            }
        }
    }

    private fun appendRoomChatOnHost(
        senderName: String,
        text: String,
        isSystemEvent: Boolean,
        senderSeatId: String? = null,
        matchElapsedSeconds: Long? = if (
            _lobbyRoomState.value?.phase == RoomPhase.IN_MATCH ||
            _currentDestination.value == AppDestination.TABLETOP
        ) {
            _matchElapsedSeconds.value
        } else {
            null
        }
    ) {
        val entry = RoomChatMessage(
            id = UUID.randomUUID().toString(),
            senderName = senderName,
            text = text,
            isSystemEvent = isSystemEvent,
            senderSeatId = senderSeatId,
            matchElapsedSeconds = matchElapsedSeconds
        )
        seenRoomMessageIds.add(entry.id)
        if (senderSeatId != null &&
            senderSeatId != localSeatPlayerId.value &&
            !senderName.equals("Room", ignoreCase = true)
        ) {
            triggerIncomingRoomMessagePopup(entry)
        }
        _lobbyRoomState.update { current ->
            val base = current ?: LobbyRoomState(
                roomId = "room_${localFriendCode.value.ifEmpty { "host" }}",
                hostSeatPlayerId = localSeatPlayerId.value
            )
            base.copy(
                chatLog = (base.chatLog + entry).takeLast(40),
                updatedTimestamp = System.currentTimeMillis()
            )
        }
    }

    fun openHostLobby(startingLife: Int = 40) {
        _lobbyStartingLife.value = startingLife
        multiplayerManager.pingSavedFriends(_savedFriends.value)
        _currentDestination.value = AppDestination.MULTIPLAYER_LOBBY
    }

    fun openHostRoom(startingLife: Int = _lobbyStartingLife.value) {
        pendingGuestJoinActions.clear()
        guestRoomDecks.clear()
        guestRoomSeatMeta.clear()
        resumeSeatVerifications.clear()
        resumeSeatReportedMeta.clear()
        resumeConflictMessage = null
        activeResumeTargetMatchId = null
        sentResumeHandshakeForRoomId = null
        seatsWithRealDeck.clear()
        seenRoomMessageIds.clear()
        pendingGuestActions.clear()
        guestAuthoritativeState = null
        hostLastAckedClientActionIds.clear()
        hostProcessedClientActionIds.clear()
        dismissIncomingRoomMessagePopup()
        hostHighRollResult = null
        roomEverHadConnectedGuests = false
        _isResumingMultiplayerMatch.value = false
        _lobbyStartingLife.value = startingLife
        _activeMatchState.value = null
        multiplayerManager.startHostSession(hostSeatPlayerId = LOCAL_PLAYER_ID)
        multiplayerManager.pingSavedFriends(_savedFriends.value)
        _lobbyRoomState.value = LobbyRoomState(
            roomId = multiplayerManager.currentRoomId() ?: "room_${localFriendCode.value.ifEmpty { "host" }}",
            phase = RoomPhase.PRE_MATCH,
            startingLife = startingLife,
            startingHandSize = 7,
            startingPlayerRule = StartingPlayerRule.RANDOM,
            hostSeatPlayerId = LOCAL_PLAYER_ID
        )
        viewModelScope.launch {
            refreshLocalDeckSummaryAndSyncRoom(deckChanged = false)
            rebuildAndBroadcastHostRoomState()
        }
        _currentDestination.value = AppDestination.GAME_ROOM
    }

    fun addRoomGuestSeat() {
        if (multiplayerRole.value == MultiplayerRole.GUEST) return
        val added = multiplayerManager.addGuestSeat() ?: return
        viewModelScope.launch {
            appendRoomChatOnHost(
                senderName = "Room",
                text = "➕ Added open seat (${added.seatName.substringBefore(" (")}).",
                isSystemEvent = true
            )
            rebuildAndBroadcastHostRoomState()
        }
    }

    fun removeOrKickRoomGuestSeat(seatPlayerId: String) {
        if (multiplayerRole.value == MultiplayerRole.GUEST || seatPlayerId == localSeatPlayerId.value) return
        val kickedName = guestRoomSeatMeta[seatPlayerId]?.displayName
        guestRoomDecks.remove(seatPlayerId)
        guestRoomSeatMeta.remove(seatPlayerId)
        resumeSeatVerifications.remove(seatPlayerId)
        resumeSeatReportedMeta.remove(seatPlayerId)
        pendingGuestJoinActions.remove(seatPlayerId)
        seatsWithRealDeck.remove(seatPlayerId)
        if (hostSeats.value.size > 1) {
            multiplayerManager.removeGuestSeat(seatPlayerId)
        } else {
            multiplayerManager.clearHostGuestSeat(seatPlayerId)
        }
        viewModelScope.launch {
            if (!kickedName.isNullOrBlank()) {
                appendRoomChatOnHost(
                    senderName = "Room",
                    text = "🚫 Removed $kickedName from the room.",
                    isSystemEvent = true
                )
            }
            rebuildAndBroadcastHostRoomState()
        }
    }

    fun moveRoomSeatOrder(seatPlayerId: String, delta: Int) {
        if (multiplayerRole.value == MultiplayerRole.GUEST || seatPlayerId == localSeatPlayerId.value) return
        val currentIds = hostSeats.value.map { it.seatPlayerId }.toMutableList()
        val idx = currentIds.indexOf(seatPlayerId)
        if (idx < 0) return
        val targetIdx = (idx + delta).coerceIn(0, currentIds.lastIndex)
        if (targetIdx == idx) return
        val item = currentIds.removeAt(idx)
        currentIds.add(targetIdx, item)
        multiplayerManager.reorderGuestSeats(currentIds)
        viewModelScope.launch { rebuildAndBroadcastHostRoomState() }
    }

    fun shuffleRoomSeatOrder() {
        if (multiplayerRole.value == MultiplayerRole.GUEST) return
        val currentIds = hostSeats.value.map { it.seatPlayerId }
        if (currentIds.size < 2) return
        multiplayerManager.reorderGuestSeats(currentIds.shuffled())
        viewModelScope.launch {
            appendRoomChatOnHost(
                senderName = "Room",
                text = "🔀 Shuffled pod turn order.",
                isSystemEvent = true
            )
            rebuildAndBroadcastHostRoomState()
        }
    }

    fun toggleAbsentPlayerExemption(playerId: String, exempt: Boolean) {
        if (multiplayerRole.value != MultiplayerRole.HOST) return
        val current = _activeMatchState.value ?: return
        val action = GameAction.SetPlayerAbsentExempt(playerId = playerId, exempt = exempt)
        val stampedCurrent = current.copy(elapsedMatchSeconds = _matchElapsedSeconds.value)
        val updated = GameReducer.reduce(stampedCurrent, action)
        _activeMatchState.value = updated
        if (_lobbyRoomState.value?.phase == RoomPhase.IN_MATCH) {
            multiplayerManager.updateLiveHostedMatchMetadata(updated, isLiveInMatch = true)
        }
        multiplayerManager.broadcastAppliedAction(
            matchId = updated.matchId,
            actorPlayerId = localSeatPlayerId.value,
            action = action,
            elapsedMatchSeconds = updated.elapsedMatchSeconds
        )
        scheduleDebouncedSaveMatch(updated, immediate = true)
    }

    fun returnAllPlayersToPostMatchRoom() {
        if (multiplayerRole.value != MultiplayerRole.HOST) return
        viewModelScope.launch {
            val match = _activeMatchState.value
            val prevRoom = _lobbyRoomState.value ?: LobbyRoomState(
                roomId = multiplayerManager.currentRoomId() ?: "room_${localFriendCode.value.ifEmpty { "host" }}",
                startingLife = _lobbyStartingLife.value
            )

            // Manual-only elimination: only players who explicitly conceded count as eliminated
            // (never auto-eliminate on life <= 0, poison >= 10, or 21 cmd dmg due to Platinum Angel, etc.)
            var winnerId: String? = null
            var loserId: String? = null
            if (match != null && match.players.size >= 2) {
                val eliminatedIds = match.concededPlayerIds
                val survivors = match.players.filter { it.playerId !in eliminatedIds }
                if (eliminatedIds.isNotEmpty() && survivors.size == 1) {
                    winnerId = survivors.first().playerId
                    loserId = match.eliminationOrder.firstOrNull { it in eliminatedIds }
                        ?: eliminatedIds.firstOrNull()
                }
            }

            val updatedWins = prevRoom.winCountsBySeat.toMutableMap()
            var nextGamesPlayed = prevRoom.gamesPlayed
            if (winnerId != null) {
                updatedWins[winnerId] = (updatedWins[winnerId] ?: 0) + 1
                nextGamesPlayed += 1
            }

            // Reset Guest Ready & rolls for the next game
            hostHighRollResult = null
            guestRoomSeatMeta.replaceAll { _, info ->
                info.copy(isReady = false, highRollResult = null)
            }

            val postMatchRule = if (loserId != null) {
                StartingPlayerRule.LAST_LOSER
            } else {
                prevRoom.startingPlayerRule
            }

            val winnerAnnouncement = winnerId?.let { wid ->
                val wName = match?.playerById(wid)?.name ?: wid
                RoomChatMessage(
                    id = UUID.randomUUID().toString(),
                    senderName = "Room",
                    text = "🏆 Game $nextGamesPlayed complete — $wName won! Ready up or swap decks for the next game.",
                    isSystemEvent = true,
                    matchElapsedSeconds = _matchElapsedSeconds.value
                )
            }

            _lobbyRoomState.value = prevRoom.copy(
                phase = RoomPhase.POST_MATCH,
                gamesPlayed = nextGamesPlayed,
                winCountsBySeat = updatedWins,
                lastWinnerSeatId = winnerId ?: prevRoom.lastWinnerSeatId,
                lastLoserSeatId = loserId ?: prevRoom.lastLoserSeatId,
                startingPlayerRule = postMatchRule,
                designatedFirstPlayerId = loserId ?: prevRoom.designatedFirstPlayerId,
                chatLog = if (winnerAnnouncement != null) {
                    (prevRoom.chatLog + winnerAnnouncement).takeLast(40)
                } else {
                    prevRoom.chatLog
                },
                resumedMatchId = null,
                resumeWarningMessage = null,
                updatedTimestamp = System.currentTimeMillis()
            )

            _isResumingMultiplayerMatch.value = false
            multiplayerManager.updateLiveHostedMatchMetadata(null, isLiveInMatch = false)
            updateLocalTabletopPresence(false)
            _currentDestination.value = AppDestination.GAME_ROOM
            rebuildAndBroadcastHostRoomState(returnToRoomScreen = true)
        }
    }

    fun enterGameRoom() {
        val activeMatch = _activeMatchState.value
        if (multiplayerRole.value == MultiplayerRole.SOLO || _lobbyRoomState.value == null) {
            if (_currentDestination.value == AppDestination.TABLETOP &&
                activeMatch != null &&
                activeMatch.isMultiplayerMatch
            ) {
                openSavedMatchInHostLobby(activeMatch.matchId)
            } else {
                openHostRoom(startingLife = _lobbyStartingLife.value)
            }
        } else {
            multiplayerManager.pingSavedFriends(_savedFriends.value)
            _currentDestination.value = AppDestination.GAME_ROOM
        }
    }

    /**
     * Returns directly to the active live multiplayer tabletop without re-creating the match
     * or minting a duplicate `matchId`.
     */
    fun returnToActiveMultiplayerMatch() {
        val active = _activeMatchState.value
        val role = multiplayerRole.value
        if (active == null || !active.isMultiplayerMatch) {
            enterGameRoom()
            return
        }
        when (role) {
            MultiplayerRole.HOST -> {
                _lobbyRoomState.update {
                    it?.copy(
                        phase = RoomPhase.IN_MATCH,
                        resumedMatchId = active.matchId,
                        resumedStateVersion = active.stateVersion,
                        resumedTurnNumber = active.turnNumber,
                        resumedLastUpdatedTimestamp = active.lastUpdatedTimestamp
                    )
                }
                multiplayerManager.updateLiveHostedMatchMetadata(active, isLiveInMatch = true)
                multiplayerManager.broadcastStateSnapshot(
                    matchState = active,
                    lastAckedClientActionIds = hostLastAckedClientActionIds.toMap(),
                    undoDepth = currentUndoDepth()
                )
                multiplayerManager.pingSavedFriends(_savedFriends.value)
                _currentDestination.value = AppDestination.TABLETOP
            }
            MultiplayerRole.GUEST -> {
                _currentDestination.value = AppDestination.TABLETOP
                requestBoardSyncFromHost()
            }
            MultiplayerRole.SOLO -> {
                smartResumeMultiplayerMatch(active.matchId)
            }
        }
    }

    private fun closeLocalRoomAndReturnToLobby() {
        updateLocalTabletopPresence(false)
        pendingGuestJoinActions.clear()
        guestRoomDecks.clear()
        guestRoomSeatMeta.clear()
        resumeSeatVerifications.clear()
        resumeSeatReportedMeta.clear()
        resumeConflictMessage = null
        activeResumeTargetMatchId = null
        sentResumeHandshakeForRoomId = null
        seatsWithRealDeck.clear()
        seenRoomMessageIds.clear()
        pendingGuestActions.clear()
        guestAuthoritativeState = null
        dismissIncomingRoomMessagePopup()
        clearGuestSyncLoadingToken()
        hostHighRollResult = null
        roomEverHadConnectedGuests = false
        returnToRoomFromDeckBuilder = false
        _isLocalGuestReady.value = false
        _lobbyRoomState.value = null
        _isResumingMultiplayerMatch.value = false
        if (_currentDestination.value != AppDestination.TABLETOP) {
            _activeMatchState.value = null
        }
        multiplayerManager.disconnectAllAndResetToSolo()
        multiplayerManager.pingSavedFriends(_savedFriends.value)
        refreshSavedMatches()
        if (_currentDestination.value == AppDestination.GAME_ROOM) {
            _currentDestination.value = AppDestination.MULTIPLAYER_LOBBY
        }
    }

    fun leaveGameRoomToLobby() {
        val currentRole = multiplayerRole.value
        val currentRoom = _lobbyRoomState.value
        if (currentRole == MultiplayerRole.GUEST) {
            multiplayerManager.sendGuestRoomUpdateToHost(
                NetworkEnvelope.GuestRoomUpdate(
                    senderPlayerId = localSeatPlayerId.value,
                    displayName = _localPlayerDisplayName.value.trim().ifEmpty { "Guest" },
                    leaveRoom = true,
                    senderFriendCode = localFriendCode.value.takeIf { it.isNotEmpty() }
                )
            )
        } else if (currentRole == MultiplayerRole.HOST && currentRoom != null) {
            multiplayerManager.broadcastRoomStateSnapshot(
                roomState = currentRoom,
                roomClosed = true
            )
        }
        closeLocalRoomAndReturnToLobby()
        _currentDestination.value = AppDestination.MULTIPLAYER_LOBBY
    }

    fun selectTabDestination(destination: AppDestination) {
        if (_currentDestination.value == destination) return
        if (destination != AppDestination.TABLETOP) {
            updateLocalTabletopPresence(false)
        }
        returnToRoomFromDeckBuilder = false
        when (destination) {
            AppDestination.MULTIPLAYER_LOBBY -> {
                refreshSavedMatches()
                multiplayerManager.pingSavedFriends(_savedFriends.value)
                _currentDestination.value = AppDestination.MULTIPLAYER_LOBBY
            }
            AppDestination.GAME_ROOM -> {
                enterGameRoom()
            }
            AppDestination.HOME -> {
                refreshSavedMatches()
                refreshSavedDecks()
                _currentDestination.value = AppDestination.HOME
            }
            AppDestination.ORACLE_TOOLS -> {
                _currentDestination.value = AppDestination.ORACLE_TOOLS
            }
            AppDestination.TABLETOP -> {
                _currentDestination.value = AppDestination.TABLETOP
            }
        }
    }

    /**
     * Opens a saved P2P match as the Host (supports flexible 2–4P host-swap!).
     * Resolves this device's persistent seat via `friendCode` (never blindly assuming `players[0]`),
     * preserves original clockwise turn order, and automatically invites the other saved players.
     */
    fun openSavedMatchInHostLobby(
        matchId: String,
        explicitSeatPlayerId: String? = null
    ) {
        viewModelScope.launch {
            val token = beginLoading(
                kind = AppLoadingKind.MATCH,
                title = "Loading Saved Match",
                subtitle = "Preparing multiplayer room..."
            )
            try {
                val loaded = persistenceRepository.loadMatch(matchId) ?: return@launch
                val resolvedHostSeatId = if (!explicitSeatPlayerId.isNullOrBlank() &&
                    loaded.playerById(explicitSeatPlayerId) != null
                ) {
                    explicitSeatPlayerId
                } else {
                    when (
                        val res = MatchResumeCoordinator.resolveLocalSeatForSavedMatch(
                            matchState = loaded,
                            localFriendCode = localFriendCode.value,
                            localDisplayName = _localPlayerDisplayName.value
                        )
                    ) {
                        is LocalSeatResolution.Resolved -> res.seat.playerId
                        is LocalSeatResolution.Ambiguous -> {
                            _pendingResumeSeatSelectionMatch.value = loaded
                            return@launch
                        }
                    }
                }

                _pendingResumeSeatSelectionMatch.value = null
                val plan = MatchResumeCoordinator.buildResumedHostSeatPlan(
                    matchState = loaded,
                    hostSeatPlayerId = resolvedHostSeatId,
                    localFriendCode = localFriendCode.value,
                    localDisplayName = _localPlayerDisplayName.value.trim().takeIf { it.isNotEmpty() }
                ) ?: return@launch

                pendingGuestJoinActions.clear()
                guestRoomDecks.clear()
                guestRoomSeatMeta.clear()
                resumeSeatVerifications.clear()
                resumeSeatReportedMeta.clear()
                resumeConflictMessage = null
                activeResumeTargetMatchId = loaded.matchId
                sentResumeHandshakeForRoomId = null
                seatsWithRealDeck.clear()
                seenRoomMessageIds.clear()
                hostHighRollResult = null
                roomEverHadConnectedGuests = false

                lastSyncedMatchIdForClock = plan.updatedMatchState.matchId
                _matchElapsedSeconds.value = plan.updatedMatchState.elapsedMatchSeconds
                multiplayerManager.updateLocalMatchElapsedSeconds(plan.updatedMatchState.elapsedMatchSeconds)
                _activeMatchState.value = plan.updatedMatchState
                _isResumingMultiplayerMatch.value = true

                val guestPeerSeats = plan.guestSeats.map { seat ->
                    val cleanCode = seat.friendCode?.let { FriendsRepository.normalizeFriendCode(it) }
                        ?.takeIf { it.isNotEmpty() }
                    PeerSeatState(
                        seatPlayerId = seat.playerId,
                        seatName = if (cleanCode != null) "${seat.name} ($cleanCode)" else seat.name,
                        friendCode = cleanCode
                    )
                }

                multiplayerManager.startHostSession(
                    existingSeats = guestPeerSeats,
                    explicitRoomId = "room_${plan.updatedMatchState.matchId}",
                    hostSeatPlayerId = plan.hostSeat.playerId,
                    resumedMatchId = plan.updatedMatchState.matchId,
                    resumedStateVersion = plan.updatedMatchState.stateVersion,
                    resumedTurnNumber = plan.updatedMatchState.turnNumber,
                    resumedLastUpdatedMs = plan.updatedMatchState.lastUpdatedTimestamp
                )
                multiplayerManager.pingSavedFriends(_savedFriends.value)

                _lobbyRoomState.value = LobbyRoomState(
                    roomId = "room_${plan.updatedMatchState.matchId}",
                    phase = RoomPhase.PRE_MATCH,
                    startingLife = plan.hostSeat.life,
                    startingHandSize = 7,
                    startingPlayerRule = StartingPlayerRule.SEAT,
                    designatedFirstPlayerId = plan.updatedMatchState.activePlayerId,
                    hostSeatPlayerId = plan.hostSeat.playerId,
                    resumedMatchId = plan.updatedMatchState.matchId,
                    resumedStateVersion = plan.updatedMatchState.stateVersion,
                    resumedTurnNumber = plan.updatedMatchState.turnNumber,
                    resumedLastUpdatedTimestamp = plan.updatedMatchState.lastUpdatedTimestamp
                )
                rebuildAndBroadcastHostRoomState()
                _currentDestination.value = AppDestination.GAME_ROOM

                // Proactively send resume invites to all other players in the saved pod whose friendCode is known!
                for (guestSeat in plan.guestSeats) {
                    val code = guestSeat.friendCode?.let { FriendsRepository.normalizeFriendCode(it) }
                        ?.takeIf { it.isNotEmpty() } ?: continue
                    multiplayerManager.inviteAndConnectFriend(
                        friendCode = code,
                        friendName = guestSeat.name,
                        matchId = plan.updatedMatchState.matchId,
                        preferredSeatPlayerId = guestSeat.playerId
                    )
                }
            } finally {
                endLoading(token)
            }
        }
    }

    fun confirmPendingResumeSeatSelection(seatPlayerId: String) {
        val pending = _pendingResumeSeatSelectionMatch.value ?: return
        _pendingResumeSeatSelectionMatch.value = null
        openSavedMatchInHostLobby(matchId = pending.matchId, explicitSeatPlayerId = seatPlayerId)
    }

    fun dismissPendingResumeSeatSelection() {
        _pendingResumeSeatSelectionMatch.value = null
    }

    /**
     * Dead-simple 1-tap "Resume Match / Reconnect" entry point!
     * Players never need to guess whether to Host or Join:
     * 1. If an invite for [matchId] is already waiting -> accept immediately.
     * 2. If an online friend is already live-hosting [matchId] (in Tabletop OR in a Resume Room with
     *    an equal/newer save) -> join them automatically as Client.
     * 3. Otherwise -> open the Resume Room as Host, proactively invite pod peers, and automatically
     *    yield if another peer is live-hosting or also tapped Resume with a fresher save / priority code.
     */
    fun smartResumeMultiplayerMatch(matchId: String) {
        viewModelScope.launch {
            when (
                MatchResumeCoordinator.resolveSmartResumeLocalAction(
                    requestedMatchId = matchId,
                    role = multiplayerRole.value,
                    roomPhase = _lobbyRoomState.value?.phase,
                    activeMatchId = _activeMatchState.value?.matchId,
                    isResumingMatch = _isResumingMultiplayerMatch.value,
                    guestStatus = guestStatus.value
                )
            ) {
                SmartResumeLocalAction.RETURN_TO_LIVE_TABLETOP -> {
                    returnToActiveMultiplayerMatch()
                    return@launch
                }
                SmartResumeLocalAction.RETURN_TO_ACTIVE_RESUME_ROOM -> {
                    multiplayerManager.pingSavedFriends(_savedFriends.value)
                    _currentDestination.value = AppDestination.GAME_ROOM
                    return@launch
                }
                SmartResumeLocalAction.NEGOTIATE_NEW_SESSION -> Unit
            }

            val pendingInvite = incomingInvite.value
            if (pendingInvite != null && pendingInvite.resumedMatchId == matchId) {
                acceptIncomingInvite(pendingInvite)
                return@launch
            }

            val hostingPeer = onlineFriends.value.values
                .filter { it.isOnline && it.hostingResumedMatchId == matchId }
                .sortedWith(
                    compareByDescending<FriendOnlineStatus> { it.hostingIsLiveInMatch }
                        .thenByDescending { it.hostingStateVersion }
                        .thenByDescending { it.hostingTurnNumber }
                        .thenByDescending { it.hostingLastUpdatedMs }
                )
                .firstOrNull()

            if (hostingPeer != null) {
                val localSummary = _savedMatches.value.firstOrNull { it.matchId == matchId }
                val shouldJoinPeer = MatchResumeCoordinator.shouldJoinPeerOnSmartResume(
                    localVersion = localSummary?.stateVersion ?: 0L,
                    localTurn = localSummary?.turnNumber ?: 0,
                    localTimestamp = localSummary?.lastUpdatedTimestamp ?: 0L,
                    peerVersion = hostingPeer.hostingStateVersion,
                    peerTurn = hostingPeer.hostingTurnNumber,
                    peerTimestamp = hostingPeer.hostingLastUpdatedMs,
                    peerIsLiveInMatch = hostingPeer.hostingIsLiveInMatch
                )
                if (shouldJoinPeer) {
                    joinSavedMatchAsClient(
                        matchId = matchId,
                        preferredHostFriendCode = hostingPeer.friendCode
                    )
                    return@launch
                }
            }

            openSavedMatchInHostLobby(matchId)
        }
    }

    /**
     * Enters Client "Join Resume" mode for a saved P2P match without forcing this device to Host.
     * If a peer is already hosting or an invite is waiting for [matchId], joins immediately;
     * otherwise broadcasts a resume join request to the pod and waits cleanly.
     */
    fun joinSavedMatchAsClient(
        matchId: String,
        preferredHostFriendCode: String? = null
    ) {
        viewModelScope.launch {
            val pendingInvite = incomingInvite.value
            if (pendingInvite != null && pendingInvite.resumedMatchId == matchId) {
                acceptIncomingInvite(pendingInvite)
                return@launch
            }

            val loaded = persistenceRepository.loadMatch(matchId)
            activeResumeTargetMatchId = matchId
            _isResumingMultiplayerMatch.value = true

            val myCode = localFriendCode.value
            val peerCodes = buildSet {
                if (!preferredHostFriendCode.isNullOrBlank()) {
                    add(FriendsRepository.normalizeFriendCode(preferredHostFriendCode))
                }
                loaded?.players?.forEach { p ->
                    val c = p.friendCode?.let { FriendsRepository.normalizeFriendCode(it) }.orEmpty()
                    if (c.isNotEmpty() && !c.equals(myCode, ignoreCase = true)) {
                        add(c)
                    }
                }
                // Fallback for legacy pre-fix saves without friendCodes on PlayerState: ping confirmed friends
                if (isEmpty()) {
                    _savedFriends.value
                        .filter { it.status == FriendRelationStatus.CONFIRMED }
                        .forEach { add(it.friendCode) }
                }
            }

            multiplayerManager.startWaitingToJoinResumedMatch(
                matchId = matchId,
                peerFriendCodes = peerCodes,
                localStateVersion = loaded?.stateVersion ?: 0L,
                localTurnNumber = loaded?.turnNumber ?: 0,
                localLastUpdatedMs = loaded?.lastUpdatedTimestamp ?: 0L
            )
            multiplayerManager.pingSavedFriends(_savedFriends.value)
        }
    }

    fun cancelWaitingToJoinResumedMatch() {
        multiplayerManager.cancelWaitingToJoinResumedMatch()
        if (multiplayerRole.value == MultiplayerRole.SOLO) {
            activeResumeTargetMatchId = null
            _isResumingMultiplayerMatch.value = false
        }
    }

    fun reinviteResumedMatchSeat(seatPlayerId: String) {
        if (multiplayerRole.value != MultiplayerRole.HOST) return
        val match = _activeMatchState.value ?: return
        val seat = match.playerById(seatPlayerId) ?: return
        val code = seat.friendCode
            ?: hostSeats.value.firstOrNull { it.seatPlayerId == seatPlayerId }?.friendCode
            ?: return
        multiplayerManager.inviteAndConnectFriend(
            friendCode = code,
            friendName = seat.name,
            matchId = match.matchId,
            preferredSeatPlayerId = seatPlayerId
        )
    }

    private fun handleHostResumeJoinRequest(
        friendCode: String,
        displayName: String,
        matchId: String
    ) {
        viewModelScope.launch {
            if (multiplayerRole.value != MultiplayerRole.HOST) return@launch
            val match = _activeMatchState.value ?: return@launch
            if (match.matchId != matchId) return@launch

            val isLiveInMatch = _lobbyRoomState.value?.phase == RoomPhase.IN_MATCH
            if (!_isResumingMultiplayerMatch.value && !isLiveInMatch) return@launch

            if (isLiveInMatch) {
                multiplayerManager.updateLiveHostedMatchMetadata(match, isLiveInMatch = true)
            }

            val hostSeatId = localSeatPlayerId.value
            val assignedBySeat = hostSeats.value
                .filter { !it.friendCode.isNullOrBlank() }
                .associate { it.seatPlayerId to it.friendCode!! }

            when (
                val res = MatchResumeCoordinator.resolveIncomingGuestSeat(
                    matchState = match,
                    hostSeatPlayerId = hostSeatId,
                    hostFriendCode = localFriendCode.value,
                    guestFriendCode = friendCode,
                    guestDisplayName = displayName,
                    claimedSeatId = null,
                    assignedFriendCodesBySeat = assignedBySeat
                )
            ) {
                is IncomingGuestSeatResolution.Assigned -> {
                    multiplayerManager.inviteAndConnectFriend(
                        friendCode = friendCode,
                        friendName = displayName.ifBlank { res.seat.name },
                        matchId = match.matchId,
                        preferredSeatPlayerId = res.seat.playerId
                    )
                }
                is IncomingGuestSeatResolution.Rejected -> {
                    resumeConflictMessage = res.reason
                    if (!isLiveInMatch) {
                        appendRoomChatOnHost(
                            senderName = "Room",
                            text = "⛔ ${res.reason}",
                            isSystemEvent = true
                        )
                        rebuildAndBroadcastHostRoomState()
                    }
                }
            }
        }
    }

    fun disconnectMultiplayerAndReturnHome() {
        pendingGuestJoinActions.clear()
        guestRoomDecks.clear()
        guestRoomSeatMeta.clear()
        seatsWithRealDeck.clear()
        seenRoomMessageIds.clear()
        dismissIncomingRoomMessagePopup()
        clearGuestSyncLoadingToken()
        hostHighRollResult = null
        _isLocalGuestReady.value = false
        _lobbyRoomState.value = null
        _isResumingMultiplayerMatch.value = false
        multiplayerManager.disconnectAllAndResetToSolo()
        refreshSavedMatches()
        refreshSavedDecks()
        _currentDestination.value = AppDestination.HOME
    }

    private suspend fun buildLocalSessionCardPool(ownerId: String): List<CardInstance> {
        val chosenCommanderName = _selectedCommanderName.value?.trim()
        val sessionEntries = _sessionSideboardEntries.value
        if (sessionEntries.isEmpty()) {
            val parsed = _deckParseResult.value ?: deckParser.parse(_deckInput.value)
            return buildPlayerCardPoolFromParseResult(
                parsed = parsed,
                ownerId = ownerId,
                chosenCommanderName = chosenCommanderName
            )
        }

        val cardInstances = mutableListOf<CardInstance>()
        val hasExplicitCommanders = sessionEntries.any { it.zone == DeckZone.COMMANDER }
        val chosenCommanderTargets = parseCommanderNamesList(chosenCommanderName)
        val placedCommanderNames = mutableSetOf<String>()
        for (entry in sessionEntries) {
            repeat(entry.quantity) {
                val lowerName = entry.name.trim().lowercase()
                val isCommanderInstance = when {
                    entry.zone == DeckZone.COMMANDER -> true
                    !hasExplicitCommanders &&
                        lowerName in chosenCommanderTargets &&
                        placedCommanderNames.add(lowerName) -> true
                    else -> false
                }
                val initialZone = when {
                    isCommanderInstance -> GameZone.COMMAND
                    entry.zone == DeckZone.SIDEBOARD -> GameZone.SIDEBOARD
                    else -> GameZone.LIBRARY
                }
                val resolvedCard = (entry.card ?: cardDao.findCardByName(entry.name))?.let { base ->
                    if (!entry.customImageUri.isNullOrBlank()) {
                        base.copy(
                            imageUriNormal = entry.customImageUri,
                            backImageUri = entry.customBackImageUri ?: base.backImageUri
                        )
                    } else {
                        base
                    }
                }
                if (resolvedCard != null) {
                    cardInstances.add(
                        resolvedCard.toCardInstance(
                            ownerId = ownerId,
                            zone = initialZone,
                            isCommander = isCommanderInstance
                        )
                    )
                } else {
                    val guessedType = guessTypeLineForName(entry.name)
                    cardInstances.add(
                        CardInstance(
                            instanceId = UUID.randomUUID().toString(),
                            oracleId = "fallback_${entry.name.lowercase()}",
                            name = entry.name,
                            typeLine = guessedType,
                            power = if (guessedType.contains("Creature")) "3" else null,
                            toughness = if (guessedType.contains("Creature")) "3" else null,
                            imageUri = entry.customImageUri,
                            backImageUri = entry.customBackImageUri,
                            ownerId = ownerId,
                            controllerId = ownerId,
                            zone = initialZone,
                            row = BattlefieldRow.defaultRowForTypeLine(guessedType),
                            isCommander = isCommanderInstance
                        )
                    )
                }
            }
        }
        return cardInstances
    }

    private suspend fun refreshLocalDeckSummaryAndSyncRoom(deckChanged: Boolean) {
        val parsed = _deckParseResult.value
        val summary = if (parsed == null && _sessionSideboardEntries.value.isEmpty()) {
            null
        } else {
            val pool = buildLocalSessionCardPool(localSeatPlayerId.value)
            if (pool.isEmpty()) {
                null
            } else {
                val formatLbl = if (_selectedCommanderName.value != null ||
                    pool.any { it.zone == GameZone.COMMAND }
                ) {
                    "Commander"
                } else {
                    parsed?.detectedFormat?.displayName ?: "Constructed"
                }
                PublicDeckSummary.fromCardPool(
                    deckName = _deckNameInput.value.ifBlank { parsed?.deckName ?: "Loaded Deck" },
                    formatLabel = formatLbl,
                    cards = pool
                )
            }
        }
        _localPublicDeckSummary.value = summary

        when (multiplayerRole.value) {
            MultiplayerRole.HOST -> {
                if (_lobbyRoomState.value != null) {
                    rebuildAndBroadcastHostRoomState()
                }
            }
            MultiplayerRole.GUEST -> {
                if (deckChanged) {
                    _isLocalGuestReady.value = false
                }
                sendLocalGuestDeckAndRoomStatusToHost(updateDeck = deckChanged)
            }
            MultiplayerRole.SOLO -> Unit
        }
    }

    private suspend fun sendLocalGuestDeckAndRoomStatusToHost(
        updateDeck: Boolean,
        rollResult: Int? = null,
        chatMessage: String? = null
    ) {
        if (multiplayerRole.value != MultiplayerRole.GUEST) return
        val seatId = localSeatPlayerId.value
        val resumedMatchId = _lobbyRoomState.value?.resumedMatchId ?: activeResumeTargetMatchId
        val isResumingRoom = !resumedMatchId.isNullOrBlank() || _isResumingMultiplayerMatch.value

        val localSavedResumeCopy = if (isResumingRoom && !resumedMatchId.isNullOrBlank()) {
            persistenceRepository.loadMatch(resumedMatchId)
        } else {
            null
        }

        val effectiveUpdateDeck = updateDeck && !isResumingRoom
        val cards = if (effectiveUpdateDeck) buildLocalSessionCardPool(seatId) else emptyList()
        val summary = if (effectiveUpdateDeck && cards.isNotEmpty()) {
            val formatLbl = if (_selectedCommanderName.value != null ||
                cards.any { it.zone == GameZone.COMMAND }
            ) {
                "Commander"
            } else {
                _deckParseResult.value?.detectedFormat?.displayName ?: "Constructed"
            }
            PublicDeckSummary.fromCardPool(
                deckName = _deckNameInput.value.ifBlank { "Guest Deck" },
                formatLabel = formatLbl,
                cards = cards
            ).also { _localPublicDeckSummary.value = it }
        } else if (!isResumingRoom) {
            _localPublicDeckSummary.value
        } else {
            null
        }

        multiplayerManager.sendGuestRoomUpdateToHost(
            NetworkEnvelope.GuestRoomUpdate(
                senderPlayerId = seatId,
                displayName = _localPlayerDisplayName.value.trim().ifEmpty { "Guest" },
                isReady = if (isResumingRoom) true else _isLocalGuestReady.value,
                deckSummary = summary,
                deckCards = cards,
                updateDeck = effectiveUpdateDeck,
                rollResult = rollResult,
                chatMessage = chatMessage,
                senderFriendCode = localFriendCode.value.takeIf { it.isNotEmpty() },
                localSavedMatchId = localSavedResumeCopy?.matchId,
                localSavedStateVersion = localSavedResumeCopy?.stateVersion,
                localSavedTurnNumber = localSavedResumeCopy?.turnNumber,
                localSavedTimestamp = localSavedResumeCopy?.lastUpdatedTimestamp
            )
        )
    }

    private fun handleIncomingGuestRoomUpdateOnHost(
        seatId: String,
        senderFriendCode: String?,
        update: NetworkEnvelope.GuestRoomUpdate
    ) {
        viewModelScope.launch {
            val guestDisplay = update.displayName.trim().ifEmpty { "Guest" }
            val effectiveCode = (senderFriendCode ?: update.senderFriendCode)
                ?.let { FriendsRepository.normalizeFriendCode(it) }
                ?.takeIf { it.isNotEmpty() }

            if (update.leaveRoom) {
                val preserveHostRoom = MatchResumeCoordinator.shouldPreserveHostRoomOnGuestDisconnect(
                    roomPhase = _lobbyRoomState.value?.phase,
                    isResumingMatch = _isResumingMultiplayerMatch.value
                )
                if (!preserveHostRoom) {
                    guestRoomDecks.remove(seatId)
                    guestRoomSeatMeta.remove(seatId)
                    pendingGuestJoinActions.remove(seatId)
                    seatsWithRealDeck.remove(seatId)
                }
                resumeSeatVerifications.remove(seatId)
                resumeSeatReportedMeta.remove(seatId)
                appendRoomChatOnHost(
                    senderName = "Room",
                    text = if (preserveHostRoom) {
                        "👋 $guestDisplay left the match (seat preserved for reconnect)."
                    } else {
                        "👋 $guestDisplay left the room."
                    },
                    isSystemEvent = true
                )
                val remainingConnected = hostSeats.value.count {
                    it.seatPlayerId != seatId && it.status == PeerSeatStatus.CONNECTED
                }
                if (!preserveHostRoom && hostSeats.value.size > 1) {
                    multiplayerManager.removeGuestSeat(seatId)
                }
                if (remainingConnected == 0 && !preserveHostRoom) {
                    closeLocalRoomAndReturnToLobby()
                } else {
                    rebuildAndBroadcastHostRoomState()
                }
                return@launch
            }

            roomEverHadConnectedGuests = true

            // If Host is already live IN_MATCH on Tabletop and a Guest reconnects via GuestRoomUpdate,
            // verify their seat and immediately push the authoritative board snapshot so they drop straight in!
            val liveMatchInProgress = if (_lobbyRoomState.value?.phase == RoomPhase.IN_MATCH) {
                _activeMatchState.value
            } else {
                null
            }
            if (liveMatchInProgress != null) {
                val hostSeatId = localSeatPlayerId.value
                val assignedBySeat = hostSeats.value
                    .filter { it.status == PeerSeatStatus.CONNECTED && !it.friendCode.isNullOrBlank() }
                    .associate { it.seatPlayerId to it.friendCode!! }
                val resolvedSeat = when (
                    val res = MatchResumeCoordinator.resolveIncomingGuestSeat(
                        matchState = liveMatchInProgress,
                        hostSeatPlayerId = hostSeatId,
                        hostFriendCode = localFriendCode.value,
                        guestFriendCode = effectiveCode,
                        guestDisplayName = guestDisplay,
                        claimedSeatId = seatId,
                        assignedFriendCodesBySeat = assignedBySeat
                    )
                ) {
                    is IncomingGuestSeatResolution.Assigned -> res.seat.playerId
                    is IncomingGuestSeatResolution.Rejected -> seatId
                }
                multiplayerManager.confirmVerifiedResumedGuestSeat(
                    seatPlayerId = resolvedSeat,
                    friendCode = effectiveCode,
                    displayName = guestDisplay
                )
                multiplayerManager.broadcastStateSnapshot(
                    matchState = liveMatchInProgress,
                    lastAckedClientActionIds = hostLastAckedClientActionIds.toMap(),
                    targetSeatIdOnly = resolvedSeat,
                    undoDepth = currentUndoDepth()
                )
            }

            // Resumed-match handshake verification: enforce distinct persistent identity & check save freshness
            val activeResumedMatch = if (_isResumingMultiplayerMatch.value) _activeMatchState.value else null
            var targetSeatId = seatId
            if (activeResumedMatch != null) {
                val hostSeatId = localSeatPlayerId.value
                val assignedBySeat = hostSeats.value
                    .filter { it.status == PeerSeatStatus.CONNECTED && !it.friendCode.isNullOrBlank() }
                    .associate { it.seatPlayerId to it.friendCode!! }

                when (
                    val res = MatchResumeCoordinator.resolveIncomingGuestSeat(
                        matchState = activeResumedMatch,
                        hostSeatPlayerId = hostSeatId,
                        hostFriendCode = localFriendCode.value,
                        guestFriendCode = effectiveCode,
                        guestDisplayName = guestDisplay,
                        claimedSeatId = seatId,
                        assignedFriendCodesBySeat = assignedBySeat
                    )
                ) {
                    is IncomingGuestSeatResolution.Rejected -> {
                        resumeConflictMessage = res.reason
                        appendRoomChatOnHost(
                            senderName = "Room",
                            text = "⛔ ${res.reason}",
                            isSystemEvent = true
                        )
                        rebuildAndBroadcastHostRoomState()
                        return@launch
                    }
                    is IncomingGuestSeatResolution.Assigned -> {
                        targetSeatId = res.seat.playerId
                        resumeConflictMessage = null
                        multiplayerManager.confirmVerifiedResumedGuestSeat(
                            seatPlayerId = targetSeatId,
                            friendCode = effectiveCode ?: res.seat.friendCode,
                            displayName = guestDisplay
                        )
                        // Upgrade legacy save player friendCode in-memory if missing
                        if (!effectiveCode.isNullOrBlank() && res.seat.friendCode.isNullOrBlank()) {
                            _activeMatchState.update { current ->
                                current?.copy(
                                    players = current.players.map { p ->
                                        if (p.playerId == targetSeatId) p.copy(friendCode = effectiveCode) else p
                                    }
                                )
                            }
                        }

                        val verification = MatchResumeCoordinator.evaluateResumeHandshake(
                            hostMatchId = activeResumedMatch.matchId,
                            hostVersion = activeResumedMatch.stateVersion,
                            hostTurn = activeResumedMatch.turnNumber,
                            hostTimestamp = activeResumedMatch.lastUpdatedTimestamp,
                            guestMatchId = update.localSavedMatchId,
                            guestVersion = update.localSavedStateVersion,
                            guestTurn = update.localSavedTurnNumber,
                            guestTimestamp = update.localSavedTimestamp
                        )
                        val prevVerification = resumeSeatVerifications.put(targetSeatId, verification)
                        resumeSeatReportedMeta[targetSeatId] = Triple(
                            update.localSavedStateVersion,
                            update.localSavedTurnNumber,
                            update.localSavedTimestamp
                        )
                        if (prevVerification != verification) {
                            when (verification) {
                                ResumeSeatVerification.GUEST_NEWER -> {
                                    val gTurn = update.localSavedTurnNumber ?: activeResumedMatch.turnNumber
                                    appendRoomChatOnHost(
                                        senderName = "Room",
                                        text = "⚠️ $guestDisplay has a newer local save (Turn $gTurn vs Host Turn ${activeResumedMatch.turnNumber}). Let $guestDisplay host to keep the newer board, or resume with Host's save.",
                                        isSystemEvent = true
                                    )
                                }
                                ResumeSeatVerification.MATCH_MISMATCH -> {
                                    appendRoomChatOnHost(
                                        senderName = "Room",
                                        text = "⚠️ $guestDisplay reported a different saved match ID (${update.localSavedMatchId}).",
                                        isSystemEvent = true
                                    )
                                }
                                ResumeSeatVerification.VERIFIED -> {
                                    appendRoomChatOnHost(
                                        senderName = "Room",
                                        text = "✓ $guestDisplay verified for ${res.seat.name} (Match #${activeResumedMatch.matchId}).",
                                        isSystemEvent = true
                                    )
                                }
                                else -> Unit
                            }
                        }
                    }
                }
            }

            if (update.updateDeck && activeResumedMatch == null) {
                if (update.deckCards.isNotEmpty()) {
                    guestRoomDecks[targetSeatId] = update.deckCards.map {
                        it.copy(ownerId = targetSeatId, controllerId = targetSeatId)
                    }
                } else {
                    guestRoomDecks.remove(targetSeatId)
                }
            }
            val prev = guestRoomSeatMeta[targetSeatId]
            val newRoll = update.rollResult ?: prev?.highRollResult
            val hostSeat = hostSeats.value.firstOrNull { it.seatPlayerId == targetSeatId }
            val verification = resumeSeatVerifications[targetSeatId] ?: ResumeSeatVerification.NONE
            val reported = resumeSeatReportedMeta[targetSeatId]
            guestRoomSeatMeta[targetSeatId] = RoomSeatInfo(
                seatPlayerId = targetSeatId,
                displayName = update.displayName.trim().ifEmpty { prev?.displayName ?: "Guest" },
                friendCode = effectiveCode ?: hostSeat?.friendCode ?: prev?.friendCode,
                isHost = false,
                isConnected = true,
                isReady = if (activeResumedMatch != null) {
                    verification != ResumeSeatVerification.MATCH_MISMATCH &&
                        verification != ResumeSeatVerification.IDENTITY_CONFLICT
                } else {
                    update.isReady
                },
                highRollResult = newRoll,
                deckSummary = update.deckSummary ?: prev?.deckSummary,
                transportLabel = hostSeat?.transportType?.label,
                resumeVerification = verification,
                reportedSaveVersion = reported?.first,
                reportedSaveTurn = reported?.second,
                reportedSaveTimestamp = reported?.third
            )

            if (update.rollResult != null) {
                appendRoomChatOnHost(
                    senderName = guestDisplay,
                    text = "🎲 Rolled d20 → ${update.rollResult}",
                    isSystemEvent = true,
                    senderSeatId = targetSeatId
                )
            }
            if (!update.chatMessage.isNullOrBlank()) {
                appendRoomChatOnHost(
                    senderName = guestDisplay,
                    text = update.chatMessage.take(180),
                    isSystemEvent = false,
                    senderSeatId = targetSeatId
                )
            }
            rebuildAndBroadcastHostRoomState()
            if (_currentDestination.value == AppDestination.MULTIPLAYER_LOBBY &&
                _lobbyRoomState.value?.phase != RoomPhase.IN_MATCH
            ) {
                _currentDestination.value = AppDestination.GAME_ROOM
            }
        }
    }

    private suspend fun rebuildAndBroadcastHostRoomState(returnToRoomScreen: Boolean = false) {
        if (multiplayerRole.value != MultiplayerRole.HOST) return
        val hostSeatId = localSeatPlayerId.value
        val base = _lobbyRoomState.value ?: LobbyRoomState(
            roomId = multiplayerManager.currentRoomId() ?: "room_${localFriendCode.value.ifEmpty { "host" }}",
            startingLife = _lobbyStartingLife.value,
            hostSeatPlayerId = hostSeatId
        )

        val resumedMatch = if (_isResumingMultiplayerMatch.value || base.phase == RoomPhase.IN_MATCH) {
            _activeMatchState.value?.takeIf { it.isMultiplayerMatch }
        } else {
            null
        }
        if (resumedMatch != null) {
            // Preserve the EXACT original clockwise MatchState.players order across host-swaps!
            val peerSeatById = hostSeats.value.associateBy { it.seatPlayerId }
            val orderedSeats = resumedMatch.players.mapIndexed { idx, player ->
                val isHost = player.playerId == hostSeatId
                if (isHost) {
                    RoomSeatInfo(
                        seatPlayerId = player.playerId,
                        displayName = _localPlayerDisplayName.value.trim().ifEmpty { player.name },
                        friendCode = localFriendCode.value.ifEmpty { player.friendCode },
                        isHost = true,
                        isConnected = true,
                        isReady = true,
                        highRollResult = hostHighRollResult,
                        transportLabel = "Host",
                        seatColorIndex = player.seatColorIndex.takeIf { it in 0..3 } ?: (idx % 4),
                        resumeVerification = ResumeSeatVerification.VERIFIED,
                        reportedSaveVersion = resumedMatch.stateVersion,
                        reportedSaveTurn = resumedMatch.turnNumber,
                        reportedSaveTimestamp = resumedMatch.lastUpdatedTimestamp
                    )
                } else {
                    val peerSeat = peerSeatById[player.playerId]
                    val meta = guestRoomSeatMeta[player.playerId]
                    val connected = peerSeat?.status == PeerSeatStatus.CONNECTED
                    val verification = if (connected) {
                        resumeSeatVerifications[player.playerId] ?: ResumeSeatVerification.VERIFIED
                    } else {
                        ResumeSeatVerification.NONE
                    }
                    val reported = resumeSeatReportedMeta[player.playerId]
                    RoomSeatInfo(
                        seatPlayerId = player.playerId,
                        displayName = meta?.displayName ?: player.name,
                        friendCode = peerSeat?.friendCode ?: player.friendCode ?: meta?.friendCode,
                        isHost = false,
                        isConnected = connected,
                        isReady = connected && verification != ResumeSeatVerification.MATCH_MISMATCH &&
                            verification != ResumeSeatVerification.IDENTITY_CONFLICT,
                        highRollResult = meta?.highRollResult,
                        transportLabel = if (connected) {
                            peerSeat.transportType.label
                        } else {
                            peerSeat?.status?.label ?: "Waiting..."
                        },
                        seatColorIndex = player.seatColorIndex.takeIf { it in 0..3 } ?: (idx % 4),
                        resumeVerification = verification,
                        reportedSaveVersion = reported?.first,
                        reportedSaveTurn = reported?.second,
                        reportedSaveTimestamp = reported?.third
                    )
                }
            }

            val newerGuestSeat = orderedSeats.firstOrNull {
                !it.isHost && it.isConnected && it.resumeVerification == ResumeSeatVerification.GUEST_NEWER
            }
            val mismatchSeat = orderedSeats.firstOrNull {
                !it.isHost && it.isConnected && it.resumeVerification == ResumeSeatVerification.MATCH_MISMATCH
            }
            val warningText = when {
                !resumeConflictMessage.isNullOrBlank() -> resumeConflictMessage
                mismatchSeat != null ->
                    "${mismatchSeat.displayName} has a different saved match ID. Resuming will overwrite their view with Host's Match #${resumedMatch.matchId}."
                newerGuestSeat != null ->
                    "${newerGuestSeat.displayName} has a newer local save (Turn ${newerGuestSeat.reportedSaveTurn ?: resumedMatch.turnNumber} vs Host Turn ${resumedMatch.turnNumber}). Let ${newerGuestSeat.displayName} host to preserve the newer board, or resume with Host's save."
                else -> null
            }

            val updatedRoom = base.copy(
                seats = orderedSeats,
                hostSeatPlayerId = hostSeatId,
                resumedMatchId = resumedMatch.matchId,
                resumedStateVersion = resumedMatch.stateVersion,
                resumedTurnNumber = resumedMatch.turnNumber,
                resumedLastUpdatedTimestamp = resumedMatch.lastUpdatedTimestamp,
                resumeWarningMessage = if (base.phase == RoomPhase.IN_MATCH) null else warningText,
                updatedTimestamp = System.currentTimeMillis()
            )
            _lobbyRoomState.value = updatedRoom
            if (returnToRoomScreen || base.phase != RoomPhase.IN_MATCH) {
                multiplayerManager.broadcastRoomStateSnapshot(
                    roomState = updatedRoom,
                    returnToRoomScreen = returnToRoomScreen
                )
            }
            return
        }

        val hostSummary = _localPublicDeckSummary.value ?: run {
            val pool = buildLocalSessionCardPool(hostSeatId)
            if (pool.isNotEmpty()) {
                val fmt = if (_selectedCommanderName.value != null || pool.any { it.zone == GameZone.COMMAND }) {
                    "Commander"
                } else {
                    _deckParseResult.value?.detectedFormat?.displayName ?: "Constructed"
                }
                PublicDeckSummary.fromCardPool(
                    deckName = _deckNameInput.value.ifBlank { "Host Deck" },
                    formatLabel = fmt,
                    cards = pool
                ).also { _localPublicDeckSummary.value = it }
            } else {
                null
            }
        }

        val hostSeatInfo = RoomSeatInfo(
            seatPlayerId = hostSeatId,
            displayName = _localPlayerDisplayName.value.trim().ifEmpty { "Host" },
            friendCode = localFriendCode.value.ifEmpty { null },
            isHost = true,
            isConnected = true,
            isReady = hostSummary != null && hostSummary.totalMainAndCommander > 0,
            highRollResult = hostHighRollResult,
            deckSummary = hostSummary,
            transportLabel = "Host",
            seatColorIndex = 0
        )

        val guestSeatInfos = hostSeats.value.mapIndexed { idx, seat ->
            val meta = guestRoomSeatMeta[seat.seatPlayerId]
            val pendingJoin = pendingGuestJoinActions[seat.seatPlayerId]
            val connected = seat.status == PeerSeatStatus.CONNECTED
            val resolvedSummary = meta?.deckSummary ?: pendingJoin?.deckCards?.takeIf { it.isNotEmpty() }?.let { cards ->
                PublicDeckSummary.fromCardPool(
                    deckName = "${pendingJoin.playerName}'s Deck",
                    formatLabel = if (cards.any { it.zone == GameZone.COMMAND }) "Commander" else "Constructed",
                    cards = cards
                )
            }
            RoomSeatInfo(
                seatPlayerId = seat.seatPlayerId,
                displayName = meta?.displayName
                    ?: pendingJoin?.playerName
                    ?: seat.seatName.substringBefore(" (").ifBlank { "Player ${idx + 2}" },
                friendCode = seat.friendCode ?: meta?.friendCode,
                isHost = false,
                isConnected = connected,
                isReady = connected && (meta?.isReady == true),
                highRollResult = meta?.highRollResult,
                deckSummary = resolvedSummary,
                transportLabel = if (connected) seat.transportType.label else seat.status.label,
                seatColorIndex = (idx + 1) % 4
            )
        }

        val updatedRoom = base.copy(
            seats = listOf(hostSeatInfo) + guestSeatInfos,
            hostSeatPlayerId = hostSeatId,
            resumedMatchId = null,
            resumeWarningMessage = null,
            updatedTimestamp = System.currentTimeMillis()
        )
        _lobbyRoomState.value = updatedRoom
        multiplayerManager.broadcastRoomStateSnapshot(
            roomState = updatedRoom,
            returnToRoomScreen = returnToRoomScreen
        )
    }

    fun launchHostMultiplayerMatch() {
        // A Guest never creates its own match — it joins the Host's board.
        if (multiplayerRole.value == MultiplayerRole.GUEST) {
            if (_activeMatchState.value != null) {
                _currentDestination.value = AppDestination.TABLETOP
            } else {
                clearGuestSyncLoadingToken()
                val syncToken = beginLoading(
                    kind = AppLoadingKind.MATCH,
                    title = "Joining Match",
                    subtitle = "Syncing board state from Host..."
                )
                guestSyncLoadingToken = syncToken
                multiplayerManager.requestFullSyncFromHost()
                viewModelScope.launch {
                    delay(8_000L)
                    if (guestSyncLoadingToken == syncToken) {
                        clearGuestSyncLoadingToken()
                    }
                }
            }
            return
        }
        if (matchLaunchJob?.isActive == true) return
        matchLaunchJob = viewModelScope.launch {
            val isResuming = MatchResumeCoordinator.shouldContinueExistingMatchOnLaunch(
                roomPhase = _lobbyRoomState.value?.phase,
                isResumingMatch = _isResumingMultiplayerMatch.value,
                activeMatch = _activeMatchState.value
            )
            val token = beginLoading(
                kind = AppLoadingKind.MATCH,
                title = if (isResuming) "Resuming Match" else "Launching Match",
                subtitle = if (isResuming) {
                    "Syncing saved board with pod..."
                } else {
                    "Building decks & shuffling libraries..."
                }
            )
            try {
                seatsWithRealDeck.clear()
                hostLastAckedClientActionIds.clear()
                val hostSeatId = localSeatPlayerId.value
                if (isResuming) {
                    val baseResumed = _activeMatchState.value ?: return@launch
                    // Preserve exact original clockwise player order, stamp current hostPlayerId,
                    // and backfill any verified friendCodes onto PlayerState (upgrading legacy saves).
                    val seatById = hostSeats.value.associateBy { it.seatPlayerId }
                    val upgradedPlayers = baseResumed.players.map { player ->
                        if (player.playerId == hostSeatId) {
                            player.copy(
                                name = _localPlayerDisplayName.value.trim().ifEmpty { player.name },
                                friendCode = player.friendCode?.takeIf { it.isNotBlank() }
                                    ?: localFriendCode.value.takeIf { it.isNotEmpty() }
                            )
                        } else {
                            val connectedMeta = guestRoomSeatMeta[player.playerId]
                            val peerSeat = seatById[player.playerId]
                            player.copy(
                                name = connectedMeta?.displayName?.takeIf { it.isNotBlank() } ?: player.name,
                                friendCode = player.friendCode?.takeIf { it.isNotBlank() }
                                    ?: peerSeat?.friendCode?.takeIf { it.isNotBlank() }
                                    ?: connectedMeta?.friendCode?.takeIf { it.isNotBlank() }
                            )
                        }
                    }
                    val pendingJoinsSnapshot = pendingGuestJoinActions.values.toList()
                    val resumed = withContext(Dispatchers.Default) {
                        var state = baseResumed.copy(
                            players = upgradedPlayers,
                            hostPlayerId = hostSeatId,
                            isMultiplayerMatch = true
                        )
                        for (joinAction in pendingJoinsSnapshot) {
                            state = GameReducer.reduce(state, joinAction.copy(replaceDeckIfFreshSeat = false))
                        }
                        state
                    }
                    pendingGuestJoinActions.clear()
                    seatsWithRealDeck.addAll(resumed.players.filter { it.playerId != hostSeatId }.map { it.playerId })
                    _lobbyRoomState.update {
                        it?.copy(
                            phase = RoomPhase.IN_MATCH,
                            resumedMatchId = resumed.matchId,
                            resumedStateVersion = resumed.stateVersion,
                            resumedTurnNumber = resumed.turnNumber,
                            resumedLastUpdatedTimestamp = resumed.lastUpdatedTimestamp,
                            resumeWarningMessage = null
                        )
                    }
                    _activeMatchState.value = resumed
                    multiplayerManager.updateLiveHostedMatchMetadata(resumed, isLiveInMatch = true)
                    multiplayerManager.broadcastStateSnapshot(resumed)
                    multiplayerManager.pingSavedFriends(_savedFriends.value)
                    scheduleDebouncedSaveMatch(resumed, immediate = true)
                    _currentDestination.value = AppDestination.TABLETOP
                    return@launch
                }

                val room = _lobbyRoomState.value
                val startingLife = room?.startingLife ?: _lobbyStartingLife.value
                val startingHandSize = room?.startingHandSize ?: 7

                val hostPlayer = PlayerState(
                    playerId = hostSeatId,
                    name = _localPlayerDisplayName.value.trim().ifEmpty { "Host" },
                    life = startingLife,
                    friendCode = localFriendCode.value.takeIf { it.isNotEmpty() },
                    seatColorIndex = 0
                )

                // Only launch connected guest seats (don't spawn ghost Goldfish bots for unused empty slots!)
                val allHostSeats = hostSeats.value
                val connectedOnly = allHostSeats.filter { it.status == PeerSeatStatus.CONNECTED }
                val seats = if (connectedOnly.isNotEmpty()) connectedOnly else allHostSeats

                val guestPlayers = seats.mapIndexed { idx, seat ->
                    val meta = guestRoomSeatMeta[seat.seatPlayerId]
                    val pendingJoin = pendingGuestJoinActions[seat.seatPlayerId]
                    PlayerState(
                        playerId = seat.seatPlayerId,
                        name = meta?.displayName
                            ?: pendingJoin?.playerName
                            ?: "Player ${idx + 2}",
                        life = startingLife,
                        friendCode = seat.friendCode ?: meta?.friendCode,
                        seatColorIndex = (idx + 1) % 4
                    )
                }

                val allPlayers = listOf(hostPlayer) + guestPlayers
                val cardInstances = mutableListOf<CardInstance>()

                val hostPool = buildLocalSessionCardPool(hostSeatId)
                cardInstances.addAll(hostPool)

                for (seat in seats) {
                    val roomDeck = guestRoomDecks[seat.seatPlayerId]
                    val pendingJoin = pendingGuestJoinActions[seat.seatPlayerId]
                    val chosenGuestDeck = when {
                        !roomDeck.isNullOrEmpty() -> roomDeck
                        pendingJoin != null && pendingJoin.deckCards.isNotEmpty() -> pendingJoin.deckCards
                        else -> null
                    }
                    if (chosenGuestDeck != null) {
                        seatsWithRealDeck.add(seat.seatPlayerId)
                        cardInstances.addAll(
                            chosenGuestDeck.map {
                                it.copy(
                                    ownerId = seat.seatPlayerId,
                                    controllerId = seat.seatPlayerId
                                )
                            }
                        )
                    } else {
                        val oppCards = buildGoldfishOpponentCards().map {
                            it.copy(
                                instanceId = UUID.randomUUID().toString(),
                                ownerId = seat.seatPlayerId,
                                controllerId = seat.seatPlayerId
                            )
                        }
                        cardInstances.addAll(oppCards)
                    }
                }

                val resolvedStartingPlayerId = when (room?.startingPlayerRule ?: StartingPlayerRule.RANDOM) {
                    StartingPlayerRule.HOST -> hostSeatId
                    StartingPlayerRule.SEAT -> room?.designatedFirstPlayerId
                        ?.takeIf { cid -> allPlayers.any { it.playerId == cid } }
                        ?: hostSeatId
                    StartingPlayerRule.LAST_LOSER -> room?.lastLoserSeatId
                        ?.takeIf { cid -> allPlayers.any { it.playerId == cid } }
                        ?: allPlayers.random().playerId
                    StartingPlayerRule.RANDOM -> allPlayers.random().playerId
                }

                updateLoading(token, subtitle = "Shuffling libraries & dealing hands...")
                val matchId = UUID.randomUUID().toString().take(8)
                val startAction = GameAction.StartMatch(
                    matchId = matchId,
                    players = allPlayers,
                    initialCards = cardInstances,
                    startingHandSize = startingHandSize,
                    randomSeed = System.currentTimeMillis(),
                    isMultiplayerMatch = true,
                    startingPlayerId = resolvedStartingPlayerId,
                    allowUndo = room?.allowUndo ?: true,
                    allowUndoDuringOtherTurns = room?.allowUndoDuringOtherTurns ?: true
                )
                val dummyInitial = MatchState(
                    matchId = matchId,
                    players = allPlayers,
                    activePlayerId = resolvedStartingPlayerId,
                    cards = emptyList(),
                    isMultiplayerMatch = true,
                    allowUndo = room?.allowUndo ?: true,
                    allowUndoDuringOtherTurns = room?.allowUndoDuringOtherTurns ?: true
                )

                val startedState = withContext(Dispatchers.Default) {
                    GameReducer.reduce(dummyInitial, startAction)
                }
                // If swapping decks in POST_MATCH right after an untouched Turn-1 launch, remove that
                // abandoned Turn-1 save so it doesn't clutter Saved Matches as a duplicate.
                val previousAbandonedMatch = _activeMatchState.value
                if (room?.phase == RoomPhase.POST_MATCH &&
                    previousAbandonedMatch != null &&
                    previousAbandonedMatch.isMultiplayerMatch &&
                    previousAbandonedMatch.matchId != startedState.matchId &&
                    previousAbandonedMatch.turnNumber <= 1 &&
                    previousAbandonedMatch.stateVersion <= 1L
                ) {
                    persistenceRepository.deleteMatch(previousAbandonedMatch.matchId)
                }
                pendingGuestJoinActions.clear()
                clearUndoHistory()
                lastSyncedMatchIdForClock = startedState.matchId
                _matchElapsedSeconds.value = 0L
                multiplayerManager.updateLocalMatchElapsedSeconds(0L)
                _lobbyRoomState.update {
                    it?.copy(
                        phase = RoomPhase.IN_MATCH,
                        resumedMatchId = startedState.matchId,
                        resumedStateVersion = startedState.stateVersion,
                        resumedTurnNumber = startedState.turnNumber,
                        resumedLastUpdatedTimestamp = startedState.lastUpdatedTimestamp,
                        resumeWarningMessage = null
                    )
                }
                _activeMatchState.value = startedState
                multiplayerManager.updateLiveHostedMatchMetadata(startedState, isLiveInMatch = true)
                // Broadcast FIRST so Guests immediately receive the board without waiting on SQLite!
                multiplayerManager.broadcastStateSnapshot(startedState)
                multiplayerManager.pingSavedFriends(_savedFriends.value)
                scheduleDebouncedSaveMatch(startedState, immediate = true)
                _currentDestination.value = AppDestination.TABLETOP
            } finally {
                endLoading(token)
            }
        }
    }

    private fun handleIncomingGuestActionOnHost(
        senderPlayerId: String,
        action: GameAction,
        clientActionId: String? = null
    ) {
        viewModelScope.launch {
            val current = _activeMatchState.value
            if (current == null) {
                if (action is GameAction.JoinSeat && action.playerId == senderPlayerId) {
                    pendingGuestJoinActions[action.playerId] = action
                }
                return@launch
            }

            if (clientActionId != null && clientActionId in hostProcessedClientActionIds) {
                // Idempotent duplicate retry from a Guest (e.g. after Host returned from background)
                multiplayerManager.broadcastStateSnapshot(
                    matchState = current,
                    lastAckedClientActionIds = hostLastAckedClientActionIds.toMap(),
                    targetSeatIdOnly = senderPlayerId,
                    undoDepth = currentUndoDepth()
                )
                return@launch
            }

            if (action !is GameAction.JoinSeat &&
                !GameReducer.isActionAuthorized(
                    state = current,
                    actorPlayerId = senderPlayerId,
                    action = action,
                    isMultiplayer = true
                )
            ) {
                // Reject unauthorized Guest action and resync only that Guest
                multiplayerManager.broadcastStateSnapshot(
                    matchState = current,
                    lastAckedClientActionIds = hostLastAckedClientActionIds.toMap(),
                    targetSeatIdOnly = senderPlayerId,
                    undoDepth = currentUndoDepth()
                )
                return@launch
            }

            val stampedCurrent = current.copy(elapsedMatchSeconds = _matchElapsedSeconds.value)
            if (action is GameAction.StartMatch) {
                clearUndoHistory()
                hostProcessedClientActionIds.clear()
            } else if (action !is GameAction.JoinSeat) {
                pushUndoSnapshot(stampedCurrent)
            }
            val updated = applyGuestActionOnHost(stampedCurrent, action)
            if (clientActionId != null) {
                hostLastAckedClientActionIds[senderPlayerId] = clientActionId
                hostProcessedClientActionIds.add(clientActionId)
                while (hostProcessedClientActionIds.size > 128) {
                    val oldest = hostProcessedClientActionIds.firstOrNull() ?: break
                    hostProcessedClientActionIds.remove(oldest)
                }
            }
            _activeMatchState.value = updated
            if (_lobbyRoomState.value?.phase == RoomPhase.IN_MATCH) {
                multiplayerManager.updateLiveHostedMatchMetadata(updated, isLiveInMatch = true)
            }

            // Broadcast IMMEDIATELY before disk persistence!
            // Routine actions use tiny AppliedAction deltas (~250 bytes); JoinSeat/StartMatch send full snapshot.
            if (action is GameAction.JoinSeat || action is GameAction.StartMatch) {
                multiplayerManager.broadcastStateSnapshot(
                    matchState = updated,
                    lastAckedClientActionIds = hostLastAckedClientActionIds.toMap(),
                    undoDepth = currentUndoDepth()
                )
                scheduleDebouncedSaveMatch(updated, immediate = true)
            } else {
                multiplayerManager.broadcastAppliedAction(
                    matchId = updated.matchId,
                    actorPlayerId = senderPlayerId,
                    action = action,
                    clientActionId = clientActionId,
                    elapsedMatchSeconds = updated.elapsedMatchSeconds,
                    undoDepth = currentUndoDepth()
                )
                val flushNow = action is GameAction.ConcedePlayer ||
                    (action is GameAction.AdvancePhase && action.passTurn)
                scheduleDebouncedSaveMatch(updated, immediate = flushNow)
            }
        }
    }

    /**
     * Applies a Guest's action on the authoritative Host. `JoinSeat` is special-cased so that:
     * - a Guest whose real deck is already in the match only updates their name (no reshuffle), and
     * - a Guest that joins after the Host launched replaces the placeholder deck in their seat.
     */
    private fun applyGuestActionOnHost(current: MatchState, action: GameAction): MatchState {
        if (action !is GameAction.JoinSeat) {
            return GameReducer.reduce(current, action)
        }
        val seatId = action.playerId
        if (seatId in seatsWithRealDeck || action.deckCards.isEmpty()) {
            return GameReducer.reduce(current, action.copy(replaceDeckIfFreshSeat = false))
        }
        val seatHasPlayedCards = current.cards.any {
            it.ownerId == seatId &&
                (it.zone == GameZone.BATTLEFIELD || it.zone == GameZone.GRAVEYARD || it.zone == GameZone.EXILE)
        }
        if (seatHasPlayedCards) {
            return GameReducer.reduce(current, action.copy(replaceDeckIfFreshSeat = false))
        }
        // Remove the placeholder cards so GameReducer loads + deals the Guest's real deck.
        seatsWithRealDeck.add(seatId)
        val withoutPlaceholder = current.copy(cards = current.cards.filterNot { it.ownerId == seatId })
        return GameReducer.reduce(withoutPlaceholder, action)
    }

    fun startNewGoldfishMatch(startingLife: Int = 40, playerCount: Int = 2) {
        if (matchLaunchJob?.isActive == true) return
        multiplayerManager.disconnectAllAndResetToSolo()
        _soloChatMessages.value = emptyList()
        val clampedCount = playerCount.coerceIn(2, WebRtcMultiplayerManager.MAX_PLAYERS)
        matchLaunchJob = viewModelScope.launch {
            val token = beginLoading(
                kind = AppLoadingKind.MATCH,
                title = "Starting Solo Match",
                subtitle = "Building $clampedCount-player pod decks..."
            )
            try {
                val parsed = deckParser.parse(_deckInput.value)
                _deckParseResult.value = parsed

                val candidateSavedDecks = _savedDecks.value.filter { it.rawContent.isNotBlank() }
                val assignedOpponentDeck = _savedDecks.value.firstOrNull {
                    it.deckId == _selectedOpponentDeckId.value
                }
                val unassignedRandomPool = if (assignedOpponentDeck != null && candidateSavedDecks.size > 1) {
                    (candidateSavedDecks.filter { it.deckId != assignedOpponentDeck.deckId }.shuffled() +
                        listOf(assignedOpponentDeck)).toMutableList()
                } else {
                    candidateSavedDecks.shuffled().toMutableList()
                }
                val opponentSeatDecks: List<SavedDeck?> = (1 until clampedCount).mapIndexed { oppIdx, _ ->
                    if (oppIdx == 0 && assignedOpponentDeck != null) {
                        assignedOpponentDeck
                    } else if (unassignedRandomPool.isNotEmpty()) {
                        unassignedRandomPool.removeAt(0)
                    } else if (candidateSavedDecks.isNotEmpty()) {
                        candidateSavedDecks.random()
                    } else {
                        null
                    }
                }

                val localPlayer = PlayerState(
                    playerId = LOCAL_PLAYER_ID,
                    name = "You",
                    life = startingLife,
                    seatColorIndex = 0
                )
                val opponentPlayers = (1 until clampedCount).mapIndexed { oppIdx, seatIndex ->
                    val seatId = if (seatIndex == 1) OPPONENT_PLAYER_ID else "player_${seatIndex + 1}"
                    val deckShortName = opponentSeatDecks[oppIdx]?.name?.trim()?.take(20)
                    val seatName = when {
                        !deckShortName.isNullOrBlank() && clampedCount == 2 -> deckShortName
                        !deckShortName.isNullOrBlank() -> "P${seatIndex + 1} · $deckShortName"
                        clampedCount == 2 -> "Goldfish Opponent"
                        else -> "Goldfish P${seatIndex + 1}"
                    }
                    PlayerState(
                        playerId = seatId,
                        name = seatName,
                        life = startingLife,
                        seatColorIndex = seatIndex % 4
                    )
                }
                val allPlayers = listOf(localPlayer) + opponentPlayers

                val chosenCommanderName = _selectedCommanderName.value?.trim()
                val cardInstances = mutableListOf<CardInstance>()
                cardInstances.addAll(
                    buildPlayerCardPoolFromParseResult(
                        parsed = parsed,
                        ownerId = LOCAL_PLAYER_ID,
                        chosenCommanderName = chosenCommanderName
                    )
                )

                // Build each opponent's board & library from its assigned or randomly selected saved deck
                // (may include the player's own deck; mirrors active deck if no saved decks exist yet)
                val parsedOpponentCache = mutableMapOf<String, DeckParseResult>()
                opponentPlayers.forEachIndexed { oppIdx, opp ->
                    val seatDeck = opponentSeatDecks[oppIdx]
                    if (seatDeck != null) {
                        updateLoading(token, subtitle = "Loading ${seatDeck.name}...")
                    }
                    val oppCards = if (seatDeck != null) {
                        val oppParsed = parsedOpponentCache.getOrPut(seatDeck.deckId) {
                            deckParser.parse(seatDeck.rawContent)
                        }
                        buildPlayerCardPoolFromParseResult(
                            parsed = oppParsed,
                            ownerId = opp.playerId,
                            chosenCommanderName = seatDeck.commanderName
                        )
                    } else if (parsed.resolvedCards.isNotEmpty() || parsed.unrecognizedCards.isNotEmpty()) {
                        buildPlayerCardPoolFromParseResult(
                            parsed = parsed,
                            ownerId = opp.playerId,
                            chosenCommanderName = chosenCommanderName
                        )
                    } else {
                        buildGoldfishOpponentCards(ownerId = opp.playerId)
                    }
                    cardInstances.addAll(oppCards)
                }

                updateLoading(token, subtitle = "Shuffling libraries & dealing hands...")
                val matchId = GOLDFISH_MATCH_ID
                persistenceRepository.listSavedMatches()
                    .filter { !it.isMultiplayerMatch && it.matchId != matchId }
                    .forEach { persistenceRepository.deleteMatch(it.matchId) }

                val startAction = GameAction.StartMatch(
                    matchId = matchId,
                    players = allPlayers,
                    initialCards = cardInstances,
                    startingHandSize = 7,
                    randomSeed = System.currentTimeMillis()
                )

                val dummyInitial = MatchState(
                    matchId = matchId,
                    players = allPlayers,
                    activePlayerId = LOCAL_PLAYER_ID,
                    cards = emptyList()
                )
                val startedState = withContext(Dispatchers.Default) {
                    GameReducer.reduce(dummyInitial, startAction)
                }
                clearUndoHistory()
                lastSyncedMatchIdForClock = startedState.matchId
                _matchElapsedSeconds.value = 0L
                multiplayerManager.updateLocalMatchElapsedSeconds(0L)
                _activeMatchState.value = startedState
                persistenceRepository.saveMatch(startedState)
                refreshSavedMatches()
                _currentDestination.value = AppDestination.TABLETOP
            } finally {
                endLoading(token)
            }
        }
    }

    private fun parseCommanderNamesList(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(" & ")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    private suspend fun buildPlayerCardPoolFromParseResult(
        parsed: DeckParseResult,
        ownerId: String,
        chosenCommanderName: String?
    ): List<CardInstance> {
        val cardInstances = mutableListOf<CardInstance>()
        val hasExplicitCommanders = parsed.commanderCards.isNotEmpty() ||
            parsed.unrecognizedCards.any { it.zone == DeckZone.COMMANDER }
        val chosenCommanderTargets = parseCommanderNamesList(chosenCommanderName)
        val placedCommanderNames = mutableSetOf<String>()

        for (entry in parsed.resolvedCards) {
            repeat(entry.quantity) {
                val lowerName = entry.card.name.trim().lowercase()
                val isCommanderInstance = lowerName !in placedCommanderNames && (
                    entry.zone == DeckZone.COMMANDER ||
                        (!hasExplicitCommanders && lowerName in chosenCommanderTargets)
                    )
                val initialZone = when {
                    isCommanderInstance -> {
                        placedCommanderNames.add(lowerName)
                        GameZone.COMMAND
                    }
                    entry.zone == DeckZone.SIDEBOARD -> GameZone.SIDEBOARD
                    else -> GameZone.LIBRARY
                }
                cardInstances.add(
                    entry.card.toCardInstance(
                        ownerId = ownerId,
                        zone = initialZone,
                        isCommander = isCommanderInstance
                    )
                )
            }
        }

        for (unrecognized in parsed.unrecognizedCards) {
            repeat(unrecognized.quantity) {
                val lowerName = unrecognized.name.trim().lowercase()
                val isCommanderInstance = lowerName !in placedCommanderNames && (
                    unrecognized.zone == DeckZone.COMMANDER ||
                        (!hasExplicitCommanders && lowerName in chosenCommanderTargets)
                    )
                val initialZone = when {
                    isCommanderInstance -> {
                        placedCommanderNames.add(lowerName)
                        GameZone.COMMAND
                    }
                    unrecognized.zone == DeckZone.SIDEBOARD -> GameZone.SIDEBOARD
                    else -> GameZone.LIBRARY
                }
                val guessedType = guessTypeLineForName(unrecognized.name)
                cardInstances.add(
                    CardInstance(
                        instanceId = UUID.randomUUID().toString(),
                        oracleId = "fallback_${unrecognized.name.lowercase()}",
                        name = unrecognized.name,
                        typeLine = guessedType,
                        power = if (guessedType.contains("Creature")) "3" else null,
                        toughness = if (guessedType.contains("Creature")) "3" else null,
                        imageUri = null,
                        backImageUri = null,
                        allPartsJson = null,
                        ownerId = ownerId,
                        controllerId = ownerId,
                        zone = initialZone,
                        isCommander = isCommanderInstance,
                        row = BattlefieldRow.defaultRowForTypeLine(guessedType)
                    )
                )
            }
        }

        if (cardInstances.count { it.zone == GameZone.LIBRARY } < 10) {
            val solRing = cardDao.findCardByName("Sol Ring")
            val island = cardDao.findCardByName("Island")
            val bolt = cardDao.findCardByName("Lightning Bolt")
            repeat(6) { idx ->
                val template = listOfNotNull(solRing, island, bolt).getOrNull(idx % 3)
                if (template != null) {
                    cardInstances.add(template.toCardInstance(ownerId, GameZone.LIBRARY))
                } else {
                    cardInstances.add(
                        CardInstance(
                            instanceId = UUID.randomUUID().toString(),
                            oracleId = "basic_island_$idx",
                            name = "Island",
                            typeLine = "Basic Land — Island",
                            ownerId = ownerId,
                            controllerId = ownerId,
                            zone = GameZone.LIBRARY,
                            row = BattlefieldRow.BACKLINE
                        )
                    )
                }
            }
        }

        return cardInstances
    }

    fun dispatchAction(action: GameAction) {
        val current = _activeMatchState.value ?: return
        val role = multiplayerRole.value
        val actorId = localSeatPlayerId.value
        val isMultiplayerSession = role != MultiplayerRole.SOLO || current.isMultiplayerMatch

        if (isMultiplayerSession &&
            !GameReducer.isActionAuthorized(
                state = current,
                actorPlayerId = actorId,
                action = action,
                isMultiplayer = true
            )
        ) {
            return
        }

        if (action is GameAction.StartMatch) {
            _matchElapsedSeconds.value = 0L
            multiplayerManager.updateLocalMatchElapsedSeconds(0L)
        }
        val stampedCurrent = current.copy(elapsedMatchSeconds = _matchElapsedSeconds.value)

        when (role) {
            MultiplayerRole.GUEST -> {
                // Optimistically update local UI + queue in-flight action so Host acks never rubber-band rapid taps!
                val clientActionId = UUID.randomUUID().toString().take(12)
                if (pendingGuestActions.size >= 32) {
                    pendingGuestActions.removeFirst()
                }
                pendingGuestActions.addLast(clientActionId to action)
                _activeMatchState.value = GameReducer.reduce(stampedCurrent, action)
                multiplayerManager.sendActionRequestToHost(action, clientActionId)
            }
            MultiplayerRole.HOST -> {
                if (action is GameAction.StartMatch) {
                    clearUndoHistory()
                } else if (action !is GameAction.JoinSeat) {
                    pushUndoSnapshot(stampedCurrent)
                }
                val updated = GameReducer.reduce(stampedCurrent, action)
                _activeMatchState.value = updated
                if (_lobbyRoomState.value?.phase == RoomPhase.IN_MATCH) {
                    multiplayerManager.updateLiveHostedMatchMetadata(updated, isLiveInMatch = true)
                }
                // Broadcast FIRST (before SQLite write!) using tiny AppliedAction delta for routine moves
                if (action is GameAction.StartMatch || action is GameAction.JoinSeat) {
                    multiplayerManager.broadcastStateSnapshot(
                        matchState = updated,
                        lastAckedClientActionIds = hostLastAckedClientActionIds.toMap(),
                        undoDepth = currentUndoDepth()
                    )
                    scheduleDebouncedSaveMatch(updated, immediate = true)
                } else {
                    multiplayerManager.broadcastAppliedAction(
                        matchId = updated.matchId,
                        actorPlayerId = actorId,
                        action = action,
                        elapsedMatchSeconds = updated.elapsedMatchSeconds,
                        undoDepth = currentUndoDepth()
                    )
                    val flushNow = action is GameAction.ConcedePlayer ||
                        (action is GameAction.AdvancePhase && action.passTurn)
                    scheduleDebouncedSaveMatch(updated, immediate = flushNow)
                }
            }
            MultiplayerRole.SOLO -> {
                if (action is GameAction.StartMatch) {
                    clearUndoHistory()
                } else {
                    pushUndoSnapshot(stampedCurrent)
                }
                val updated = GameReducer.reduce(stampedCurrent, action)
                _activeMatchState.value = updated
                scheduleDebouncedSaveMatch(updated, immediate = false)
            }
        }
    }

    fun undoLastAction() {
        val current = _activeMatchState.value ?: return
        val role = multiplayerRole.value

        when (role) {
            MultiplayerRole.SOLO -> {
                val restored = synchronized(undoHistory) {
                    val prev = undoHistory.removeLastOrNull()
                    _canUndo.value = undoHistory.isNotEmpty()
                    prev
                } ?: return
                val nextVersion = maxOf(current.stateVersion, restored.stateVersion) + 1L
                val updated = restored.copy(
                    stateVersion = nextVersion,
                    elapsedMatchSeconds = _matchElapsedSeconds.value,
                    lastUpdatedTimestamp = System.currentTimeMillis()
                )
                _activeMatchState.value = updated
                scheduleDebouncedSaveMatch(updated, immediate = true)
            }
            MultiplayerRole.HOST -> {
                if (!current.canPlayerUndo(localSeatPlayerId.value, isMultiplayer = true)) return
                performHostUndo(requestedByPlayerId = localSeatPlayerId.value)
            }
            MultiplayerRole.GUEST -> {
                if (!_canUndo.value) return
                if (!current.canPlayerUndo(localSeatPlayerId.value, isMultiplayer = true)) return
                multiplayerManager.sendUndoRequestToHost()
            }
        }
    }

    private fun performHostUndo(requestedByPlayerId: String) {
        val current = _activeMatchState.value ?: return
        if (multiplayerRole.value != MultiplayerRole.HOST) return
        if (!current.canPlayerUndo(requestedByPlayerId, isMultiplayer = true)) return

        val restored = synchronized(undoHistory) {
            val prev = undoHistory.removeLastOrNull()
            _canUndo.value = undoHistory.isNotEmpty()
            prev
        } ?: return

        val now = System.currentTimeMillis()
        val actorName = current.playerById(requestedByPlayerId)?.name
            ?: restored.playerById(requestedByPlayerId)?.name
            ?: "Player"
        val undoLogEntry = GameLogEntry(
            id = UUID.randomUUID().toString(),
            turnNumber = restored.turnNumber,
            phase = restored.currentPhase,
            actorName = actorName,
            message = "$actorName undid the last action",
            timestamp = now,
            matchElapsedSeconds = _matchElapsedSeconds.value
        )
        val nextVersion = maxOf(current.stateVersion, restored.stateVersion) + 1L
        val restoredForSync = restored.copy(
            hostPlayerId = current.hostPlayerId ?: restored.hostPlayerId,
            allowUndo = current.allowUndo,
            allowUndoDuringOtherTurns = current.allowUndoDuringOtherTurns,
            stateVersion = nextVersion,
            elapsedMatchSeconds = _matchElapsedSeconds.value,
            lastUpdatedTimestamp = now,
            actionLog = (restored.actionLog + undoLogEntry).takeLast(120)
        )

        _activeMatchState.value = restoredForSync
        if (_lobbyRoomState.value?.phase == RoomPhase.IN_MATCH) {
            multiplayerManager.updateLiveHostedMatchMetadata(restoredForSync, isLiveInMatch = true)
        }
        multiplayerManager.broadcastStateSnapshot(
            matchState = restoredForSync,
            lastAckedClientActionIds = hostLastAckedClientActionIds.toMap(),
            undoDepth = currentUndoDepth(),
            clearPendingActions = true
        )
        scheduleDebouncedSaveMatch(restoredForSync, immediate = true)
    }

    fun restartCurrentMatch(startingLifeOverride: Int? = null) {
        if (matchLaunchJob?.isActive == true) return
        val current = _activeMatchState.value ?: return
        if (multiplayerRole.value == MultiplayerRole.GUEST) return

        matchLaunchJob = viewModelScope.launch {
            val token = beginLoading(
                kind = AppLoadingKind.MATCH,
                title = "Restarting Match",
                subtitle = "Reshuffling libraries & dealing hands..."
            )
            try {
                val localChosenCmdTargets = parseCommanderNamesList(_selectedCommanderName.value)
                val localSeatId = localSeatPlayerId.value
                val (freshPlayers, rebuiltCards) = withContext(Dispatchers.Default) {
                    val hasCommanders = current.cards.any { it.zone == GameZone.COMMAND } ||
                        current.players.any { it.commanderCastCount > 0 }
                    val defaultLife = startingLifeOverride ?: if (hasCommanders) 40 else 20

                    val players = current.players.map { player ->
                        PlayerState(
                            playerId = player.playerId,
                            name = player.name,
                            life = defaultLife,
                            friendCode = player.friendCode,
                            seatColorIndex = player.seatColorIndex
                        )
                    }

                    val cards = mutableListOf<CardInstance>()
                    for (player in current.players) {
                        val ownedNonTokens = current.cards.filter { it.ownerId == player.playerId && !it.isToken }
                        val hasTaggedCommanders = ownedNonTokens.any { it.isCommander || it.zone == GameZone.COMMAND }
                        var placedFallbackCmd = hasTaggedCommanders
                        val placedLocalCmds = mutableSetOf<String>()
                        for (card in ownedNonTokens) {
                            val lowerName = card.name.trim().lowercase()
                            val isCmd = when {
                                card.isCommander || card.zone == GameZone.COMMAND -> true
                                !hasTaggedCommanders && player.playerId == localSeatId &&
                                    lowerName in localChosenCmdTargets && lowerName !in placedLocalCmds -> {
                                    placedLocalCmds.add(lowerName)
                                    placedFallbackCmd = true
                                    true
                                }
                                !placedFallbackCmd && hasCommanders &&
                                    card.typeLine.contains("Legendary", ignoreCase = true) &&
                                    (card.typeLine.contains("Creature", ignoreCase = true) ||
                                        card.typeLine.contains("Planeswalker", ignoreCase = true)) -> {
                                    placedFallbackCmd = true
                                    true
                                }
                                else -> false
                            }
                            val targetZone = when {
                                isCmd -> GameZone.COMMAND
                                card.zone == GameZone.SIDEBOARD -> GameZone.SIDEBOARD
                                else -> GameZone.LIBRARY
                            }
                            cards.add(card.copy(zone = targetZone, isCommander = isCmd))
                        }
                    }
                    players to cards
                }

                dispatchAction(
                    GameAction.StartMatch(
                        matchId = current.matchId,
                        players = freshPlayers,
                        initialCards = rebuiltCards,
                        startingHandSize = 7,
                        randomSeed = System.currentTimeMillis(),
                        isMultiplayerMatch = current.isMultiplayerMatch || multiplayerRole.value != MultiplayerRole.SOLO,
                        allowUndo = current.allowUndo,
                        allowUndoDuringOtherTurns = current.allowUndoDuringOtherTurns
                    )
                )
            } finally {
                endLoading(token)
            }
        }
    }

    suspend fun searchTokens(query: String): List<OracleCard> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        val ptRegex = Regex("""^([0-9*+]+)/([0-9*+]+)$""")
        val words = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        val ptToken = words.firstOrNull { ptRegex.matches(it) }
        val textWords = words.filterNot { it == ptToken }
        val primaryQuery = textWords.firstOrNull().orEmpty()

        val localRaw = cardDao.searchTokens(primaryQuery, limit = 140)
        val filteredLocal = if (words.size <= 1 && ptToken == null) {
            localRaw
        } else {
            val ptMatch = ptToken?.let { ptRegex.matchEntire(it) }
            val wantedPower = ptMatch?.groupValues?.get(1)
            val wantedToughness = ptMatch?.groupValues?.get(2)
            localRaw.filter { card ->
                val ptOk = if (wantedPower != null && wantedToughness != null) {
                    card.power.equals(wantedPower, ignoreCase = true) &&
                        card.toughness.equals(wantedToughness, ignoreCase = true)
                } else {
                    true
                }
                val textOk = textWords.all { word ->
                    card.name.contains(word, ignoreCase = true) ||
                        card.typeLine.contains(word, ignoreCase = true) ||
                        (card.oracleText?.contains(word, ignoreCase = true) == true)
                }
                ptOk && textOk
            }
        }

        if (filteredLocal.isNotEmpty()) {
            return@withContext filteredLocal.take(60)
        }
        if (trimmed.isNotEmpty()) {
            return@withContext oracleSyncer.searchTokensOnline(trimmed).take(60)
        }
        emptyList()
    }

    fun spawnOracleToken(
        controllerId: String,
        tokenCard: OracleCard,
        count: Int = 1,
        enterTapped: Boolean = false
    ) {
        val safeCount = count.coerceIn(1, 20)
        repeat(safeCount) {
            dispatchAction(
                GameAction.SpawnToken(
                    instanceId = UUID.randomUUID().toString(),
                    controllerId = controllerId,
                    name = tokenCard.name,
                    manaCost = tokenCard.manaCost,
                    typeLine = tokenCard.typeLine.ifBlank { "Token" },
                    oracleText = tokenCard.oracleText,
                    power = tokenCard.power?.takeIf { it.isNotBlank() },
                    toughness = tokenCard.toughness?.takeIf { it.isNotBlank() },
                    imageUri = tokenCard.imageUriNormal,
                    oracleId = tokenCard.oracleId,
                    enterTapped = enterTapped
                )
            )
        }
    }

    fun spawnCustomTokens(
        controllerId: String,
        name: String,
        typeLine: String,
        power: String?,
        toughness: String?,
        oracleText: String? = null,
        count: Int = 1,
        enterTapped: Boolean = false
    ) {
        viewModelScope.launch {
            val cleanName = name.trim().ifEmpty { "Token" }
            val oracleMatch = withContext(Dispatchers.IO) {
                cardDao.searchTokens(cleanName, limit = 10)
                    .firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
                    ?: cardDao.findCardByName(cleanName)
                    ?: cardDao.findCardByName(cleanName.removeSuffix(" Token").trim())
            }
            val safeCount = count.coerceIn(1, 20)
            repeat(safeCount) {
                dispatchAction(
                    GameAction.SpawnToken(
                        instanceId = UUID.randomUUID().toString(),
                        controllerId = controllerId,
                        name = cleanName,
                        manaCost = oracleMatch?.manaCost,
                        typeLine = typeLine.ifBlank { oracleMatch?.typeLine ?: "Token" },
                        oracleText = oracleText ?: oracleMatch?.oracleText,
                        power = power?.takeIf { it.isNotBlank() },
                        toughness = toughness?.takeIf { it.isNotBlank() },
                        imageUri = oracleMatch?.imageUriNormal,
                        oracleId = oracleMatch?.oracleId ?: "token_${cleanName.lowercase()}",
                        enterTapped = enterTapped
                    )
                )
            }
        }
    }

    fun spawnLinkedTokenForCard(sourceCard: CardInstance) {
        viewModelScope.launch {
            val parts = sourceCard.allPartsJson?.let { rawJson ->
                runCatching {
                    ScryfallOracleSyncer.defaultJson.decodeFromString<List<LinkedCardPartDto>>(rawJson)
                }.getOrDefault(emptyList())
            }.orEmpty()

            val tokenPart = parts.firstOrNull {
                it.component.equals("token", ignoreCase = true) ||
                    (!it.name.equals(sourceCard.name, ignoreCase = true) && it.name.isNotBlank())
            }

            val tokenOracle = tokenPart?.name?.let { cardDao.findCardByName(it) }
            val tokenName = tokenOracle?.name ?: tokenPart?.name ?: "${sourceCard.name} Token"
            val tokenTypeLine = tokenOracle?.typeLine
                ?: tokenPart?.typeLine
                ?: "Token Creature — Spirit"
            val tokenPower = tokenOracle?.power ?: "1"
            val tokenToughness = tokenOracle?.toughness ?: "1"

            dispatchAction(
                GameAction.SpawnToken(
                    instanceId = UUID.randomUUID().toString(),
                    controllerId = sourceCard.controllerId,
                    name = tokenName,
                    manaCost = tokenOracle?.manaCost,
                    typeLine = tokenTypeLine,
                    oracleText = tokenOracle?.oracleText,
                    power = tokenPower,
                    toughness = tokenToughness,
                    imageUri = tokenOracle?.imageUriNormal,
                    oracleId = tokenOracle?.oracleId ?: "token_${tokenName.lowercase()}"
                )
            )
        }
    }

    fun resumeMatch(matchId: String) {
        if (matchLaunchJob?.isActive == true) return
        matchLaunchJob = viewModelScope.launch {
            val token = beginLoading(
                kind = AppLoadingKind.MATCH,
                title = "Resuming Match",
                subtitle = "Restoring saved battlefield..."
            )
            try {
                val loaded = persistenceRepository.loadMatch(matchId) ?: return@launch
                if (loaded.isMultiplayerMatch) {
                    smartResumeMultiplayerMatch(matchId)
                    return@launch
                }
                clearUndoHistory()
                lastSyncedMatchIdForClock = loaded.matchId
                _matchElapsedSeconds.value = loaded.elapsedMatchSeconds
                multiplayerManager.updateLocalMatchElapsedSeconds(loaded.elapsedMatchSeconds)
                _activeMatchState.value = loaded
                _currentDestination.value = AppDestination.TABLETOP
            } finally {
                endLoading(token)
            }
        }
    }

    fun deleteSavedMatch(matchId: String) {
        viewModelScope.launch {
            if (debouncedSaveMatchId == matchId) {
                debouncedSaveJob?.cancel()
                debouncedSaveJob = null
                debouncedSaveMatchId = null
            }
            if (guestAuthoritativeState?.matchId == matchId) {
                guestAuthoritativeState = null
            }
            if (_activeMatchState.value?.matchId == matchId) {
                _activeMatchState.value = null
            }
            persistenceRepository.deleteMatch(matchId)
            refreshSavedMatches()
        }
    }

    private suspend fun buildGoldfishOpponentCards(
        ownerId: String = OPPONENT_PLAYER_ID
    ): List<CardInstance> = withContext(Dispatchers.IO) {
        val result = mutableListOf<CardInstance>()
        val commanderName = "Atraxa, Praetors' Voice"
        val commanderOracle = cardDao.findCardByName(commanderName)
        if (commanderOracle != null) {
            result.add(commanderOracle.toCardInstance(ownerId, GameZone.COMMAND))
        } else {
            result.add(
                CardInstance(
                    instanceId = UUID.randomUUID().toString(),
                    oracleId = "opp_cmd_atraxa",
                    name = commanderName,
                    manaCost = "{G}{W}{U}{B}",
                    typeLine = "Legendary Creature — Phyrexian Angel Horror",
                    oracleText = "Flying, vigilance, deathtouch, lifelink\nAt the beginning of your end step, proliferate.",
                    power = "4",
                    toughness = "4",
                    ownerId = ownerId,
                    controllerId = ownerId,
                    zone = GameZone.COMMAND,
                    row = BattlefieldRow.FRONTLINE
                )
            )
        }

        val oppLibraryNames = listOf(
            "Sol Ring", "Command Tower", "Arcane Signet", "Delver of Secrets",
            "Lightning Bolt", "Counterspell", "Swords to Plowshares",
            "Negate", "Island", "Mountain", "Plains", "Forest", "Swamp",
            "Island", "Mountain", "Plains"
        )
        for (name in oppLibraryNames) {
            val oracle = cardDao.findCardByName(name)
            if (oracle != null) {
                result.add(oracle.toCardInstance(ownerId, GameZone.LIBRARY))
            } else {
                result.add(
                    CardInstance(
                        instanceId = UUID.randomUUID().toString(),
                        oracleId = "opp_lib_${name.lowercase()}",
                        name = name,
                        typeLine = guessTypeLineForName(name),
                        ownerId = ownerId,
                        controllerId = ownerId,
                        zone = GameZone.LIBRARY,
                        row = BattlefieldRow.defaultRowForTypeLine(guessTypeLineForName(name))
                    )
                )
            }
        }
        result
    }

    private fun OracleCard.toCardInstance(
        ownerId: String,
        zone: GameZone,
        isCommander: Boolean = zone == GameZone.COMMAND
    ): CardInstance {
        return CardInstance(
            instanceId = UUID.randomUUID().toString(),
            oracleId = oracleId,
            name = name,
            manaCost = manaCost,
            typeLine = typeLine,
            oracleText = oracleText,
            power = power,
            toughness = toughness,
            imageUri = imageUriNormal,
            backImageUri = backImageUri,
            allPartsJson = allPartsJson,
            ownerId = ownerId,
            controllerId = ownerId,
            zone = zone,
            isCommander = isCommander,
            row = BattlefieldRow.defaultRowForTypeLine(typeLine)
        )
    }

    private fun guessTypeLineForName(name: String): String {
        val lower = name.lowercase()
        return when {
            lower.contains("island") || lower.contains("mountain") ||
                lower.contains("plains") || lower.contains("forest") ||
                lower.contains("swamp") || lower.contains("tower") -> "Land"
            lower.contains("ring") || lower.contains("signet") -> "Artifact"
            lower.contains("bolt") || lower.contains("counterspell") ||
                lower.contains("negate") || lower.contains("swords") -> "Instant"
            else -> "Legendary Creature — Avatar"
        }
    }

    private suspend fun performSearch(rawQuery: String) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            _searchResults.value = emptyList()
            return
        }

        val results = withContext(Dispatchers.IO) {
            val ftsQuery = buildFtsPrefixQuery(trimmed)
            val ftsMatches = if (ftsQuery != null) {
                runCatching {
                    cardDao.searchCardsFts(ftsQuery = ftsQuery, rawQuery = trimmed, limit = 40)
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }

            ftsMatches.ifEmpty {
                cardDao.searchCardsByNameOrType(query = trimmed, limit = 40)
            }
        }

        _searchResults.value = results
        if (_selectedCard.value == null && results.isNotEmpty()) {
            _selectedCard.value = results.first()
        }
    }

    private suspend fun performFilteredDbSearch(filter: CardSearchFilter) {
        _isDbSearching.value = true
        val (items, count) = withContext(Dispatchers.IO) {
            runCatching {
                val listQuery = OracleSqlQueryBuilder.buildFilteredSearchQuery(filter = filter, limit = 120)
                val countQuery = OracleSqlQueryBuilder.buildFilteredCountQuery(filter = filter)
                val rows = cardDao.searchCardsFiltered(listQuery)
                val total = cardDao.countCardsFiltered(countQuery)
                rows to total
            }.getOrDefault(emptyList<OracleCard>() to 0)
        }
        _dbFilteredResults.value = items
        _dbFilteredTotalCount.value = count
        _isDbSearching.value = false
    }

    private fun buildFtsPrefixQuery(input: String): String? {
        val tokens = input
            .split(Regex("\\s+"))
            .map { token -> token.replace(Regex("[^A-Za-z0-9'-]"), "") }
            .filter { it.isNotEmpty() }

        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { "$it*" }
    }

    override fun onCleared() {
        super.onCleared()
        preconRepository.close()
    }

    companion object {
        const val LOCAL_PLAYER_ID = "player_1"
        const val OPPONENT_PLAYER_ID = "opponent_1"
        const val GOLDFISH_MATCH_ID = "solo_goldfish"
        private const val ORACLE_CHECK_COOLDOWN_MS = 60_000L
        private const val PREF_ORACLE_LAST_UPDATED_AT = "oracle_last_synced_updated_at"
        private const val PREF_ORACLE_LAST_DOWNLOAD_URI = "oracle_last_synced_download_uri"
    }
}
