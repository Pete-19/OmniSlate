package com.omnislate.app.ui.deck

import android.content.Context
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.omnislate.app.domain.deck.DeckParseResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Never turn arbitrary links from an imported deck into a batch of background requests. */
internal fun DeckParseResult.artworkUrls(): List<String> = resolvedCards.asSequence()
    .filter { it.quantity > 0 }
    .flatMap {
        sequenceOf(
            it.customImageUri?.takeIf(String::isNotBlank) ?: it.card.imageUriNormal,
            it.customBackImageUri ?: it.card.backImageUri
        )
    }
    .filterNotNull()
    .distinct()
    .filter { url ->
        val parsed = url.toHttpUrlOrNull()
        parsed != null && parsed.isHttps && parsed.port == 443 &&
            parsed.host == "cards.scryfall.io" && parsed.username.isEmpty() && parsed.password.isEmpty()
    }
    .toList()

internal data class ArtworkProgress(
    val deck: String,
    val total: Int,
    val checked: Int = 0,
    val saved: Int = 0,
    val cancelled: Boolean = false
) {
    val running get() = !cancelled && checked < total
}

/** Use the exact same source key and loader as the cards. Coil retains the original bytes on disk. */
internal suspend fun cacheCardFace(context: Context, loader: ImageLoader, url: String): Boolean {
    val request = ImageRequest.Builder(context)
        .data(url)
        .size(96, 134)
        .memoryCachePolicy(CachePolicy.DISABLED)
        .build()
    val result = loader.execute(request)
    if (result !is SuccessResult || result.dataSource != DataSource.DISK) delay(150)
    if (result !is SuccessResult) return false
    val snapshot = loader.diskCache?.openSnapshot(result.diskCacheKey ?: url) ?: return false
    snapshot.close()
    return true
}

internal class DeckArtworkCache(
    private val context: Context,
    private val scope: CoroutineScope,
    private val loadFace: suspend (String) -> Boolean = { cacheCardFace(context, context.imageLoader, it) }
) {
    private var download: Job? = null
    private val _progress = MutableStateFlow<ArtworkProgress?>(null)
    val progress = _progress.asStateFlow()
    private val _clearing = MutableStateFlow(false)
    val clearing = _clearing.asStateFlow()

    fun start(name: String, urls: List<String>) {
        if (download?.isCompleted == false || clearing.value || urls.isEmpty()) return
        var status = ArtworkProgress(name, urls.size)
        _progress.value = status
        download = scope.launch {
            try {
                for (url in urls) {
                    val saved = try {
                        withContext(Dispatchers.IO) { loadFace(url) }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        false
                    }
                    ensureActive()
                    status = status.copy(checked = status.checked + 1, saved = status.saved + if (saved) 1 else 0)
                    _progress.value = status
                }
            } finally {
                if (status.running) _progress.value = status.copy(cancelled = true)
            }
        }
    }

    fun cancel() = download?.cancel()

    fun clear(onDone: (String) -> Unit) {
        if (clearing.value) return
        _clearing.value = true
        scope.launch {
            try {
                download?.cancelAndJoin()
                _progress.value = null
                withContext(Dispatchers.IO) {
                    context.imageLoader.diskCache?.clear()
                    context.imageLoader.memoryCache?.clear()
                }
                onDone("Image cache cleared.")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                onDone("Could not clear the image cache. Try again.")
            } finally {
                _clearing.value = false
            }
        }
    }
}
