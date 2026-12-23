package com.omnislate.app.data.persistence

import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.TurnPhase
import com.omnislate.app.platform.PlatformFileStorage
import com.omnislate.app.platform.currentEpochMillis
import com.omnislate.app.platform.ioDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class SavedMatchSeatSummary(
    val playerId: String,
    val name: String,
    val friendCode: String? = null
)

data class MatchSummary(
    val matchId: String,
    val playerNames: List<String>,
    val turnNumber: Int,
    val currentPhase: TurnPhase,
    val lastUpdatedTimestamp: Long,
    val isMultiplayerMatch: Boolean = false,
    val playerSeats: List<SavedMatchSeatSummary> = emptyList(),
    val stateVersion: Long = 0L,
    val hostPlayerId: String? = null
)

@Serializable
data class SavedDeck(
    val deckId: String,
    val name: String,
    val commanderName: String? = null,
    val rawContent: String,
    val formatLabel: String = "Plaintext",
    val cardCount: Int = 0,
    val lastUpdatedTimestamp: Long = currentEpochMillis(),
    val commanderImageUri: String? = null,
    val colorIdentity: List<String> = emptyList(),
    val averageCmc: Float = 0f,
    val mainboardCount: Int = 0,
    val sideboardCount: Int = 0,
    val creatureCount: Int = 0,
    val spellCount: Int = 0,
    val artifactEnchantmentCount: Int = 0,
    val landCount: Int = 0,
    val coverCardName: String? = null,
    val coverCardImageUri: String? = null,
    val preferredTabletopThemeId: String? = null,
    val preferredPlaymatPattern: String? = null,
    val preferredCardSleeveId: String? = null,
    val preferredCustomThemeSlotId: String? = null
) {
    val effectiveCoverImageUri: String?
        get() = coverCardImageUri ?: commanderImageUri

    val hasCustomThemeProfile: Boolean
        get() = !preferredTabletopThemeId.isNullOrBlank() ||
            !preferredPlaymatPattern.isNullOrBlank() ||
            !preferredCardSleeveId.isNullOrBlank() ||
            !preferredCustomThemeSlotId.isNullOrBlank()
}

class MatchPersistenceRepository(
    private val storage: PlatformFileStorage,
    private val json: Json = defaultJson
) {
    suspend fun saveMatch(state: MatchState) = withContext(ioDispatcher) {
        val serialized = json.encodeToString(MatchState.serializer(), state)
        storage.writeText(pathForMatch(state.matchId), serialized)
    }

    suspend fun loadMatch(matchId: String): MatchState? = withContext(ioDispatcher) {
        val raw = storage.readText(pathForMatch(matchId)) ?: return@withContext null
        runCatching {
            json.decodeFromString(MatchState.serializer(), raw)
        }.getOrNull()
    }

    suspend fun listSavedMatches(): List<MatchSummary> = withContext(ioDispatcher) {
        val fileNames = storage.listFileNames(SAVES_DIR)
            .filter { it.startsWith("match_") && it.endsWith(".json") }

        fileNames.mapNotNull { fileName ->
            val raw = storage.readText("$SAVES_DIR/$fileName") ?: return@mapNotNull null
            runCatching {
                val state = json.decodeFromString(MatchState.serializer(), raw)
                MatchSummary(
                    matchId = state.matchId,
                    playerNames = state.players.map { it.name },
                    turnNumber = state.turnNumber,
                    currentPhase = state.currentPhase,
                    lastUpdatedTimestamp = state.lastUpdatedTimestamp,
                    isMultiplayerMatch = state.isMultiplayerMatch,
                    playerSeats = state.players.map { player ->
                        SavedMatchSeatSummary(
                            playerId = player.playerId,
                            name = player.name,
                            friendCode = player.friendCode
                        )
                    },
                    stateVersion = state.stateVersion,
                    hostPlayerId = state.effectiveHostPlayerId()
                )
            }.getOrNull()
        }.sortedByDescending { it.lastUpdatedTimestamp }
    }

    suspend fun deleteMatch(matchId: String) = withContext(ioDispatcher) {
        storage.delete(pathForMatch(matchId))
    }

    suspend fun saveDeck(deck: SavedDeck) = withContext(ioDispatcher) {
        val serialized = json.encodeToString(SavedDeck.serializer(), deck)
        storage.writeText(pathForDeck(deck.deckId), serialized)
    }

    suspend fun listSavedDecks(): List<SavedDeck> = withContext(ioDispatcher) {
        val fileNames = storage.listFileNames(DECKS_DIR)
            .filter { it.startsWith("deck_") && it.endsWith(".json") }

        fileNames.mapNotNull { fileName ->
            val raw = storage.readText("$DECKS_DIR/$fileName") ?: return@mapNotNull null
            runCatching {
                json.decodeFromString(SavedDeck.serializer(), raw)
            }.getOrNull()
        }.sortedByDescending { it.lastUpdatedTimestamp }
    }

    suspend fun deleteDeck(deckId: String) = withContext(ioDispatcher) {
        storage.delete(pathForDeck(deckId))
        if (loadLastUsedDeckId() == deckId) {
            clearLastUsedDeckId()
        }
    }

    suspend fun saveLastUsedDeckId(deckId: String) = withContext(ioDispatcher) {
        storage.writeText(LAST_USED_DECK_PATH, deckId.trim())
    }

    suspend fun loadLastUsedDeckId(): String? = withContext(ioDispatcher) {
        storage.readText(LAST_USED_DECK_PATH)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    suspend fun clearLastUsedDeckId() = withContext(ioDispatcher) {
        storage.delete(LAST_USED_DECK_PATH)
    }

    private fun pathForMatch(matchId: String): String {
        val safeId = matchId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return "$SAVES_DIR/match_$safeId.json"
    }

    private fun pathForDeck(deckId: String): String {
        val safeId = deckId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return "$DECKS_DIR/deck_$safeId.json"
    }

    companion object {
        private const val SAVES_DIR = "saves"
        private const val DECKS_DIR = "decks"
        private const val LAST_USED_DECK_PATH = "$DECKS_DIR/last_used_deck_id.txt"

        val defaultJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = false
        }
    }
}
