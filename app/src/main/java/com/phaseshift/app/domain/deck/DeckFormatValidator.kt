package com.phaseshift.app.domain.deck

import com.phaseshift.app.data.local.OracleCard
import com.phaseshift.app.ui.parseManaSymbols

enum class PlayFormat(
    val displayName: String,
    val shortLabel: String,
    val defaultStartingLife: Int,
    val isCommanderStyle: Boolean
) {
    COMMANDER("Commander (EDH)", "Commander", 40, true),
    STANDARD("Standard (60)", "Standard", 20, false),
    MODERN("Modern (60)", "Modern", 20, false),
    PIONEER("Pioneer (60)", "Pioneer", 20, false),
    PAUPER("Pauper (60)", "Pauper", 20, false),
    LEGACY("Legacy / Vintage", "Legacy", 20, false),
    BRAWL("Brawl (60)", "Brawl", 25, true),
    CASUAL("Casual / Freeform", "Casual", 40, false);

    companion object {
        fun fromStoredName(name: String?): PlayFormat {
            if (name.isNullOrBlank()) return COMMANDER
            return entries.firstOrNull {
                it.name.equals(name, ignoreCase = true) ||
                    it.displayName.equals(name, ignoreCase = true) ||
                    it.shortLabel.equals(name, ignoreCase = true)
            } ?: COMMANDER
        }

        fun resolve(
            formatLabel: String?,
            entries: List<DeckEditorEntry>,
            defaultFallback: PlayFormat = COMMANDER
        ): PlayFormat {
            val clean = formatLabel?.trim().orEmpty()
            if (clean.isNotEmpty()) {
                val direct = PlayFormat.entries.firstOrNull {
                    it.displayName.equals(clean, ignoreCase = true) ||
                        it.shortLabel.equals(clean, ignoreCase = true) ||
                        it.name.equals(clean, ignoreCase = true)
                }
                if (direct != null) return direct
                if (clean.contains("commander", ignoreCase = true) || clean.contains("edh", ignoreCase = true)) {
                    return COMMANDER
                }
                if (clean.contains("brawl", ignoreCase = true)) return BRAWL
                if (clean.contains("standard", ignoreCase = true)) return STANDARD
                if (clean.contains("modern", ignoreCase = true)) return MODERN
                if (clean.contains("pioneer", ignoreCase = true)) return PIONEER
                if (clean.contains("pauper", ignoreCase = true)) return PAUPER
                if (clean.contains("legacy", ignoreCase = true) || clean.contains("vintage", ignoreCase = true)) {
                    return LEGACY
                }
                if (clean.contains("casual", ignoreCase = true) || clean.contains("freeform", ignoreCase = true)) {
                    return CASUAL
                }
            }
            // Infer from deck composition when stored label is only a file-import format (e.g. "Plaintext")
            val hasCommander = entries.any { it.zone == DeckZone.COMMANDER }
            val playableCount = entries.filter { it.zone != DeckZone.SIDEBOARD }.sumOf { it.quantity }
            return when {
                hasCommander && playableCount in 55..65 -> BRAWL
                hasCommander || playableCount >= 95 -> COMMANDER
                playableCount in 40..75 && !hasCommander -> {
                    if (defaultFallback.isCommanderStyle) STANDARD else defaultFallback
                }
                else -> defaultFallback
            }
        }
    }
}

enum class ValidationSeverity {
    ERROR,
    WARNING
}

data class DeckValidationIssue(
    val severity: ValidationSeverity,
    val title: String,
    val detail: String,
    val offendingCardNames: Set<String> = emptySet()
)

data class DeckValidationReport(
    val format: PlayFormat,
    val issues: List<DeckValidationIssue>
) {
    val errorCount: Int get() = issues.count { it.severity == ValidationSeverity.ERROR }
    val warningCount: Int get() = issues.count { it.severity == ValidationSeverity.WARNING }
    val isLegal: Boolean get() = errorCount == 0
    val offendingCardNames: Set<String> = issues
        .filter { it.severity == ValidationSeverity.ERROR }
        .flatMap { it.offendingCardNames }
        .map { it.lowercase() }
        .toSet()
}

object PlayFormatValidator {

    private val WUBRG = setOf("W", "U", "B", "R", "G")
    private val REMINDER_TEXT_REGEX = Regex("""\([^)]*\)""")
    private val BRACED_SYMBOL_REGEX = Regex("""\{([^}]+)\}""")

    /**
     * Known zero-mana / color-indicator cards whose color identity is not represented in manaCost or oracle text.
     */
    private val COLOR_INDICATOR_OVERRIDES: Map<String, Set<String>> = mapOf(
        "rograkh, son of rohgahh" to setOf("R"),
        "dryad arbor" to setOf("G"),
        "kobolds of kher keep" to setOf("R"),
        "crimson kobolds" to setOf("R"),
        "crookshank kobolds" to setOf("R"),
        "pact of negation" to setOf("U"),
        "summoner's pact" to setOf("G"),
        "slaughter pact" to setOf("B"),
        "pact of the titan" to setOf("R"),
        "intervention pact" to setOf("W"),
        "ancestral vision" to setOf("U"),
        "wheel of fate" to setOf("R"),
        "living end" to setOf("B"),
        "hypergenesis" to setOf("G"),
        "restore balance" to setOf("W"),
        "inevitable betrayal" to setOf("U"),
        "profane tutor" to setOf("B"),
        "crashing footfalls" to setOf("G"),
        "glimpse of tomorrow" to setOf("R"),
        "evermind" to setOf("U"),
        "transguild courier" to setOf("W", "U", "B", "R", "G"),
        "sphinx of the guildpact" to setOf("W", "U", "B", "R", "G"),
        "fallaji wayfarer" to setOf("W", "U", "B", "R", "G")
    )

    fun cardColorIdentity(card: OracleCard): Set<String> {
        val colors = mutableSetOf<String>()

        COLOR_INDICATOR_OVERRIDES[card.name.trim().lowercase()]?.let { colors.addAll(it) }

        // 1. Mana cost pips
        parseManaSymbols(card.manaCost).forEach { sym ->
            extractWubrgFromToken(sym, colors)
        }

        // 2. Oracle text mana symbols (strip reminder text in parentheses so Extort {W/B} etc. don't count!)
        val textWithoutReminders = card.oracleText
            ?.replace(REMINDER_TEXT_REGEX, "")
            .orEmpty()
        BRACED_SYMBOL_REGEX.findAll(textWithoutReminders).forEach { match ->
            extractWubrgFromToken(match.groupValues[1], colors)
        }

        // 3. Characteristic-defining "is all colors" / Devoid already handled by mana cost
        if (textWithoutReminders.contains("is all colors", ignoreCase = true)) {
            colors.addAll(WUBRG)
        }

        // 4. Basic land types in type line (e.g. Plains, Breeding Pool — Land — Forest Island)
        val typeLower = card.typeLine.lowercase()
        if (typeLower.contains("land")) {
            if (Regex("""\bplains\b""").containsMatchIn(typeLower)) colors.add("W")
            if (Regex("""\bisland\b""").containsMatchIn(typeLower)) colors.add("U")
            if (Regex("""\bswamp\b""").containsMatchIn(typeLower)) colors.add("B")
            if (Regex("""\bmountain\b""").containsMatchIn(typeLower)) colors.add("R")
            if (Regex("""\bforest\b""").containsMatchIn(typeLower)) colors.add("G")
        }

        return colors
    }

    private fun extractWubrgFromToken(rawToken: String, out: MutableSet<String>) {
        rawToken.uppercase().split("/").forEach { part ->
            if (part in WUBRG) out.add(part)
        }
    }

    fun combinedColorIdentity(entries: List<DeckEditorEntry>): List<String> {
        val colors = mutableSetOf<String>()
        entries.forEach { entry ->
            val card = entry.card ?: return@forEach
            colors.addAll(cardColorIdentity(card))
        }
        return listOf("W", "U", "B", "R", "G").filter { it in colors }
    }

    fun validate(
        entries: List<DeckEditorEntry>,
        format: PlayFormat
    ): DeckValidationReport {
        val activeEntries = entries.filter { it.quantity > 0 }
        if (activeEntries.isEmpty()) {
            return DeckValidationReport(format = format, issues = emptyList())
        }

        val issues = mutableListOf<DeckValidationIssue>()
        val commanders = activeEntries.filter { it.zone == DeckZone.COMMANDER }
        val mainboard = activeEntries.filter { it.zone == DeckZone.MAIN }
        val sideboard = activeEntries.filter { it.zone == DeckZone.SIDEBOARD }

        val commanderCount = commanders.sumOf { it.quantity }
        val mainCount = mainboard.sumOf { it.quantity }
        val sideboardCount = sideboard.sumOf { it.quantity }
        val playableCount = commanderCount + mainCount

        // Check unrecognized cards as a non-blocking warning
        val unrecognized = activeEntries.filter { it.card == null }
        if (unrecognized.isNotEmpty()) {
            val preview = unrecognized.take(3).joinToString(", ") { it.name }
            val extra = if (unrecognized.size > 3) " +${unrecognized.size - 3} more" else ""
            issues.add(
                DeckValidationIssue(
                    severity = ValidationSeverity.WARNING,
                    title = "${unrecognized.size} card(s) not in local Oracle DB",
                    detail = "Sync Oracle DB to check color identity & rules for: $preview$extra"
                )
            )
        }

        if (format == PlayFormat.CASUAL) {
            return DeckValidationReport(format = format, issues = issues)
        }

        if (format.isCommanderStyle) {
            val targetSize = if (format == PlayFormat.BRAWL) 60 else 100

            // 1. Exact deck size check
            if (playableCount != targetSize) {
                val diff = targetSize - playableCount
                val diffLabel = if (diff > 0) "Need $diff more card(s)" else "${-diff} card(s) over limit"
                issues.add(
                    DeckValidationIssue(
                        severity = ValidationSeverity.ERROR,
                        title = "Deck size: $playableCount / $targetSize cards",
                        detail = "${format.shortLabel} requires exactly $targetSize cards (Main + Commander). $diffLabel."
                    )
                )
            }

            // 2. Commander count & Partner / Background pairing validation
            when {
                commanderCount == 0 -> {
                    issues.add(
                        DeckValidationIssue(
                            severity = ValidationSeverity.ERROR,
                            title = "No Commander assigned",
                            detail = "Assign 1 Commander (or 2 valid Partners / Background) using the crown icon on a card."
                        )
                    )
                }
                commanderCount > 2 -> {
                    issues.add(
                        DeckValidationIssue(
                            severity = ValidationSeverity.ERROR,
                            title = "Too many Commanders ($commanderCount)",
                            detail = "${format.shortLabel} allows 1 Commander, or 2 valid Partner / Background commanders.",
                            offendingCardNames = commanders.map { it.name }.toSet()
                        )
                    )
                }
                commanderCount == 2 -> {
                    if (commanders.size == 1 && commanders.first().quantity == 2) {
                        issues.add(
                            DeckValidationIssue(
                                severity = ValidationSeverity.ERROR,
                                title = "Duplicate Commander",
                                detail = "You cannot run 2 copies of ${commanders.first().name} as commanders.",
                                offendingCardNames = setOf(commanders.first().name)
                            )
                        )
                    } else {
                        val c1 = commanders[0].card
                        val c2 = commanders[1].card
                        if (c1 != null && c2 != null && !areValidPartnerPair(c1, c2)) {
                            issues.add(
                                DeckValidationIssue(
                                    severity = ValidationSeverity.WARNING,
                                    title = "Verify 2-Commander Pairing",
                                    detail = "${c1.name} & ${c2.name} don't appear to share Partner, Friends Forever, Doctor's Companion, or Choose a Background."
                                )
                            )
                        }
                    }
                }
                commanderCount == 1 -> {
                    val cmd = commanders.first().card
                    if (cmd != null && !canBeSoloCommander(cmd)) {
                        issues.add(
                            DeckValidationIssue(
                                severity = ValidationSeverity.WARNING,
                                title = "Check Commander eligibility",
                                detail = "${cmd.name} (${cmd.typeLine}) is not a Legendary Creature or Planeswalker with \"can be your commander\"."
                            )
                        )
                    }
                }
            }

            // 3. Singleton copy limit across Main + Commander
            val countsByName = mutableMapOf<String, Pair<Int, DeckEditorEntry>>()
            (commanders + mainboard).forEach { entry ->
                val key = entry.name.trim().lowercase()
                val prev = countsByName[key]
                countsByName[key] = ((prev?.first ?: 0) + entry.quantity) to (prev?.second ?: entry)
            }
            val duplicateEntries = countsByName.values.filter { (qty, entry) ->
                val limit = maxAllowedCopiesForCard(entry.card, defaultLimit = 1)
                qty > limit
            }
            if (duplicateEntries.isNotEmpty()) {
                val names = duplicateEntries.map { it.second.name }.toSet()
                val summary = duplicateEntries.take(4).joinToString(", ") { (qty, e) -> "${e.name} (${qty}x)" }
                val extra = if (duplicateEntries.size > 4) " +${duplicateEntries.size - 4} more" else ""
                issues.add(
                    DeckValidationIssue(
                        severity = ValidationSeverity.ERROR,
                        title = "${duplicateEntries.size} singleton violation(s)",
                        detail = "Only 1 copy of each non-basic card is allowed: $summary$extra",
                        offendingCardNames = names
                    )
                )
            }

            // 4. Color identity check against combined commanders
            val resolvedCommanders = commanders.mapNotNull { it.card }
            if (resolvedCommanders.isNotEmpty()) {
                val allowedColors = resolvedCommanders
                    .flatMap { cardColorIdentity(it) }
                    .toSet()
                val offColorCards = mainboard.mapNotNull { entry ->
                    val card = entry.card ?: return@mapNotNull null
                    val extraColors = cardColorIdentity(card) - allowedColors
                    if (extraColors.isNotEmpty()) entry.name to extraColors else null
                }
                if (offColorCards.isNotEmpty()) {
                    val allowedLabel = if (allowedColors.isEmpty()) {
                        "Colorless"
                    } else {
                        listOf("W", "U", "B", "R", "G").filter { it in allowedColors }.joinToString("")
                    }
                    val preview = offColorCards.take(4).joinToString(", ") { (name, extras) ->
                        "$name (+${extras.joinToString("")})"
                    }
                    val extra = if (offColorCards.size > 4) " +${offColorCards.size - 4} more" else ""
                    issues.add(
                        DeckValidationIssue(
                            severity = ValidationSeverity.ERROR,
                            title = "${offColorCards.size} card(s) outside color identity ($allowedLabel)",
                            detail = "$preview$extra",
                            offendingCardNames = offColorCards.map { it.first }.toSet()
                        )
                    )
                }
            }
        } else {
            // 60-card Constructed formats (Standard, Modern, Pioneer, Pauper, Legacy/Vintage)
            if (mainCount < 60) {
                issues.add(
                    DeckValidationIssue(
                        severity = ValidationSeverity.ERROR,
                        title = "Maindeck size: $mainCount / 60+ cards",
                        detail = "${format.shortLabel} requires at least 60 cards in Maindeck (${60 - mainCount} more needed)."
                    )
                )
            }
            if (sideboardCount > 15) {
                issues.add(
                    DeckValidationIssue(
                        severity = ValidationSeverity.ERROR,
                        title = "Sideboard size: $sideboardCount / 15 max",
                        detail = "Sideboard exceeds 15 cards by ${sideboardCount - 15}."
                    )
                )
            }
            if (commanderCount > 0) {
                issues.add(
                    DeckValidationIssue(
                        severity = ValidationSeverity.WARNING,
                        title = "$commanderCount card(s) in Command Zone",
                        detail = "${format.shortLabel} does not use a Command Zone; move them to Maindeck or switch format to Commander."
                    )
                )
            }

            // Max 4 copies across Main + Sideboard combined
            val combinedCounts = mutableMapOf<String, Pair<Int, DeckEditorEntry>>()
            (mainboard + sideboard).forEach { entry ->
                val key = entry.name.trim().lowercase()
                val prev = combinedCounts[key]
                combinedCounts[key] = ((prev?.first ?: 0) + entry.quantity) to (prev?.second ?: entry)
            }
            val overFour = combinedCounts.values.filter { (qty, entry) ->
                val limit = maxAllowedCopiesForCard(entry.card, defaultLimit = 4)
                qty > limit
            }
            if (overFour.isNotEmpty()) {
                val names = overFour.map { it.second.name }.toSet()
                val summary = overFour.take(4).joinToString(", ") { (qty, e) -> "${e.name} (${qty}x)" }
                val extra = if (overFour.size > 4) " +${overFour.size - 4} more" else ""
                issues.add(
                    DeckValidationIssue(
                        severity = ValidationSeverity.ERROR,
                        title = "${overFour.size} card(s) exceed 4-copy limit",
                        detail = "$summary$extra",
                        offendingCardNames = names
                    )
                )
            }
        }

        return DeckValidationReport(format = format, issues = issues)
    }

    private fun maxAllowedCopiesForCard(card: OracleCard?, defaultLimit: Int): Int {
        if (card == null) return defaultLimit
        val typeLower = card.typeLine.lowercase()
        if (typeLower.contains("basic")) return Int.MAX_VALUE
        val text = card.oracleText?.lowercase().orEmpty()
        if (text.contains("a deck can have any number of cards named")) return Int.MAX_VALUE
        if (text.contains("up to seven cards named")) return 7
        if (text.contains("up to nine cards named")) return 9
        return defaultLimit
    }

    private fun canBeSoloCommander(card: OracleCard): Boolean {
        val type = card.typeLine.lowercase()
        val text = card.oracleText?.lowercase().orEmpty()
        if (type.contains("legendary") && type.contains("creature")) return true
        if (text.contains("can be your commander")) return true
        if (type.contains("legendary") && type.contains("vehicle")) return true
        if (type.contains("legendary") && type.contains("spacecraft")) return true
        return false
    }

    private fun areValidPartnerPair(c1: OracleCard, c2: OracleCard): Boolean {
        val t1 = c1.oracleText?.lowercase().orEmpty()
        val t2 = c2.oracleText?.lowercase().orEmpty()
        val type1 = c1.typeLine.lowercase()
        val type2 = c2.typeLine.lowercase()

        // Partner with <Specific Name>
        if (t1.contains("partner with ${c2.name.lowercase()}") &&
            t2.contains("partner with ${c1.name.lowercase()}")
        ) {
            return true
        }

        // Generic Partner (not "Partner with")
        val p1 = hasGenericPartner(t1)
        val p2 = hasGenericPartner(t2)
        if (p1 && p2) return true

        // Friends forever
        if (t1.contains("friends forever") && t2.contains("friends forever")) return true

        // Choose a Background + Legendary Background enchantment
        val bg1 = t1.contains("choose a background") && type2.contains("background")
        val bg2 = t2.contains("choose a background") && type1.contains("background")
        if (bg1 || bg2) return true

        // Time Lord Doctor + Doctor's companion
        val doc1 = type1.contains("time lord") && type1.contains("doctor") && t2.contains("doctor's companion")
        val doc2 = type2.contains("time lord") && type2.contains("doctor") && t1.contains("doctor's companion")
        if (doc1 || doc2) return true

        return false
    }

    private fun hasGenericPartner(lowerOracleText: String): Boolean {
        return lowerOracleText.lines().any { line ->
            val trimmed = line.trim()
            trimmed == "partner" ||
                trimmed.startsWith("partner (") ||
                trimmed.contains(", partner") && !trimmed.contains("partner with")
        }
    }
}
