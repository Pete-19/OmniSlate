package com.omnislate.app

import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.domain.deck.DeckEditorEntry
import com.omnislate.app.domain.deck.DeckParseResult
import com.omnislate.app.domain.deck.DeckParser
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.domain.deck.ResolvedDeckCard
import com.omnislate.app.domain.deck.UnrecognizedDeckCard
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.AppLoadingKind
import com.omnislate.app.ui.AppSettings
import com.omnislate.app.ui.LoadingController
import com.omnislate.app.ui.buildFtsPrefixQuery
import com.omnislate.app.ui.deck.DeckEditor
import com.omnislate.app.ui.deck.buildSavedDeck
import com.omnislate.app.ui.deck.commanderNameOrFallback
import com.omnislate.app.ui.deck.resolveDeckDownloadUrl
import com.omnislate.app.ui.deck.rewriteDeckNameInRawContent
import com.omnislate.app.ui.session.MatchCardFactory
import com.omnislate.app.ui.session.prepareRestart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureControllerTest {
    private val hero = OracleCard(
        oracleId = "hero", name = "Hero", typeLine = "Legendary Creature",
        manaCost = "{U}", cmc = 1.0, oracleText = null, power = "1", toughness = "1",
        imageUriNormal = "default", backImageUri = null, allPartsJson = null
    )
    private val dao = FakeCardDao(listOf(hero))
    private val parser = DeckParser(dao)

    @Test
    fun matchOverlayTakesPriorityAndRestoresPendingDeckWork() {
        val loading = LoadingController()
        val active = loading.activeLoadingState
        val first = loading.begin(AppLoadingKind.DECK, "Loading")
        val match = loading.begin(AppLoadingKind.MATCH, "Joining")
        val last = loading.begin(AppLoadingKind.DECK, "Importing")
        loading.update(last, subtitle = "Parsing")
        assertEquals("Joining", active.value?.title)
        loading.end(match)
        loading.update(match, title = "Late update")
        assertEquals("Parsing", active.value?.subtitle)
        loading.end(last)
        assertEquals("Loading", active.value?.title)
        loading.end(first)
        assertNull(active.value)
    }

    @Test
    fun movingACopyToCommandAndBackPreservesTheDraft() = runBlocking {
        val editor = DeckEditor(this, MutableStateFlow(AppSettings()), dao, parser, LoadingController()) { _, _ ->
            error("Moving cards must not persist a printing")
        }
        editor.addCardToDeckEditor(hero, quantityDelta = 3)
        val entries = editor.deckEditorEntries
        editor.moveDeckEditorEntryToZone(entries.value.single(), DeckZone.COMMANDER)
        assertEquals(2, entries.value.single { it.zone == DeckZone.MAIN }.quantity)
        val commander = entries.value.single { it.zone == DeckZone.COMMANDER }
        assertEquals(1, commander.quantity)
        editor.moveDeckEditorEntryToZone(commander, DeckZone.MAIN)
        assertEquals(3, entries.value.single().quantity)
    }

    @Test
    fun explicitPartnersTakePrecedenceOverSavedAndInferredCommanders() {
        val parsed = DeckParseResult(
            resolvedCards = listOf(ResolvedDeckCard(hero, 1, DeckZone.MAIN)),
            unrecognizedCards = listOf("First", "FIRST", "Second").map {
                UnrecognizedDeckCard(it, 1, DeckZone.COMMANDER)
            }
        )
        assertEquals("First & Second", parsed.commanderNameOrFallback("Saved"))
        val implicit = parsed.copy(unrecognizedCards = emptyList())
        assertEquals("Saved", implicit.commanderNameOrFallback("Saved"))
        assertEquals("Hero", implicit.commanderNameOrFallback())
    }

    @Test
    fun replacingSavedDeckPreservesIdentityCoverAndPerDeckAppearance() {
        val original = SavedDeck(
            deckId = "original", name = "Deck", rawContent = "old",
            coverCardName = "Custom", coverCardImageUri = "cover",
            preferredTabletopThemeId = "COMMANDER_ART", preferredPlaymatPattern = "LINEN",
            preferredCardSleeveId = "AMETHYST_NYX", preferredCustomThemeSlotId = "theme"
        )
        val saved = buildSavedDeck(
            "Deck", "new", "EDH", hero.name, 1,
            listOf(DeckEditorEntry(hero.name, 1, DeckZone.COMMANDER, hero)),
            original, cover = "Imported" to "embedded"
        )
        assertEquals(original.deckId, saved.deckId)
        assertEquals(original.coverCardName, saved.coverCardName)
        assertEquals(original.coverCardImageUri, saved.coverCardImageUri)
        assertEquals(original.preferredTabletopThemeId, saved.preferredTabletopThemeId)
        assertEquals(original.preferredPlaymatPattern, saved.preferredPlaymatPattern)
        assertEquals(original.preferredCardSleeveId, saved.preferredCardSleeveId)
        assertEquals(original.preferredCustomThemeSlotId, saved.preferredCustomThemeSlotId)
        assertEquals("new", saved.rawContent)
        assertEquals("default", saved.commanderImageUri)
    }

    @Test
    fun sideboardSwapsAndCustomPrintingsTakePrecedenceOverOriginalDeck() = runBlocking {
        val factory = MatchCardFactory(dao, parser)
        val cards = factory.buildLocalSessionCardPool(
            ownerId = "seat", chosenCommanderName = "Hero",
            sessionEntries = listOf(
                DeckEditorEntry(hero.name, 2, DeckZone.MAIN, hero, customImageUri = "alternate"),
                DeckEditorEntry("Reserve", 1, DeckZone.SIDEBOARD)
            ),
            parsedDeck = null, rawDeck = "10 Forest"
        )
        assertEquals(3, cards.map { it.instanceId }.distinct().size)
        assertTrue(cards.all { it.ownerId == "seat" && it.controllerId == "seat" })
        assertEquals("alternate", cards.single { it.zone == GameZone.COMMAND }.imageUri)
        assertEquals("Hero", cards.single { it.zone == GameZone.LIBRARY }.name)
        assertEquals("Reserve", cards.single { it.zone == GameZone.SIDEBOARD }.name)
    }

    @Test
    fun restartPreservesSeatIdentityAndSideboardButDropsTokensAndCounters() = runBlocking {
        val factory = MatchCardFactory(dao, parser)
        val pool = factory.buildLocalSessionCardPool(
            ownerId = "seat", chosenCommanderName = null,
            sessionEntries = listOf(
                DeckEditorEntry(hero.name, 1, DeckZone.COMMANDER, hero),
                DeckEditorEntry("Reserve", 1, DeckZone.SIDEBOARD)
            ),
            parsedDeck = null, rawDeck = ""
        )
        val token = pool.first().copy(instanceId = "token", zone = GameZone.BATTLEFIELD, isToken = true)
        val player = PlayerState("seat", "Pat", life = 7, poisonCounters = 4, friendCode = "FRIEND", seatColorIndex = 2)
        val state = MatchState("pod", listOf(player), "seat", cards = pool + token)
        val setup = prepareRestart(state, startingLifeOverride = null, localSeatId = "seat", localChosenCmdTargets = emptySet())
        assertEquals(player.copy(life = 40, poisonCounters = 0), setup.players.single())
        assertEquals(pool, setup.cards)
    }

    @Test
    fun deckUrlsAndXmlNamesKeepTheirFormat() {
        assertEquals(
            "https://archidekt.com/api/decks/123/",
            resolveDeckDownloadUrl("https://archidekt.com/decks/123/old")
        )
        assertEquals(
            "https://deckstats.net/decks/1/2?lang=en&include_comments=1&export_txt=1",
            resolveDeckDownloadUrl("https://deckstats.net/decks/1/2?lang=en")
        )
        val xml = "<cockatrice_deck><deckname>Old</deckname></cockatrice_deck>"
        assertEquals(xml.replace("Old", "Sun &amp; Moon"), rewriteDeckNameInRawContent(xml, "Sun & Moon"))
    }

    @Test
    fun cardSearchPreservesHyphensAndApostrophesAndSkipsEmptyTokens() {
        assertEquals("Urza's* Mine-Land*", buildFtsPrefixQuery("  Urza's : Mine-Land! "))
        assertNull(buildFtsPrefixQuery("!? *"))
    }
}
