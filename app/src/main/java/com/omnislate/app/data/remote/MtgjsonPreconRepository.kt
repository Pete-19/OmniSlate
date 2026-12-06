package com.omnislate.app.data.remote

import com.omnislate.app.domain.deck.PlayFormat
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class PreconCategory(val label: String) {
    COMMANDER("Commander"),
    STARTER("Starter & Theme"),
    CHALLENGER("Challenger"),
    BRAWL("Brawl"),
    DUEL("Duel & Guild"),
    JUMPSTART("Jumpstart"),
    ALL("All");

    companion object {
        fun fromMtgjsonType(rawType: String): PreconCategory? {
            val normalized = rawType.trim().lowercase()
            return when (normalized) {
                "commander deck",
                "mtgo commander deck" -> COMMANDER

                "brawl deck",
                "historic brawl precon deck" -> BRAWL

                "challenger deck",
                "pioneer challenger deck",
                "event deck",
                "modern event deck",
                "world championship deck",
                "pro tour deck" -> CHALLENGER

                "duel deck",
                "mtgo duel deck",
                "guild kit",
                "clash pack",
                "planechase deck",
                "archenemy deck",
                "premium deck",
                "dandan deck",
                "duel of the planeswalkers deck" -> DUEL

                "jumpstart" -> JUMPSTART

                "starter kit",
                "starter deck",
                "arena starter deck",
                "arena starter kit",
                "spellslinger starter kit",
                "welcome deck",
                "sample deck",
                "game night deck",
                "intro pack",
                "planeswalker deck",
                "theme deck",
                "mtgo theme deck",
                "halfdeck" -> STARTER

                else -> null
            }
        }

        fun defaultForPlayFormat(format: PlayFormat): PreconCategory = when (format) {
            PlayFormat.COMMANDER -> COMMANDER
            PlayFormat.BRAWL -> BRAWL
            PlayFormat.PIONEER, PlayFormat.MODERN -> CHALLENGER
            PlayFormat.STANDARD -> STARTER
            PlayFormat.PAUPER, PlayFormat.LEGACY, PlayFormat.CASUAL -> ALL
        }
    }
}

@Serializable
data class PreconDeckSummary(
    val code: String,
    val fileName: String,
    val name: String,
    val releaseDate: String = "",
    val type: String = ""
) {
    val category: PreconCategory?
        get() = PreconCategory.fromMtgjsonType(type)

    val releaseYear: String
        get() = releaseDate.take(4)

    val isCollectorEdition: Boolean
        get() = COLLECTOR_EDITION_REGEX.containsMatchIn(name)

    val baseNameWithoutCollector: String
        get() = name.replace(COLLECTOR_EDITION_REGEX, "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
            .lowercase()

    val suggestedPlayFormat: PlayFormat
        get() = mapMtgjsonTypeToPlayFormat(type)

    val formattedReleaseDate: String
        get() = formatIsoDate(releaseDate)

    val formatShortBadge: String
        get() = when (suggestedPlayFormat) {
            PlayFormat.COMMANDER -> "EDH"
            PlayFormat.STANDARD -> "STD"
            PlayFormat.MODERN -> "MOD"
            PlayFormat.PIONEER -> "PIO"
            PlayFormat.PAUPER -> "PAU"
            PlayFormat.LEGACY -> "LEG"
            PlayFormat.BRAWL -> "BRAWL"
            PlayFormat.CASUAL -> "CASUAL"
        }

    /**
     * Factual deck construction label based on official format / product structure.
     */
    val structureLabel: String
        get() {
            val normalized = type.trim().lowercase()
            return when {
                normalized.contains("commander") || normalized.contains("brawl") -> "Singleton"
                normalized == "jumpstart" -> "Mix-in pack"
                normalized == "welcome deck" || normalized == "sample deck" || normalized == "halfdeck" -> "Half-deck"
                normalized == "dandan deck" -> "Shared deck"
                else -> "Constructed"
            }
        }

    /**
     * Typical official card count for this product category (shown as an estimate before the
     * individual deck file is downloaded).
     */
    val typicalSizeLabel: String
        get() {
            val normalized = type.trim().lowercase()
            return when (normalized) {
                "commander deck",
                "mtgo commander deck",
                "historic brawl precon deck" -> "~100 cards"

                "challenger deck",
                "pioneer challenger deck",
                "event deck",
                "modern event deck",
                "world championship deck",
                "pro tour deck" -> "~60 + 15 SB"

                "jumpstart" -> "~20 cards"

                "welcome deck",
                "sample deck",
                "halfdeck" -> "~30 cards"

                "dandan deck" -> "~80 cards"

                else -> "~60 cards"
            }
        }

    companion object {
        private val COLLECTOR_EDITION_REGEX = Regex(
            """\s*collector'?s\s+edition\b""",
            RegexOption.IGNORE_CASE
        )
        private val DISPLAY_DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

        internal fun formatIsoDate(raw: String): String {
            val clean = raw.trim()
            if (clean.length < 10) return clean
            return runCatching {
                LocalDate.parse(clean.take(10)).format(DISPLAY_DATE_FORMATTER)
            }.getOrDefault(clean)
        }

        fun mapMtgjsonTypeToPlayFormat(rawType: String): PlayFormat {
            val normalized = rawType.trim().lowercase()
            return when {
                normalized.contains("commander") -> PlayFormat.COMMANDER
                normalized.contains("brawl") -> PlayFormat.BRAWL
                normalized.contains("pioneer") -> PlayFormat.PIONEER
                normalized.contains("modern") -> PlayFormat.MODERN
                normalized == "challenger deck" ||
                    normalized == "starter kit" ||
                    normalized == "arena starter deck" ||
                    normalized == "arena starter kit" ||
                    normalized == "spellslinger starter kit" -> PlayFormat.STANDARD
                else -> PlayFormat.CASUAL
            }
        }
    }
}

@Serializable
data class LoadedPreconDeck(
    val summary: PreconDeckSummary,
    val schemaVersion: Int = 1,
    val commanderNames: List<String> = emptyList(),
    val spotlightCardName: String? = null,
    val spotlightArtCropUri: String? = null,
    val colorIdentity: List<String> = emptyList(),
    val commanderCount: Int = 0,
    val mainboardCount: Int = 0,
    val sideboardCount: Int = 0,
    val creatureCount: Int = 0,
    val spellCount: Int = 0,
    val artifactEnchantmentCount: Int = 0,
    val landCount: Int = 0,
    val uniqueCardCount: Int = 0,
    val averageManaValue: Float = 0f,
    val mythicCount: Int = 0,
    val rareCount: Int = 0,
    val uncommonCount: Int = 0,
    val commonCount: Int = 0,
    val rawPlaintext: String,
    val previewLines: List<String> = emptyList()
) {
    val totalCardCount: Int
        get() = commanderCount + mainboardCount + sideboardCount

    val playableCardCount: Int
        get() = commanderCount + mainboardCount

    val hasCompositionStats: Boolean
        get() = (creatureCount + spellCount + artifactEnchantmentCount + landCount) > 0

    val hasRarityStats: Boolean
        get() = (mythicCount + rareCount + uncommonCount + commonCount) > 0

    val playFormat: PlayFormat
        get() = summary.suggestedPlayFormat

    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

data class PreconCatalogResult(
    val decks: List<PreconDeckSummary>,
    val catalogDate: String?,
    val fromCache: Boolean,
    val isStale: Boolean
)

@Serializable
private data class MtgjsonMetaDto(
    val date: String? = null,
    val version: String? = null
)

@Serializable
private data class MtgjsonDeckListEnvelopeDto(
    val meta: MtgjsonMetaDto? = null,
    val data: List<PreconDeckSummary> = emptyList()
)

@Serializable
private data class MtgjsonCardIdentifiersDto(
    val scryfallId: String? = null
)

@Serializable
private data class MtgjsonDeckCardDto(
    val name: String = "",
    val count: Int = 1,
    val setCode: String? = null,
    val number: String? = null,
    val side: String? = null,
    val isFoil: Boolean? = null,
    val colorIdentity: List<String> = emptyList(),
    val supertypes: List<String> = emptyList(),
    val types: List<String> = emptyList(),
    val type: String? = null,
    val manaValue: Double? = null,
    val convertedManaCost: Double? = null,
    val rarity: String? = null,
    val identifiers: MtgjsonCardIdentifiersDto? = null
)

@Serializable
private data class ScryfallSetItemDto(
    val code: String = "",
    val name: String = ""
)

@Serializable
private data class ScryfallSetsEnvelopeDto(
    val data: List<ScryfallSetItemDto> = emptyList()
)

@Serializable
private data class MtgjsonDeckDataDto(
    val code: String = "",
    val name: String = "",
    val releaseDate: String? = null,
    val type: String = "",
    val commander: List<MtgjsonDeckCardDto> = emptyList(),
    val displayCommander: List<MtgjsonDeckCardDto> = emptyList(),
    val mainBoard: List<MtgjsonDeckCardDto> = emptyList(),
    val sideBoard: List<MtgjsonDeckCardDto> = emptyList()
)

@Serializable
private data class MtgjsonDeckEnvelopeDto(
    val meta: MtgjsonMetaDto? = null,
    val data: MtgjsonDeckDataDto
)

private data class NormalizedPreconLine(
    val name: String,
    val count: Int,
    val setCode: String?,
    val number: String?,
    val colorIdentity: List<String>,
    val supertypes: List<String>,
    val types: List<String>,
    val typeLine: String,
    val manaValue: Double?,
    val rarity: String?,
    val scryfallId: String?
) {
    val isLand: Boolean
        get() = types.any { it.equals("Land", ignoreCase = true) } ||
            typeLine.contains("Land", ignoreCase = true)

    val isCreature: Boolean
        get() = types.any { it.equals("Creature", ignoreCase = true) } ||
            typeLine.contains("Creature", ignoreCase = true)

    val isPlaneswalker: Boolean
        get() = types.any { it.equals("Planeswalker", ignoreCase = true) } ||
            typeLine.contains("Planeswalker", ignoreCase = true)

    val isLegendary: Boolean
        get() = supertypes.any { it.equals("Legendary", ignoreCase = true) } ||
            typeLine.contains("Legendary", ignoreCase = true)

    val isSpell: Boolean
        get() = types.any {
            it.equals("Instant", ignoreCase = true) || it.equals("Sorcery", ignoreCase = true)
        } || typeLine.contains("Instant", ignoreCase = true) ||
            typeLine.contains("Sorcery", ignoreCase = true)

    fun toPlaintextLine(): String {
        val cleanSet = setCode?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        val cleanNum = number?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            cleanSet != null && cleanNum != null -> "$count $name ($cleanSet) $cleanNum"
            cleanSet != null -> "$count $name ($cleanSet)"
            else -> "$count $name"
        }
    }
}

class MtgjsonPreconRepository(
    filesDir: File,
    cacheDir: File
) {
    private val catalogFile = File(File(filesDir, "precon_cache"), "deck_list.json")
    private val setNamesFile = File(File(filesDir, "precon_cache"), "set_names.json")
    private val deckCacheDir = File(cacheDir, "precon_decks")

    private val client: HttpClient by lazy {
        HttpClient(OkHttp) {
            engine {
                config {
                    connectTimeout(20, TimeUnit.SECONDS)
                    readTimeout(60, TimeUnit.SECONDS)
                    writeTimeout(20, TimeUnit.SECONDS)
                    callTimeout(75, TimeUnit.SECONDS)
                }
            }
            defaultRequest {
                header(HttpHeaders.UserAgent, "OmniSlate/1.0 (Android; MTG Tabletop Sandbox)")
                header(HttpHeaders.Accept, "application/json")
            }
        }
    }

    suspend fun readCachedCatalog(): PreconCatalogResult? = withContext(Dispatchers.IO) {
        if (!catalogFile.isFile) return@withContext null
        runCatching {
            val raw = catalogFile.readText(Charsets.UTF_8)
            val (decks, metaDate) = parseDeckListJson(raw)
            if (decks.isEmpty()) return@withContext null
            val ageMs = (System.currentTimeMillis() - catalogFile.lastModified()).coerceAtLeast(0L)
            PreconCatalogResult(
                decks = decks,
                catalogDate = metaDate,
                fromCache = true,
                isStale = ageMs >= CATALOG_TTL_MS
            )
        }.getOrNull()
    }

    suspend fun fetchCatalog(forceRefresh: Boolean = false): PreconCatalogResult =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) {
                val cached = readCachedCatalog()
                if (cached != null && !cached.isStale) {
                    return@withContext cached
                }
            }
            val response = client.get(DECK_LIST_URL)
            if (!response.status.isSuccess()) {
                error("MTGJSON returned HTTP ${response.status.value}")
            }
            val body = response.bodyAsText()
            val (decks, metaDate) = parseDeckListJson(body)
            if (decks.isEmpty()) {
                error("MTGJSON deck catalog was empty")
            }
            runCatching {
                catalogFile.parentFile?.mkdirs()
                val tmp = File(catalogFile.parentFile, "${catalogFile.name}.tmp")
                tmp.writeText(body, Charsets.UTF_8)
                if (!tmp.renameTo(catalogFile)) {
                    catalogFile.writeText(body, Charsets.UTF_8)
                    tmp.delete()
                }
            }
            PreconCatalogResult(
                decks = decks,
                catalogDate = metaDate,
                fromCache = false,
                isStale = false
            )
        }

    suspend fun readCachedSetNames(): Pair<Map<String, String>, Boolean>? =
        withContext(Dispatchers.IO) {
            if (!setNamesFile.isFile) return@withContext null
            runCatching {
                val map = json.decodeFromString(
                    MapSerializer(String.serializer(), String.serializer()),
                    setNamesFile.readText(Charsets.UTF_8)
                )
                if (map.isEmpty()) return@withContext null
                val ageMs = (System.currentTimeMillis() - setNamesFile.lastModified()).coerceAtLeast(0L)
                map to (ageMs >= SET_NAMES_TTL_MS)
            }.getOrNull()
        }

    /**
     * Fetches only factual `{ code -> setName }` mappings (no artwork, set logo SVGs, or copy).
     */
    suspend fun fetchSetNames(forceRefresh: Boolean = false): Map<String, String> =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) {
                val cached = readCachedSetNames()
                if (cached != null && !cached.second) {
                    return@withContext cached.first
                }
            }
            val response = client.get(SCRYFALL_SETS_URL)
            if (!response.status.isSuccess()) {
                error("Could not fetch set names (HTTP ${response.status.value})")
            }
            val body = response.bodyAsText()
            val map = parseSetNamesJson(body)
            if (map.isNotEmpty()) {
                runCatching {
                    setNamesFile.parentFile?.mkdirs()
                    val encoded = json.encodeToString(
                        MapSerializer(String.serializer(), String.serializer()),
                        map
                    )
                    val tmp = File(setNamesFile.parentFile, "${setNamesFile.name}.tmp")
                    tmp.writeText(encoded, Charsets.UTF_8)
                    if (!tmp.renameTo(setNamesFile)) {
                        setNamesFile.writeText(encoded, Charsets.UTF_8)
                        tmp.delete()
                    }
                }
            }
            map
        }

    suspend fun readCachedDecksMap(): Map<String, LoadedPreconDeck> = withContext(Dispatchers.IO) {
        val files = deckCacheDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?: return@withContext emptyMap()
        val result = HashMap<String, LoadedPreconDeck>(files.size)
        for (file in files) {
            val loaded = runCatching {
                json.decodeFromString(LoadedPreconDeck.serializer(), file.readText(Charsets.UTF_8))
            }.getOrNull() ?: continue
            if (loaded.summary.fileName.isNotBlank()) {
                result[loaded.summary.fileName] = loaded
            }
        }
        result
    }

    suspend fun loadPreconDeck(
        summary: PreconDeckSummary,
        forceRefresh: Boolean = false
    ): LoadedPreconDeck = withContext(Dispatchers.IO) {
        val safeKey = sanitizeFileKey(summary.fileName)
        val cachedFile = File(deckCacheDir, "$safeKey.json")
        val cachedDeck = if (cachedFile.isFile) {
            runCatching {
                json.decodeFromString(LoadedPreconDeck.serializer(), cachedFile.readText(Charsets.UTF_8))
            }.getOrNull()
        } else {
            null
        }
        if (!forceRefresh && cachedDeck != null &&
            cachedDeck.schemaVersion >= LoadedPreconDeck.CURRENT_SCHEMA_VERSION
        ) {
            return@withContext cachedDeck
        }

        val encodedFileName = summary.fileName.trim().encodeURLPathPart()
        val url = "$DECK_BASE_URL/$encodedFileName.json"
        val fetched = runCatching {
            val response = client.get(url)
            if (!response.status.isSuccess()) {
                error("Could not download \"${summary.name}\" (HTTP ${response.status.value})")
            }
            val body = response.bodyAsText()
            val loaded = parseMtgjsonDeckJson(body, fallbackSummary = summary)
            if (loaded.totalCardCount == 0) {
                error("Deck \"${summary.name}\" contained no playable cards")
            }
            runCatching {
                deckCacheDir.mkdirs()
                cachedFile.writeText(
                    json.encodeToString(LoadedPreconDeck.serializer(), loaded),
                    Charsets.UTF_8
                )
            }
            loaded
        }
        fetched.getOrElse { err ->
            if (!forceRefresh && cachedDeck != null) {
                cachedDeck
            } else {
                throw err
            }
        }
    }

    fun close() {
        runCatching { client.close() }
    }

    companion object {
        const val DECK_LIST_URL = "https://mtgjson.com/api/v5/DeckList.json"
        const val DECK_BASE_URL = "https://mtgjson.com/api/v5/decks"
        const val SCRYFALL_SETS_URL = "https://api.scryfall.com/sets"
        private const val CATALOG_TTL_MS = 24L * 60L * 60L * 1000L
        private const val SET_NAMES_TTL_MS = 7L * 24L * 60L * 60L * 1000L
        private val WUBRG_ORDER = listOf("W", "U", "B", "R", "G")
        private val SCRYFALL_UUID_REGEX = Regex(
            """^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$""",
            RegexOption.IGNORE_CASE
        )

        internal fun buildScryfallArtCropUri(scryfallId: String?): String? {
            val clean = scryfallId?.trim()?.lowercase(Locale.US) ?: return null
            if (!SCRYFALL_UUID_REGEX.matches(clean)) return null
            return "https://cards.scryfall.io/art_crop/front/${clean[0]}/${clean[1]}/$clean.jpg"
        }

        internal fun parseSetNamesJson(rawJson: String): Map<String, String> {
            val envelope = json.decodeFromString(ScryfallSetsEnvelopeDto.serializer(), rawJson)
            val result = LinkedHashMap<String, String>(envelope.data.size)
            for (item in envelope.data) {
                val code = item.code.trim().uppercase(Locale.US)
                val name = item.name.trim()
                if (code.isNotEmpty() && name.isNotEmpty()) {
                    result[code] = name
                }
            }
            return result
        }

        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

        private fun sanitizeFileKey(raw: String): String =
            raw.trim().replace(Regex("""[^A-Za-z0-9._-]"""), "_").take(140).ifEmpty { "deck" }

        /**
         * Parses MTGJSON v5 `DeckList.json`, keeping only playable preconstructed decks and
         * sorting newest-first by release date.
         */
        internal fun parseDeckListJson(rawJson: String): Pair<List<PreconDeckSummary>, String?> {
            val envelope = json.decodeFromString(MtgjsonDeckListEnvelopeDto.serializer(), rawJson)
            val playable = envelope.data
                .asSequence()
                .filter { entry ->
                    entry.fileName.isNotBlank() &&
                        entry.name.isNotBlank() &&
                        PreconCategory.fromMtgjsonType(entry.type) != null
                }
                .distinctBy { it.fileName }
                .sortedWith(
                    compareByDescending<PreconDeckSummary> { it.releaseDate }
                        .thenBy { it.code.uppercase() }
                        .thenBy { it.name.lowercase() }
                )
                .toList()
            return playable to envelope.meta?.date
        }

        /**
         * Hides foil "Collector's Edition" duplicate entries when a standard twin exists in the
         * same set with the same base deck name.
         */
        internal fun filterCollectorEditionDuplicates(
            decks: List<PreconDeckSummary>
        ): List<PreconDeckSummary> {
            val standardKeys = decks
                .asSequence()
                .filterNot { it.isCollectorEdition }
                .map { "${it.code.uppercase()}::${it.baseNameWithoutCollector}" }
                .toHashSet()
            return decks.filter { deck ->
                !deck.isCollectorEdition ||
                    "${deck.code.uppercase()}::${deck.baseNameWithoutCollector}" !in standardKeys
            }
        }

        /**
         * Parses an individual MTGJSON v5 `decks/{fileName}.json` document into clean,
         * OmniSlate-compatible plaintext (`Commander` / `Deck` / `Sideboard`) while safely
         * deduplicating multi-face cards (`side = "a"` / `"b"`) and merging foil/non-foil splits.
         */
        internal fun parseMtgjsonDeckJson(
            rawJson: String,
            fallbackSummary: PreconDeckSummary
        ): LoadedPreconDeck {
            val envelope = json.decodeFromString(MtgjsonDeckEnvelopeDto.serializer(), rawJson)
            val data = envelope.data
            val effectiveSummary = PreconDeckSummary(
                code = data.code.ifBlank { fallbackSummary.code },
                fileName = fallbackSummary.fileName,
                name = data.name.ifBlank { fallbackSummary.name },
                releaseDate = data.releaseDate?.takeIf { it.isNotBlank() } ?: fallbackSummary.releaseDate,
                type = data.type.ifBlank { fallbackSummary.type }
            )

            val isCommanderFormat = effectiveSummary.suggestedPlayFormat.isCommanderStyle
            val usedDisplayFallback = data.commander.isEmpty() &&
                isCommanderFormat &&
                data.displayCommander.isNotEmpty()
            val rawCommanders = when {
                data.commander.isNotEmpty() -> data.commander
                usedDisplayFallback -> data.displayCommander
                else -> emptyList()
            }

            val commanderLines = normalizeBoard(rawCommanders)
            var mainLines = normalizeBoard(data.mainBoard)
            val sideLines = normalizeBoard(data.sideBoard)

            // On legacy precons without an explicit `commander` field, `displayCommander` can also
            // be counted inside a 100-card `mainBoard` — avoid producing a 101-card duplicate.
            if (usedDisplayFallback && commanderLines.isNotEmpty()) {
                val mainTotal = mainLines.sumOf { it.count }
                val cmdTotal = commanderLines.sumOf { it.count }
                if (mainTotal + cmdTotal == 101 || mainTotal + cmdTotal == 61) {
                    val remainingToSubtract = commanderLines
                        .groupBy { it.name.lowercase() }
                        .mapValues { (_, list) -> list.sumOf { it.count } }
                        .toMutableMap()
                    mainLines = mainLines.mapNotNull { line ->
                        val key = line.name.lowercase()
                        val sub = remainingToSubtract[key] ?: 0
                        if (sub <= 0) {
                            line
                        } else {
                            val deduct = minOf(line.count, sub)
                            remainingToSubtract[key] = sub - deduct
                            val left = line.count - deduct
                            if (left > 0) line.copy(count = left) else null
                        }
                    }
                }
            }

            val identitySource = commanderLines.ifEmpty { mainLines }
            val rawColors = identitySource
                .flatMap { it.colorIdentity }
                .map { it.trim().uppercase() }
                .toSet()
            val orderedColors = WUBRG_ORDER.filter { it in rawColors }
                .ifEmpty { if (identitySource.isNotEmpty()) listOf("C") else emptyList() }

            val plaintext = buildString {
                appendLine("// NAME: ${effectiveSummary.name}")
                val metaBits = buildList {
                    if (effectiveSummary.code.isNotBlank()) add(effectiveSummary.code.uppercase())
                    if (effectiveSummary.type.isNotBlank()) add(effectiveSummary.type)
                    if (effectiveSummary.releaseDate.isNotBlank()) add(effectiveSummary.releaseDate)
                }.joinToString(" • ")
                if (metaBits.isNotBlank()) {
                    appendLine("// Precon: $metaBits (MTGJSON)")
                }
                if (commanderLines.isNotEmpty()) {
                    appendLine()
                    appendLine("Commander")
                    commanderLines.forEach { appendLine(it.toPlaintextLine()) }
                }
                if (mainLines.isNotEmpty()) {
                    appendLine()
                    appendLine("Deck")
                    mainLines.forEach { appendLine(it.toPlaintextLine()) }
                }
                if (sideLines.isNotEmpty()) {
                    appendLine()
                    appendLine("Sideboard")
                    sideLines.forEach { appendLine(it.toPlaintextLine()) }
                }
            }.trimEnd()

            val previewLines = buildList {
                commanderLines.forEach { add("${it.count}× ${it.name}  [CMDR]") }
                mainLines.forEach { add("${it.count}× ${it.name}") }
                if (sideLines.isNotEmpty()) {
                    sideLines.forEach { add("${it.count}× ${it.name}  [SB]") }
                }
            }

            val playableLines = commanderLines + mainLines
            var creatureCount = 0
            var spellCount = 0
            var artifactEnchantmentCount = 0
            var landCount = 0
            var manaValueSum = 0.0
            var manaValueCardCount = 0
            var mythicCount = 0
            var rareCount = 0
            var uncommonCount = 0
            var commonCount = 0

            for (line in playableLines) {
                val qty = line.count
                when {
                    line.isCreature -> creatureCount += qty
                    line.isLand -> landCount += qty
                    line.isSpell -> spellCount += qty
                    line.types.isNotEmpty() || line.typeLine.isNotBlank() -> artifactEnchantmentCount += qty
                }
                if (!line.isLand) {
                    val mv = line.manaValue
                    if (mv != null && mv >= 0.0) {
                        manaValueSum += mv * qty
                        manaValueCardCount += qty
                    }
                }
            }
            for (line in playableLines + sideLines) {
                when (line.rarity?.trim()?.lowercase(Locale.US)) {
                    "mythic" -> mythicCount += line.count
                    "rare" -> rareCount += line.count
                    "uncommon" -> uncommonCount += line.count
                    "common" -> commonCount += line.count
                }
            }
            val uniqueCardCount = (playableLines + sideLines)
                .map { it.name.lowercase(Locale.US) }
                .distinct()
                .size
            val averageManaValue = if (manaValueCardCount > 0) {
                (manaValueSum / manaValueCardCount).toFloat()
            } else {
                0f
            }

            val spotlightLine = selectSpotlightCard(commanderLines, mainLines)
            val spotlightArtCropUri = buildScryfallArtCropUri(spotlightLine?.scryfallId)

            return LoadedPreconDeck(
                summary = effectiveSummary,
                schemaVersion = LoadedPreconDeck.CURRENT_SCHEMA_VERSION,
                commanderNames = commanderLines.map { it.name }.distinctBy { it.lowercase() },
                spotlightCardName = spotlightLine?.name,
                spotlightArtCropUri = spotlightArtCropUri,
                colorIdentity = orderedColors,
                commanderCount = commanderLines.sumOf { it.count },
                mainboardCount = mainLines.sumOf { it.count },
                sideboardCount = sideLines.sumOf { it.count },
                creatureCount = creatureCount,
                spellCount = spellCount,
                artifactEnchantmentCount = artifactEnchantmentCount,
                landCount = landCount,
                uniqueCardCount = uniqueCardCount,
                averageManaValue = averageManaValue,
                mythicCount = mythicCount,
                rareCount = rareCount,
                uncommonCount = uncommonCount,
                commonCount = commonCount,
                rawPlaintext = plaintext,
                previewLines = previewLines
            )
        }

        private fun normalizeBoard(rawCards: List<MtgjsonDeckCardDto>): List<NormalizedPreconLine> {
            if (rawCards.isEmpty()) return emptyList()

            // Collect front-face keys so secondary faces (`side = "b"`, `"c"`, etc.) of DFC /
            // split / adventure / flip cards are never double-counted.
            val frontFaceKeys = rawCards
                .asSequence()
                .filter { it.side.equals("a", ignoreCase = true) && it.name.isNotBlank() }
                .map { faceDedupKey(it) }
                .toHashSet()

            val merged = LinkedHashMap<String, NormalizedPreconLine>()
            for (card in rawCards) {
                val cleanName = card.name.trim()
                if (cleanName.isEmpty()) continue
                val side = card.side?.trim()
                if (!side.isNullOrEmpty() && !side.equals("a", ignoreCase = true)) {
                    if (faceDedupKey(card) in frontFaceKeys) {
                        continue
                    }
                }
                val qty = card.count.coerceAtLeast(1)
                val cleanSet = card.setCode?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
                val cleanNum = card.number?.trim()?.takeIf { it.isNotEmpty() }
                val mergeKey = "${cleanName.lowercase()}|${cleanSet.orEmpty()}|${cleanNum.orEmpty()}"
                val existing = merged[mergeKey]
                val effectiveMv = card.manaValue ?: card.convertedManaCost
                val cleanTypeLine = card.type?.trim().orEmpty()
                val cleanScryfallId = card.identifiers?.scryfallId?.trim()?.takeIf { it.isNotEmpty() }
                if (existing == null) {
                    merged[mergeKey] = NormalizedPreconLine(
                        name = cleanName,
                        count = qty,
                        setCode = cleanSet,
                        number = cleanNum,
                        colorIdentity = card.colorIdentity,
                        supertypes = card.supertypes,
                        types = card.types,
                        typeLine = cleanTypeLine,
                        manaValue = effectiveMv,
                        rarity = card.rarity,
                        scryfallId = cleanScryfallId
                    )
                } else {
                    merged[mergeKey] = existing.copy(
                        count = existing.count + qty,
                        colorIdentity = existing.colorIdentity.ifEmpty { card.colorIdentity },
                        supertypes = existing.supertypes.ifEmpty { card.supertypes },
                        types = existing.types.ifEmpty { card.types },
                        typeLine = existing.typeLine.ifBlank { cleanTypeLine },
                        manaValue = existing.manaValue ?: effectiveMv,
                        rarity = existing.rarity ?: card.rarity,
                        scryfallId = existing.scryfallId ?: cleanScryfallId
                    )
                }
            }
            return merged.values.toList()
        }

        private fun selectSpotlightCard(
            commanderLines: List<NormalizedPreconLine>,
            mainLines: List<NormalizedPreconLine>
        ): NormalizedPreconLine? {
            commanderLines.firstOrNull { !it.scryfallId.isNullOrBlank() }?.let { return it }
            commanderLines.firstOrNull()?.let { return it }
            val withId = mainLines.filter { !it.scryfallId.isNullOrBlank() }
            if (withId.isEmpty()) return mainLines.firstOrNull()
            return withId.firstOrNull { (it.isLegendary && it.isCreature) && it.rarity.equals("mythic", true) }
                ?: withId.firstOrNull { it.isPlaneswalker && it.rarity.equals("mythic", true) }
                ?: withId.firstOrNull { it.isLegendary && it.isCreature && it.rarity.equals("rare", true) }
                ?: withId.firstOrNull { it.isPlaneswalker }
                ?: withId.firstOrNull { it.isLegendary && it.isCreature }
                ?: withId.firstOrNull { !it.isLand && it.rarity.equals("mythic", true) }
                ?: withId.firstOrNull { !it.isLand && it.rarity.equals("rare", true) }
                ?: withId.firstOrNull { !it.isLand }
                ?: withId.firstOrNull()
        }

        private fun faceDedupKey(card: MtgjsonDeckCardDto): String {
            val sideLower = card.side?.trim()?.lowercase().orEmpty()
            val rawNum = card.number.orEmpty().trim().lowercase()
            val normalizedNum = if (sideLower.length == 1 && rawNum.endsWith(sideLower)) {
                rawNum.dropLast(1)
            } else {
                rawNum
            }
            return "${card.name.trim().lowercase()}|${card.setCode.orEmpty().trim().lowercase()}|$normalizedNum"
        }
    }
}
