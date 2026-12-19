package com.omnislate.app.ui.deck

import android.app.Application
import android.net.Uri
import com.omnislate.app.data.remote.LoadedPreconDeck
import com.omnislate.app.data.remote.PreconDeckSummary
import com.omnislate.app.ui.AppLoadingKind
import com.omnislate.app.ui.LoadingController
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class DeckImports(
    private val application: Application,
    private val scope: CoroutineScope,
    private val loading: LoadingController,
    private val decks: DeckLibrary,
    private val precons: PreconCatalog,
    private val httpClient: HttpClient
) {
    private val _isImportingDeck = MutableStateFlow(false)
    val isImportingDeck: StateFlow<Boolean> = _isImportingDeck.asStateFlow()

    fun importDeckFromUri(uri: Uri, fallbackFileName: String? = null) {
        scope.launch {
            _isImportingDeck.value = true
            val token = loading.begin(
                kind = AppLoadingKind.DECK,
                title = "Importing Deck",
                subtitle = fallbackFileName ?: "Reading deck file..."
            )
            try {
                val content = withContext(Dispatchers.IO) {
                    runCatching {
                        application.contentResolver.openInputStream(uri)
                            ?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() }
                    }.getOrNull()
                }
                if (!content.isNullOrBlank()) {
                    loading.update(token, subtitle = "Resolving Oracle cards...")
                    val suggestedName = fallbackFileName
                        ?.substringBeforeLast(".")
                        ?.takeIf { it.isNotBlank() }
                    decks.applyAndPersistImportedDeck(
                        rawContent = content,
                        fallbackDeckName = suggestedName ?: "Imported File Deck",
                        sourceLabel = fallbackFileName ?: "file"
                    )
                } else {
                    decks.setImportStatus("Could not read deck file.")
                }
            } finally {
                _isImportingDeck.value = false
                loading.end(token)
            }
        }
    }

    fun importDeckFromClipboardText(clipboardText: String, customDeckName: String? = null) {
        val trimmed = clipboardText.trim()
        if (trimmed.isEmpty()) {
            decks.setImportStatus("Clipboard is empty.")
            return
        }
        scope.launch {
            _isImportingDeck.value = true
            val token = loading.begin(
                kind = AppLoadingKind.DECK,
                title = "Importing Deck",
                subtitle = customDeckName?.trim()?.takeIf { it.isNotEmpty() } ?: "Resolving clipboard decklist..."
            )
            try {
                decks.applyAndPersistImportedDeck(
                    rawContent = trimmed,
                    fallbackDeckName = customDeckName?.trim()?.takeIf { it.isNotEmpty() } ?: "Clipboard Deck",
                    sourceLabel = "clipboard"
                )
            } finally {
                _isImportingDeck.value = false
                loading.end(token)
            }
        }
    }

    fun importDeckFromUrl(rawUrl: String, customDeckName: String? = null) {
        val trimmedUrl = rawUrl.trim()
        if (trimmedUrl.isEmpty()) {
            decks.setImportStatus("Please enter a valid deck URL.")
            return
        }
        scope.launch {
            _isImportingDeck.value = true
            decks.setImportStatus("Fetching deck from URL...")
            val token = loading.begin(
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
                        decks.setImportStatus("Server returned an empty deck response.")
                    } else {
                        loading.update(token, subtitle = "Resolving Oracle cards...")
                        decks.applyAndPersistImportedDeck(
                            rawContent = body,
                            fallbackDeckName = customDeckName?.trim()?.takeIf { it.isNotEmpty() }
                                ?: guessDeckNameFromUrl(trimmedUrl),
                            sourceLabel = "URL"
                        )
                    }
                }.onFailure { err ->
                    decks.setImportStatus("Failed to import from URL: ${err.message ?: "Network error"}")
                }
            } finally {
                _isImportingDeck.value = false
                loading.end(token)
            }
        }
    }

    fun importPreconDeck(
        summary: PreconDeckSummary,
        preloaded: LoadedPreconDeck? = null,
        onComplete: ((success: Boolean, message: String) -> Unit)? = null
    ) {
        if (_isImportingDeck.value) return
        scope.launch {
            _isImportingDeck.value = true
            decks.setImportStatus("Importing precon \"${summary.name}\"...")
            val token = loading.begin(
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
                    precons.rememberDeck(summary, preloaded)
                    Result.success(preloaded)
                } else {
                    precons.previewPreconDeck(summary)
                }
                loadResult.onSuccess { loaded ->

                    loading.update(token, subtitle = "Resolving Oracle cards...")
                    decks.applyAndPersistImportedDeck(
                        rawContent = loaded.rawPlaintext,
                        fallbackDeckName = loaded.summary.name,
                        sourceLabel = "MTGJSON Precon",
                        explicitFormatOverride = loaded.playFormat
                    )
                    val msg = decks.deckImportStatus.value
                        ?: "Loaded \"${loaded.summary.name}\" (${loaded.totalCardCount} cards)"
                    onComplete?.invoke(true, msg)
                }.onFailure { err ->
                    val errMsg = "Failed to import precon: ${err.message ?: "Network error"}"
                    decks.setImportStatus(errMsg)
                    onComplete?.invoke(false, errMsg)
                }
            } finally {
                _isImportingDeck.value = false
                loading.end(token)
            }
        }
    }
}
