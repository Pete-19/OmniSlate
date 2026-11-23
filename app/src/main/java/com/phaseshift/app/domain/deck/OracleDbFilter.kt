package com.phaseshift.app.domain.deck

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.phaseshift.app.data.local.OracleCard

enum class MtgColor(val symbol: String, val displayName: String) {
    WHITE("W", "White"),
    BLUE("U", "Blue"),
    BLACK("B", "Black"),
    RED("R", "Red"),
    GREEN("G", "Green")
}

enum class ColorFilterMode(val label: String, val description: String) {
    ANY_SELECTED("Includes Any", "Cards with at least one selected color"),
    INCLUDE_ALL("Includes All", "Cards containing every selected color"),
    EXACT("Exact Colors", "Cards with exactly the selected colors"),
    COMMANDER_IDENTITY("Cmdr Identity", "Color identity fits within selected colors")
}

enum class CardSortOption(val label: String) {
    NAME_ASC("Name (A–Z)"),
    NAME_DESC("Name (Z–A)"),
    MV_ASC("Mana Value (Low → High)"),
    MV_DESC("Mana Value (High → Low)"),
    POWER_DESC("Power (High → Low)")
}

data class CardSearchFilter(
    val nameQuery: String = "",
    val oracleTextQuery: String = "",
    val typeQuery: String = "",
    val selectedCardTypes: Set<String> = emptySet(),
    val selectedColors: Set<MtgColor> = emptySet(),
    val includeColorless: Boolean = false,
    val multicolorOnly: Boolean = false,
    val colorMode: ColorFilterMode = ColorFilterMode.ANY_SELECTED,
    val minCmc: Double? = null,
    val maxCmc: Double? = null,
    val exactCmc: Int? = null,
    val powerFilter: String = "",
    val toughnessFilter: String = "",
    val legendaryOnly: Boolean = false,
    val hasLinkedTokensOnly: Boolean = false,
    val sortOption: CardSortOption = CardSortOption.NAME_ASC
) {
    val activeFilterCount: Int
        get() {
            var count = 0
            if (oracleTextQuery.isNotBlank()) count++
            if (typeQuery.isNotBlank()) count++
            count += selectedCardTypes.size
            if (selectedColors.isNotEmpty()) count++
            if (includeColorless) count++
            if (multicolorOnly) count++
            if (minCmc != null || maxCmc != null || exactCmc != null) count++
            if (powerFilter.isNotBlank()) count++
            if (toughnessFilter.isNotBlank()) count++
            if (legendaryOnly) count++
            if (hasLinkedTokensOnly) count++
            return count
        }

    val isDefault: Boolean
        get() = nameQuery.isBlank() && activeFilterCount == 0 && sortOption == CardSortOption.NAME_ASC
}

object OracleSqlQueryBuilder {

    val STANDARD_CARD_TYPES = listOf(
        "Creature",
        "Instant",
        "Sorcery",
        "Artifact",
        "Enchantment",
        "Planeswalker",
        "Land",
        "Battle"
    )

    fun buildFilteredSearchQuery(
        filter: CardSearchFilter,
        limit: Int = 120,
        offset: Int = 0
    ): SupportSQLiteQuery {
        val (whereSql, args) = buildWhereClause(filter)
        val trimmedName = filter.nameQuery.trim()

        val orderBySql = when (filter.sortOption) {
            CardSortOption.NAME_ASC -> {
                if (trimmedName.isNotEmpty()) {
                    """
                    CASE
                        WHEN LOWER(name) = LOWER(?) THEN 0
                        WHEN LOWER(name) LIKE LOWER(?) || '%' THEN 1
                        ELSE 2
                    END,
                    name ASC
                    """.trimIndent()
                } else {
                    "name ASC"
                }
            }
            CardSortOption.NAME_DESC -> "name DESC"
            CardSortOption.MV_ASC -> "cmc ASC, name ASC"
            CardSortOption.MV_DESC -> "cmc DESC, name ASC"
            CardSortOption.POWER_DESC -> "CAST(COALESCE(power, '-1') AS REAL) DESC, name ASC"
        }

        val finalArgs = ArrayList<Any>(args.size + 4)
        finalArgs.addAll(args)
        if (filter.sortOption == CardSortOption.NAME_ASC && trimmedName.isNotEmpty()) {
            finalArgs.add(trimmedName)
            finalArgs.add(trimmedName)
        }
        finalArgs.add(limit)
        finalArgs.add(offset)

        val sql = """
            SELECT * FROM oracle_cards
            $whereSql
            ORDER BY $orderBySql
            LIMIT ? OFFSET ?
        """.trimIndent()

        return SimpleSQLiteQuery(sql, finalArgs.toTypedArray())
    }

    fun buildFilteredCountQuery(filter: CardSearchFilter): SupportSQLiteQuery {
        val (whereSql, args) = buildWhereClause(filter)
        val sql = "SELECT COUNT(*) FROM oracle_cards $whereSql"
        return SimpleSQLiteQuery(sql, args.toTypedArray())
    }

    private fun buildWhereClause(filter: CardSearchFilter): Pair<String, List<Any>> {
        val clauses = mutableListOf<String>()
        val args = mutableListOf<Any>()

        // Exclude pure art series or reversible duplicates if desired? Keep all Oracle cards searchable like Cockatrice!

        // 1. Card Name query (tokens must all appear in name)
        val nameTokens = filter.nameQuery.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        for (token in nameTokens) {
            clauses.add("name LIKE '%' || ? || '%' COLLATE NOCASE")
            args.add(token)
        }

        // 2. Rules / Oracle Text query (all tokens / phrases)
        val textTokens = filter.oracleTextQuery.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        for (token in textTokens) {
            clauses.add("COALESCE(oracleText, '') LIKE '%' || ? || '%' COLLATE NOCASE")
            args.add(token)
        }

        // 3. Freeform Type / Subtype query (e.g. "Phyrexian Angel", "Equipment", "Aura")
        val typeTokens = filter.typeQuery.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        for (token in typeTokens) {
            clauses.add("typeLine LIKE '%' || ? || '%' COLLATE NOCASE")
            args.add(token)
        }

        // 4. Selected card type pills (OR across chosen card types, e.g. Instant OR Sorcery, or Creature)
        if (filter.selectedCardTypes.isNotEmpty()) {
            val typeOrParts = filter.selectedCardTypes.map {
                args.add(it)
                "typeLine LIKE '%' || ? || '%' COLLATE NOCASE"
            }
            clauses.add("(" + typeOrParts.joinToString(" OR ") + ")")
        }

        // 5. Legendary toggle
        if (filter.legendaryOnly) {
            clauses.add("typeLine LIKE '%Legendary%' COLLATE NOCASE")
        }

        // 6. Linked tokens toggle
        if (filter.hasLinkedTokensOnly) {
            clauses.add("allPartsJson IS NOT NULL AND LENGTH(allPartsJson) > 2")
        }

        // 7. Color & Color Identity filtering (Cockatrice-style)
        val selected = filter.selectedColors
        if (filter.includeColorless && selected.isEmpty()) {
            // Strictly colorless: manaCost has none of W, U, B, R, G
            MtgColor.entries.forEach { c ->
                clauses.add("COALESCE(manaCost, '') NOT LIKE '%{' || ? || '%' COLLATE NOCASE")
                args.add(c.symbol)
            }
        } else if (selected.isNotEmpty()) {
            val unselected = MtgColor.entries.filter { it !in selected }
            when (filter.colorMode) {
                ColorFilterMode.ANY_SELECTED -> {
                    val parts = mutableListOf<String>()
                    selected.forEach { c ->
                        parts.add("COALESCE(manaCost, '') LIKE '%{' || ? || '%' COLLATE NOCASE")
                        args.add(c.symbol)
                    }
                    if (filter.includeColorless) {
                        val colorlessExpr = MtgColor.entries.joinToString(" AND ") { c ->
                            args.add(c.symbol)
                            "COALESCE(manaCost, '') NOT LIKE '%{' || ? || '%' COLLATE NOCASE"
                        }
                        parts.add("($colorlessExpr)")
                    }
                    clauses.add("(" + parts.joinToString(" OR ") + ")")
                }
                ColorFilterMode.INCLUDE_ALL -> {
                    selected.forEach { c ->
                        clauses.add("COALESCE(manaCost, '') LIKE '%{' || ? || '%' COLLATE NOCASE")
                        args.add(c.symbol)
                    }
                }
                ColorFilterMode.EXACT -> {
                    selected.forEach { c ->
                        clauses.add("COALESCE(manaCost, '') LIKE '%{' || ? || '%' COLLATE NOCASE")
                        args.add(c.symbol)
                    }
                    unselected.forEach { c ->
                        clauses.add("COALESCE(manaCost, '') NOT LIKE '%{' || ? || '%' COLLATE NOCASE")
                        args.add(c.symbol)
                    }
                }
                ColorFilterMode.COMMANDER_IDENTITY -> {
                    // Commander Color Identity: neither manaCost nor oracleText may contain unselected mana symbols
                    unselected.forEach { c ->
                        clauses.add("COALESCE(manaCost, '') NOT LIKE '%{' || ? || '%' COLLATE NOCASE")
                        args.add(c.symbol)
                        clauses.add("COALESCE(oracleText, '') NOT LIKE '%{' || ? || '%' COLLATE NOCASE")
                        args.add(c.symbol)
                    }
                }
            }
        }

        // 8. Multicolor Only toggle (at least 2 distinct WUBRG colors in manaCost)
        if (filter.multicolorOnly) {
            val colorIndicators = MtgColor.entries.joinToString(" + ") { c ->
                "(CASE WHEN COALESCE(manaCost, '') LIKE '%{${c.symbol}%' THEN 1 ELSE 0 END)"
            }
            clauses.add("($colorIndicators) >= 2")
        }

        // 9. Mana Value (CMC) filter
        if (filter.exactCmc != null) {
            if (filter.exactCmc >= 7) {
                clauses.add("cmc >= ?")
                args.add(7.0)
            } else {
                clauses.add("cmc = ?")
                args.add(filter.exactCmc.toDouble())
            }
        } else {
            if (filter.minCmc != null) {
                clauses.add("cmc >= ?")
                args.add(filter.minCmc)
            }
            if (filter.maxCmc != null) {
                clauses.add("cmc <= ?")
                args.add(filter.maxCmc)
            }
        }

        // 10. Power & Toughness filter (supports exact like "4", "*", or comparisons like ">=4", "<=2")
        appendStatFilter(column = "power", rawExpr = filter.powerFilter, clauses = clauses, args = args)
        appendStatFilter(column = "toughness", rawExpr = filter.toughnessFilter, clauses = clauses, args = args)

        val whereSql = if (clauses.isEmpty()) {
            ""
        } else {
            "WHERE " + clauses.joinToString(" AND ")
        }
        return whereSql to args
    }

    private fun appendStatFilter(
        column: String,
        rawExpr: String,
        clauses: MutableList<String>,
        args: MutableList<Any>
    ) {
        val trimmed = rawExpr.trim()
        if (trimmed.isEmpty()) return

        val opMatch = Regex("""^(>=|<=|>|<|=)\s*(-?\d+(?:\.\d+)?)$""").find(trimmed)
        if (opMatch != null) {
            val op = opMatch.groupValues[1]
            val num = opMatch.groupValues[2].toDoubleOrNull() ?: return
            clauses.add("$column IS NOT NULL AND $column GLOB '[0-9-]*' AND CAST($column AS REAL) $op ?")
            args.add(num)
        } else {
            clauses.add("LOWER(COALESCE($column, '')) = LOWER(?)")
            args.add(trimmed)
        }
    }
}

/**
 * Editable entry inside the Deck Builder / Editor.
 */
data class DeckEditorEntry(
    val name: String,
    val quantity: Int,
    val zone: DeckZone,
    val card: OracleCard? = null,
    val setCode: String? = null,
    val collectorNumber: String? = null,
    val setName: String? = null,
    val customImageUri: String? = null,
    val customBackImageUri: String? = null
) {
    val key: String
        get() = "${zone.name}:${name.lowercase()}"

    val versionBadgeLabel: String?
        get() {
            val code = setCode?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: return null
            val num = collectorNumber?.trim()?.takeIf { it.isNotEmpty() }
            return if (num != null) "$code #$num" else code
        }

    val typeCategory: String
        get() {
            if (zone == DeckZone.COMMANDER) return "Commander"
            if (zone == DeckZone.SIDEBOARD) return "Sideboard"
            val tl = card?.typeLine.orEmpty()
            return when {
                tl.contains("Creature", ignoreCase = true) -> "Creatures"
                tl.contains("Planeswalker", ignoreCase = true) -> "Planeswalkers"
                tl.contains("Instant", ignoreCase = true) || tl.contains("Sorcery", ignoreCase = true) -> "Instants & Sorceries"
                tl.contains("Artifact", ignoreCase = true) -> "Artifacts"
                tl.contains("Enchantment", ignoreCase = true) -> "Enchantments"
                tl.contains("Battle", ignoreCase = true) -> "Battles"
                tl.contains("Land", ignoreCase = true) -> "Lands"
                else -> "Other Spells"
            }
        }
}

object DeckSerializer {

    private fun formatPlaintextCardLine(entry: DeckEditorEntry): String {
        val code = entry.setCode?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        val num = entry.collectorNumber?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            code != null && num != null -> "${entry.quantity} ${entry.name} ($code) $num"
            code != null -> "${entry.quantity} ${entry.name} ($code)"
            else -> "${entry.quantity} ${entry.name}"
        }
    }

    fun toPlaintext(
        deckName: String,
        entries: List<DeckEditorEntry>
    ): String {
        val sb = StringBuilder()
        val cleanName = deckName.trim().ifEmpty { "Custom Deck" }
        sb.appendLine("About")
        sb.appendLine("Name $cleanName")
        sb.appendLine()

        val commanders = entries.filter { it.zone == DeckZone.COMMANDER && it.quantity > 0 }
        val mainboard = entries.filter { it.zone == DeckZone.MAIN && it.quantity > 0 }
        val sideboard = entries.filter { it.zone == DeckZone.SIDEBOARD && it.quantity > 0 }

        if (commanders.isNotEmpty()) {
            sb.appendLine("Commander")
            commanders.forEach { entry ->
                sb.appendLine(formatPlaintextCardLine(entry))
            }
            sb.appendLine()
        }

        sb.appendLine("Deck")
        mainboard.forEach { entry ->
            sb.appendLine(formatPlaintextCardLine(entry))
        }

        if (sideboard.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Sideboard")
            sideboard.forEach { entry ->
                sb.appendLine(formatPlaintextCardLine(entry))
            }
        }

        val customPrintings = entries
            .filter {
                it.quantity > 0 &&
                    (!it.customImageUri.isNullOrBlank() || !it.setCode.isNullOrBlank() || !it.setName.isNullOrBlank())
            }
            .distinctBy { it.name.lowercase() }

        if (customPrintings.isNotEmpty()) {
            sb.appendLine()
            customPrintings.forEach { entry ->
                val safeName = entry.name.replace("|", "/")
                val safeCode = entry.setCode?.replace("|", "/").orEmpty()
                val safeColl = entry.collectorNumber?.replace("|", "/").orEmpty()
                val safeSetName = entry.setName?.replace("|", "/").orEmpty()
                val safeImg = (entry.customImageUri ?: entry.card?.imageUriNormal)?.replace("|", "").orEmpty()
                val safeBack = (entry.customBackImageUri ?: entry.card?.backImageUri)?.replace("|", "").orEmpty()
                sb.appendLine("# @PRINTING: $safeName|$safeCode|$safeColl|$safeSetName|$safeImg|$safeBack")
            }
        }

        return sb.toString().trim()
    }

    fun toCockatriceXml(
        deckName: String,
        entries: List<DeckEditorEntry>
    ): String {
        fun esc(text: String): String = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        fun formatXmlCardTag(entry: DeckEditorEntry): String {
            val extraAttrs = buildString {
                if (!entry.setCode.isNullOrBlank()) append(""" set="${esc(entry.setCode)}"""")
                if (!entry.collectorNumber.isNullOrBlank()) append(""" collector="${esc(entry.collectorNumber)}"""")
                if (!entry.setName.isNullOrBlank()) append(""" setname="${esc(entry.setName)}"""")
                val img = entry.customImageUri
                if (!img.isNullOrBlank()) append(""" picURL="${esc(img)}"""")
                val backImg = entry.customBackImageUri
                if (!backImg.isNullOrBlank()) append(""" backPicURL="${esc(backImg)}"""")
            }
            return """        <card number="${entry.quantity}" name="${esc(entry.name)}"$extraAttrs/>"""
        }

        val cleanName = deckName.trim().ifEmpty { "Custom Deck" }
        val commanders = entries.filter { it.zone == DeckZone.COMMANDER && it.quantity > 0 }
        val mainboard = entries.filter { it.zone == DeckZone.MAIN && it.quantity > 0 }
        val sideboard = entries.filter { it.zone == DeckZone.SIDEBOARD && it.quantity > 0 }

        return buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<cockatrice_deck version="1">""")
            appendLine("""    <deckname>${esc(cleanName)}</deckname>""")
            if (commanders.isNotEmpty()) {
                appendLine("""    <zone name="commander">""")
                commanders.forEach {
                    appendLine(formatXmlCardTag(it))
                }
                appendLine("""    </zone>""")
            }
            appendLine("""    <zone name="main">""")
            mainboard.forEach {
                appendLine(formatXmlCardTag(it))
            }
            appendLine("""    </zone>""")
            if (sideboard.isNotEmpty()) {
                appendLine("""    <zone name="sideboard">""")
                sideboard.forEach {
                    appendLine(formatXmlCardTag(it))
                }
                appendLine("""    </zone>""")
            }
            append("""</cockatrice_deck>""")
        }
    }

    fun fromParseResult(result: DeckParseResult): List<DeckEditorEntry> {
        val list = mutableListOf<DeckEditorEntry>()
        result.resolvedCards.forEach { resolved ->
            list.add(
                DeckEditorEntry(
                    name = resolved.card.name,
                    quantity = resolved.quantity,
                    zone = resolved.zone,
                    card = resolved.card,
                    setCode = resolved.setCode,
                    collectorNumber = resolved.collectorNumber,
                    setName = resolved.setName,
                    customImageUri = resolved.customImageUri,
                    customBackImageUri = resolved.customBackImageUri
                )
            )
        }
        result.unrecognizedCards.forEach { unknown ->
            list.add(
                DeckEditorEntry(
                    name = unknown.name,
                    quantity = unknown.quantity,
                    zone = unknown.zone,
                    card = null
                )
            )
        }
        return list
    }
}
