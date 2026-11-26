package com.phaseshift.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.phaseshift.app.data.local.ArenaDatabase
import com.phaseshift.app.data.local.CardDao
import com.phaseshift.app.data.local.OracleCard
import com.phaseshift.app.data.network.FriendOnlineStatus
import com.phaseshift.app.data.network.IncomingMatchInvite
import com.phaseshift.app.data.network.LobbyRoomState
import com.phaseshift.app.data.network.MultiplayerRole
import com.phaseshift.app.data.network.NetworkEnvelope
import com.phaseshift.app.data.network.PeerSeatState
import com.phaseshift.app.data.network.PeerSeatStatus
import com.phaseshift.app.data.network.PublicDeckSummary
import com.phaseshift.app.data.network.RoomChatMessage
import com.phaseshift.app.data.network.RoomPhase
import com.phaseshift.app.data.network.RoomSeatInfo
import com.phaseshift.app.data.network.StartingPlayerRule
import com.phaseshift.app.data.network.WebRtcMultiplayerManager
import com.phaseshift.app.data.persistence.FriendRelationStatus
import com.phaseshift.app.data.persistence.FriendsRepository
import com.phaseshift.app.data.persistence.LocalFriendProfile
import com.phaseshift.app.data.persistence.BackupFolderInfo
import com.phaseshift.app.data.persistence.MatchPersistenceRepository
import com.phaseshift.app.data.persistence.MatchSummary
import com.phaseshift.app.data.persistence.SavedDeck
import com.phaseshift.app.data.persistence.SavedFriend
import com.phaseshift.app.data.persistence.UserDeckBackupManager
import com.phaseshift.app.data.remote.CardPrintingOption
import com.phaseshift.app.data.remote.ScryfallOracleSyncer
import com.phaseshift.app.data.remote.SyncProgress
import com.phaseshift.app.domain.deck.CardSearchFilter
import com.phaseshift.app.domain.deck.DeckEditorEntry
import com.phaseshift.app.domain.deck.DeckExportFormat
import com.phaseshift.app.domain.deck.DeckParseResult
import com.phaseshift.app.domain.deck.DeckParser
import com.phaseshift.app.domain.deck.DeckSerializer
import com.phaseshift.app.domain.deck.DeckZone
import com.phaseshift.app.domain.deck.OracleSqlQueryBuilder
import com.phaseshift.app.domain.deck.PlayFormat
import com.phaseshift.app.game.model.BattlefieldRow
import com.phaseshift.app.game.model.CardInstance
import com.phaseshift.app.game.model.GameAction
import com.phaseshift.app.game.model.GameReducer
import com.phaseshift.app.game.model.GameZone
import com.phaseshift.app.game.model.LinkedCardPartDto
import com.phaseshift.app.game.model.MatchState
import com.phaseshift.app.game.model.PlayerState
import com.phaseshift.app.ui.theme.AppThemeId
import com.phaseshift.app.ui.theme.CardSleeveId
import com.phaseshift.app.ui.theme.CustomThemeEditorTarget
import com.phaseshift.app.ui.theme.CustomThemePaletteConfig
import com.phaseshift.app.ui.theme.PlaymatPattern
import com.phaseshift.app.ui.theme.SavedCustomThemeSlot
import com.phaseshift.app.ui.theme.TabletopThemeId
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
    val tapFlashEnabled: Boolean = true,
    val showActionTickerOnTabletop: Boolean = true,
    val appThemeId: String = AppThemeId.ARENA_GOLD.name,
    val tabletopThemeId: String = TabletopThemeId.FOLLOW_MENU.name,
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
    val savedCustomThemes: List<SavedCustomThemeSlot> = emptyList()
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
    private val httpClient: HttpClient = HttpClient(OkHttp)
    private val appPrefs = application.getSharedPreferences(
        "phaseshift_app_settings",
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
            tapFlashEnabled = appPrefs.getBoolean("tap_flash_enabled", true),
            showActionTickerOnTabletop = appPrefs.getBoolean("show_action_ticker", true),
            appThemeId = AppThemeId.fromStoredName(
                appPrefs.getString("app_theme_id", AppThemeId.ARENA_GOLD.name)
            ).name,
            tabletopThemeId = TabletopThemeId.fromStoredName(
                appPrefs.getString("tabletop_theme_id", TabletopThemeId.FOLLOW_MENU.name)
            ).name,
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
            )
        )
    )
    val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()

    fun updateAppSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_appSettings.value).let { s ->
            s.copy(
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
            .putBoolean("tap_flash_enabled", updated.tapFlashEnabled)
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
                        TabletopThemeId.FOLLOW_MENU.name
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

    // Low-latency sync bookkeeping:
    // - Guest tracks in-flight local actions to prevent optimistic rubber-banding on rapid taps
    // - Host tracks latest acked clientActionId per seat and debounces SQLite writes after broadcasts
    private val pendingGuestActions = ArrayDeque<Pair<String, GameAction>>()
    private var guestAuthoritativeState: MatchState? = null
    private val hostLastAckedClientActionIds = ConcurrentHashMap<String, String>()
    private var debouncedSaveJob: Job? = null

    // Seats (in the currently hosted match) whose library already holds the Guest's real deck,
    // so repeated JoinSeat packets never reshuffle / redeal that Guest's cards.
    private val seatsWithRealDeck = mutableSetOf<String>()

    private val _savedFriends = MutableStateFlow<List<SavedFriend>>(emptyList())
    val savedFriends: StateFlow<List<SavedFriend>> = _savedFriends.asStateFlow()

    private val _lobbyRoomState = MutableStateFlow<LobbyRoomState?>(null)
    val lobbyRoomState: StateFlow<LobbyRoomState?> = _lobbyRoomState.asStateFlow()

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
        onHostReceivedGuestRoomUpdate = { senderPlayerId, update ->
            handleIncomingGuestRoomUpdateOnHost(senderPlayerId, update)
        },
        onHostPeerConnected = { seatId ->
            viewModelScope.launch {
                roomEverHadConnectedGuests = true
                val active = _activeMatchState.value
                if (multiplayerManager.role.value == MultiplayerRole.HOST) {
                    if (active != null && _lobbyRoomState.value?.phase == RoomPhase.IN_MATCH) {
                        val target = seatId.takeIf { it != LOCAL_PLAYER_ID }
                        multiplayerManager.broadcastStateSnapshot(
                            matchState = active,
                            lastAckedClientActionIds = hostLastAckedClientActionIds.toMap(),
                            targetSeatIdOnly = target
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
        onGuestReceivedStateSnapshot = { snapshot, lastAckedClientActionIds ->
            viewModelScope.launch {
                clearUndoHistory()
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
                if (matchChanged) {
                    pendingGuestActions.clear()
                } else {
                    val myAcked = lastAckedClientActionIds[localSeatPlayerId.value]
                    pruneAcknowledgedGuestActions(myAcked)
                }
                _activeMatchState.value = applyPendingGuestActions(authoritative)
                _lobbyRoomState.update { it?.copy(phase = RoomPhase.IN_MATCH) }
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
                if (applied.actorPlayerId == localSeatPlayerId.value && applied.clientActionId != null) {
                    pruneAcknowledgedGuestActions(applied.clientActionId)
                }
                _activeMatchState.value = applyPendingGuestActions(nextAuth)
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
                _lobbyRoomState.value = roomSnapshot
                _lobbyStartingLife.value = roomSnapshot.startingLife
                if (returnToRoomScreen) {
                    _isLocalGuestReady.value = false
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
        }
    )

    val localFriendCode: StateFlow<String> = multiplayerManager.localFriendCode
    val onlineFriends: StateFlow<Map<String, FriendOnlineStatus>> = multiplayerManager.onlineFriends
    val incomingInvite: StateFlow<IncomingMatchInvite?> = multiplayerManager.incomingInvite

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
        multiplayerManager.requestFullSyncFromHost()
    }

    fun updateLocalTabletopPresence(isPresent: Boolean) {
        if (!isPresent) {
            val active = _activeMatchState.value
            if (active != null && multiplayerRole.value != MultiplayerRole.GUEST) {
                scheduleDebouncedSaveMatch(active, immediate = true)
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

    private fun scheduleDebouncedSaveMatch(state: MatchState, immediate: Boolean = false) {
        debouncedSaveJob?.cancel()
        debouncedSaveJob = viewModelScope.launch {
            if (!immediate) {
                delay(1_200L)
            }
            persistenceRepository.saveMatch(state)
            if (immediate) {
                _savedMatches.value = persistenceRepository.listSavedMatches()
            }
        }
    }

    private val undoHistory = ArrayDeque<MatchState>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private fun pushUndoSnapshot(snapshot: MatchState) {
        synchronized(undoHistory) {
            if (undoHistory.size >= 35) {
                undoHistory.removeFirst()
            }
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

    init {
        refreshSavedMatches()
        restoreLastUsedDeckOnStartup()
        initializeFriendsSystem()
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
                if (multiplayerRole.value == MultiplayerRole.HOST && _lobbyRoomState.value != null) {
                    val connectedCount = seats.count { it.status == PeerSeatStatus.CONNECTED }
                    if (connectedCount > 0) {
                        roomEverHadConnectedGuests = true
                        rebuildAndBroadcastHostRoomState()
                    } else if (roomEverHadConnectedGuests &&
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
                if (_currentDestination.value == AppDestination.TABLETOP &&
                    active != null &&
                    isEveryMatchPlayerPresent(active)
                ) {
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
                parseDeckInput()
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
        }
    }

    fun startOracleSync() {
        if (syncJob?.isActive == true) return
        syncJob = viewModelScope.launch {
            oracleSyncer.syncOracleCards().collect { progress ->
                _syncProgress.value = progress
                if (progress is SyncProgress.Completed) {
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
        viewModelScope.launch {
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

    fun saveAndEquipEditorDeck() {
        val entries = _deckEditorEntries.value.filter { it.quantity > 0 }
        val cleanName = _deckEditorName.value.trim().ifEmpty { "Custom Deck" }
        val chosenFormat = _deckEditorFormat.value
        if (entries.isEmpty()) {
            _deckEditorStatus.value = "Add at least 1 card before saving."
            return
        }
        viewModelScope.launch {
            val serialized = DeckSerializer.toPlaintext(deckName = cleanName, entries = entries)
            applyAndPersistImportedDeck(
                rawContent = serialized,
                fallbackDeckName = cleanName,
                sourceLabel = "Deck Builder",
                explicitFormatOverride = chosenFormat
            )
            _deckEditorStatus.value =
                "Saved & equipped \"$cleanName\" (${entries.sumOf { it.quantity }} cards • ${chosenFormat.shortLabel})"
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
            val content = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                }.getOrNull()
            }
            if (!content.isNullOrBlank()) {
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
            _isImportingDeck.value = false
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
            applyAndPersistImportedDeck(
                rawContent = trimmed,
                fallbackDeckName = customDeckName?.trim()?.takeIf { it.isNotEmpty() } ?: "Clipboard Deck",
                sourceLabel = "clipboard"
            )
            _isImportingDeck.value = false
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
            val resolvedUrl = resolveDeckDownloadUrl(trimmedUrl)
            val fetchResult = withContext(Dispatchers.IO) {
                runCatching {
                    val response = httpClient.get(resolvedUrl) {
                        header(HttpHeaders.UserAgent, "PhaseShift/1.0 (Android; Cockatrice-compatible)")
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
            _isImportingDeck.value = false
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
        parseDeckInput()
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
            _deckBackupStatus.value = "Choose your backup folder (e.g. Documents/PhaseShift/Decks) to restore decks."
            return
        }
        viewModelScope.launch {
            _isSyncingBackupFolder.value = true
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



    fun parseDeckInput() {
        viewModelScope.launch {
            val raw = _deckInput.value
            if (raw.isBlank()) {
                _deckParseResult.value = null
                return@launch
            }
            val result = deckParser.parse(raw)
            val totalCount = result.totalResolvedCount + result.unrecognizedCards.sumOf { it.quantity }
            if (totalCount == 0) {
                _deckParseResult.value = null
                return@launch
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
        _isResumingMultiplayerMatch.value = false
        _isLocalGuestReady.value = false
        if (_currentDestination.value != AppDestination.TABLETOP) {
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
                    senderSeatId = LOCAL_PLAYER_ID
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
                    senderSeatId = LOCAL_PLAYER_ID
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
            MultiplayerRole.SOLO -> Unit
        }
    }

    private fun appendRoomChatOnHost(
        senderName: String,
        text: String,
        isSystemEvent: Boolean,
        senderSeatId: String? = null
    ) {
        val entry = RoomChatMessage(
            id = UUID.randomUUID().toString(),
            senderName = senderName,
            text = text,
            isSystemEvent = isSystemEvent,
            senderSeatId = senderSeatId
        )
        seenRoomMessageIds.add(entry.id)
        if (senderSeatId != null &&
            senderSeatId != LOCAL_PLAYER_ID &&
            !senderName.equals("Room", ignoreCase = true)
        ) {
            triggerIncomingRoomMessagePopup(entry)
        }
        _lobbyRoomState.update { current ->
            val base = current ?: LobbyRoomState(roomId = "room_${localFriendCode.value.ifEmpty { "host" }}")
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
        seatsWithRealDeck.clear()
        seenRoomMessageIds.clear()
        pendingGuestActions.clear()
        guestAuthoritativeState = null
        hostLastAckedClientActionIds.clear()
        dismissIncomingRoomMessagePopup()
        hostHighRollResult = null
        roomEverHadConnectedGuests = false
        _isResumingMultiplayerMatch.value = false
        _lobbyStartingLife.value = startingLife
        _activeMatchState.value = null
        multiplayerManager.startHostSession()
        multiplayerManager.pingSavedFriends(_savedFriends.value)
        _lobbyRoomState.value = LobbyRoomState(
            roomId = multiplayerManager.currentRoomId() ?: "room_${localFriendCode.value.ifEmpty { "host" }}",
            phase = RoomPhase.PRE_MATCH,
            startingLife = startingLife,
            startingHandSize = 7,
            startingPlayerRule = StartingPlayerRule.RANDOM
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
        if (multiplayerRole.value == MultiplayerRole.GUEST || seatPlayerId == LOCAL_PLAYER_ID) return
        val kickedName = guestRoomSeatMeta[seatPlayerId]?.displayName
        guestRoomDecks.remove(seatPlayerId)
        guestRoomSeatMeta.remove(seatPlayerId)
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
        if (multiplayerRole.value == MultiplayerRole.GUEST || seatPlayerId == LOCAL_PLAYER_ID) return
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
        multiplayerManager.broadcastAppliedAction(
            matchId = updated.matchId,
            actorPlayerId = LOCAL_PLAYER_ID,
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
                    isSystemEvent = true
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
                updatedTimestamp = System.currentTimeMillis()
            )

            _isResumingMultiplayerMatch.value = false
            updateLocalTabletopPresence(false)
            _currentDestination.value = AppDestination.GAME_ROOM
            rebuildAndBroadcastHostRoomState(returnToRoomScreen = true)
        }
    }

    fun enterGameRoom() {
        if (multiplayerRole.value == MultiplayerRole.SOLO || _lobbyRoomState.value == null) {
            openHostRoom(startingLife = _lobbyStartingLife.value)
        } else {
            multiplayerManager.pingSavedFriends(_savedFriends.value)
            _currentDestination.value = AppDestination.GAME_ROOM
        }
    }

    private fun closeLocalRoomAndReturnToLobby() {
        pendingGuestJoinActions.clear()
        guestRoomDecks.clear()
        guestRoomSeatMeta.clear()
        seatsWithRealDeck.clear()
        seenRoomMessageIds.clear()
        dismissIncomingRoomMessagePopup()
        hostHighRollResult = null
        roomEverHadConnectedGuests = false
        returnToRoomFromDeckBuilder = false
        _isLocalGuestReady.value = false
        _lobbyRoomState.value = null
        _isResumingMultiplayerMatch.value = false
        updateLocalTabletopPresence(false)
        multiplayerManager.disconnectAllAndResetToSolo()
        multiplayerManager.pingSavedFriends(_savedFriends.value)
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
                    leaveRoom = true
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

    fun openSavedMatchInHostLobby(matchId: String) {
        viewModelScope.launch {
            val loaded = persistenceRepository.loadMatch(matchId) ?: return@launch
            pendingGuestJoinActions.clear()
            seatsWithRealDeck.clear()
            roomEverHadConnectedGuests = false
            lastSyncedMatchIdForClock = loaded.matchId
            _matchElapsedSeconds.value = loaded.elapsedMatchSeconds
            multiplayerManager.updateLocalMatchElapsedSeconds(loaded.elapsedMatchSeconds)
            _activeMatchState.value = loaded
            _isResumingMultiplayerMatch.value = true
            val hostPlayer = loaded.players.firstOrNull()
            if (hostPlayer != null) {
                _localPlayerDisplayName.value = hostPlayer.name
            }
            val guestSeats = loaded.players.drop(1).map { it.playerId to "${it.name} (${it.playerId})" }
            multiplayerManager.startHostSession(existingSeats = guestSeats)
            multiplayerManager.pingSavedFriends(_savedFriends.value)
            _lobbyRoomState.value = LobbyRoomState(
                roomId = "room_${loaded.matchId}",
                phase = RoomPhase.PRE_MATCH,
                startingLife = hostPlayer?.life ?: 40,
                startingHandSize = 7,
                startingPlayerRule = StartingPlayerRule.SEAT,
                designatedFirstPlayerId = loaded.activePlayerId
            )
            rebuildAndBroadcastHostRoomState()
            _currentDestination.value = AppDestination.GAME_ROOM
        }
    }

    fun generateHostOfferForSeat(seatPlayerId: String) {
        val currentMatchId = _activeMatchState.value?.matchId
        multiplayerManager.generateHostOfferForSeat(
            seatPlayerId = seatPlayerId,
            matchId = currentMatchId
        )
    }

    fun acceptGuestAnswerForSeat(seatPlayerId: String, rawAnswerCode: String) {
        multiplayerManager.acceptGuestAnswerForSeat(seatPlayerId, rawAnswerCode)
    }

    fun acceptHostOfferAndGenerateAnswer(rawOfferCode: String) {
        multiplayerManager.acceptHostOfferAndGenerateAnswer(rawOfferCode)
    }

    fun disconnectMultiplayerAndReturnHome() {
        pendingGuestJoinActions.clear()
        guestRoomDecks.clear()
        guestRoomSeatMeta.clear()
        seatsWithRealDeck.clear()
        seenRoomMessageIds.clear()
        dismissIncomingRoomMessagePopup()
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
        val cards = if (updateDeck) buildLocalSessionCardPool(seatId) else emptyList()
        val summary = if (updateDeck && cards.isNotEmpty()) {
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
        } else {
            _localPublicDeckSummary.value
        }

        multiplayerManager.sendGuestRoomUpdateToHost(
            NetworkEnvelope.GuestRoomUpdate(
                senderPlayerId = seatId,
                displayName = _localPlayerDisplayName.value.trim().ifEmpty { "Guest" },
                isReady = _isLocalGuestReady.value,
                deckSummary = summary,
                deckCards = cards,
                updateDeck = updateDeck,
                rollResult = rollResult,
                chatMessage = chatMessage
            )
        )
    }

    private fun handleIncomingGuestRoomUpdateOnHost(
        seatId: String,
        update: NetworkEnvelope.GuestRoomUpdate
    ) {
        viewModelScope.launch {
            val guestDisplay = update.displayName.trim().ifEmpty { "Guest" }
            if (update.leaveRoom) {
                guestRoomDecks.remove(seatId)
                guestRoomSeatMeta.remove(seatId)
                pendingGuestJoinActions.remove(seatId)
                seatsWithRealDeck.remove(seatId)
                appendRoomChatOnHost(
                    senderName = "Room",
                    text = "👋 $guestDisplay left the room.",
                    isSystemEvent = true
                )
                val remainingConnected = hostSeats.value.count {
                    it.seatPlayerId != seatId && it.status == PeerSeatStatus.CONNECTED
                }
                if (hostSeats.value.size > 1) {
                    multiplayerManager.removeGuestSeat(seatId)
                }
                if (remainingConnected == 0) {
                    closeLocalRoomAndReturnToLobby()
                } else {
                    rebuildAndBroadcastHostRoomState()
                }
                return@launch
            }

            roomEverHadConnectedGuests = true
            if (update.updateDeck) {
                if (update.deckCards.isNotEmpty()) {
                    guestRoomDecks[seatId] = update.deckCards.map {
                        it.copy(ownerId = seatId, controllerId = seatId)
                    }
                } else {
                    guestRoomDecks.remove(seatId)
                }
            }
            val prev = guestRoomSeatMeta[seatId]
            val newRoll = update.rollResult ?: prev?.highRollResult
            val hostSeat = hostSeats.value.firstOrNull { it.seatPlayerId == seatId }
            guestRoomSeatMeta[seatId] = RoomSeatInfo(
                seatPlayerId = seatId,
                displayName = update.displayName.trim().ifEmpty { prev?.displayName ?: "Guest" },
                friendCode = hostSeat?.friendCode ?: prev?.friendCode,
                isHost = false,
                isConnected = true,
                isReady = update.isReady,
                highRollResult = newRoll,
                deckSummary = update.deckSummary ?: prev?.deckSummary,
                transportLabel = hostSeat?.transportType?.label
            )

            if (update.rollResult != null) {
                appendRoomChatOnHost(
                    senderName = guestDisplay,
                    text = "🎲 Rolled d20 → ${update.rollResult}",
                    isSystemEvent = true,
                    senderSeatId = seatId
                )
            }
            if (!update.chatMessage.isNullOrBlank()) {
                appendRoomChatOnHost(
                    senderName = guestDisplay,
                    text = update.chatMessage.take(180),
                    isSystemEvent = false,
                    senderSeatId = seatId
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
        val base = _lobbyRoomState.value ?: LobbyRoomState(
            roomId = multiplayerManager.currentRoomId() ?: "room_${localFriendCode.value.ifEmpty { "host" }}",
            startingLife = _lobbyStartingLife.value
        )
        val hostSummary = _localPublicDeckSummary.value ?: run {
            val pool = buildLocalSessionCardPool(LOCAL_PLAYER_ID)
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
            seatPlayerId = LOCAL_PLAYER_ID,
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
                multiplayerManager.requestFullSyncFromHost()
            }
            return
        }
        viewModelScope.launch {
            seatsWithRealDeck.clear()
            hostLastAckedClientActionIds.clear()
            if (_isResumingMultiplayerMatch.value && _activeMatchState.value != null) {
                var resumed = (_activeMatchState.value ?: return@launch).copy(isMultiplayerMatch = true)
                for ((_, joinAction) in pendingGuestJoinActions) {
                    resumed = GameReducer.reduce(resumed, joinAction.copy(replaceDeckIfFreshSeat = false))
                }
                pendingGuestJoinActions.clear()
                seatsWithRealDeck.addAll(resumed.players.drop(1).map { it.playerId })
                _lobbyRoomState.update { it?.copy(phase = RoomPhase.IN_MATCH) }
                _activeMatchState.value = resumed
                multiplayerManager.broadcastStateSnapshot(resumed)
                scheduleDebouncedSaveMatch(resumed, immediate = true)
                _currentDestination.value = AppDestination.TABLETOP
                return@launch
            }

            val room = _lobbyRoomState.value
            val startingLife = room?.startingLife ?: _lobbyStartingLife.value
            val startingHandSize = room?.startingHandSize ?: 7

            val hostPlayer = PlayerState(
                playerId = LOCAL_PLAYER_ID,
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

            val hostPool = buildLocalSessionCardPool(LOCAL_PLAYER_ID)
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
                StartingPlayerRule.HOST -> LOCAL_PLAYER_ID
                StartingPlayerRule.SEAT -> room?.designatedFirstPlayerId
                    ?.takeIf { cid -> allPlayers.any { it.playerId == cid } }
                    ?: LOCAL_PLAYER_ID
                StartingPlayerRule.LAST_LOSER -> room?.lastLoserSeatId
                    ?.takeIf { cid -> allPlayers.any { it.playerId == cid } }
                    ?: allPlayers.random().playerId
                StartingPlayerRule.RANDOM -> allPlayers.random().playerId
            }

            val matchId = UUID.randomUUID().toString().take(8)
            val startAction = GameAction.StartMatch(
                matchId = matchId,
                players = allPlayers,
                initialCards = cardInstances,
                startingHandSize = startingHandSize,
                randomSeed = System.currentTimeMillis(),
                isMultiplayerMatch = true,
                startingPlayerId = resolvedStartingPlayerId
            )
            val dummyInitial = MatchState(
                matchId = matchId,
                players = allPlayers,
                activePlayerId = resolvedStartingPlayerId,
                cards = emptyList(),
                isMultiplayerMatch = true
            )

            val startedState = GameReducer.reduce(dummyInitial, startAction)
            pendingGuestJoinActions.clear()
            clearUndoHistory()
            lastSyncedMatchIdForClock = startedState.matchId
            _matchElapsedSeconds.value = 0L
            multiplayerManager.updateLocalMatchElapsedSeconds(0L)
            _lobbyRoomState.update { it?.copy(phase = RoomPhase.IN_MATCH) }
            _activeMatchState.value = startedState
            // Broadcast FIRST so Guests immediately receive the board without waiting on SQLite!
            multiplayerManager.broadcastStateSnapshot(startedState)
            scheduleDebouncedSaveMatch(startedState, immediate = true)
            _currentDestination.value = AppDestination.TABLETOP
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

            if (action !is GameAction.JoinSeat && !isEveryMatchPlayerPresent(current, MultiplayerRole.HOST)) {
                multiplayerManager.broadcastStateSnapshot(
                    matchState = current,
                    lastAckedClientActionIds = hostLastAckedClientActionIds.toMap(),
                    targetSeatIdOnly = senderPlayerId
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
                    targetSeatIdOnly = senderPlayerId
                )
                return@launch
            }

            clearUndoHistory()
            val stampedCurrent = current.copy(elapsedMatchSeconds = _matchElapsedSeconds.value)
            val updated = applyGuestActionOnHost(stampedCurrent, action)
            if (clientActionId != null) {
                hostLastAckedClientActionIds[senderPlayerId] = clientActionId
            }
            _activeMatchState.value = updated

            // Broadcast IMMEDIATELY before disk persistence!
            // Routine actions use tiny AppliedAction deltas (~250 bytes); JoinSeat/StartMatch send full snapshot.
            if (action is GameAction.JoinSeat || action is GameAction.StartMatch) {
                multiplayerManager.broadcastStateSnapshot(
                    matchState = updated,
                    lastAckedClientActionIds = hostLastAckedClientActionIds.toMap()
                )
                scheduleDebouncedSaveMatch(updated, immediate = true)
            } else {
                multiplayerManager.broadcastAppliedAction(
                    matchId = updated.matchId,
                    actorPlayerId = senderPlayerId,
                    action = action,
                    clientActionId = clientActionId,
                    elapsedMatchSeconds = updated.elapsedMatchSeconds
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
        multiplayerManager.disconnectAllAndResetToSolo()
        viewModelScope.launch {
            val clampedCount = playerCount.coerceIn(2, WebRtcMultiplayerManager.MAX_PLAYERS)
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
            val startedState = GameReducer.reduce(dummyInitial, startAction)
            clearUndoHistory()
            lastSyncedMatchIdForClock = startedState.matchId
            _matchElapsedSeconds.value = 0L
            multiplayerManager.updateLocalMatchElapsedSeconds(0L)
            _activeMatchState.value = startedState
            persistenceRepository.saveMatch(startedState)
            refreshSavedMatches()
            _currentDestination.value = AppDestination.TABLETOP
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

        if (isMultiplayerSession && !isEveryMatchPlayerPresent(current, role)) {
            return
        }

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
                clearUndoHistory()
                val updated = GameReducer.reduce(stampedCurrent, action)
                _activeMatchState.value = updated
                // Broadcast FIRST (before SQLite write!) using tiny AppliedAction delta for routine moves
                if (action is GameAction.StartMatch || action is GameAction.JoinSeat) {
                    multiplayerManager.broadcastStateSnapshot(
                        matchState = updated,
                        lastAckedClientActionIds = hostLastAckedClientActionIds.toMap()
                    )
                    scheduleDebouncedSaveMatch(updated, immediate = true)
                } else {
                    multiplayerManager.broadcastAppliedAction(
                        matchId = updated.matchId,
                        actorPlayerId = actorId,
                        action = action,
                        elapsedMatchSeconds = updated.elapsedMatchSeconds
                    )
                    val flushNow = action is GameAction.ConcedePlayer ||
                        (action is GameAction.AdvancePhase && action.passTurn)
                    scheduleDebouncedSaveMatch(updated, immediate = flushNow)
                }
            }
            MultiplayerRole.SOLO -> {
                pushUndoSnapshot(stampedCurrent)
                val updated = GameReducer.reduce(stampedCurrent, action)
                _activeMatchState.value = updated
                scheduleDebouncedSaveMatch(updated, immediate = false)
            }
        }
    }

    fun undoLastAction() {
        val current = _activeMatchState.value
        if (multiplayerRole.value != MultiplayerRole.SOLO || current?.isMultiplayerMatch == true) return
        val restored = synchronized(undoHistory) {
            val prev = undoHistory.removeLastOrNull()
            _canUndo.value = undoHistory.isNotEmpty()
            prev
        } ?: return

        _activeMatchState.value = restored
        viewModelScope.launch {
            persistenceRepository.saveMatch(restored)
            _savedMatches.value = persistenceRepository.listSavedMatches()
        }
    }

    fun restartCurrentMatch(startingLifeOverride: Int? = null) {
        val current = _activeMatchState.value ?: return
        if (multiplayerRole.value == MultiplayerRole.GUEST) return
        if (!isEveryMatchPlayerPresent(current)) return

        val hasCommanders = current.cards.any { it.zone == GameZone.COMMAND } ||
            current.players.any { it.commanderCastCount > 0 }
        val defaultLife = startingLifeOverride ?: if (hasCommanders) 40 else 20

        val freshPlayers = current.players.map { player ->
            PlayerState(
                playerId = player.playerId,
                name = player.name,
                life = defaultLife
            )
        }

        val localChosenCmdTargets = parseCommanderNamesList(_selectedCommanderName.value)
        val rebuiltCards = mutableListOf<CardInstance>()
        for (player in current.players) {
            val ownedNonTokens = current.cards.filter { it.ownerId == player.playerId && !it.isToken }
            val hasTaggedCommanders = ownedNonTokens.any { it.isCommander || it.zone == GameZone.COMMAND }
            var placedFallbackCmd = hasTaggedCommanders
            val placedLocalCmds = mutableSetOf<String>()
            for (card in ownedNonTokens) {
                val lowerName = card.name.trim().lowercase()
                val isCmd = when {
                    card.isCommander || card.zone == GameZone.COMMAND -> true
                    !hasTaggedCommanders && player.playerId == LOCAL_PLAYER_ID &&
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
                rebuiltCards.add(card.copy(zone = targetZone, isCommander = isCmd))
            }
        }

        dispatchAction(
            GameAction.StartMatch(
                matchId = current.matchId,
                players = freshPlayers,
                initialCards = rebuiltCards,
                startingHandSize = 7,
                randomSeed = System.currentTimeMillis(),
                isMultiplayerMatch = current.isMultiplayerMatch || multiplayerRole.value != MultiplayerRole.SOLO
            )
        )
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
                cardDao.findCardByName(cleanName)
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
        viewModelScope.launch {
            val loaded = persistenceRepository.loadMatch(matchId) ?: return@launch
            if (loaded.isMultiplayerMatch) {
                openSavedMatchInHostLobby(matchId)
                return@launch
            }
            clearUndoHistory()
            lastSyncedMatchIdForClock = loaded.matchId
            _matchElapsedSeconds.value = loaded.elapsedMatchSeconds
            multiplayerManager.updateLocalMatchElapsedSeconds(loaded.elapsedMatchSeconds)
            _activeMatchState.value = loaded
            _currentDestination.value = AppDestination.TABLETOP
        }
    }

    fun deleteSavedMatch(matchId: String) {
        viewModelScope.launch {
            persistenceRepository.deleteMatch(matchId)
            refreshSavedMatches()
            if (_activeMatchState.value?.matchId == matchId) {
                _activeMatchState.value = null
            }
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

    companion object {
        const val LOCAL_PLAYER_ID = "player_1"
        const val OPPONENT_PLAYER_ID = "opponent_1"
        const val GOLDFISH_MATCH_ID = "solo_goldfish"
    }
}
