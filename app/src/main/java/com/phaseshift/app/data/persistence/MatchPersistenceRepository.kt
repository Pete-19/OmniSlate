package com.phaseshift.app.data.persistence

import com.phaseshift.app.game.model.MatchState
import com.phaseshift.app.game.model.TurnPhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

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
    val lastUpdatedTimestamp: Long = System.currentTimeMillis(),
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
    private val rootFilesDir: File,
    private val json: Json = defaultJson
) {
    private val savesDir: File
        get() = File(rootFilesDir, "saves").apply { mkdirs() }

    private val decksDir: File
        get() = File(rootFilesDir, "decks").apply { mkdirs() }

    suspend fun saveMatch(state: MatchState) = withContext(Dispatchers.IO) {
        val targetFile = fileForMatch(state.matchId)
        val serialized = json.encodeToString(MatchState.serializer(), state)
        targetFile.writeText(serialized, Charsets.UTF_8)
    }

    suspend fun loadMatch(matchId: String): MatchState? = withContext(Dispatchers.IO) {
        val file = fileForMatch(matchId)
        if (!file.exists()) return@withContext null
        runCatching {
            json.decodeFromString(MatchState.serializer(), file.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    suspend fun listSavedMatches(): List<MatchSummary> = withContext(Dispatchers.IO) {
        val files = savesDir.listFiles { file ->
            file.isFile && file.name.startsWith("match_") && file.name.endsWith(".json")
        } ?: return@withContext emptyList()

        files.mapNotNull { file ->
            runCatching {
                val state = json.decodeFromString(MatchState.serializer(), file.readText(Charsets.UTF_8))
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

    suspend fun deleteMatch(matchId: String) = withContext(Dispatchers.IO) {
        val file = fileForMatch(matchId)
        if (file.exists()) {
            file.delete()
        }
    }

    suspend fun saveDeck(deck: SavedDeck) = withContext(Dispatchers.IO) {
        val targetFile = fileForDeck(deck.deckId)
        val serialized = json.encodeToString(SavedDeck.serializer(), deck)
        targetFile.writeText(serialized, Charsets.UTF_8)
    }

    suspend fun listSavedDecks(): List<SavedDeck> = withContext(Dispatchers.IO) {
        val files = decksDir.listFiles { file ->
            file.isFile && file.name.startsWith("deck_") && file.name.endsWith(".json")
        } ?: return@withContext emptyList()

        files.mapNotNull { file ->
            runCatching {
                json.decodeFromString(SavedDeck.serializer(), file.readText(Charsets.UTF_8))
            }.getOrNull()
        }.sortedByDescending { it.lastUpdatedTimestamp }
    }

    suspend fun deleteDeck(deckId: String) = withContext(Dispatchers.IO) {
        val file = fileForDeck(deckId)
        if (file.exists()) {
            file.delete()
        }
        if (loadLastUsedDeckId() == deckId) {
            clearLastUsedDeckId()
        }
    }

    suspend fun saveLastUsedDeckId(deckId: String) = withContext(Dispatchers.IO) {
        lastUsedDeckFile.writeText(deckId.trim(), Charsets.UTF_8)
    }

    suspend fun loadLastUsedDeckId(): String? = withContext(Dispatchers.IO) {
        if (!lastUsedDeckFile.exists()) return@withContext null
        runCatching { lastUsedDeckFile.readText(Charsets.UTF_8).trim() }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
    }

    suspend fun clearLastUsedDeckId() = withContext(Dispatchers.IO) {
        if (lastUsedDeckFile.exists()) {
            lastUsedDeckFile.delete()
        }
    }

    private val lastUsedDeckFile: File
        get() = File(decksDir, "last_used_deck_id.txt")

    private fun fileForMatch(matchId: String): File {
        val safeId = matchId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return File(savesDir, "match_$safeId.json")
    }

    private fun fileForDeck(deckId: String): File {
        val safeId = deckId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return File(decksDir, "deck_$safeId.json")
    }

    companion object {
        val defaultJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = false
        }
    }
}
