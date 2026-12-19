package com.omnislate.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.omnislate.app.data.local.ArenaDatabase
import com.omnislate.app.data.local.CardDao
import com.omnislate.app.data.persistence.FriendsRepository
import com.omnislate.app.data.persistence.MatchPersistenceRepository
import com.omnislate.app.data.persistence.UserDeckBackupManager
import com.omnislate.app.data.remote.MtgjsonPreconRepository
import com.omnislate.app.data.remote.ScryfallOracleSyncer
import com.omnislate.app.domain.deck.DeckParser
import com.omnislate.app.ui.deck.DeckArtworkCache
import com.omnislate.app.ui.deck.DeckImports
import com.omnislate.app.ui.deck.DeckLibrary
import com.omnislate.app.ui.deck.PreconCatalog
import com.omnislate.app.ui.session.GameSession
import com.omnislate.app.ui.session.MatchCardFactory
import com.omnislate.app.ui.session.TokenController
import com.omnislate.app.ui.theme.CardSleeveId
import com.omnislate.app.ui.theme.CustomThemeEditorTarget
import com.omnislate.app.ui.theme.CustomThemePaletteConfig
import com.omnislate.app.ui.theme.PlaymatPattern
import com.omnislate.app.ui.theme.TabletopThemeId
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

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

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database: ArenaDatabase = ArenaDatabase.getInstance(application)
    private val cardDao: CardDao = database.cardDao()
    private val oracleSyncer: ScryfallOracleSyncer = ScryfallOracleSyncer(database, application.cacheDir)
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

    internal val loading = LoadingController()
    internal val settings: SettingsStore = SettingsStore(application, viewModelScope, appPrefs, ::onStartingLifeChanged)
    internal val catalog: OracleCatalog = OracleCatalog(
        viewModelScope, cardDao, oracleSyncer, appPrefs,
        isTabletopActive = ::isTabletopActive,
        onCatalogUpdated = ::onCatalogUpdated
    )
    internal val decks: DeckLibrary = DeckLibrary(
        viewModelScope, settings.appSettings, loading, cardDao, deckParser,
        persistenceRepository, userDeckBackupManager, ::onDeckChanged
    )
    internal val artwork = DeckArtworkCache(application, viewModelScope)
    internal val precons = PreconCatalog(viewModelScope, preconRepository)
    internal val imports = DeckImports(application, viewModelScope, loading, decks, precons, httpClient)
    internal val session: GameSession = GameSession(
        application, viewModelScope, persistenceRepository, friendsRepository, settings,
        decks, deckParser, MatchCardFactory(cardDao, deckParser), loading
    )
    internal val tokens = TokenController(viewModelScope, cardDao, oracleSyncer, session.board::dispatchAction)

    // Start observers only after every controller and cross-feature callback is wired.
    init {
        session.board.refreshSavedMatches()
        decks.restoreLastUsedDeckOnStartup()
        session.friends.initializeFriendsSystem()
        session.lobby.observeHostSeats()
        session.board.startClock()
    }

    private fun onStartingLifeChanged(life: Int) {
        session.lobby.startingLife = life
    }

    private fun isTabletopActive(): Boolean = session.currentDestination.value == AppDestination.TABLETOP

    private fun onCatalogUpdated() {
        decks.refreshCatalogCards()
        decks.refreshSavedDecks()
    }

    private suspend fun onDeckChanged(changed: Boolean) {
        session.lobby.refreshLocalDeckSummaryAndSyncRoom(changed)
    }

    fun selectTabletopThemeFromMatch(theme: TabletopThemeId) {
        val activeDeck = decks.currentActiveSavedDeck()
        if (activeDeck != null && activeDeck.hasCustomThemeProfile && activeDeck.preferredTabletopThemeId != null) {
            decks.updateSavedDeckThemeProfile(
                deckId = activeDeck.deckId,
                preferredTabletopThemeId = theme.name,
                preferredPlaymatPattern = activeDeck.preferredPlaymatPattern,
                preferredCardSleeveId = activeDeck.preferredCardSleeveId,
                preferredCustomThemeSlotId = activeDeck.preferredCustomThemeSlotId
            )
        } else {
            settings.updateAppSettings { it.copy(tabletopThemeId = theme.name) }
        }
    }

    fun selectPlaymatPatternFromMatch(pattern: PlaymatPattern?) {
        val activeDeck = decks.currentActiveSavedDeck()
        if (activeDeck != null && activeDeck.hasCustomThemeProfile && activeDeck.preferredPlaymatPattern != null) {
            decks.updateSavedDeckThemeProfile(
                deckId = activeDeck.deckId,
                preferredTabletopThemeId = activeDeck.preferredTabletopThemeId,
                preferredPlaymatPattern = pattern?.name,
                preferredCardSleeveId = activeDeck.preferredCardSleeveId,
                preferredCustomThemeSlotId = activeDeck.preferredCustomThemeSlotId
            )
        } else {
            settings.updateAppSettings { it.copy(playmatPatternOverride = pattern?.name) }
        }
    }

    fun selectCardSleeveFromMatch(sleeve: CardSleeveId) {
        val activeDeck = decks.currentActiveSavedDeck()
        if (activeDeck != null && activeDeck.hasCustomThemeProfile && activeDeck.preferredCardSleeveId != null) {
            decks.updateSavedDeckThemeProfile(
                deckId = activeDeck.deckId,
                preferredTabletopThemeId = activeDeck.preferredTabletopThemeId,
                preferredPlaymatPattern = activeDeck.preferredPlaymatPattern,
                preferredCardSleeveId = sleeve.name,
                preferredCustomThemeSlotId = activeDeck.preferredCustomThemeSlotId
            )
        } else {
            settings.updateAppSettings { it.copy(cardSleeveId = sleeve.name) }
        }
    }

    fun applyCustomThemeColorsFromMatch(
        target: CustomThemeEditorTarget,
        config: CustomThemePaletteConfig
    ) {
        settings.applyCustomThemeColors(target, config)
        val activeDeck = decks.currentActiveSavedDeck()
        if (activeDeck != null && activeDeck.hasCustomThemeProfile && target != CustomThemeEditorTarget.MENU) {
            val newThemeName = if (target == CustomThemeEditorTarget.PLAYMAT) {
                TabletopThemeId.CUSTOM_COLOR.name
            } else {
                TabletopThemeId.COMMANDER_ART.name
            }
            decks.updateSavedDeckThemeProfile(
                deckId = activeDeck.deckId,
                preferredTabletopThemeId = if (activeDeck.preferredTabletopThemeId != null) newThemeName else null,
                preferredPlaymatPattern = if (activeDeck.preferredPlaymatPattern != null) config.playmatPatternOverride else null,
                preferredCardSleeveId = activeDeck.preferredCardSleeveId,
                preferredCustomThemeSlotId = null
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        session.shutdown()
        oracleSyncer.close()
        preconRepository.close()
        httpClient.close()
    }

    companion object {
        const val LOCAL_PLAYER_ID = "player_1"
        const val OPPONENT_PLAYER_ID = "opponent_1"
        const val GOLDFISH_MATCH_ID = "solo_goldfish"
    }
}
