package com.omnislate.app

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.TabletopScreen
import com.omnislate.app.ui.deck.DeckArtworkCache
import com.omnislate.app.ui.deck.cacheCardFace
import com.omnislate.app.ui.home.BugReportDialog
import com.omnislate.app.ui.tabletop.ReadableCardFace
import com.omnislate.app.ui.theme.OmniSlateTheme
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class OfflineAndFeedbackTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun brokenImageKeepsCardTextAndFaceDownHidesIdentity() {
        val card = CardInstance("id", "demo", "Whispering Fjord", typeLine = "Land",
            imageUri = "file:///missing-fixture.png", ownerId = "self", controllerId = "self",
            zone = GameZone.BATTLEFIELD)
        val hidden = mutableStateOf(false)
        compose.setContent {
            OmniSlateTheme {
                Box(Modifier.size(128.dp, 180.dp)) { ReadableCardFace(card.copy(isFaceDown = hidden.value)) }
            }
        }
        compose.onNodeWithText(card.name).assertIsDisplayed()
        compose.runOnIdle { hidden.value = true }
        compose.onNodeWithText(card.name).assertDoesNotExist()
        compose.onNodeWithContentDescription(card.name).assertDoesNotExist()
    }

    @Test
    fun successfulPrefetchCanBeReadFromDiskWithBothNetworkAndMemoryDisabled() {
        val context = compose.activity.applicationContext
        val requests = AtomicInteger()
        val png = ByteArrayOutputStream().apply {
            Bitmap.createBitmap(48, 64, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, this)
        }.toByteArray()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            if (requests.incrementAndGet() > 1) throw java.io.IOException("Fixture is offline")
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").header("Content-Type", "image/png")
                .body(png.toResponseBody("image/png".toMediaType())).build()
        }.build()
        val directory = File(context.cacheDir, "fixture-${System.nanoTime()}")
        val loader = ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { client })) }
            .diskCache { DiskCache.Builder().directory(directory).maxSizeBytes(5_000_000).build() }
            .build()
        try {
            runBlocking(Dispatchers.IO) {
                val url = "https://example.invalid/test.png"
                assertTrue(cacheCardFace(context, loader, url))
                val offline = ImageRequest.Builder(context).data(url)
                    .memoryCachePolicy(CachePolicy.DISABLED)
                    .networkCachePolicy(CachePolicy.DISABLED)
                    .size(450, 630).build()
                assertEquals(DataSource.DISK, (loader.execute(offline) as SuccessResult).dataSource)
                assertEquals(1, requests.get())
                loader.diskCache!!.clear()
                assertNull(loader.diskCache!!.openSnapshot(url))
                assertFalse(loader.execute(offline) is SuccessResult)
            }
        } finally {
            loader.shutdown()
            directory.deleteRecursively()
        }
    }

    @Test
    fun partialBatchCanBeCancelledAndRetriedWithoutLosingProgress() {
        val calls = AtomicInteger()
        val cache = DeckArtworkCache(compose.activity.applicationContext, compose.activity.lifecycleScope) {
            when (calls.incrementAndGet()) {
                1 -> true
                2 -> throw java.io.IOException("Interrupted transfer")
                3 -> awaitCancellation()
                else -> true
            }
        }
        val faces = listOf("one", "two", "three", "four")
        compose.runOnUiThread { cache.start("Example", faces) }
        compose.waitUntil(5_000) { calls.get() == 3 }
        compose.runOnUiThread { cache.cancel() }
        compose.waitUntil(5_000) { cache.progress.value?.cancelled == true }
        assertEquals(2, cache.progress.value?.checked)
        assertEquals(1, cache.progress.value?.saved)
        compose.runOnUiThread { cache.start("Example", faces) }
        compose.waitUntil(5_000) { cache.progress.value?.running == false }
        assertEquals(4, cache.progress.value?.saved)
    }

    @Test
    fun warningOnlyAppearsDuringASlowAcknowledgement() {
        val pending = mutableStateOf<String?>(null)
        val match = MatchState("t", listOf(PlayerState("p1", "One"), PlayerState("p2", "Two")),
            "p1", cards = emptyList(), isMultiplayerMatch = true)
        val syncs = AtomicInteger()
        compose.setContent {
            OmniSlateTheme {
                TabletopScreen(match, {}, {}, {}, localPlayerId = "p2", isGuestPeer = true,
                    isMultiplayer = true, presentPlayerIds = setOf("p1", "p2"),
                    inFlightActionId = pending.value, onRequestSync = { syncs.incrementAndGet() })
            }
        }
        compose.waitForIdle()
        val baseline = syncs.get()
        compose.runOnIdle { pending.value = "waiting" }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("SYNC…", useUnmergedTree = true).assertDoesNotExist()
        compose.mainClock.advanceTimeBy(2_200)
        compose.onNodeWithText("SYNC…", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(syncs.get() > baseline)
        compose.runOnIdle { pending.value = null }
        compose.onNodeWithText("SYNC…", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun reportDraftIsEditableAndCanBeClosedWithoutLeavingApp() {
        val open = mutableStateOf(true)
        compose.setContent { OmniSlateTheme { if (open.value) BugReportDialog { open.value = false } } }
        compose.onNodeWithText("GitHub issues are public", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("What happened?", substring = true).performTextReplacement("My report")
        compose.onNodeWithText("My report").assertExists()
        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithText("Open GitHub").assertDoesNotExist()
    }
}
