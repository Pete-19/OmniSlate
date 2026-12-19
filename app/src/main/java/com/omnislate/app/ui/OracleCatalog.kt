package com.omnislate.app.ui

import android.content.SharedPreferences
import com.omnislate.app.data.local.CardDao
import com.omnislate.app.data.remote.CardPrintingOption
import com.omnislate.app.data.remote.ScryfallBulkDataDto
import com.omnislate.app.data.remote.ScryfallOracleSyncer
import com.omnislate.app.data.remote.SyncProgress
import com.omnislate.app.ui.practice.PracticeCards
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.util.Locale

internal class OracleCatalog(
    private val scope: CoroutineScope,
    private val cardDao: CardDao,
    private val oracleSyncer: ScryfallOracleSyncer,
    private val appPrefs: SharedPreferences,
    private val isTabletopActive: () -> Boolean,
    private val onCatalogUpdated: () -> Unit
) {
    private val _cardCount = MutableStateFlow(0)
    val cardCount = _cardCount.asStateFlow()

    private val _syncProgress = MutableStateFlow<SyncProgress>(SyncProgress.Idle)
    val syncProgress: StateFlow<SyncProgress> = _syncProgress.asStateFlow()

    val search = CatalogSearch(scope, cardDao)
    val practiceCards = cardDao.observeCardsByName(PracticeCards.names)
        .map(PracticeCards::from)
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)

    private var syncJob: Job? = null
    private var countLoaded = false
    private var manualSyncRequested = false
    private var lastOracleUpdateCheckMs = 0L

    // Both entry points run on the UI thread. A manual tap can upgrade a pending automatic
    // metadata check without starting a second request or a concurrent import.
    fun checkOracleDatabaseUpToDateOnAppOpen() = requestSync(manual = false)

    fun startOracleSync() = requestSync(manual = true)

    private fun requestSync(manual: Boolean) {
        if (manual && !_syncProgress.value.isSyncing) {
            manualSyncRequested = true
            _syncProgress.value = SyncProgress.FetchingMetadata
        }
        if (syncJob?.isActive == true) return
        syncJob = scope.launch {
            try {
                syncIfNeeded()
            } finally {
                manualSyncRequested = false
            }
        }
    }

    private suspend fun syncIfNeeded() {
        if (!countLoaded) {
            _cardCount.value = cardDao.getCardCount()
            countLoaded = true
        }
        val haveCards = _cardCount.value > 0
        val recentlyChecked = System.currentTimeMillis() - lastOracleUpdateCheckMs < ORACLE_CHECK_COOLDOWN_MS
        if (!manualSyncRequested && haveCards && (isTabletopActive() || recentlyChecked)) return

        if (!haveCards) _syncProgress.value = SyncProgress.FetchingMetadata
        val metadata = try {
            oracleSyncer.fetchBulkMetadata()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Automatic checks stay quiet when offline players have a usable catalog.
            if (!haveCards || manualSyncRequested) {
                _syncProgress.value = SyncProgress.Error(
                    "Could not reach Scryfall. Check your connection and try again.", e
                )
            }
            return
        }
        if (!manualSyncRequested && haveCards) {
            if (isTabletopActive()) return
            if (isCurrent(metadata)) {
                lastOracleUpdateCheckMs = System.currentTimeMillis()
                _syncProgress.value = SyncProgress.Idle
                return
            }
        }

        val result = oracleSyncer.syncOracleCards(metadata)
            .onEach { if (it.isSyncing) _syncProgress.value = it }
            .last()
        if (result is SyncProgress.Completed) recordUpdate(result)
        _syncProgress.value = result
    }

    private fun isCurrent(metadata: ScryfallBulkDataDto) = ScryfallOracleSyncer.isLocalDatabaseUpToDate(
        localCardCount = _cardCount.value,
        lastSyncedUpdatedAt = appPrefs.getString(PREF_ORACLE_LAST_UPDATED_AT, null),
        lastSyncedDownloadUri = appPrefs.getString(PREF_ORACLE_LAST_DOWNLOAD_URI, null),
        remoteMetadata = metadata
    )

    private fun recordUpdate(progress: SyncProgress.Completed) {
        _cardCount.value = progress.totalCards
        appPrefs.edit()
            .putString(PREF_ORACLE_LAST_UPDATED_AT, progress.updatedAt)
            .putString(PREF_ORACLE_LAST_DOWNLOAD_URI, progress.downloadUri)
            .apply()
        lastOracleUpdateCheckMs = System.currentTimeMillis()
        if (progress.changedCards > 0) {
            search.invalidate()
            onCatalogUpdated()
        }
    }

    suspend fun fetchCardPrintings(
        cardName: String,
        oracleId: String? = null
    ): List<CardPrintingOption> {
        return oracleSyncer.fetchPrintingsForCard(cardName = cardName, oracleId = oracleId)
    }

    private companion object {
        private const val ORACLE_CHECK_COOLDOWN_MS = 60_000L
        private const val PREF_ORACLE_LAST_UPDATED_AT = "oracle_last_synced_updated_at"
        private const val PREF_ORACLE_LAST_DOWNLOAD_URI = "oracle_last_synced_download_uri"
    }
}

internal fun buildFtsPrefixQuery(input: String): String? {
    val tokens = input
        .split(Regex("\\s+"))
        .map { token -> token.replace(Regex("[^A-Za-z0-9'-]"), "") }
        .filter { it.isNotEmpty() }

    if (tokens.isEmpty()) return null
    return tokens.joinToString(" ") { "$it*" }
}

internal fun SyncProgress.statusLabel(): String = when (this) {
    SyncProgress.FetchingMetadata -> "Checking the Scryfall catalog…"
    is SyncProgress.Downloading -> {
        val mb = 1024f * 1024f
        val total = totalBytes?.let { String.format(Locale.US, " of %.1f", it / mb) }.orEmpty()
        String.format(Locale.US, "Downloading cards • %.1f%s MB", bytesRead / mb, total)
    }
    is SyncProgress.Indexing -> String.format(Locale.US, "Indexing %,d cards…", cardsProcessed)
    else -> ""
}
