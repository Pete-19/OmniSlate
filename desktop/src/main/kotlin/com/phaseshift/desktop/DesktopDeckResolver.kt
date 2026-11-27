package com.phaseshift.desktop

import com.phaseshift.app.domain.deck.DeckZone
import com.phaseshift.app.domain.deck.RawDeckEntry
import com.phaseshift.app.game.model.CardInstance
import com.phaseshift.app.game.model.GameZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.File
import java.io.StringReader
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

@Serializable
data class DesktopCachedCard(
    val oracleId: String,
    val name: String,
    val manaCost: String? = null,
    val typeLine: String = "Card",
    val oracleText: String? = null,
    val power: String? = null,
    val toughness: String? = null,
    val imageUri: String? = null,
    val backImageUri: String? = null
)

@Serializable
private data class ScryfallCollectionResponse(
    val data: List<ScryfallCardResp> = emptyList()
)

@Serializable
private data class ScryfallCardResp(
    val id: String = "",
    @SerialName("oracle_id") val oracleId: String? = null,
    val name: String = "",
    @SerialName("mana_cost") val manaCost: String? = null,
    @SerialName("type_line") val typeLine: String? = null,
    @SerialName("oracle_text") val oracleText: String? = null,
    val power: String? = null,
    val toughness: String? = null,
    @SerialName("image_uris") val imageUris: ScryfallImageUrisResp? = null,
    @SerialName("card_faces") val cardFaces: List<ScryfallFaceResp>? = null
)

@Serializable
private data class ScryfallFaceResp(
    @SerialName("oracle_id") val oracleId: String? = null,
    @SerialName("mana_cost") val manaCost: String? = null,
    @SerialName("type_line") val typeLine: String? = null,
    @SerialName("oracle_text") val oracleText: String? = null,
    val power: String? = null,
    val toughness: String? = null,
    @SerialName("image_uris") val imageUris: ScryfallImageUrisResp? = null
)

@Serializable
private data class ScryfallImageUrisResp(
    val normal: String? = null,
    val large: String? = null,
    val small: String? = null
) {
    val preferred: String? get() = normal ?: large ?: small
}

/**
 * Parses plaintext (MTGA/Moxfield/Archidekt) and Cockatrice `.cod` XML decklists,
 * resolves card artwork & Oracle text via Scryfall `/cards/collection`, and caches results locally.
 */
class DesktopDeckResolver(private val storageDir: File) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val cacheFile = File(storageDir, "card_cache.json")
    private val memoryCache = ConcurrentHashMap<String, DesktopCachedCard>()

    init {
        loadCache()
    }

    private fun loadCache() {
        runCatching {
            if (cacheFile.exists()) {
                val parsed = json.decodeFromString(
                    MapSerializer(String.serializer(), DesktopCachedCard.serializer()),
                    cacheFile.readText()
                )
                memoryCache.putAll(parsed)
            }
        }
    }

    private fun saveCache() {
        runCatching {
            storageDir.mkdirs()
            val encoded = json.encodeToString(
                MapSerializer(String.serializer(), DesktopCachedCard.serializer()),
                memoryCache.toMap()
            )
            cacheFile.writeText(encoded)
        }
    }

    fun parseDeckEntries(rawText: String): List<RawDeckEntry> {
        val trimmed = rawText.trim().removePrefix("\uFEFF")
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.startsWith("<?xml", ignoreCase = true) || trimmed.contains("<cockatrice_deck", ignoreCase = true)) {
            return runCatching { parseCockatriceXml(trimmed) }.getOrDefault(emptyList())
        }
        return parsePlaintext(trimmed)
    }

    private fun parseCockatriceXml(xml: String): List<RawDeckEntry> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(InputSource(StringReader(xml)))
        val results = mutableListOf<RawDeckEntry>()
        val zones = doc.getElementsByTagName("zone")
        for (i in 0 until zones.length) {
            val zoneEl = zones.item(i) as? Element ?: continue
            val zName = zoneEl.getAttribute("name").lowercase()
            val zone = when {
                zName.contains("side") -> DeckZone.SIDEBOARD
                zName.contains("cmd") || zName.contains("command") -> DeckZone.COMMANDER
                else -> DeckZone.MAIN
            }
            val cards = zoneEl.getElementsByTagName("card")
            for (j in 0 until cards.length) {
                val cardEl = cards.item(j) as? Element ?: continue
                val qty = cardEl.getAttribute("number").toIntOrNull()?.coerceAtLeast(1) ?: 1
                val name = cardEl.getAttribute("name").trim()
                if (name.isNotEmpty()) {
                    results.add(RawDeckEntry(quantity = qty, cardName = name, zone = zone))
                }
            }
        }
        return results
    }

    private fun parsePlaintext(text: String): List<RawDeckEntry> {
        val entries = mutableListOf<RawDeckEntry>()
        var currentZone = DeckZone.MAIN
        val lineRegex = Regex("""^(\d+)\s*[xX]?\s+(.+)$""")
        val trailingSetRegex = Regex("""\s+[\(\[][A-Za-z0-9:_-]{2,8}[\)\]](\s+[A-Za-z0-9★†-]+)?$""")

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("//") || line.startsWith("#")) continue
            val lower = line.lowercase().trimEnd(':')
            when (lower) {
                "commander", "commanders", "command zone" -> {
                    currentZone = DeckZone.COMMANDER
                    continue
                }
                "sideboard", "maybeboard" -> {
                    currentZone = DeckZone.SIDEBOARD
                    continue
                }
                "deck", "mainboard", "main", "main deck" -> {
                    currentZone = DeckZone.MAIN
                    continue
                }
            }

            val m = lineRegex.matchEntire(line) ?: continue
            val qty = m.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: 1
            var cardName = m.groupValues[2].trim()
            val isInlineCommander = cardName.contains("*CMDR*", ignoreCase = true)
            cardName = cardName
                .replace(Regex("""\s*\*CMDR\*""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\s*\*[FE]\*""", RegexOption.IGNORE_CASE), "")
                .replace(trailingSetRegex, "")
                .trim()
            if (cardName.isNotEmpty()) {
                entries.add(
                    RawDeckEntry(
                        quantity = qty,
                        cardName = cardName,
                        zone = if (isInlineCommander) DeckZone.COMMANDER else currentZone
                    )
                )
            }
        }
        return entries
    }

    suspend fun buildCardInstancesForDeck(
        rawDeckText: String,
        ownerId: String
    ): List<CardInstance> = withContext(Dispatchers.IO) {
        val entries = parseDeckEntries(rawDeckText)
        if (entries.isEmpty()) return@withContext emptyList()

        // Batch-fetch missing cards from Scryfall `/cards/collection` (up to 75 per request)
        val missingNames = entries
            .map { it.cardName }
            .distinctBy { it.lowercase() }
            .filter { memoryCache[it.lowercase()] == null }

        if (missingNames.isNotEmpty()) {
            var cacheUpdated = false
            for (batch in missingNames.chunked(70)) {
                val payload = buildJsonObject {
                    put("identifiers", buildJsonArray {
                        batch.forEach { name ->
                            add(buildJsonObject { put("name", name.substringBefore(" // ").trim()) })
                        }
                    })
                }.toString()

                val req = Request.Builder()
                    .url("https://api.scryfall.com/cards/collection")
                    .header("User-Agent", "PhaseShiftDesktop/1.0")
                    .header("Accept", "application/json")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                runCatching {
                    http.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body?.string().orEmpty()
                            val parsed = json.decodeFromString(ScryfallCollectionResponse.serializer(), body)
                            for (card in parsed.data) {
                                val front = card.cardFaces?.firstOrNull()
                                val back = card.cardFaces?.getOrNull(1)
                                val cached = DesktopCachedCard(
                                    oracleId = card.oracleId ?: front?.oracleId ?: card.id.ifBlank { UUID.randomUUID().toString() },
                                    name = card.name,
                                    manaCost = card.manaCost ?: front?.manaCost,
                                    typeLine = card.typeLine ?: front?.typeLine ?: "Card",
                                    oracleText = card.oracleText ?: card.cardFaces
                                        ?.mapNotNull { it.oracleText?.takeIf(String::isNotBlank) }
                                        ?.joinToString("\n//\n"),
                                    power = card.power ?: front?.power,
                                    toughness = card.toughness ?: front?.toughness,
                                    imageUri = card.imageUris?.preferred ?: front?.imageUris?.preferred,
                                    backImageUri = back?.imageUris?.preferred
                                )
                                memoryCache[card.name.lowercase()] = cached
                                val frontName = card.name.substringBefore(" // ").trim().lowercase()
                                memoryCache.putIfAbsent(frontName, cached)
                                cacheUpdated = true
                            }
                        }
                    }
                }
            }
            if (cacheUpdated) saveCache()
        }

        val instances = mutableListOf<CardInstance>()
        for (entry in entries) {
            val cached = memoryCache[entry.cardName.lowercase()]
                ?: memoryCache[entry.cardName.substringBefore(" // ").trim().lowercase()]
            val zone = when (entry.zone) {
                DeckZone.COMMANDER -> GameZone.COMMAND
                DeckZone.SIDEBOARD -> GameZone.SIDEBOARD
                DeckZone.MAIN -> GameZone.LIBRARY
            }
            repeat(entry.quantity) {
                instances.add(
                    CardInstance(
                        instanceId = UUID.randomUUID().toString(),
                        oracleId = cached?.oracleId ?: "fallback_${entry.cardName.lowercase()}",
                        name = cached?.name ?: entry.cardName,
                        manaCost = cached?.manaCost,
                        typeLine = cached?.typeLine ?: guessTypeLine(entry.cardName),
                        oracleText = cached?.oracleText,
                        power = cached?.power,
                        toughness = cached?.toughness,
                        imageUri = cached?.imageUri,
                        backImageUri = cached?.backImageUri,
                        ownerId = ownerId,
                        controllerId = ownerId,
                        zone = zone,
                        isCommander = entry.zone == DeckZone.COMMANDER
                    )
                )
            }
        }
        instances
    }

    private fun guessTypeLine(name: String): String {
        val lower = name.lowercase()
        return when {
            lower in setOf("plains", "island", "swamp", "mountain", "forest", "wastes") ||
                lower.contains("command tower") || lower.contains("land") -> "Land"
            else -> "Card"
        }
    }

    companion object {
        val STARTER_COMMANDER_DECK = """
            Commander
            1 Atraxa, Praetors' Voice

            Deck
            1 Sol Ring
            1 Arcane Signet
            1 Command Tower
            1 Swords to Plowshares
            1 Counterspell
            1 Cultivate
            1 Kodama's Reach
            1 Rhystic Study
            1 Cyclonic Rift
            1 Lightning Greaves
            1 Beast Within
            1 Evolution Sage
            1 Deepglow Skate
            1 Eternal Witness
            1 Teferi's Protection
            1 Path to Exile
            1 Assassin's Trophy
            1 Exotic Orchard
            1 Arcane Sanctum
            1 Opulent Palace
            1 Sandsteppe Citadel
            1 Seaside Citadel
            6 Plains
            6 Island
            6 Swamp
            6 Forest
        """.trimIndent()
    }
}
