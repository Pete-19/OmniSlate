package com.omnislate.app

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.imageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import com.omnislate.app.domain.deck.DeckEditorEntry
import com.omnislate.app.domain.deck.PlayFormat
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.AppDestination
import com.omnislate.app.ui.DeckBuilderScreen
import com.omnislate.app.ui.MainViewModel
import com.omnislate.app.ui.TabletopScreen
import com.omnislate.app.ui.deck.cacheCardFace
import com.omnislate.app.ui.theme.OmniSlateTheme
import com.omnislate.app.ui.theme.TabletopThemeId
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Rule
import org.junit.Test

class StoreScreenshots {
    @get:Rule(order = 0) val catalog = PracticeCatalogRule()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun populatedTabletopAndHand() {
        val capture = InstrumentationRegistry.getArguments().getString("screenshots")
        compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        if (capture == null) {
            // Keep normal CI runs offline. Synthetic faces are never used for store captures.
            val directory = File(compose.activity.cacheDir, "store-samples").apply { mkdirs() }
            val hand = StoreDemoCards.create(directory).take(7)
            val game = MatchState("smoke", listOf(PlayerState("p1", "Kai"), PlayerState("p2", "Mira")),
                "p1", cards = hand, isMultiplayerMatch = true)
            showTable { game }
            return
        }

        // ComponentActivity does not run MainActivity's Coil setup. Use the same HTTP headers.
        SingletonImageLoader.setSafe { context ->
            val client = OkHttpClient.Builder().addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder()
                    .header("User-Agent", "OmniSlate/1.0").header("Accept", "image/*").build())
            }.build()
            ImageLoader.Builder(context).components {
                add(OkHttpNetworkFetcherFactory(callFactory = { client }))
            }.build()
        }
        val directory = File(compose.activity.cacheDir, "store-input")
        val fixtures = StoreMatches(directory, catalog.database)
        catalog.clear()
        runBlocking(Dispatchers.IO) { fixtures.importCatalog() }
        when (capture) {
            "table" -> captureTable(fixtures)
            "studio" -> captureStudio(runBlocking(Dispatchers.IO) { fixtures.commanderDeck("DraconicDomination") })
            else -> error("Unknown capture mode $capture")
        }
    }

    private fun showTable(current: () -> MatchState) {
        compose.setContent {
            val game = current()
            val theme = if (game.players.size == 4) TabletopThemeId.VELVET_FELT else TabletopThemeId.NYX_STARFIELD
            OmniSlateTheme(tabletopThemeId = theme) {
                key(game.matchId) {
                    TabletopScreen(
                        matchState = game, onDispatchAction = {}, onSpawnLinkedToken = {},
                        onExitToHome = {}, localPlayerId = "p1", canUndo = true, isMultiplayer = true,
                        presentPlayerIds = game.players.map { it.playerId }.toSet(), tabletopThemeId = theme
                    )
                }
            }
        }
        compose.onNodeWithContentDescription("Spread Hand View", useUnmergedTree = true).assertIsDisplayed()
    }

    private fun loadArtwork(faces: List<Pair<String, String?>>) {
        val context = compose.activity.applicationContext
        runBlocking(Dispatchers.IO) {
            val loader = context.imageLoader
            for ((name, url) in faces.distinctBy { it.second }) {
                check(url != null && url.startsWith("https://cards.scryfall.io/")) { "No public image for $name" }
                if (!cacheCardFace(context, loader, url)) {
                    val retry = loader.execute(ImageRequest.Builder(context).data(url).size(128, 180).build())
                    if (retry is ErrorResult) throw IllegalStateException("Could not load $name", retry.throwable)
                }
            }
        }
    }

    private fun awaitFace(name: String) {
        compose.waitUntil(15_000) {
            compose.onAllNodesWithContentDescription(name, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun captureTable(fixtures: StoreMatches) {
        val pod = runBlocking(Dispatchers.IO) { fixtures.pod() }
        val combat = runBlocking(Dispatchers.IO) { fixtures.combat() }
        loadArtwork((pod.cards + combat.cards).filter {
            it.zone == GameZone.BATTLEFIELD || (it.zone == GameZone.HAND && it.ownerId == "p1")
        }.map { it.name to it.activeImageUri })

        val current = mutableStateOf(pod)
        showTable { current.value }
        pod.cards.filter { it.isCommander }.forEach { awaitFace(it.name) }
        compose.onNodeWithContentDescription("Minimize Hand", useUnmergedTree = true).performClick()
        compose.onNodeWithContentDescription("Expand Hand", useUnmergedTree = true).assertIsDisplayed()
        save("01-commander")
        compose.onNodeWithContentDescription("Tabletop menu").performClick()
        compose.onNodeWithText("Playmat & Theme...").performClick()
        compose.onNodeWithText("Playmat, Sleeves & Theme").assertIsDisplayed()
        compose.onNodeWithText("In-Match Playmat Theme").performClick()
        save("06-customize")
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithContentDescription("Expand Hand", useUnmergedTree = true).performClick()
        compose.onNodeWithContentDescription("Spread Hand View", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Grid").assertIsDisplayed()
        save("03-hand")
        compose.runOnIdle { current.value = combat }
        awaitFace("Questing Beast")
        awaitFace("Baneslayer Angel")
        save("02-combat")
        compose.runOnIdle { current.value = pod }
        awaitFace("The Ur-Dragon")
        compose.onNodeWithContentDescription("The Ur-Dragon", useUnmergedTree = true)
            .performTouchInput { longClick() }
        compose.onNodeWithText("Oracle Text").assertIsDisplayed()
        save("04-inspector")
    }

    private fun captureStudio(entries: List<DeckEditorEntry>) {
        loadArtwork(entries.filter { it.typeCategory in setOf("Commander", "Creatures") }.take(10)
            .map { it.name to (it.customImageUri ?: it.card?.imageUriNormal) })
        val model = compose.runOnUiThread {
            ViewModelProvider(compose.activity)[MainViewModel::class.java].also {
                // Use the imported catalog count without starting a second sync.
                it.session.navigateTo(AppDestination.TABLETOP)
                it.catalog.checkOracleDatabaseUpToDateOnAppOpen()
            }
        }
        compose.waitUntil(15_000) { !model.decks.isStartupDeckLoading.value && model.catalog.cardCount.value > 30_000 }
        compose.runOnUiThread {
            model.decks.editor.replaceDeck("Draconic Domination", PlayFormat.COMMANDER, entries)
            model.session.openDeckBuilderWithActiveDeck()
        }
        compose.setContent { OmniSlateTheme { DeckBuilderScreen(model) } }
        compose.waitForIdle()
        compose.runOnUiThread {
            val window = compose.activity.window
            WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
        }
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToKey("decklist_view_mode_toolbar")
        compose.onNodeWithText("Details").performClick()
        list.performScrollToKey("decklist_view_mode_toolbar")
        awaitFace("The Ur-Dragon")
        save("05-studio")
    }

    private fun save(name: String) {
        compose.waitForIdle()
        Thread.sleep(1200)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val portrait = name == "05-studio"
        check(bitmap.width == (if (portrait) 1080 else 1920) && bitmap.height == (if (portrait) 1920 else 1080)) {
            "Wrong rotation or size for $name. Got ${bitmap.width} × ${bitmap.height}."
        }
        File(compose.activity.cacheDir, "$name.jpg").outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 97, it))
        }
        StoreListing.save(compose.activity, name, bitmap)
        bitmap.recycle()
    }
}
