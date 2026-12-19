package com.omnislate.app

import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.omnislate.app.data.local.ArenaDatabase
import com.omnislate.app.data.persistence.MatchPersistenceRepository
import com.omnislate.app.data.persistence.UserDeckBackupManager
import com.omnislate.app.data.remote.OracleCardImporter
import com.omnislate.app.data.remote.ScryfallBulkDataDto
import com.omnislate.app.data.remote.ScryfallOracleSyncer
import com.omnislate.app.data.remote.SyncProgress
import com.omnislate.app.domain.deck.DeckEditorEntry
import com.omnislate.app.domain.deck.DeckParser
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.domain.deck.resolveDeckNames
import com.omnislate.app.ui.AppSettings
import com.omnislate.app.ui.LoadingController
import com.omnislate.app.ui.OracleCatalog
import com.omnislate.app.ui.deck.DeckLibrary
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.GZIPOutputStream

class OracleCatalogTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: ArenaDatabase
    private lateinit var archiveDir: File
    private lateinit var importer: OracleCardImporter

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(context, ArenaDatabase::class.java).build()
        archiveDir = java.nio.file.Files.createTempDirectory(context.cacheDir.toPath(), "sync-test").toFile()
        importer = OracleCardImporter(db, ScryfallOracleSyncer.defaultJson)
    }

    @After
    fun cleanup() {
        db.close()
        archiveDir.deleteRecursively()
    }

    private fun record(id: Int, name: String = "Card $id") =
        """{"oracle_id":"id-$id","name":"$name","type_line":"Artifact"}"""

    private fun archive(text: String) = ByteArrayOutputStream().use { bytes ->
        GZIPOutputStream(bytes).bufferedWriter().use { it.write(text) }
        bytes.toByteArray()
    }

    private suspend fun importCards(text: String) = importer.importArchive(archive(text).inputStream()) {}

    @Test
    fun incrementalUpdatesMaintainFtsAndDeckNameMatching() = runBlocking {
        val cards = listOf(record(1, "Red // Blue"), record(2, "Red"), record(3, "Front // Back"))
        val snapshot = cards.joinToString("\n")
        assertEquals(3, importCards(snapshot).changed)
        assertEquals(0, importCards(snapshot).changed)
        val dao = db.cardDao()
        val matches = dao.resolveDeckNames(listOf("RED", "red // blue", "FRONT", "Front/Back"))
        assertEquals("id-2", matches["RED"]?.oracleId)
        assertEquals("id-1", matches["red // blue"]?.oracleId)
        assertEquals("id-3", matches["FRONT"]?.oracleId)
        assertEquals("id-3", matches["Front/Back"]?.oracleId)
        assertEquals(2, dao.searchCardsFts("Red*", "Red").size)
        val refreshed = importCards(snapshot.replace("Blue", "Green"))
        assertEquals(1, refreshed.changed)
        assertEquals(3, refreshed.stored)
        assertTrue(dao.searchCardsFts("Blue*", "Blue").isEmpty())
        assertEquals("id-1", dao.searchCardsFts("Green*", "Green").single().oracleId)
    }

    @Test
    fun deckBatchMatchesTheIndividualResultsInALargeCatalog() = runBlocking<Unit> {
        val size = 30_000
        importCards((1..size).joinToString("\n") { record(it) })
        val dao = db.cardDao()
        val names = (1..100).map { "Card ${it * (size / 100)}" }
        val start = System.nanoTime()
        val singles = names.associateWith { dao.findCardByName(it) }
        val middle = System.nanoTime()
        val batch = dao.resolveDeckNames(names)
        val end = System.nanoTime()
        assertEquals(singles, batch)
        assertEquals(100, batch.values.filterNotNull().size)
        android.util.Log.i(
            "OracleCatalogTest",
            "$size cards. Individual lookups ${(middle - start) / 1_000_000} ms, batch ${(end - middle) / 1_000_000} ms"
        )
    }

    @Test
    fun cancellationAndEmptySnapshotsLeaveTheDatabaseIntact() = runBlocking {
        val data = archive((1..501).joinToString("\n") { record(it) })
        val failure = runCatching {
            importer.importArchive(data.inputStream()) { throw CancellationException("stop after batch") }
        }.exceptionOrNull()
        assertTrue(failure is CancellationException)
        assertEquals(0, db.cardDao().getCardCount())
        assertTrue(runCatching { importCards("  \n") }.isFailure)
        assertEquals(0, db.cardDao().getCardCount())
    }

    @Test
    fun refreshKeepsTheCurrentDraftPrintingsAndSessionSwaps() = runBlocking {
        importCards(record(1, "Original"))
        val dao = db.cardDao()
        val decks = DeckLibrary(
            this, MutableStateFlow(AppSettings()), LoadingController(), dao, DeckParser(dao),
            MatchPersistenceRepository(archiveDir), UserDeckBackupManager(context, archiveDir)
        ) {}
        decks.onDeckInputChange("3 Original")
        decks.parseDeckInput()
        withTimeout(5_000) { decks.sessionSideboardEntries.first { it.isNotEmpty() } }
        decks.swapSessionSideboardCard("Original", DeckZone.MAIN, DeckZone.SIDEBOARD)
        val entry = DeckEditorEntry("Draft card", 2, DeckZone.MAIN, customImageUri = "custom")
        val editor = decks.editor
        editor.replaceDeck("Unsaved draft", editor.deckEditorFormat.value, listOf(entry))

        importCards(record(1, "Original").replace("Artifact", "Land") + "\n" + record(2, "Draft card"))
        decks.refreshCatalogCards()
        withTimeout(5_000) { editor.deckEditorEntries.first { it.single().card != null } }
        assertEquals("Unsaved draft", editor.deckEditorName.value)
        val updated = editor.deckEditorEntries.value.single()
        assertEquals("id-2", updated.card?.oracleId)
        assertEquals("custom", updated.card?.imageUriNormal)
        assertEquals(2, updated.quantity)
        val sideboard = decks.sessionSideboardEntries.value.single { it.zone == DeckZone.SIDEBOARD }
        assertEquals("Land", sideboard.card?.typeLine)
        assertEquals(1, sideboard.quantity)
        assertTrue(decks.hasSessionSideboardSwaps.value)
    }

    // Serve synthetic data in the OkHttp interceptor so these tests never reach Scryfall.
    private fun client(bodyForPath: (String) -> ByteArray) = HttpClient(OkHttp) {
        install(ContentNegotiation) { json(ScryfallOracleSyncer.defaultJson) }
        engine {
            config {
                addInterceptor { chain ->
                    val path = chain.request().url.encodedPath
                    val type = if (path.endsWith(".gz")) "application/gzip" else "application/json"
                    Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                        .code(200).message("OK")
                        .body(bodyForPath(path).toResponseBody(type.toMediaType()))
                        .header("Content-Type", type)
                        .build()
                }
            }
        }
    }

    @Test
    fun interruptedRefreshRollsBackEarlierBatchesAndCanRetry() = runBlocking {
        importCards(record(1, "Original"))
        val records = (1..501).joinToString("\n") { record(it) }
        var body = archive(records + "\n{broken")
        val metadata = ScryfallBulkDataDto("https://example.invalid/snapshot.gz")
        val client = client { body }
        try {
            val syncer = ScryfallOracleSyncer(db, archiveDir, httpClient = client)
            val failed = syncer.syncOracleCards(metadata).toList()
            assertTrue(failed.toString(), SyncProgress.Indexing(500) in failed)
            assertTrue(failed.last() is SyncProgress.Error)
            assertEquals(1, db.cardDao().getCardCount())
            assertEquals("Original", db.cardDao().searchCardsFts("Original*", "Original").single().name)
            assertTrue(archiveDir.listFiles().orEmpty().isEmpty())
            body = archive(records)
            val retried = syncer.syncOracleCards(metadata).toList()
            assertEquals(501, (retried.last() as SyncProgress.Completed).totalCards)
            assertTrue(db.cardDao().searchCardsFts("Original*", "Original").isEmpty())
            assertTrue(archiveDir.listFiles().orEmpty().isEmpty())
        } finally {
            client.close()
        }
    }

    @Test
    fun overlappingChecksShareOneDownloadAndOnlyCommittedChangesRefreshDecks() = runBlocking {
        val prefsName = archiveDir.name
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val metadataCalls = AtomicInteger()
        val downloads = AtomicInteger()
        val client = client { path ->
            if (path.endsWith(".gz")) {
                downloads.incrementAndGet()
                archive(record(1, "Original"))
            } else {
                metadataCalls.incrementAndGet()
                """{"jsonl_download_uri":"https://example.invalid/snapshot.gz","updated_at":"today"}"""
                    .toByteArray()
            }
        }
        try {
            var updates = 0
            val syncer = ScryfallOracleSyncer(db, archiveDir, httpClient = client)
            val catalog = OracleCatalog(scope, db.cardDao(), syncer, prefs, { false }) { updates++ }
            catalog.checkOracleDatabaseUpToDateOnAppOpen()
            catalog.startOracleSync()
            catalog.startOracleSync()
            assertEquals(0, catalog.cardCount.value)
            withTimeout(10_000) {
                val first = catalog.syncProgress.first { !it.isSyncing }
                assertTrue(first.toString(), first is SyncProgress.Completed)
                assertEquals(1, metadataCalls.get())
                assertEquals(1, downloads.get())
                assertEquals(1, updates)
                assertEquals(1, catalog.cardCount.value)
                assertEquals("today", prefs.getString("oracle_last_synced_updated_at", null))
                catalog.startOracleSync()
                val second = catalog.syncProgress.first { !it.isSyncing }
                assertEquals(0, (second as SyncProgress.Completed).changedCards)
                assertEquals(2, downloads.get())
                assertEquals(1, updates)
                assertFalse(catalog.syncProgress.value.isSyncing)
            }
        } finally {
            scope.cancel()
            client.close()
            context.deleteSharedPreferences(prefsName)
        }
    }
}
