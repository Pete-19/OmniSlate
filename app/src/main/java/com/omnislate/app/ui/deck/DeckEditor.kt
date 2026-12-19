package com.omnislate.app.ui.deck

import com.omnislate.app.data.local.CardDao
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.data.remote.CardPrintingOption
import com.omnislate.app.domain.deck.DeckEditorEntry
import com.omnislate.app.domain.deck.DeckExportFormat
import com.omnislate.app.domain.deck.DeckParser
import com.omnislate.app.domain.deck.DeckSerializer
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.domain.deck.PlayFormat
import com.omnislate.app.ui.AppLoadingKind
import com.omnislate.app.ui.AppSettings
import com.omnislate.app.ui.LoadingController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class DeckEditor(
    private val scope: CoroutineScope,
    private val appSettings: StateFlow<AppSettings>,
    private val cardDao: CardDao,
    private val deckParser: DeckParser,
    private val loading: LoadingController,
    private val onPrintingChanged: (String, List<DeckEditorEntry>) -> Unit
) {
    private var deckEditorLoadJob: Job? = null

    // Interactive Deck Builder / Editor State
    private val _deckEditorName = MutableStateFlow("New Custom Deck")
    val deckEditorName: StateFlow<String> = _deckEditorName.asStateFlow()

    private val _deckEditorFormat = MutableStateFlow(
        PlayFormat.fromStoredName(appSettings.value.defaultDeckFormat)
    )
    val deckEditorFormat: StateFlow<PlayFormat> = _deckEditorFormat.asStateFlow()

    private val _deckEditorEntries = MutableStateFlow<List<DeckEditorEntry>>(emptyList())
    val deckEditorEntries: StateFlow<List<DeckEditorEntry>> = _deckEditorEntries.asStateFlow()

    private val _deckEditorStatus = MutableStateFlow<String?>(null)
    val deckEditorStatus: StateFlow<String?> = _deckEditorStatus.asStateFlow()

    fun onDeckEditorNameChange(newName: String) {
        _deckEditorName.value = newName
    }

    fun onDeckEditorFormatChange(format: PlayFormat) {
        _deckEditorFormat.value = format
    }

    fun clearDeckEditorStatus() {
        _deckEditorStatus.value = null
    }

    fun startNewBlankDeckInEditor(name: String = "New Custom Deck") {
        _deckEditorName.value = name
        _deckEditorFormat.value = PlayFormat.fromStoredName(appSettings.value.defaultDeckFormat)
        _deckEditorEntries.value = emptyList()
        _deckEditorStatus.value = "Started blank deck \"$name\" (${_deckEditorFormat.value.shortLabel})"
    }

    fun loadSavedDeckIntoEditor(deck: SavedDeck) {
        deckEditorLoadJob?.cancel()
        deckEditorLoadJob = scope.launch {
            val token = loading.begin(
                kind = AppLoadingKind.DECK,
                title = "Opening Deck",
                subtitle = deck.name
            )
            try {
                val parsed = deckParser.parse(deck.rawContent)
                val entries = DeckSerializer.fromParseResult(parsed)
                _deckEditorName.value = deck.name
                _deckEditorEntries.value = entries
                _deckEditorFormat.value = PlayFormat.resolve(
                    formatLabel = deck.formatLabel,
                    entries = entries,
                    defaultFallback = PlayFormat.fromStoredName(appSettings.value.defaultDeckFormat)
                )
                _deckEditorStatus.value = "Loaded \"${deck.name}\" into Deck Builder"
            } finally {
                loading.end(token)
            }
        }
    }

    fun addCardToDeckEditor(
        card: OracleCard,
        zone: DeckZone = DeckZone.MAIN,
        quantityDelta: Int = 1
    ) {
        val current = _deckEditorEntries.value.toMutableList()
        if (zone == DeckZone.COMMANDER) {
            // If this card already exists in Maindeck (Library) or Sideboard, remove 1 copy from where it was before
            val priorIdx = current.indexOfFirst {
                it.zone != DeckZone.COMMANDER && it.name.equals(card.name, ignoreCase = true)
            }
            if (priorIdx >= 0) {
                val prior = current[priorIdx]
                if (prior.quantity <= 1) {
                    current.removeAt(priorIdx)
                } else {
                    current[priorIdx] = prior.copy(quantity = prior.quantity - 1)
                }
            }

            // Ensure card isn't duplicated in commander zone
            val existingIdx = current.indexOfFirst {
                it.zone == DeckZone.COMMANDER && it.name.equals(card.name, ignoreCase = true)
            }
            if (existingIdx >= 0) {
                current[existingIdx] = current[existingIdx].copy(quantity = 1, card = card)
            } else {
                current.add(0, DeckEditorEntry(name = card.name, quantity = 1, zone = DeckZone.COMMANDER, card = card))
            }
        } else {
            val idx = current.indexOfFirst {
                it.zone == zone && it.name.equals(card.name, ignoreCase = true)
            }
            if (idx >= 0) {
                val updatedQty = (current[idx].quantity + quantityDelta).coerceAtLeast(0)
                if (updatedQty == 0) {
                    current.removeAt(idx)
                } else {
                    current[idx] = current[idx].copy(quantity = updatedQty, card = card)
                }
            } else if (quantityDelta > 0) {
                current.add(
                    DeckEditorEntry(
                        name = card.name,
                        quantity = quantityDelta,
                        zone = zone,
                        card = card
                    )
                )
            }
        }
        _deckEditorEntries.value = current
        _deckEditorStatus.value = "Added ${card.name} to ${zone.name.lowercase().replaceFirstChar { it.uppercase() }}"
    }

    fun addCardByNameToDeckEditor(
        rawName: String,
        zone: DeckZone = DeckZone.MAIN,
        quantity: Int = 1
    ) {
        val cleanName = rawName.trim()
        if (cleanName.isEmpty() || quantity <= 0) return
        scope.launch {
            val resolved = withContext(Dispatchers.IO) { cardDao.findCardByName(cleanName) }
            if (resolved != null) {
                addCardToDeckEditor(resolved, zone = zone, quantityDelta = quantity)
            } else {
                val current = _deckEditorEntries.value.toMutableList()
                if (zone == DeckZone.COMMANDER) {
                    val priorIdx = current.indexOfFirst {
                        it.zone != DeckZone.COMMANDER && it.name.equals(cleanName, ignoreCase = true)
                    }
                    if (priorIdx >= 0) {
                        val prior = current[priorIdx]
                        if (prior.quantity <= 1) {
                            current.removeAt(priorIdx)
                        } else {
                            current[priorIdx] = prior.copy(quantity = prior.quantity - 1)
                        }
                    }
                    val existingIdx = current.indexOfFirst {
                        it.zone == DeckZone.COMMANDER && it.name.equals(cleanName, ignoreCase = true)
                    }
                    if (existingIdx >= 0) {
                        current[existingIdx] = current[existingIdx].copy(quantity = 1)
                    } else {
                        current.add(0, DeckEditorEntry(name = cleanName, quantity = 1, zone = DeckZone.COMMANDER, card = null))
                    }
                } else {
                    val idx = current.indexOfFirst {
                        it.zone == zone && it.name.equals(cleanName, ignoreCase = true)
                    }
                    if (idx >= 0) {
                        current[idx] = current[idx].copy(quantity = current[idx].quantity + quantity)
                    } else {
                        current.add(DeckEditorEntry(name = cleanName, quantity = quantity, zone = zone, card = null))
                    }
                }
                _deckEditorEntries.value = current
                _deckEditorStatus.value = "Added ${if (zone == DeckZone.COMMANDER) 1 else quantity}x $cleanName (${zone.name})"
            }
        }
    }

    fun updateDeckEditorEntryQuantity(entry: DeckEditorEntry, newQuantity: Int) {
        val current = _deckEditorEntries.value.toMutableList()
        val idx = current.indexOfFirst {
            it.zone == entry.zone && it.name.equals(entry.name, ignoreCase = true)
        }
        if (idx < 0) return
        if (newQuantity <= 0) {
            current.removeAt(idx)
        } else {
            current[idx] = current[idx].copy(quantity = newQuantity)
        }
        _deckEditorEntries.value = current
    }

    fun moveDeckEditorEntryToZone(entry: DeckEditorEntry, targetZone: DeckZone) {
        if (entry.zone == targetZone) return
        val current = _deckEditorEntries.value.toMutableList()
        current.removeAll { it.zone == entry.zone && it.name.equals(entry.name, ignoreCase = true) }

        val targetQty = if (targetZone == DeckZone.COMMANDER) 1 else entry.quantity
        val existingIdx = current.indexOfFirst {
            it.zone == targetZone && it.name.equals(entry.name, ignoreCase = true)
        }
        if (existingIdx >= 0) {
            val combined = if (targetZone == DeckZone.COMMANDER) 1 else current[existingIdx].quantity + targetQty
            current[existingIdx] = current[existingIdx].copy(
                quantity = combined,
                card = current[existingIdx].card ?: entry.card
            )
        } else {
            if (targetZone == DeckZone.COMMANDER) {
                current.add(0, entry.copy(zone = targetZone, quantity = 1))
            } else {
                current.add(entry.copy(zone = targetZone, quantity = targetQty))
            }
        }

        // If moving multiple copies to Commander, keep remaining copies in original zone
        if (targetZone == DeckZone.COMMANDER && entry.quantity > 1) {
            current.add(entry.copy(quantity = entry.quantity - 1))
        }
        _deckEditorEntries.value = current
    }

    fun applyPrintingVersionToDeckEditorCard(
        cardName: String,
        printing: CardPrintingOption
    ) {
        val current = _deckEditorEntries.value.toMutableList()
        var updatedCount = 0
        for (i in current.indices) {
            val entry = current[i]
            if (entry.name.equals(cardName, ignoreCase = true)) {
                val updatedCard = entry.card?.copy(
                    imageUriNormal = printing.imageUriNormal,
                    backImageUri = printing.backImageUri ?: entry.card.backImageUri
                )
                current[i] = entry.copy(
                    card = updatedCard,
                    setCode = printing.setCode.uppercase(),
                    collectorNumber = printing.collectorNumber,
                    setName = printing.setName,
                    customImageUri = printing.imageUriNormal,
                    customBackImageUri = printing.backImageUri
                )
                updatedCount++
            }
        }
        if (updatedCount > 0) {
            _deckEditorEntries.value = current
            _deckEditorStatus.value =
                "Selected ${printing.shortBadgeLabel} (${printing.setName}) for $cardName"

            onPrintingChanged(_deckEditorName.value.trim(), current)
        }
    }

    fun refreshCards(cards: Map<String, OracleCard?>) {
        _deckEditorEntries.value = _deckEditorEntries.value.withCatalogCards(cards)
    }

    fun replaceDeck(name: String, format: PlayFormat, entries: List<DeckEditorEntry>) {
        _deckEditorName.value = name
        _deckEditorFormat.value = format
        _deckEditorEntries.value = entries
    }

    fun exportEditorDeck(format: DeckExportFormat): String {
        return DeckSerializer.export(
            format = format,
            deckName = _deckEditorName.value,
            entries = _deckEditorEntries.value
        )
    }

    fun exportEditorDeckAsPlaintext(): String {
        return DeckSerializer.toPlaintext(
            deckName = _deckEditorName.value,
            entries = _deckEditorEntries.value
        )
    }

    fun exportEditorDeckAsCockatriceXml(): String {
        return DeckSerializer.toCockatriceXml(
            deckName = _deckEditorName.value,
            entries = _deckEditorEntries.value
        )
    }

    fun setDeckEditorStatus(message: String) {
        _deckEditorStatus.value = message
    }
}

/** Only update card details. Keep live quantities, zones and the player's chosen printings. */
internal fun List<DeckEditorEntry>.withCatalogCards(cards: Map<String, OracleCard?>) = map { entry ->
    val card = cards[entry.name] ?: return@map entry
    val updated = if (entry.customImageUri.isNullOrBlank()) card else card.copy(
        imageUriNormal = entry.customImageUri,
        backImageUri = entry.customBackImageUri ?: card.backImageUri
    )
    entry.copy(card = updated)
}
