package com.omnislate.app

import androidx.sqlite.db.SupportSQLiteQuery
import com.omnislate.app.data.local.CardDao
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.domain.deck.DeckEditorEntry
import com.omnislate.app.domain.deck.DeckParser
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.domain.deck.resolveDeckNames
import com.omnislate.app.ui.CatalogSearch
import com.omnislate.app.ui.session.MatchCardFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogPerformanceTest {
    private fun card(name: String) = OracleCard(
        name, name, null, 1.0, "Artifact", null, null, null, null, null, null
    )

    private class CountingDao(
        val rows: List<OracleCard>,
        private val delegate: CardDao = FakeCardDao(rows)
    ) : CardDao by delegate {
        val batches = mutableListOf<Int>()
        var searches = 0
        var counts = 0

        override suspend fun findCardByName(name: String): OracleCard? =
            error("A deck should resolve names in batches")

        override suspend fun findCardsByNames(names: List<String>): List<OracleCard> {
            batches.add(names.size)
            return delegate.findCardsByNames(names)
        }

        override suspend fun searchCardsFiltered(query: SupportSQLiteQuery): List<OracleCard> {
            searches++
            return rows.take(121)
        }

        override suspend fun countCardsFiltered(query: SupportSQLiteQuery): Int {
            counts++
            return rows.size
        }
    }

    @Test
    fun hundredDistinctNamesUseOneQueryAndLargeImportsStayBelowBindLimit() = runBlocking {
        val cards = (1..100).map { card("Sample Card $it") }
        val dao = CountingDao(cards)
        val parsed = DeckParser(dao).parsePlaintext(cards.joinToString("\n") { "1 ${it.name}" })
        assertEquals(cards, parsed.resolvedCards.map { it.card })
        assertEquals(listOf(100), dao.batches)
        dao.batches.clear()
        val matches = dao.resolveDeckNames((1..901).map { "Sample Card $it" })
        assertEquals(listOf(450, 450, 1), dao.batches)
        assertEquals(100, matches.values.count { it != null })
    }

    @Test
    fun exactNamesWinAndFrontFacesAndImportAliasesStillResolve() = runBlocking {
        val split = card("Fire // Ice")
        val fire = card("Fire")
        val day = card("Day // Night")
        val dao = CountingDao(listOf(split, fire, day))
        val results = dao.resolveDeckNames(listOf("FIRE", "Fire // Ice", "Day", "day/night", "Unknown"))
        assertEquals(fire, results["FIRE"])
        assertEquals(split, results["Fire // Ice"])
        assertEquals(day, results["Day"])
        assertEquals(day, results["day/night"])
        assertNull(results["Unknown"])
    }

    @Test
    fun repeatedCopiesAndMissingCardsAreLookedUpOncePerPool() = runBlocking {
        val dao = CountingDao(listOf(card("Island")))
        val pool = MatchCardFactory(dao, DeckParser(dao)).buildLocalSessionCardPool(
            "seat", null,
            listOf(
                DeckEditorEntry("Island", 30, DeckZone.MAIN, customImageUri = "chosen"),
                DeckEditorEntry("Unknown", 4, DeckZone.SIDEBOARD)
            ), null, ""
        )
        assertEquals(listOf(2), dao.batches)
        assertEquals(34, pool.distinctBy { it.instanceId }.size)
        assertEquals(30, pool.count { it.imageUri == "chosen" })
        assertEquals(4, pool.count { it.name == "Unknown" })
    }

    @Test
    fun searchesWaitForTheTabAndReuseAnExactPageAcrossVisits() = runBlocking {
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        try {
            val dao = CountingDao((1..120).map { card("Card $it") })
            val search = CatalogSearch(scope, dao)
            search.invalidate()
            yield()
            assertEquals(0, dao.searches)
            withTimeout(5_000) {
                assertEquals(120, search.page.first { !it.searching }.total)
                assertEquals(1, dao.searches)
                assertEquals(0, dao.counts)
                val subscription = launch { search.page.collect {} }
                yield()
                assertEquals(1, dao.searches)
                search.updateFilter { it.copy(nameQuery = "missing") }
                search.page.first { it.searching }
                search.resetFilter()
                search.page.first { !it.searching }
                assertEquals(1, dao.searches)
                subscription.cancel()
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun largeResultsAreCappedAndRequeriedAfterSync() = runBlocking {
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        try {
            val dao = CountingDao((1..170).map { card("Card $it") })
            val search = CatalogSearch(scope, dao)
            withTimeout(5_000) {
                val subscription = launch { search.page.collect {} }
                val page = search.page.first { !it.searching }
                assertEquals(120, page.cards.size)
                assertEquals(170, page.total)
                search.invalidate()
                while (dao.counts < 2) yield()
                assertEquals(2, dao.searches)
                assertEquals(2, dao.counts)
                subscription.cancel()
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun changingFiltersCancelsAnInFlightQuery() = runBlocking {
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val dao = object : CardDao by FakeCardDao(emptyList()) {
            override suspend fun searchCardsFiltered(query: SupportSQLiteQuery): List<OracleCard> {
                if (!started.complete(Unit)) return listOf(card("Latest"))
                try {
                    awaitCancellation()
                } finally {
                    cancelled.complete(Unit)
                }
            }
        }
        try {
            val search = CatalogSearch(scope, dao)
            withTimeout(5_000) {
                val subscription = launch { search.page.collect {} }
                started.await()
                search.updateFilter { it.copy(nameQuery = "Latest") }
                assertEquals("Latest", search.page.first { !it.searching }.cards.single().name)
                assertTrue(cancelled.isCompleted)
                subscription.cancel()
            }
        } finally {
            scope.cancel()
        }
    }
}
