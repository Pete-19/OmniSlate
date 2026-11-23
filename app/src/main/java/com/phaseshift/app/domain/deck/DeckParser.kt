package com.phaseshift.app.domain.deck

import com.phaseshift.app.data.local.CardDao
import com.phaseshift.app.data.local.OracleCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

enum class DeckZone {
    MAIN,
    SIDEBOARD,
    COMMANDER
}

enum class DeckFormat(val displayName: String) {
    PLAINTEXT("MTGA / Moxfield / Archidekt Plaintext"),
    COCKATRICE_XML("Cockatrice XML (.cod)"),
    MTGO_XML("MTGO XML (.dek)"),
    MWDECK("Magic Workstation (.mwDeck / .dec)"),
    JSON("JSON Deck (.json)"),
    CSV("CSV Deck (.csv)")
}

data class RawDeckEntry(
    val quantity: Int,
    val cardName: String,
    val zone: DeckZone,
    val setCode: String? = null,
    val collectorNumber: String? = null,
    val setName: String? = null,
    val customImageUri: String? = null,
    val customBackImageUri: String? = null
)

data class ResolvedDeckCard(
    val card: OracleCard,
    val quantity: Int,
    val zone: DeckZone,
    val setCode: String? = null,
    val collectorNumber: String? = null,
    val setName: String? = null,
    val customImageUri: String? = null,
    val customBackImageUri: String? = null
)

data class UnrecognizedDeckCard(
    val name: String,
    val quantity: Int,
    val zone: DeckZone
)

data class DeckParseResult(
    val deckName: String? = null,
    val detectedFormat: DeckFormat = DeckFormat.PLAINTEXT,
    val resolvedCards: List<ResolvedDeckCard>,
    val unrecognizedCards: List<UnrecognizedDeckCard>
) {
    val mainboardCards: List<ResolvedDeckCard>
        get() = resolvedCards.filter { it.zone == DeckZone.MAIN }

    val sideboardCards: List<ResolvedDeckCard>
        get() = resolvedCards.filter { it.zone == DeckZone.SIDEBOARD }

    val commanderCards: List<ResolvedDeckCard>
        get() = resolvedCards.filter { it.zone == DeckZone.COMMANDER }

    val totalResolvedCount: Int
        get() = resolvedCards.sumOf { it.quantity }

    val mainboardCount: Int
        get() = mainboardCards.sumOf { it.quantity }

    val sideboardCount: Int
        get() = sideboardCards.sumOf { it.quantity }

    val commanderCount: Int
        get() = commanderCards.sumOf { it.quantity }

    val unrecognizedNames: List<String>
        get() = unrecognizedCards.map { it.name }
}

class DeckParser(private val cardDao: CardDao) {

    /**
     * Auto-detects and parses common MTG deck formats:
     * - MTG Arena / Moxfield / Archidekt / MTGGoldfish / TappedOut Plaintext (`.txt`, `.dec`)
     * - Cockatrice XML (`.cod`)
     * - Magic Online XML (`.dek`)
     * - Magic Workstation / Apprentice (`.mwDeck`, `.dec` with `[SET]` prefix)
     * - JSON deck exports (`.json`)
     * - CSV deck exports (`.csv` from ManaBox, Archidekt, Deckbox, DragonShield)
     */
    suspend fun parse(rawInput: String): DeckParseResult = withContext(Dispatchers.IO) {
        val trimmed = rawInput.trim().removePrefix("\uFEFF")
        if (trimmed.isEmpty()) {
            return@withContext DeckParseResult(
                resolvedCards = emptyList(),
                unrecognizedCards = emptyList()
            )
        }

        val (deckName, format, rawEntries) = when {
            isCockatriceXml(trimmed) -> {
                val (name, entries) = runCatching { parseCockatriceXmlEntries(trimmed) }
                    .getOrElse { null to emptyList() }
                Triple(name, DeckFormat.COCKATRICE_XML, entries)
            }
            isMtgoDekXml(trimmed) -> {
                val (name, entries) = runCatching { parseMtgoDekXmlEntries(trimmed) }
                    .getOrElse { null to emptyList() }
                Triple(name, DeckFormat.MTGO_XML, entries)
            }
            isJsonDeck(trimmed) -> {
                val (name, entries) = runCatching { parseJsonDeckEntries(trimmed) }
                    .getOrElse { null to emptyList() }
                Triple(name, DeckFormat.JSON, entries)
            }
            isCsvDeck(trimmed) -> {
                val (name, entries) = parseCsvDeckEntries(trimmed)
                Triple(name, DeckFormat.CSV, entries)
            }
            else -> {
                val isMw = isMwDeckFormat(trimmed)
                val (name, entries) = parsePlaintextAndMwEntries(trimmed)
                Triple(
                    name,
                    if (isMw) DeckFormat.MWDECK else DeckFormat.PLAINTEXT,
                    entries
                )
            }
        }

        resolveEntries(
            deckName = deckName,
            detectedFormat = format,
            entries = rawEntries
        )
    }

    suspend fun parsePlaintext(plaintext: String): DeckParseResult = withContext(Dispatchers.IO) {
        val (name, rawEntries) = parsePlaintextAndMwEntries(plaintext)
        resolveEntries(deckName = name, detectedFormat = DeckFormat.PLAINTEXT, entries = rawEntries)
    }

    suspend fun parseCockatriceXml(xmlContent: String): DeckParseResult = withContext(Dispatchers.IO) {
        val (deckName, rawEntries) = parseCockatriceXmlEntries(xmlContent)
        resolveEntries(deckName = deckName, detectedFormat = DeckFormat.COCKATRICE_XML, entries = rawEntries)
    }

    internal fun isCockatriceXml(input: String): Boolean {
        val trimmed = input.trimStart()
        return trimmed.startsWith("<") && trimmed.contains("<cockatrice_deck", ignoreCase = true)
    }

    internal fun isMtgoDekXml(input: String): Boolean {
        val trimmed = input.trimStart()
        return trimmed.startsWith("<") &&
            trimmed.contains("<Deck", ignoreCase = true) &&
            trimmed.contains("<Cards", ignoreCase = true)
    }

    internal fun isJsonDeck(input: String): Boolean {
        val trimmed = input.trimStart()
        return (trimmed.startsWith("{") && trimmed.endsWith("}")) ||
            (trimmed.startsWith("[") && trimmed.endsWith("]"))
    }

    internal fun isCsvDeck(input: String): Boolean {
        val firstNonBlank = input.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: return false
        if (!firstNonBlank.contains(",")) return false
        val columns = splitCsvLine(firstNonBlank).map { it.trim().lowercase() }
        val hasNameCol = columns.any { it == "name" || it == "card name" || it == "card" }
        val hasCountCol = columns.any {
            it == "quantity" || it == "count" || it == "qty" || it == "amount" || it == "number"
        }
        return hasNameCol && hasCountCol
    }

    internal fun isMwDeckFormat(input: String): Boolean {
        return input.lineSequence().any { line ->
            val trimmed = line.trim()
            trimmed.startsWith("// NAME:", ignoreCase = true) ||
                MWDECK_BRACKET_SET_REGEX.containsMatchIn(trimmed)
        }
    }

    internal fun parsePlaintextEntries(text: String): List<RawDeckEntry> {
        return parsePlaintextAndMwEntries(text).second
    }

    internal fun parsePlaintextAndMwEntries(text: String): Pair<String?, List<RawDeckEntry>> {
        val entries = mutableListOf<RawDeckEntry>()
        val printingOverrides = mutableMapOf<String, RawDeckEntry>()
        var currentZone = DeckZone.MAIN
        var detectedDeckName: String? = null
        var inAboutSection = false
        var skippingMaybeboard = false

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                inAboutSection = false
                continue
            }

            // Handle "//" or "#" comments and section headers (e.g. "// NAME: My Deck", "// Commander", "# Sideboard")
            if (line.startsWith("//") || line.startsWith("#")) {
                val commentBody = line.trimStart('/', '#', ' ').trim()
                if (commentBody.startsWith("@PRINTING:", ignoreCase = true)) {
                    val payload = commentBody.substringAfter(":").trim()
                    val parts = payload.split("|")
                    val pName = parts.getOrNull(0)?.trim().orEmpty()
                    if (pName.isNotEmpty()) {
                        val pSetCode = parts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
                        val pCollNum = parts.getOrNull(2)?.trim()?.takeIf { it.isNotEmpty() }
                        val pSetName = parts.getOrNull(3)?.trim()?.takeIf { it.isNotEmpty() }
                        val pImg = parts.getOrNull(4)?.trim()?.takeIf { it.isNotEmpty() }
                        val pBackImg = parts.getOrNull(5)?.trim()?.takeIf { it.isNotEmpty() }
                        printingOverrides[pName.lowercase()] = RawDeckEntry(
                            quantity = 1,
                            cardName = pName,
                            zone = DeckZone.MAIN,
                            setCode = pSetCode,
                            collectorNumber = pCollNum,
                            setName = pSetName,
                            customImageUri = pImg,
                            customBackImageUri = pBackImg
                        )
                    }
                    continue
                }
                if (commentBody.startsWith("name:", ignoreCase = true)) {
                    detectedDeckName = commentBody.substringAfter(":").trim().takeIf { it.isNotEmpty() }
                    continue
                }
                val lowerComment = commentBody.lowercase().removeSuffix(":")
                when {
                    lowerComment.startsWith("sideboard") || lowerComment == "side" -> {
                        currentZone = DeckZone.SIDEBOARD
                        skippingMaybeboard = false
                    }
                    lowerComment.startsWith("commander") || lowerComment.startsWith("command zone") -> {
                        currentZone = DeckZone.COMMANDER
                        skippingMaybeboard = false
                    }
                    lowerComment.startsWith("maybeboard") || lowerComment.startsWith("considering") -> {
                        skippingMaybeboard = true
                    }
                    lowerComment.startsWith("main") || lowerComment.startsWith("deck") ||
                        lowerComment.startsWith("creature") || lowerComment.startsWith("land") ||
                        lowerComment.startsWith("instant") || lowerComment.startsWith("sorcery") ||
                        lowerComment.startsWith("artifact") || lowerComment.startsWith("enchantment") ||
                        lowerComment.startsWith("planeswalker") -> {
                        if (currentZone != DeckZone.SIDEBOARD) {
                            currentZone = DeckZone.MAIN
                        }
                        skippingMaybeboard = false
                    }
                }
                continue
            }

            // MTG Arena "About" -> "Name <DeckName>" header
            if (line.equals("About", ignoreCase = true)) {
                inAboutSection = true
                continue
            }
            if (inAboutSection && line.startsWith("Name ", ignoreCase = true)) {
                detectedDeckName = line.substringAfter(" ").trim().takeIf { it.isNotEmpty() }
                continue
            }
            if (line.startsWith("Deck Name:", ignoreCase = true) || line.startsWith("Title:", ignoreCase = true)) {
                detectedDeckName = line.substringAfter(":").trim().takeIf { it.isNotEmpty() }
                continue
            }

            val normalizedHeader = line
                .replace(Regex("""\s*[\(\[\{]\d+[\)\]\}]\s*:?$"""), "")
                .removeSuffix(":")
                .trim()
                .lowercase()

            when (normalizedHeader) {
                "deck", "main", "mainboard", "maindeck", "main deck",
                "creatures", "creature", "lands", "land", "instants", "instant",
                "sorceries", "sorcery", "artifacts", "artifact", "enchantments", "enchantment",
                "planeswalkers", "planeswalker", "battles", "battle", "spells" -> {
                    inAboutSection = false
                    skippingMaybeboard = false
                    currentZone = DeckZone.MAIN
                    continue
                }
                "sideboard", "side", "companion" -> {
                    inAboutSection = false
                    skippingMaybeboard = false
                    currentZone = DeckZone.SIDEBOARD
                    continue
                }
                "commander", "commanders", "command zone", "command", "oathbreaker" -> {
                    inAboutSection = false
                    skippingMaybeboard = false
                    currentZone = DeckZone.COMMANDER
                    continue
                }
                "maybeboard", "maybe", "considering" -> {
                    inAboutSection = false
                    skippingMaybeboard = true
                    continue
                }
            }

            if (skippingMaybeboard) continue

            // Support inline "SB: 1 Card Name" or "CMDR: 1 Card Name" syntax
            val (prefixZone, effectiveLine) = when {
                line.startsWith("SB:", ignoreCase = true) -> {
                    DeckZone.SIDEBOARD to line.substringAfter(":").trim()
                }
                line.startsWith("CMDR:", ignoreCase = true) || line.startsWith("COMMANDER:", ignoreCase = true) -> {
                    DeckZone.COMMANDER to line.substringAfter(":").trim()
                }
                else -> currentZone to line
            }

            val match = PLAINTEXT_CARD_LINE_REGEX.matchEntire(effectiveLine)
            if (match != null) {
                val quantity = match.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: 1
                val rawNamePart = match.groupValues[2].trim()

                // Check for inline commander tags like *CMDR*, [Commander], [Commander{top}]
                val hasInlineCommanderTag = INLINE_COMMANDER_TAG_REGEX.containsMatchIn(rawNamePart)
                val finalZone = if (hasInlineCommanderTag) DeckZone.COMMANDER else prefixZone

                val (inlineSetCode, inlineCollNum) = extractInlineSetAndCollector(rawNamePart)
                val cleanedName = cleanCardName(rawNamePart)
                if (cleanedName.isNotEmpty()) {
                    entries.add(
                        RawDeckEntry(
                            quantity = quantity,
                            cardName = cleanedName,
                            zone = finalZone,
                            setCode = inlineSetCode,
                            collectorNumber = inlineCollNum
                        )
                    )
                }
            }
        }

        val withOverrides = if (printingOverrides.isEmpty()) {
            entries
        } else {
            entries.map { entry ->
                val ov = printingOverrides[entry.cardName.lowercase()]
                if (ov != null) {
                    entry.copy(
                        setCode = ov.setCode ?: entry.setCode,
                        collectorNumber = ov.collectorNumber ?: entry.collectorNumber,
                        setName = ov.setName ?: entry.setName,
                        customImageUri = ov.customImageUri ?: entry.customImageUri,
                        customBackImageUri = ov.customBackImageUri ?: entry.customBackImageUri
                    )
                } else {
                    entry
                }
            }
        }

        return detectedDeckName to mergeDuplicateEntries(withOverrides)
    }

    internal fun parseCockatriceXmlEntries(xmlContent: String): Pair<String?, List<RawDeckEntry>> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val builder = factory.newDocumentBuilder()
        val document = builder.parse(InputSource(StringReader(xmlContent.trim())))
        val root = document.documentElement

        val deckName = root.getElementsByTagName("deckname")
            .takeIf { it.length > 0 }
            ?.item(0)
            ?.textContent
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

        val entries = mutableListOf<RawDeckEntry>()
        val zoneNodes = root.getElementsByTagName("zone")
        for (i in 0 until zoneNodes.length) {
            val zoneElement = zoneNodes.item(i) as? Element ?: continue
            val zoneNameAttr = zoneElement.getAttribute("name").trim().lowercase()
            val zone = when (zoneNameAttr) {
                "side", "sideboard" -> DeckZone.SIDEBOARD
                "commander", "command" -> DeckZone.COMMANDER
                else -> DeckZone.MAIN
            }

            val cardNodes = zoneElement.getElementsByTagName("card")
            for (j in 0 until cardNodes.length) {
                val cardElement = cardNodes.item(j) as? Element ?: continue
                val numberAttr = cardElement.getAttribute("number").trim()
                val quantity = numberAttr.toIntOrNull()?.coerceAtLeast(1) ?: 1
                val rawCardName = cardElement.getAttribute("name").trim()
                    .ifEmpty { cardElement.textContent?.trim().orEmpty() }
                val cardName = cleanCardName(rawCardName)
                val setAttr = cardElement.getAttribute("set").trim().takeIf { it.isNotEmpty() }
                val collAttr = cardElement.getAttribute("collector").trim().takeIf { it.isNotEmpty() }
                val setNameAttr = cardElement.getAttribute("setname").trim().takeIf { it.isNotEmpty() }
                val picUrlAttr = cardElement.getAttribute("picURL").trim().takeIf { it.isNotEmpty() }
                val backPicUrlAttr = cardElement.getAttribute("backPicURL").trim().takeIf { it.isNotEmpty() }

                if (cardName.isNotEmpty()) {
                    entries.add(
                        RawDeckEntry(
                            quantity = quantity,
                            cardName = cardName,
                            zone = zone,
                            setCode = setAttr,
                            collectorNumber = collAttr,
                            setName = setNameAttr,
                            customImageUri = picUrlAttr,
                            customBackImageUri = backPicUrlAttr
                        )
                    )
                }
            }
        }

        return deckName to mergeDuplicateEntries(entries)
    }

    /**
     * Parses Magic Online (`.dek`) XML format:
     * `<Deck><Cards CatID="123" Quantity="4" Sideboard="false" Name="Lightning Bolt" /></Deck>`
     */
    internal fun parseMtgoDekXmlEntries(xmlContent: String): Pair<String?, List<RawDeckEntry>> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val builder = factory.newDocumentBuilder()
        val document = builder.parse(InputSource(StringReader(xmlContent.trim())))
        val root = document.documentElement

        val deckName = root.getAttribute("Name").trim().takeIf { it.isNotEmpty() }
            ?: root.getElementsByTagName("NetDeckName")
                .takeIf { it.length > 0 }
                ?.item(0)
                ?.textContent
                ?.trim()
                ?.takeIf { it.isNotEmpty() }

        val entries = mutableListOf<RawDeckEntry>()
        val cardNodes = root.getElementsByTagName("Cards")
        for (i in 0 until cardNodes.length) {
            val cardElement = cardNodes.item(i) as? Element ?: continue
            val quantity = cardElement.getAttribute("Quantity").trim().toIntOrNull()?.coerceAtLeast(1) ?: 1
            val rawName = cardElement.getAttribute("Name").trim()
                .ifEmpty { cardElement.textContent?.trim().orEmpty() }
            val isSideboard = cardElement.getAttribute("Sideboard").trim().equals("true", ignoreCase = true)
            val isCommander = cardElement.getAttribute("Annotation").contains("Commander", ignoreCase = true)

            val cleaned = cleanCardName(rawName)
            if (cleaned.isNotEmpty()) {
                val zone = when {
                    isCommander -> DeckZone.COMMANDER
                    isSideboard -> DeckZone.SIDEBOARD
                    else -> DeckZone.MAIN
                }
                entries.add(RawDeckEntry(quantity = quantity, cardName = cleaned, zone = zone))
            }
        }

        return deckName to mergeDuplicateEntries(entries)
    }

    /**
     * Parses JSON deck exports (Moxfield, Archidekt, Scryfall, or generic JSON deck objects/arrays).
     */
    internal fun parseJsonDeckEntries(jsonContent: String): Pair<String?, List<RawDeckEntry>> {
        val element = Json.parseToJsonElement(jsonContent)
        val entries = mutableListOf<RawDeckEntry>()
        var deckName: String? = null

        fun extractFromEntryObject(obj: JsonObject, defaultZone: DeckZone) {
            val qty = (obj["quantity"] ?: obj["count"] ?: obj["amount"] ?: obj["number"])
                ?.jsonPrimitive?.intOrNull?.coerceAtLeast(1) ?: 1

            val directName = (obj["name"] ?: obj["cardName"] ?: obj["card_name"])
                ?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }

            val nestedCardObj = (obj["card"] ?: obj["oracleCard"]) as? JsonObject
            val nestedName = nestedCardObj?.let { cardObj ->
                (cardObj["name"] ?: (cardObj["oracleCard"] as? JsonObject)?.get("name"))
                    ?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
            }

            val rawName = directName ?: nestedName ?: return
            val categoryStr = (obj["zone"] ?: obj["board"] ?: obj["section"] ?: obj["category"])
                ?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
                .orEmpty()
                .lowercase()

            val categoriesArray = (obj["categories"] as? JsonArray)
                ?.mapNotNull { runCatching { it.jsonPrimitive.content.lowercase() }.getOrNull() }
                .orEmpty()

            if (categoryStr.contains("maybe") || categoriesArray.any { it.contains("maybe") }) return

            val zone = when {
                categoryStr.contains("command") || categoriesArray.any { it.contains("command") } -> DeckZone.COMMANDER
                categoryStr.contains("side") || categoriesArray.any { it.contains("side") } -> DeckZone.SIDEBOARD
                else -> defaultZone
            }

            val cleaned = cleanCardName(rawName)
            if (cleaned.isNotEmpty()) {
                entries.add(RawDeckEntry(quantity = qty, cardName = cleaned, zone = zone))
            }
        }

        fun extractFromBoardElement(boardElement: JsonElement?, zone: DeckZone) {
            when (boardElement) {
                is JsonArray -> {
                    for (item in boardElement) {
                        if (item is JsonObject) {
                            extractFromEntryObject(item, zone)
                        }
                    }
                }
                is JsonObject -> {
                    // Moxfield style: { "Card Name": { "quantity": 1, "card": { "name": "Card Name" } } }
                    val cardsSubElement = boardElement["cards"]
                    if (cardsSubElement != null && cardsSubElement is JsonObject) {
                        extractFromBoardElement(cardsSubElement, zone)
                        return
                    }
                    for ((key, value) in boardElement) {
                        if (value is JsonObject) {
                            val hasNameInside = value.containsKey("name") || value.containsKey("card")
                            if (hasNameInside) {
                                extractFromEntryObject(value, zone)
                            } else {
                                val qty = (value["quantity"] ?: value["count"])?.jsonPrimitive?.intOrNull ?: 1
                                val cleaned = cleanCardName(key)
                                if (cleaned.isNotEmpty()) {
                                    entries.add(RawDeckEntry(quantity = qty, cardName = cleaned, zone = zone))
                                }
                            }
                        } else {
                            val qty = runCatching { value.jsonPrimitive.intOrNull }.getOrNull()
                            if (qty != null && qty > 0) {
                                val cleaned = cleanCardName(key)
                                if (cleaned.isNotEmpty()) {
                                    entries.add(RawDeckEntry(quantity = qty, cardName = cleaned, zone = zone))
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }
        }

        when (element) {
            is JsonArray -> {
                extractFromBoardElement(element, DeckZone.MAIN)
            }
            is JsonObject -> {
                deckName = (element["name"] ?: element["title"] ?: element["deckName"])
                    ?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }

                val boardsObj = element["boards"] as? JsonObject
                if (boardsObj != null) {
                    extractFromBoardElement(boardsObj["commanders"] ?: boardsObj["commander"], DeckZone.COMMANDER)
                    extractFromBoardElement(boardsObj["mainboard"] ?: boardsObj["main"], DeckZone.MAIN)
                    extractFromBoardElement(boardsObj["sideboard"] ?: boardsObj["side"], DeckZone.SIDEBOARD)
                }

                extractFromBoardElement(element["commanders"] ?: element["commander"], DeckZone.COMMANDER)
                extractFromBoardElement(
                    element["mainboard"] ?: element["main"] ?: element["deck"] ?: element["cards"],
                    DeckZone.MAIN
                )
                extractFromBoardElement(element["sideboard"] ?: element["side"], DeckZone.SIDEBOARD)

                val entriesObj = element["entries"] as? JsonObject
                if (entriesObj != null) {
                    extractFromBoardElement(entriesObj["commanders"] ?: entriesObj["commander"], DeckZone.COMMANDER)
                    extractFromBoardElement(entriesObj["mainboard"] ?: entriesObj["main"] ?: entriesObj["nonlands"], DeckZone.MAIN)
                    extractFromBoardElement(entriesObj["lands"], DeckZone.MAIN)
                    extractFromBoardElement(entriesObj["sideboard"], DeckZone.SIDEBOARD)
                }
            }
            else -> Unit
        }

        return deckName to mergeDuplicateEntries(entries)
    }

    /**
     * Parses CSV deck exports (ManaBox, Archidekt, Deckbox, DragonShield, etc.).
     */
    internal fun parseCsvDeckEntries(csvContent: String): Pair<String?, List<RawDeckEntry>> {
        val lines = csvContent.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty()) return null to emptyList()

        val headers = splitCsvLine(lines.first()).map { it.trim().lowercase() }
        val nameIdx = headers.indexOfFirst { it == "name" || it == "card name" || it == "card" }
        val qtyIdx = headers.indexOfFirst {
            it == "quantity" || it == "count" || it == "qty" || it == "amount" || it == "number"
        }
        val zoneIdx = headers.indexOfFirst {
            it == "zone" || it == "section" || it == "board" || it == "category" || it == "commander"
        }

        if (nameIdx < 0 || qtyIdx < 0) return null to emptyList()

        val entries = mutableListOf<RawDeckEntry>()
        for (line in lines.drop(1)) {
            val cols = splitCsvLine(line)
            if (nameIdx >= cols.size || qtyIdx >= cols.size) continue
            val rawName = cols[nameIdx].trim()
            val qty = cols[qtyIdx].trim().toIntOrNull()?.coerceAtLeast(1) ?: 1
            val zoneRaw = if (zoneIdx in cols.indices) cols[zoneIdx].trim().lowercase() else ""

            if (zoneRaw.contains("maybe")) continue

            val zone = when {
                zoneRaw == "true" || zoneRaw.contains("command") -> DeckZone.COMMANDER
                zoneRaw.contains("side") -> DeckZone.SIDEBOARD
                else -> DeckZone.MAIN
            }

            val cleaned = cleanCardName(rawName)
            if (cleaned.isNotEmpty()) {
                entries.add(RawDeckEntry(quantity = qty, cardName = cleaned, zone = zone))
            }
        }

        return null to mergeDuplicateEntries(entries)
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }

    private suspend fun resolveEntries(
        deckName: String?,
        detectedFormat: DeckFormat,
        entries: List<RawDeckEntry>
    ): DeckParseResult {
        val resolved = mutableListOf<ResolvedDeckCard>()
        val unrecognized = mutableListOf<UnrecognizedDeckCard>()
        val lookupCache = mutableMapOf<String, OracleCard?>()

        for (entry in entries) {
            val cacheKey = entry.cardName.lowercase()
            val oracleCard = if (lookupCache.containsKey(cacheKey)) {
                lookupCache[cacheKey]
            } else {
                lookupOracleCardSmart(entry.cardName).also { lookupCache[cacheKey] = it }
            }

            if (oracleCard != null) {
                val customizedCard = if (!entry.customImageUri.isNullOrBlank()) {
                    oracleCard.copy(
                        imageUriNormal = entry.customImageUri,
                        backImageUri = entry.customBackImageUri ?: oracleCard.backImageUri
                    )
                } else {
                    oracleCard
                }
                resolved.add(
                    ResolvedDeckCard(
                        card = customizedCard,
                        quantity = entry.quantity,
                        zone = entry.zone,
                        setCode = entry.setCode,
                        collectorNumber = entry.collectorNumber,
                        setName = entry.setName,
                        customImageUri = entry.customImageUri,
                        customBackImageUri = entry.customBackImageUri
                    )
                )
            } else {
                unrecognized.add(
                    UnrecognizedDeckCard(
                        name = entry.cardName,
                        quantity = entry.quantity,
                        zone = entry.zone
                    )
                )
            }
        }

        return DeckParseResult(
            deckName = deckName,
            detectedFormat = detectedFormat,
            resolvedCards = resolved,
            unrecognizedCards = unrecognized
        )
    }

    private suspend fun lookupOracleCardSmart(rawName: String): OracleCard? {
        cardDao.findCardByName(rawName)?.let { return it }
        if (rawName.contains("/")) {
            val frontFace = rawName.substringBefore("/").trim()
            if (frontFace.isNotEmpty()) {
                cardDao.findCardByName(frontFace)?.let { return it }
            }
        }
        return null
    }

    internal fun extractInlineSetAndCollector(rawName: String): Pair<String?, String?> {
        val working = rawName
            .replace(ARCHIDEKT_CARET_TAG_REGEX, "")
            .replace(INLINE_COMMANDER_TAG_REGEX, "")
            .replace(FOIL_TAG_REGEX, "")
            .replace(TRAILING_HASHTAG_CATEGORY_REGEX, "")
            .trim()
        ARENA_SET_COLLECTOR_CAPTURE_REGEX.find(working)?.let { m ->
            val setCode = m.groupValues[1].trim().uppercase().takeIf { it.isNotEmpty() }
            val collNum = m.groupValues[2].trim().takeIf { it.isNotEmpty() }
            if (setCode != null) return setCode to collNum
        }
        TRAILING_SET_CAPTURE_REGEX.find(working)?.let { m ->
            val token = m.groupValues[1].trim()
            if (token.contains(":")) {
                val setCode = token.substringBefore(":").trim().uppercase().takeIf { it.isNotEmpty() }
                val collNum = token.substringAfter(":").trim().takeIf { it.isNotEmpty() }
                if (setCode != null) return setCode to collNum
            } else {
                return token.uppercase().takeIf { it.isNotEmpty() } to null
            }
        }
        return null to null
    }

    internal fun cleanCardName(rawName: String): String {
        var working = rawName.trim()
        // Strip leading MWS set code like "[LEA] Lightning Bolt" or "(LEA) Lightning Bolt"
        working = working.replace(LEADING_SET_PREFIX_REGEX, "")
        // Strip Archidekt ^Have,#37d67a^ color/category tags
        working = working.replace(ARCHIDEKT_CARET_TAG_REGEX, "")
        // Strip inline commander/foil tags like *CMDR*, *F*, *E*, [Commander{top}]
        working = working.replace(INLINE_COMMANDER_TAG_REGEX, "")
        working = working.replace(FOIL_TAG_REGEX, "")
        // Strip trailing #category tags (e.g. "#Ramp #Draw")
        working = working.replace(TRAILING_HASHTAG_CATEGORY_REGEX, "")
        // Strip trailing MTG Arena / Moxfield set & collector suffixes like "(LTR) 246" or "[LTR:246]" or "(LTR)"
        working = working.replace(ARENA_SET_COLLECTOR_SUFFIX_REGEX, "")
        working = working.replace(TRAILING_SET_PARENS_OR_BRACKETS_REGEX, "")
        // Normalize single slash DFC names like "Delver of Secrets / Insectile Aberration" to " // "
        if (working.contains(" / ") && !working.contains("//")) {
            working = working.replace(" / ", " // ")
        }
        return working.trim()
    }

    private fun mergeDuplicateEntries(entries: List<RawDeckEntry>): List<RawDeckEntry> {
        val merged = linkedMapOf<Pair<DeckZone, String>, RawDeckEntry>()
        for (entry in entries) {
            val key = entry.zone to entry.cardName.lowercase()
            val existing = merged[key]
            if (existing == null) {
                merged[key] = entry
            } else {
                merged[key] = existing.copy(
                    quantity = existing.quantity + entry.quantity,
                    setCode = entry.setCode ?: existing.setCode,
                    collectorNumber = entry.collectorNumber ?: existing.collectorNumber,
                    setName = entry.setName ?: existing.setName,
                    customImageUri = entry.customImageUri ?: existing.customImageUri,
                    customBackImageUri = entry.customBackImageUri ?: existing.customBackImageUri
                )
            }
        }
        return merged.values.toList()
    }

    companion object {
        // Matches e.g. "1 Sol Ring", "4x Lightning Bolt", "2X Counterspell"
        private val PLAINTEXT_CARD_LINE_REGEX = Regex("""^(\d+)\s*[xX]?\s+(.+)$""")

        // Matches leading MWS set code prefix like "[LEA] " or "[2XM:190] "
        private val MWDECK_BRACKET_SET_REGEX = Regex("""^\d+\s*[xX]?\s+\[[A-Za-z0-9:_-]{2,10}\]\s+""")
        private val LEADING_SET_PREFIX_REGEX = Regex("""^\[[A-Za-z0-9:_-]{2,10}\]\s+""")

        // Matches Archidekt caret tags like "^Have,#37d67a^"
        private val ARCHIDEKT_CARET_TAG_REGEX = Regex("""\s*\^[^^]+\^""")

        // Matches inline commander markers like "*CMDR*" or "[Commander{top}]"
        private val INLINE_COMMANDER_TAG_REGEX = Regex(
            """\s*(\*CMDR\*|\[Commander[^\]]*\]|\(Commander\))""",
            RegexOption.IGNORE_CASE
        )

        // Matches foil/etched markers like "*F*", "*E*", "(F)", "(FE)"
        private val FOIL_TAG_REGEX = Regex("""\s*(\*[FE]\*|\([FE]{1,2}\))""", RegexOption.IGNORE_CASE)

        // Matches trailing hashtag tags like "#Ramp #Removal"
        private val TRAILING_HASHTAG_CATEGORY_REGEX = Regex("""(\s+#[A-Za-z0-9_-]+)+$""")

        // Matches MTG Arena / Moxfield suffix like " (LTR) 246" or " (PLST) C16-43"
        private val ARENA_SET_COLLECTOR_SUFFIX_REGEX = Regex(
            """\s+[\(\[][A-Za-z0-9:_-]{2,8}[\)\]]\s+[A-Za-z0-9★†-]+$"""
        )
        private val ARENA_SET_COLLECTOR_CAPTURE_REGEX = Regex(
            """\s+[\(\[]([A-Za-z0-9_-]{2,8})[\)\]]\s+([A-Za-z0-9★†-]+)$"""
        )

        // Matches trailing set code in parens/brackets like " (CMM)" or " [CMM:472]" or " <246>"
        private val TRAILING_SET_PARENS_OR_BRACKETS_REGEX = Regex(
            """(\s+[\(\[<][A-Za-z0-9:_-]{2,10}[\)\]>])+$"""
        )
        private val TRAILING_SET_CAPTURE_REGEX = Regex(
            """\s+[\(\[]([A-Za-z0-9:_-]{2,10})[\)\]]$"""
        )
    }
}
