package com.omnislate.app.ui.deck

internal fun resolveDeckDownloadUrl(rawUrl: String): String {
    val url = rawUrl.trim()
    // Archidekt: https://archidekt.com/decks/123456/... -> https://archidekt.com/api/decks/123456/
    val archidektMatch = Regex("""archidekt\.com/decks/(\d+)""", RegexOption.IGNORE_CASE).find(url)
    if (archidektMatch != null) {
        return "https://archidekt.com/api/decks/${archidektMatch.groupValues[1]}/"
    }
    // MTGGoldfish: https://www.mtggoldfish.com/deck/123456#paper -> https://www.mtggoldfish.com/deck/download/123456
    val goldfishMatch = Regex("""mtggoldfish\.com/deck/(\d+)""", RegexOption.IGNORE_CASE).find(url)
    if (goldfishMatch != null) {
        return "https://www.mtggoldfish.com/deck/download/${goldfishMatch.groupValues[1]}"
    }
    // TappedOut: https://tappedout.net/mtg-decks/my-deck/ -> https://tappedout.net/mtg-decks/my-deck/?fmt=txt
    val tappedOutMatch = Regex("""tappedout\.net/mtg-decks/([^/?#]+)""", RegexOption.IGNORE_CASE).find(url)
    if (tappedOutMatch != null && !url.contains("fmt=")) {
        return "https://tappedout.net/mtg-decks/${tappedOutMatch.groupValues[1]}/?fmt=txt"
    }
    // Deckstats: https://deckstats.net/decks/12345/67890-my-deck -> append ?include_comments=1&export_dec=1
    if (url.contains("deckstats.net/decks/", ignoreCase = true) && !url.contains("export_")) {
        val separator = if (url.contains("?")) "&" else "?"
        return "${url}${separator}include_comments=1&export_txt=1"
    }
    // Moxfield: https://www.moxfield.com/decks/<publicId> -> https://api2.moxfield.com/v3/decks/all/<publicId>
    val moxfieldMatch = Regex("""moxfield\.com/decks/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE).find(url)
    if (moxfieldMatch != null) {
        return "https://api2.moxfield.com/v3/decks/all/${moxfieldMatch.groupValues[1]}"
    }
    return url
}

internal fun guessDeckNameFromUrl(url: String): String {
    val lastSegment = url.substringBefore("?").substringBefore("#").trimEnd('/').substringAfterLast('/')
    return lastSegment
        .substringBeforeLast(".")
        .replace('-', ' ')
        .replace('_', ' ')
        .trim()
        .takeIf { it.isNotEmpty() }
        ?: "Online Imported Deck"
}

internal fun rewriteDeckNameInRawContent(rawContent: String, newName: String): String {
    val trimmed = rawContent.trimStart()
    return when {
        trimmed.startsWith("About", ignoreCase = true) -> {
            rawContent.replaceFirst(
                Regex("""(?m)^Name\s+.*$"""),
                "Name ${Regex.escapeReplacement(newName)}"
            )
        }
        trimmed.contains("<deckname>", ignoreCase = true) -> {
            val escaped = newName
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
            rawContent.replaceFirst(
                Regex("""<deckname>.*?</deckname>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)),
                "<deckname>${Regex.escapeReplacement(escaped)}</deckname>"
            )
        }
        else -> rawContent
    }
}
