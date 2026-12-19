package com.omnislate.app.ui.deck

import android.net.Uri
import com.omnislate.app.data.persistence.BackupFolderInfo
import com.omnislate.app.data.persistence.MatchPersistenceRepository
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.data.persistence.UserDeckBackupManager
import com.omnislate.app.domain.deck.DeckParser
import com.omnislate.app.domain.deck.DeckSerializer
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.domain.deck.PlayFormat
import com.omnislate.app.ui.AppLoadingKind
import com.omnislate.app.ui.AppSettings
import com.omnislate.app.ui.LoadingController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class DeckBackups(
    private val scope: CoroutineScope,
    private val appSettings: StateFlow<AppSettings>,
    private val loading: LoadingController,
    private val deckParser: DeckParser,
    private val persistenceRepository: MatchPersistenceRepository,
    private val userDeckBackupManager: UserDeckBackupManager,
    private val onDecksRestored: (List<SavedDeck>) -> Unit,
    private val onFirstRestored: (SavedDeck) -> Unit
) {
    private val _backupFolderInfo = MutableStateFlow(userDeckBackupManager.getBackupFolderInfo())
    val backupFolderInfo: StateFlow<BackupFolderInfo> = _backupFolderInfo.asStateFlow()

    private val _deckBackupStatus = MutableStateFlow<String?>(null)
    val deckBackupStatus: StateFlow<String?> = _deckBackupStatus.asStateFlow()

    private val _isSyncingBackupFolder = MutableStateFlow(false)
    val isSyncingBackupFolder: StateFlow<Boolean> = _isSyncingBackupFolder.asStateFlow()

    fun clearDeckBackupStatus() {
        _deckBackupStatus.value = null
    }

    fun linkAndSyncBackupFolder(treeUri: Uri) {
        scope.launch {
            _isSyncingBackupFolder.value = true
            try {
                val info = userDeckBackupManager.setLinkedTreeUri(treeUri)
                _backupFolderInfo.value = info
                val restoredCount = restoreFromTreeUriInternal(treeUri)
                val allDecks = persistenceRepository.listSavedDecks()
                onDecksRestored(allDecks)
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
        scope.launch {
            _isSyncingBackupFolder.value = true
            val token = loading.begin(
                kind = AppLoadingKind.DECK,
                title = "Restoring Decks",
                subtitle = "Reading linked backup folder..."
            )
            try {
                val restoredCount = restoreFromTreeUriInternal(treeUri)
                val allDecks = persistenceRepository.listSavedDecks()
                onDecksRestored(allDecks)
                val backedUpCount = userDeckBackupManager.syncAllDecks(allDecks)
                _deckBackupStatus.value = if (restoredCount > 0) {
                    "Restored $restoredCount deck(s) • Synced $backedUpCount deck(s)"
                } else {
                    "All $backedUpCount deck(s) are already up to date in ${_backupFolderInfo.value.displayPath}"
                }
            } finally {
                _isSyncingBackupFolder.value = false
                loading.end(token)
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
                defaultFallback = PlayFormat.fromStoredName(appSettings.value.defaultDeckFormat)
            )
            val savedDeck = buildSavedDeck(
                name = finalDeckName,
                rawContent = file.content,
                formatLabel = resolvedPlayFormat.displayName,
                commanderName = chosenCommander,
                cardCount = totalCount,
                entries = editorList,
                existingDeck = null,
                cover = file.coverCardName to file.coverCardImageUri
            )
            persistenceRepository.saveDeck(savedDeck)
            existingByName[finalDeckName.lowercase()] = savedDeck
            if (firstRestored == null) {
                firstRestored = savedDeck
            }
            restoredCount++
        }

        if (firstRestored != null) {
            onFirstRestored(firstRestored)
        }
        return restoredCount
    }

    fun refreshFolderInfo() {
        _backupFolderInfo.value = userDeckBackupManager.getBackupFolderInfo()
    }
}
