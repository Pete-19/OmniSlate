package com.omnislate.app.ui.deck

import com.omnislate.app.data.remote.LoadedPreconDeck
import com.omnislate.app.data.remote.MtgjsonPreconRepository
import com.omnislate.app.data.remote.PreconDeckSummary
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class PreconCatalog(
    private val scope: CoroutineScope,
    private val preconRepository: MtgjsonPreconRepository
) {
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

    fun loadPreconCatalog(forceRefresh: Boolean = false) {
        if (forceRefresh) {
            preconPrefetchFailed.clear()
        }
        if (_cachedPreconDecks.value.isEmpty()) {
            scope.launch {
                val diskDecks = preconRepository.readCachedDecksMap()
                if (diskDecks.isNotEmpty()) {
                    _cachedPreconDecks.value = diskDecks + _cachedPreconDecks.value
                }
            }
        }
        loadPreconSetNames(forceRefresh = forceRefresh)
        if (preconCatalogJob?.isActive == true && !forceRefresh) return
        if (forceRefresh) preconCatalogJob?.cancel()
        preconCatalogJob = scope.launch {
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
        preconSetNamesJob = scope.launch {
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
        scope.launch {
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
                rememberDeck(summary, loaded)
            }

    fun rememberDeck(summary: PreconDeckSummary, loaded: LoadedPreconDeck) {
        _cachedPreconDecks.value = _cachedPreconDecks.value + (summary.fileName to loaded)
    }
}
