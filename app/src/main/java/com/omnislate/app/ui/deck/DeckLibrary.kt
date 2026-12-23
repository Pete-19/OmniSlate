package com.omnislate.app.ui.deck

import com.omnislate.app.data.local.CardDao
import com.omnislate.app.data.network.PublicDeckSummary
import com.omnislate.app.data.network.fromEditorEntries
import com.omnislate.app.data.persistence.MatchPersistenceRepository
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.data.persistence.UserDeckBackupManager
import com.omnislate.app.domain.deck.DeckEditorEntry
import com.omnislate.app.domain.deck.DeckParseResult
import com.omnislate.app.domain.deck.DeckParser
import com.omnislate.app.domain.deck.DeckSerializer
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.domain.deck.PlayFormat
import com.omnislate.app.domain.deck.resolveDeckNames
import com.omnislate.app.ui.AppLoadingKind
import com.omnislate.app.ui.AppSettings
import com.omnislate.app.ui.CoverCardOption
import com.omnislate.app.ui.LoadingController
import com.omnislate.app.ui.buildFtsPrefixQuery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Owns the equipped deck. A draft stays in the editor until the player saves or equips it. */
internal class DeckLibrary(
    private val scope: CoroutineScope,
    private val appSettings: StateFlow<AppSettings>,
    private val loading: LoadingController,
    private val cardDao: CardDao,
    private val deckParser: DeckParser,
    private val persistenceRepository: MatchPersistenceRepository,
    private val userDeckBackupManager: UserDeckBackupManager,
    private val onDeckChanged: suspend (Boolean) -> Unit
) {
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

    private val _selectedOpponentDeckId = MutableStateFlow<String?>(null)
    val selectedOpponentDeckId: StateFlow<String?> = _selectedOpponentDeckId.asStateFlow()

    private val _deckImportStatus = MutableStateFlow<String?>(null)
    val deckImportStatus: StateFlow<String?> = _deckImportStatus.asStateFlow()

    private val _isStartupDeckLoading = MutableStateFlow(true)
    val isStartupDeckLoading: StateFlow<Boolean> = _isStartupDeckLoading.asStateFlow()

    private var deckParseJob: Job? = null

    private val _sessionSideboardEntries = MutableStateFlow<List<DeckEditorEntry>>(emptyList())
    val sessionSideboardEntries: StateFlow<List<DeckEditorEntry>> = _sessionSideboardEntries.asStateFlow()

    private val _hasSessionSideboardSwaps = MutableStateFlow(false)
    val hasSessionSideboardSwaps: StateFlow<Boolean> = _hasSessionSideboardSwaps.asStateFlow()

    val editor = DeckEditor(scope, appSettings, cardDao, deckParser, loading, ::persistPrintingChange)
    val backups = DeckBackups(
        scope, appSettings, loading, deckParser, persistenceRepository, userDeckBackupManager,
        onDecksRestored = { _savedDecks.value = it },
        onFirstRestored = { if (_deckInput.value.isBlank()) loadSavedDeck(it) }
    )

    suspend fun parseForSoloMatch(): DeckParseResult {
        val parsed = deckParser.parse(_deckInput.value)
        _deckParseResult.value = parsed
        return parsed
    }

    fun setImportStatus(message: String) {
        _deckImportStatus.value = message
    }

    private fun persistPrintingChange(editorDeckName: String, current: List<DeckEditorEntry>) {
        val matchesSavedOrActive = editorDeckName.equals(_deckNameInput.value.trim(), ignoreCase = true) ||
            _savedDecks.value.any { it.name.equals(editorDeckName, ignoreCase = true) }
        if (matchesSavedOrActive && current.any { it.quantity > 0 }) {
            scope.launch {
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

    // Refresh metadata independently for the equipped deck, draft and live sideboard.
    fun refreshCatalogCards() {
        scope.launch {
            val raw = _deckInput.value
            val previous = _deckParseResult.value
            val parsed = if (raw.isNotBlank()) deckParser.parse(raw) else null
            // Reuse base cards from the equipped deck without copying one entry's custom art to another.
            val resolved = parsed?.resolvedCards.orEmpty()
                .filter { it.customImageUri.isNullOrBlank() }
                .associate { it.card.name to it.card }
            val extraNames = (editor.deckEditorEntries.value + _sessionSideboardEntries.value)
                .map { it.name }.filterNot { it in resolved }
            val cards = resolved + cardDao.resolveDeckNames(extraNames)
            editor.refreshCards(cards)

            // A deck selection made while Room was working takes precedence.
            if (parsed == null || _deckInput.value != raw || _deckParseResult.value !== previous) return@launch
            _deckParseResult.value = parsed
            if (_hasSessionSideboardSwaps.value) {
                _sessionSideboardEntries.value = _sessionSideboardEntries.value.withCatalogCards(cards)
            } else {
                _sessionSideboardEntries.value = DeckSerializer.fromParseResult(parsed)
                _selectedCommanderName.value = parsed.commanderNameOrFallback(_selectedCommanderName.value)
            }
            if (parsed != previous) onDeckChanged(false)
        }
    }

    fun refreshSavedDecks() {
        scope.launch {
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

    fun restoreLastUsedDeckOnStartup() {
        scope.launch {
            _isStartupDeckLoading.value = true
            try {
                val rawDecks = persistenceRepository.listSavedDecks()
                val decks = enrichSavedDecksIfNeeded(rawDecks)
                _savedDecks.value = decks
                backups.refreshFolderInfo()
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

    fun saveEditorDeck() {
        val entries = editor.deckEditorEntries.value.filter { it.quantity > 0 }
        val cleanName = editor.deckEditorName.value.trim().ifEmpty { "Custom Deck" }
        val chosenFormat = editor.deckEditorFormat.value
        if (entries.isEmpty()) {
            editor.setDeckEditorStatus("Add at least 1 card before saving.")
            return
        }
        scope.launch {
            val serialized = DeckSerializer.toPlaintext(deckName = cleanName, entries = entries)
            val parsed = deckParser.parse(serialized)
            val totalCount = parsed.totalResolvedCount + parsed.unrecognizedCards.sumOf { it.quantity }
            if (totalCount == 0) {
                editor.setDeckEditorStatus("Add at least 1 valid card before saving.")
                return@launch
            }

            val chosenCommander = parsed.commanderNameOrFallback()

            val existingDeck = _savedDecks.value
                .firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
            val editorList = DeckSerializer.fromParseResult(parsed)
            val savedDeck = buildSavedDeck(
                cleanName, serialized, chosenFormat.shortLabel, chosenCommander, totalCount, editorList, existingDeck
            )
            persistenceRepository.saveDeck(savedDeck)
            _savedDecks.value = persistenceRepository.listSavedDecks()
            scope.launch {
                userDeckBackupManager.backupDeck(savedDeck)
            }
            editor.replaceDeck(cleanName, chosenFormat, editorList)

            // If this deck is already the currently equipped deck, keep the equipped copy up to date too
            if (_deckNameInput.value.equals(cleanName, ignoreCase = true)) {
                _deckInput.value = serialized
                _deckParseResult.value = parsed
                _selectedCommanderName.value = chosenCommander
                _sessionSideboardEntries.value = editorList
                _hasSessionSideboardSwaps.value = false
                onDeckChanged(true)
            }
            editor.setDeckEditorStatus("Saved \"$cleanName\" ($totalCount cards • ${chosenFormat.shortLabel}) to Deck Library")
        }
    }

    fun equipEditorDeck() {
        val entries = editor.deckEditorEntries.value.filter { it.quantity > 0 }
        val cleanName = editor.deckEditorName.value.trim().ifEmpty { "Custom Deck" }
        val chosenFormat = editor.deckEditorFormat.value
        if (entries.isEmpty()) {
            editor.setDeckEditorStatus("Add at least 1 card before equipping.")
            return
        }
        scope.launch {
            val serialized = DeckSerializer.toPlaintext(deckName = cleanName, entries = entries)
            val parsed = deckParser.parse(serialized)
            val totalCount = parsed.totalResolvedCount + parsed.unrecognizedCards.sumOf { it.quantity }
            if (totalCount == 0) {
                editor.setDeckEditorStatus("Add at least 1 valid card before equipping.")
                return@launch
            }

            val chosenCommander = parsed.commanderNameOrFallback()

            val editorList = DeckSerializer.fromParseResult(parsed)
            _deckInput.value = serialized
            _deckParseResult.value = parsed
            _deckNameInput.value = cleanName
            _selectedCommanderName.value = chosenCommander
            _sessionSideboardEntries.value = editorList
            _hasSessionSideboardSwaps.value = false

            _savedDecks.value
                .firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
                ?.let { persistenceRepository.saveLastUsedDeckId(it.deckId) }

            onDeckChanged(true)
            editor.setDeckEditorStatus("Equipped \"$cleanName\" for Solo & Multiplayer ($totalCount cards • ${chosenFormat.shortLabel})")
        }
    }

    fun onDeckInputChange(newInput: String) {
        _deckInput.value = newInput
    }

    fun selectCommanderName(name: String?) {
        _selectedCommanderName.value = name
        scope.launch {
            onDeckChanged(true)
        }
    }

    fun selectOpponentDeckId(deckId: String?) {
        _selectedOpponentDeckId.value = deckId
    }

    fun clearDeckImportStatus() {
        _deckImportStatus.value = null
    }

    suspend fun applyAndPersistImportedDeck(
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

        val chosenCommander = parsed.commanderNameOrFallback()
        _selectedCommanderName.value = chosenCommander

        val existingDeck = _savedDecks.value
            .firstOrNull { it.name.equals(finalDeckName, ignoreCase = true) }

        val editorList = DeckSerializer.fromParseResult(parsed)
        val resolvedPlayFormat = explicitFormatOverride ?: PlayFormat.resolve(
            formatLabel = existingDeck?.formatLabel ?: parsed.detectedFormat.displayName,
            entries = editorList,
            defaultFallback = PlayFormat.fromStoredName(appSettings.value.defaultDeckFormat)
        )
        val savedDeck = buildSavedDeck(
            finalDeckName, rawContent, resolvedPlayFormat.shortLabel, chosenCommander, totalCount, editorList, existingDeck
        )
        persistenceRepository.saveDeck(savedDeck)
        persistenceRepository.saveLastUsedDeckId(savedDeck.deckId)
        _savedDecks.value = persistenceRepository.listSavedDecks()
        scope.launch {
            userDeckBackupManager.backupDeck(savedDeck)
        }
        editor.replaceDeck(finalDeckName, resolvedPlayFormat, editorList)
        _sessionSideboardEntries.value = editorList
        _hasSessionSideboardSwaps.value = false
        _deckImportStatus.value =
            "Loaded \"$finalDeckName\" ($totalCount cards • ${resolvedPlayFormat.shortLabel})"
        onDeckChanged(true)
    }

    fun loadSavedDeck(deck: SavedDeck) {
        _deckNameInput.value = deck.name
        _deckInput.value = deck.rawContent
        _selectedCommanderName.value = deck.commanderName
        _deckImportStatus.value = "Loaded \"${deck.name}\" (${deck.cardCount} cards)"
        scope.launch {
            persistenceRepository.saveLastUsedDeckId(deck.deckId)
        }
        parseDeckInput(showOverlay = true, loadingDeckName = deck.name)
    }

    fun deleteSavedDeck(deckId: String) {
        scope.launch {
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
        scope.launch {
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
                onDeckChanged(false)
            }
            if (editor.deckEditorName.value.equals(existing.name, ignoreCase = true)) {
                editor.onDeckEditorNameChange(trimmedName)
                editor.setDeckEditorStatus("Renamed deck to \"$trimmedName\"")
            }
        }
    }

    fun updateSavedDeckCoverCard(
        deckId: String,
        coverCardName: String?,
        coverCardImageUri: String?
    ) {
        scope.launch {
            val existing = _savedDecks.value.firstOrNull { it.deckId == deckId } ?: return@launch
            val updated = existing.copy(
                coverCardName = coverCardName?.trim()?.takeIf { it.isNotEmpty() },
                coverCardImageUri = coverCardImageUri?.trim()?.takeIf { it.isNotEmpty() },
                lastUpdatedTimestamp = System.currentTimeMillis()
            )
            persistenceRepository.saveDeck(updated)
            _savedDecks.value = persistenceRepository.listSavedDecks()
            userDeckBackupManager.backupDeck(updated)
            if (editor.deckEditorName.value.equals(existing.name, ignoreCase = true)) {
                val message = if (updated.coverCardName != null) {
                    "Updated cover card for \"${updated.name}\" to ${updated.coverCardName}"
                } else {
                    "Reset cover card for \"${updated.name}\" to default"
                }
                editor.setDeckEditorStatus(message)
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
        scope.launch {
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
        deckParseJob = scope.launch {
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
            loading.begin(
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
            val editorList = DeckSerializer.fromParseResult(result)
            _sessionSideboardEntries.value = editorList
            _hasSessionSideboardSwaps.value = false
            _selectedCommanderName.value = result.commanderNameOrFallback(_selectedCommanderName.value)
            val matchingSaved = _savedDecks.value.firstOrNull {
                it.name.equals(resolvedName, ignoreCase = true)
            }
            val format = PlayFormat.resolve(
                formatLabel = matchingSaved?.formatLabel,
                entries = editorList,
                defaultFallback = PlayFormat.fromStoredName(appSettings.value.defaultDeckFormat)
            )
            editor.replaceDeck(resolvedName.ifBlank { "Custom Deck" }, format, editorList)
            onDeckChanged(true)
        } finally {
            if (token != null) {
                loading.end(token)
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
        scope.launch {
            onDeckChanged(true)
        }
    }

    fun resetSessionSideboardSwaps() {
        val parsed = _deckParseResult.value ?: return
        _sessionSideboardEntries.value = DeckSerializer.fromParseResult(parsed)
        _hasSessionSideboardSwaps.value = false
        scope.launch {
            onDeckChanged(true)
        }
    }

    fun currentActiveSavedDeck(): SavedDeck? {
        val activeName = _deckNameInput.value.trim()
        if (activeName.isEmpty()) return null
        return _savedDecks.value.firstOrNull { it.name.equals(activeName, ignoreCase = true) }
    }
}
