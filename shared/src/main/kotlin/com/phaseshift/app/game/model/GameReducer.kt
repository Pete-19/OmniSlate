package com.phaseshift.app.game.model

import kotlin.random.Random

object GameReducer {

    private val ARROW_VALID_ZONES = setOf(GameZone.BATTLEFIELD, GameZone.STACK)
    private val HIDDEN_ZONES = setOf(GameZone.LIBRARY, GameZone.HAND, GameZone.SIDEBOARD)

    /**
     * Enforces strict Player-to-Player (P2P) ownership and turn-phase permissions.
     * In Solo mode (`isMultiplayer = false`), all actions are permitted for goldfishing.
     */
    fun isActionAuthorized(
        state: MatchState,
        actorPlayerId: String,
        action: GameAction,
        isMultiplayer: Boolean
    ): Boolean {
        if (!isMultiplayer) return true

        fun ownsOrControlsCard(cardId: String): Boolean {
            val card = state.cards.firstOrNull { it.instanceId == cardId } ?: return false
            return card.controllerId == actorPlayerId
        }

        return when (action) {
            is GameAction.StartMatch -> {
                state.players.isEmpty() || state.effectiveHostPlayerId() == actorPlayerId
            }
            is GameAction.JoinSeat -> action.playerId == actorPlayerId
            is GameAction.DrawCard -> action.playerId == actorPlayerId
            is GameAction.Mulligan -> action.playerId == actorPlayerId
            is GameAction.UntapAll -> action.playerId == actorPlayerId
            is GameAction.UpdateLife -> action.playerId == actorPlayerId
            is GameAction.UpdateCommanderDamage -> action.playerId == actorPlayerId
            is GameAction.UpdateManaPool -> action.playerId == actorPlayerId
            is GameAction.UpdatePlayerCounters -> action.playerId == actorPlayerId
            is GameAction.ShuffleLibrary -> action.playerId == actorPlayerId
            is GameAction.ScryMillTop -> action.playerId == actorPlayerId
            is GameAction.ExileTopCards -> action.playerId == actorPlayerId
            is GameAction.DiscardRandom -> action.playerId == actorPlayerId
            is GameAction.RevealCards -> {
                action.playerId == actorPlayerId && action.cardInstanceIds.all { id ->
                    val c = state.cards.firstOrNull { it.instanceId == id }
                    c != null && (c.controllerId == actorPlayerId || c.ownerId == actorPlayerId)
                }
            }
            is GameAction.DismissReveal -> action.playerId == actorPlayerId
            is GameAction.SendPriorityAlert -> action.playerId == actorPlayerId
            is GameAction.DismissPriorityAlert -> true
            is GameAction.ConcedePlayer -> action.playerId == actorPlayerId
            is GameAction.SetPlayerAbsentExempt -> {
                state.effectiveHostPlayerId() == actorPlayerId
            }
            is GameAction.LogEffect -> action.playerId == actorPlayerId
            is GameAction.RollDie -> action.playerId == actorPlayerId
            is GameAction.AdvancePhase -> state.activePlayerId == actorPlayerId
            is GameAction.SetActiveStartingPlayer -> state.turnNumber <= 1
            is GameAction.MoveCard -> ownsOrControlsCard(action.instanceId)
            is GameAction.MoveCardAndShuffle -> ownsOrControlsCard(action.cardId)
            is GameAction.TapCard -> ownsOrControlsCard(action.instanceId)
            is GameAction.TransformCard -> ownsOrControlsCard(action.instanceId)
            is GameAction.ModifyCounter -> ownsOrControlsCard(action.instanceId)
            is GameAction.UpdateCardMetadata -> ownsOrControlsCard(action.instanceId)
            is GameAction.AttachCard -> ownsOrControlsCard(action.sourceCardId)
            is GameAction.SpawnToken -> action.controllerId == actorPlayerId
            is GameAction.CloneCard -> {
                val source = state.cards.firstOrNull { it.instanceId == action.sourceCardId } ?: return false
                val destController = action.controllerId ?: actorPlayerId
                val isSourceVisible = !source.isFaceDown || source.controllerId == actorPlayerId
                val isPublicOrOwned = source.zone !in HIDDEN_ZONES || source.controllerId == actorPlayerId
                destController == actorPlayerId && isSourceVisible && isPublicOrOwned
            }
            is GameAction.RequestCardControl -> {
                val target = state.cards.firstOrNull { it.instanceId == action.cardId } ?: return false
                action.requesterId == actorPlayerId &&
                    target.zone == GameZone.BATTLEFIELD &&
                    target.controllerId != actorPlayerId
            }
            is GameAction.RespondControlRequest -> {
                val requests = state.effectiveControlRequests()
                val pending = if (action.requestId != null) {
                    requests.firstOrNull { it.requestId == action.requestId }
                } else {
                    requests.firstOrNull { it.currentControllerId == actorPlayerId }
                } ?: return false
                action.responderId == actorPlayerId && pending.currentControllerId == actorPlayerId
            }
            is GameAction.AddArrow -> ownsOrControlsCard(action.sourceCardId)
            is GameAction.RemoveArrowsFromCard -> {
                ownsOrControlsCard(action.cardId) || state.activePlayerId == actorPlayerId
            }
            is GameAction.ClearAllArrows -> {
                state.activePlayerId == actorPlayerId ||
                    state.arrows.all { arrow -> ownsOrControlsCard(arrow.sourceCardId) }
            }
        }
    }

    fun reduce(state: MatchState, action: GameAction): MatchState {
        val nextState = when (action) {
            is GameAction.StartMatch -> handleStartMatch(action)
            is GameAction.DrawCard -> handleDrawCard(state, action)
            is GameAction.Mulligan -> handleMulligan(state, action)
            is GameAction.MoveCard -> handleMoveCard(state, action)
            is GameAction.MoveCardAndShuffle -> handleMoveCardAndShuffle(state, action)
            is GameAction.TapCard -> handleTapCard(state, action)
            is GameAction.UntapAll -> handleUntapAll(state, action)
            is GameAction.TransformCard -> handleTransformCard(state, action)
            is GameAction.ModifyCounter -> handleModifyCounter(state, action)
            is GameAction.SpawnToken -> handleSpawnToken(state, action)
            is GameAction.CloneCard -> handleCloneCard(state, action)
            is GameAction.AttachCard -> handleAttachCard(state, action)
            is GameAction.UpdateCardMetadata -> handleUpdateCardMetadata(state, action)
            is GameAction.UpdateLife -> handleUpdateLife(state, action)
            is GameAction.UpdateCommanderDamage -> handleUpdateCommanderDamage(state, action)
            is GameAction.UpdateManaPool -> handleUpdateManaPool(state, action)
            is GameAction.UpdatePlayerCounters -> handleUpdatePlayerCounters(state, action)
            is GameAction.AdvancePhase -> handleAdvancePhase(state, action)
            is GameAction.SetActiveStartingPlayer -> handleSetActiveStartingPlayer(state, action)
            is GameAction.ShuffleLibrary -> handleShuffleLibrary(state, action)
            is GameAction.ScryMillTop -> handleScryMillTop(state, action)
            is GameAction.ExileTopCards -> handleExileTopCards(state, action)
            is GameAction.DiscardRandom -> handleDiscardRandom(state, action)
            is GameAction.RevealCards -> handleRevealCards(state, action)
            is GameAction.DismissReveal -> handleDismissReveal(state, action)
            is GameAction.SendPriorityAlert -> handleSendPriorityAlert(state, action)
            is GameAction.DismissPriorityAlert -> handleDismissPriorityAlert(state, action)
            is GameAction.RequestCardControl -> handleRequestCardControl(state, action)
            is GameAction.RespondControlRequest -> handleRespondControlRequest(state, action)
            is GameAction.ConcedePlayer -> handleConcedePlayer(state, action)
            is GameAction.SetPlayerAbsentExempt -> handleSetPlayerAbsentExempt(state, action)
            is GameAction.LogEffect -> state.copy(lastUpdatedTimestamp = action.timestamp)
            is GameAction.AddArrow -> handleAddArrow(state, action)
            is GameAction.RemoveArrowsFromCard -> handleRemoveArrowsFromCard(state, action)
            is GameAction.ClearAllArrows -> handleClearAllArrows(state, action)
            is GameAction.RollDie -> state.copy(lastUpdatedTimestamp = action.timestamp)
            is GameAction.JoinSeat -> handleJoinSeat(state, action)
        }

        val nextVersion = if (action is GameAction.StartMatch) 1L else (state.stateVersion + 1L)
        val preservedHostId = if (action is GameAction.StartMatch) {
            state.hostPlayerId?.takeIf { hid -> nextState.players.any { it.playerId == hid } }
                ?: nextState.players.firstOrNull()?.playerId
        } else {
            nextState.hostPlayerId ?: state.hostPlayerId
        }
        val stampedState = nextState.copy(
            hostPlayerId = preservedHostId,
            stateVersion = nextVersion
        )

        val logEntry = buildLogEntry(before = state, after = stampedState, action = action)
        return if (logEntry != null) {
            val baseLog = if (action is GameAction.StartMatch) emptyList() else stampedState.actionLog
            stampedState.copy(actionLog = (baseLog + logEntry).takeLast(250))
        } else {
            stampedState
        }
    }

    private data class LogSpec(
        val actor: String,
        val message: String,
        val refs: List<LogCardRef> = emptyList(),
        val privateViewerPlayerId: String? = null,
        val privateMessage: String? = null,
        val privateRefs: List<LogCardRef> = emptyList()
    )

    private fun buildLogEntry(
        before: MatchState,
        after: MatchState,
        action: GameAction
    ): GameLogEntry? {
        fun playerName(playerId: String): String =
            after.playerById(playerId)?.name
                ?: before.playerById(playerId)?.name
                ?: playerId

        val activeName = playerName(before.activePlayerId)
        val spec: LogSpec = when (action) {
            is GameAction.StartMatch -> {
                val first = after.playerById(after.activePlayerId)?.name
                    ?: action.players.firstOrNull()?.name
                    ?: "Player"
                LogSpec(first, "Started a new match (Turn 1 — $first goes first)")
            }
            is GameAction.DrawCard -> {
                val drawnCards = if (action.count > 0) {
                    before.cards
                        .asSequence()
                        .filter { it.controllerId == action.playerId && it.zone == GameZone.LIBRARY }
                        .take(action.count)
                        .toList()
                } else {
                    emptyList()
                }
                val actualCount = drawnCards.size.takeIf { it > 0 } ?: action.count
                val publicMsg = "Drew $actualCount card${if (actualCount == 1) "" else "s"}"
                val privateMsg = when {
                    drawnCards.isEmpty() -> null
                    drawnCards.size == 1 -> "Drew ${drawnCards.first().name}"
                    drawnCards.size <= 3 ->
                        "Drew ${drawnCards.size} cards: ${drawnCards.joinToString(", ") { it.name }}"
                    else -> {
                        val preview = drawnCards.take(3).joinToString(", ") { it.name }
                        "Drew ${drawnCards.size} cards: $preview + ${drawnCards.size - 3} more"
                    }
                }
                LogSpec(
                    actor = playerName(action.playerId),
                    message = publicMsg,
                    privateViewerPlayerId = if (privateMsg != null) action.playerId else null,
                    privateMessage = privateMsg,
                    privateRefs = drawnCards.map { it.toLogCardRef() }
                )
            }
            is GameAction.Mulligan -> {
                LogSpec(playerName(action.playerId), "Mulliganed to ${action.handSize} cards")
            }
            is GameAction.MoveCard -> {
                val cardBefore = before.cards.firstOrNull { it.instanceId == action.instanceId } ?: return null
                val cardAfter = after.cards.firstOrNull { it.instanceId == action.instanceId }
                val actorPlayerId = action.newControllerId ?: cardBefore.controllerId
                val actorName = playerName(actorPlayerId)

                val isHiddenMove = action.isFaceDown ||
                    (cardBefore.zone in HIDDEN_ZONES && action.targetZone in HIDDEN_ZONES) ||
                    (cardBefore.isFaceDown && (cardAfter?.isFaceDown == true || action.targetZone in HIDDEN_ZONES))

                val shownName = if (isHiddenMove) {
                    if (action.isFaceDown || cardBefore.isFaceDown) "a face-down card" else "a card"
                } else {
                    cardBefore.name
                }
                val refs = if (isHiddenMove) emptyList() else listOf((cardAfter ?: cardBefore).toLogCardRef())

                val isPrivateLibraryDraw = cardBefore.zone == GameZone.LIBRARY &&
                    action.targetZone == GameZone.HAND &&
                    !action.isFaceDown &&
                    !cardBefore.isFaceDown

                val desc = when {
                    cardBefore.zone == GameZone.BATTLEFIELD && action.targetZone == GameZone.BATTLEFIELD -> {
                        if (action.newControllerId != null && action.newControllerId != cardBefore.controllerId) {
                            "Gave control of $shownName to ${playerName(action.newControllerId)}"
                        } else if (action.targetRow != null && action.targetRow != cardBefore.row) {
                            val rowLabel = if (action.targetRow == BattlefieldRow.FRONTLINE) "Frontline" else "Backline"
                            "Moved $shownName to $rowLabel"
                        } else {
                            "Repositioned $shownName"
                        }
                    }
                    action.targetZone == GameZone.BATTLEFIELD -> {
                        val tapSuffix = if (action.enterTapped) " (tapped)" else ""
                        "Played $shownName to Battlefield$tapSuffix (from ${cardBefore.zone.displayName})"
                    }
                    action.targetZone == GameZone.STACK -> {
                        "Cast $shownName to Stack (from ${cardBefore.zone.displayName})"
                    }
                    action.targetZone == GameZone.LIBRARY -> {
                        val posDesc = when {
                            action.toBottomOfLibrary -> "Bottom of Library"
                            (action.libraryOffsetFromTop ?: 0) > 0 -> "${action.libraryOffsetFromTop!! + 1}th from Top of Library"
                            else -> "Top of Library"
                        }
                        "Put $shownName on $posDesc (from ${cardBefore.zone.displayName})"
                    }
                    else -> {
                        val fdSuffix = if (action.isFaceDown) " (face-down)" else ""
                        "Moved $shownName from ${cardBefore.zone.displayName} to ${action.targetZone.displayName}$fdSuffix"
                    }
                }
                LogSpec(
                    actor = actorName,
                    message = desc,
                    refs = refs,
                    privateViewerPlayerId = if (isPrivateLibraryDraw) actorPlayerId else null,
                    privateMessage = if (isPrivateLibraryDraw) "Drew ${cardBefore.name} (from Library)" else null,
                    privateRefs = if (isPrivateLibraryDraw) listOf((cardAfter ?: cardBefore).toLogCardRef()) else emptyList()
                )
            }
            is GameAction.MoveCardAndShuffle -> {
                val card = before.cards.firstOrNull { it.instanceId == action.cardId } ?: return null
                val actorName = playerName(card.controllerId)
                val isHiddenDest = action.targetZone in HIDDEN_ZONES
                val shownName = if (isHiddenDest) "a card" else card.name
                val refs = if (isHiddenDest) emptyList() else listOf(card.toLogCardRef())
                val tapSuffix = if (action.enterTapped) " (tapped)" else ""
                LogSpec(
                    actorName,
                    "Tutored $shownName to ${action.targetZone.displayName}$tapSuffix & shuffled Library",
                    refs
                )
            }
            is GameAction.TapCard -> {
                val cardAfter = after.cards.firstOrNull { it.instanceId == action.instanceId } ?: return null
                val verb = if (cardAfter.isTapped) "Tapped" else "Untapped"
                if (cardAfter.isFaceDown) {
                    LogSpec(playerName(cardAfter.controllerId), "$verb face-down permanent")
                } else {
                    LogSpec(
                        playerName(cardAfter.controllerId),
                        "$verb ${cardAfter.name}",
                        listOf(cardAfter.toLogCardRef())
                    )
                }
            }
            is GameAction.UntapAll -> {
                LogSpec(playerName(action.playerId), "Untapped permanents")
            }
            is GameAction.TransformCard -> {
                val cardAfter = after.cards.firstOrNull { it.instanceId == action.instanceId } ?: return null
                val actorName = playerName(cardAfter.controllerId)
                if (cardAfter.isFaceDown) {
                    LogSpec(actorName, "Turned permanent face-down")
                } else {
                    val verb = if (action.toggleFaceDown) "Turned ${cardAfter.name} face-up" else "Transformed ${cardAfter.name}"
                    LogSpec(actorName, verb, listOf(cardAfter.toLogCardRef()))
                }
            }
            is GameAction.ModifyCounter -> {
                val card = after.cards.firstOrNull { it.instanceId == action.instanceId } ?: return null
                val sign = if (action.delta >= 0) "+${action.delta}" else "${action.delta}"
                val newTotal = card.counters[action.counterType] ?: 0
                val shownName = if (card.isFaceDown) "face-down permanent" else card.name
                val refs = if (card.isFaceDown) emptyList() else listOf(card.toLogCardRef())
                LogSpec(
                    playerName(card.controllerId),
                    "$sign ${action.counterType} counter on $shownName (now $newTotal)",
                    refs
                )
            }
            is GameAction.SpawnToken -> {
                val spawned = after.cards.firstOrNull { it.instanceId == action.instanceId }
                val pt = if (!action.power.isNullOrBlank() && !action.toughness.isNullOrBlank()) {
                    " (${action.power}/${action.toughness})"
                } else {
                    ""
                }
                LogSpec(
                    playerName(action.controllerId),
                    "Created token ${action.name}$pt",
                    listOfNotNull(spawned?.toLogCardRef())
                )
            }
            is GameAction.CloneCard -> {
                val source = before.cards.firstOrNull { it.instanceId == action.sourceCardId } ?: return null
                val clone = after.cards.firstOrNull { it.instanceId == action.newInstanceId }
                val actorName = playerName(action.controllerId ?: source.controllerId)
                LogSpec(
                    actorName,
                    "Created token copy of ${source.name}",
                    listOfNotNull((clone ?: source).toLogCardRef())
                )
            }
            is GameAction.AttachCard -> {
                val source = after.cards.firstOrNull { it.instanceId == action.sourceCardId } ?: return null
                val actorName = playerName(source.controllerId)
                if (action.targetCardId == null) {
                    LogSpec(actorName, "Unattached ${source.name}", listOf(source.toLogCardRef()))
                } else {
                    val target = after.cards.firstOrNull { it.instanceId == action.targetCardId }
                    val refs = buildList {
                        if (!source.isFaceDown) add(source.toLogCardRef())
                        if (target != null && !target.isFaceDown) add(target.toLogCardRef())
                    }
                    LogSpec(
                        actorName,
                        "Attached ${source.name} to ${target?.takeUnless { it.isFaceDown }?.name ?: "permanent"}",
                        refs
                    )
                }
            }
            is GameAction.UpdateCardMetadata -> {
                val cardAfter = after.cards.firstOrNull { it.instanceId == action.instanceId } ?: return null
                val actorName = playerName(cardAfter.controllerId)
                val shownName = if (cardAfter.isFaceDown) "face-down permanent" else cardAfter.name
                val refs = if (cardAfter.isFaceDown) emptyList() else listOf(cardAfter.toLogCardRef())
                val desc = when {
                    action.toggleDoesNotUntap -> {
                        if (cardAfter.doesNotUntap) "Locked $shownName (does not untap)"
                        else "Unlocked $shownName (untaps normally)"
                    }
                    action.updateAnnotation -> {
                        if (cardAfter.annotation.isNullOrBlank()) "Cleared note on $shownName"
                        else "Annotated $shownName: \"${cardAfter.annotation}\""
                    }
                    action.resetTempPt -> "Reset temporary P/T on $shownName"
                    else -> {
                        val pSign = if (cardAfter.powerMod >= 0) "+${cardAfter.powerMod}" else "${cardAfter.powerMod}"
                        val tSign = if (cardAfter.toughnessMod >= 0) "+${cardAfter.toughnessMod}" else "${cardAfter.toughnessMod}"
                        "Set temp P/T mod on $shownName to $pSign/$tSign"
                    }
                }
                LogSpec(actorName, desc, refs)
            }
            is GameAction.UpdateLife -> {
                val playerAfter = after.playerById(action.playerId) ?: return null
                val parts = mutableListOf<String>()
                if (action.delta != 0) {
                    val sign = if (action.delta > 0) "+${action.delta}" else "${action.delta}"
                    parts.add("Life $sign → ${playerAfter.life}")
                }
                if (action.poisonDelta != 0) {
                    val sign = if (action.poisonDelta > 0) "+${action.poisonDelta}" else "${action.poisonDelta}"
                    parts.add("Poison $sign → ${playerAfter.poisonCounters}")
                }
                if (parts.isEmpty()) return null
                LogSpec(playerAfter.name, parts.joinToString(", "))
            }
            is GameAction.UpdateCommanderDamage -> {
                val playerAfter = after.playerById(action.playerId) ?: return null
                val totalCmd = playerAfter.commanderDamageReceived[action.commanderName] ?: 0
                val sourceDisplay = if (action.commanderName.contains("::")) {
                    val seatId = action.commanderName.substringBefore("::")
                    val cmdName = action.commanderName.substringAfter("::")
                    val seatName = after.playerById(seatId)?.name
                    if (seatName != null) "$cmdName ($seatName)" else cmdName
                } else {
                    after.playerById(action.commanderName)?.name ?: action.commanderName
                }
                val sign = if (action.delta > 0) "+${action.delta}" else "${action.delta}"
                LogSpec(
                    playerAfter.name,
                    "Commander dmg from $sourceDisplay $sign (total $totalCmd, Life ${playerAfter.life})"
                )
            }
            is GameAction.UpdateManaPool -> {
                val playerAfter = after.playerById(action.playerId) ?: return null
                when {
                    action.toggleLock -> LogSpec(
                        playerAfter.name,
                        if (playerAfter.manaPoolLocked) "Locked mana pool (persists across phases & turns)"
                        else "Unlocked mana pool"
                    )
                    action.clearAll -> LogSpec(playerAfter.name, "Emptied mana pool")
                    else -> {
                        val count = playerAfter.manaPool[action.symbol] ?: 0
                        val sign = if (action.delta >= 0) "+${action.delta}" else "${action.delta}"
                        LogSpec(playerAfter.name, "Mana {${action.symbol}} $sign (pool: $count)")
                    }
                }
            }
            is GameAction.UpdatePlayerCounters -> {
                val playerAfter = after.playerById(action.playerId) ?: return null
                val desc = when {
                    action.toggleRevealTopOfLibrary -> {
                        if (playerAfter.revealTopOfLibrary) "Revealed top card of Library"
                        else "Hid top card of Library"
                    }
                    action.energyDelta != 0 -> "Energy → ${playerAfter.energyCounters}"
                    action.experienceDelta != 0 -> "Experience → ${playerAfter.experienceCounters}"
                    action.commanderCastDelta != 0 -> {
                        val key = action.commanderCastKey
                        if (!key.isNullOrBlank()) {
                            val casts = playerAfter.commanderCastCounts[key] ?: 0
                            "$key Tax → +${casts * 2}"
                        } else {
                            "Commander Tax → +${playerAfter.commanderTax}"
                        }
                    }
                    action.stormDelta != 0 -> "Storm count → ${playerAfter.stormCount}"
                    else -> return null
                }
                LogSpec(playerAfter.name, desc)
            }
            is GameAction.AdvancePhase -> {
                if (after.turnNumber != before.turnNumber) {
                    LogSpec(playerName(after.activePlayerId), "Started Turn ${after.turnNumber} (${after.currentPhase.label})")
                } else {
                    LogSpec(playerName(after.activePlayerId), "Advanced to ${after.currentPhase.label}")
                }
            }
            is GameAction.SetActiveStartingPlayer -> {
                LogSpec(playerName(action.targetPlayerId), "Selected to go first (Turn 1)")
            }
            is GameAction.ShuffleLibrary -> {
                LogSpec(playerName(action.playerId), "Shuffled Library")
            }
            is GameAction.ScryMillTop -> {
                val pName = playerName(action.playerId)
                if (action.millCount > 0) {
                    val beforeLibIds = before.cards
                        .filter { it.controllerId == action.playerId && it.zone == GameZone.LIBRARY }
                        .take(action.millCount)
                        .map { it.instanceId }
                        .toSet()
                    val milled = after.cards.filter { it.instanceId in beforeLibIds && it.zone == GameZone.GRAVEYARD }
                    val names = milled.joinToString(", ") { it.name }
                    LogSpec(
                        pName,
                        "Milled ${milled.size} card${if (milled.size == 1) "" else "s"}${if (names.isNotEmpty()) ": $names" else ""}",
                        milled.map { it.toLogCardRef() }
                    )
                } else {
                    val topN = action.keepOnTopInstanceIds.size
                    val botN = action.putOnBottomInstanceIds.size
                    val detail = buildList {
                        if (topN > 0) add("$topN kept on top")
                        if (botN > 0) add("$botN put on bottom")
                    }.joinToString(", ")
                    LogSpec(pName, if (detail.isNotEmpty()) "Scryed ($detail)" else "Scryed top of Library")
                }
            }
            is GameAction.ExileTopCards -> {
                val pName = playerName(action.playerId)
                val beforeLibIds = before.cards
                    .filter { it.controllerId == action.playerId && it.zone == GameZone.LIBRARY }
                    .take(action.count)
                    .map { it.instanceId }
                    .toSet()
                val exiled = after.cards.filter { it.instanceId in beforeLibIds && it.zone == GameZone.EXILE }
                if (exiled.isEmpty()) return null
                if (action.isFaceDown) {
                    LogSpec(
                        pName,
                        "Exiled top ${exiled.size} card${if (exiled.size == 1) "" else "s"} of Library face-down"
                    )
                } else {
                    LogSpec(
                        pName,
                        "Exiled top ${exiled.size}: ${exiled.joinToString(", ") { it.name }}",
                        exiled.map { it.toLogCardRef() }
                    )
                }
            }
            is GameAction.DiscardRandom -> {
                val beforeHandIds = before.cards
                    .filter { it.controllerId == action.playerId && it.zone == GameZone.HAND }
                    .map { it.instanceId }
                    .toSet()
                val discarded = after.cards.filter { it.instanceId in beforeHandIds && it.zone == GameZone.GRAVEYARD }
                if (discarded.isEmpty()) return null
                LogSpec(
                    playerName(action.playerId),
                    "Randomly discarded: ${discarded.joinToString(", ") { it.name }}",
                    discarded.map { it.toLogCardRef() }
                )
            }
            is GameAction.RevealCards -> {
                val revealed = after.activeReveal?.cards ?: return null
                if (revealed.isEmpty()) {
                    LogSpec(playerName(action.playerId), "${action.title}: (Empty)")
                } else {
                    LogSpec(
                        playerName(action.playerId),
                        "${action.title}: ${revealed.joinToString(", ") { it.name }}",
                        revealed
                    )
                }
            }
            is GameAction.DismissReveal -> return null
            is GameAction.SendPriorityAlert -> {
                LogSpec(playerName(action.playerId), "⚡ ${action.message}")
            }
            is GameAction.DismissPriorityAlert -> return null
            is GameAction.RequestCardControl -> {
                val card = before.cards.firstOrNull { it.instanceId == action.cardId } ?: return null
                val shown = if (card.isFaceDown) "a face-down permanent" else card.name
                val refs = if (card.isFaceDown) emptyList() else listOf(card.toLogCardRef())
                LogSpec(playerName(action.requesterId), "Requested control of $shown", refs)
            }
            is GameAction.RespondControlRequest -> {
                val requests = before.effectiveControlRequests()
                val req = if (action.requestId != null) {
                    requests.firstOrNull { it.requestId == action.requestId }
                } else {
                    requests.firstOrNull { it.currentControllerId == action.responderId }
                } ?: return null
                val card = after.cards.firstOrNull { it.instanceId == req.cardInstanceId }
                val refs = if (card != null && !card.isFaceDown) listOf(card.toLogCardRef()) else emptyList()
                val verb = if (action.accept) {
                    "Granted control of ${req.cardName} to ${req.requesterName}"
                } else {
                    "Declined control request for ${req.cardName}"
                }
                LogSpec(playerName(action.responderId), verb, refs)
            }
            is GameAction.ConcedePlayer -> {
                LogSpec(playerName(action.playerId), "Conceded the game")
            }
            is GameAction.SetPlayerAbsentExempt -> {
                val targetName = playerName(action.playerId)
                val msg = if (action.exempt) {
                    "Continued match while $targetName is away"
                } else {
                    "Re-enabled presence check for $targetName"
                }
                LogSpec("Host", msg)
            }
            is GameAction.LogEffect -> {
                LogSpec(playerName(action.playerId), action.effectMessage)
            }
            is GameAction.AddArrow -> {
                val sourceCard = before.cards.firstOrNull { it.instanceId == action.sourceCardId } ?: return null
                val targetCard = if (!action.targetId.startsWith("PLAYER_")) {
                    before.cards.firstOrNull { it.instanceId == action.targetId }
                } else {
                    null
                }
                val targetName = if (action.targetId.startsWith("PLAYER_")) {
                    playerName(action.targetId.removePrefix("PLAYER_"))
                } else {
                    targetCard?.takeUnless { it.isFaceDown }?.name ?: "face-down permanent"
                }
                val refs = buildList {
                    if (!sourceCard.isFaceDown) add(sourceCard.toLogCardRef())
                    if (targetCard != null && !targetCard.isFaceDown) add(targetCard.toLogCardRef())
                }
                LogSpec(
                    playerName(sourceCard.controllerId),
                    "Targeted $targetName with ${if (sourceCard.isFaceDown) "face-down permanent" else sourceCard.name}",
                    refs
                )
            }
            is GameAction.RemoveArrowsFromCard -> {
                val card = before.cards.firstOrNull { it.instanceId == action.cardId } ?: return null
                LogSpec(
                    playerName(card.controllerId),
                    "Removed arrows from ${if (card.isFaceDown) "face-down permanent" else card.name}",
                    if (card.isFaceDown) emptyList() else listOf(card.toLogCardRef())
                )
            }
            is GameAction.ClearAllArrows -> {
                LogSpec(activeName, "Cleared all targeting arrows")
            }
            is GameAction.RollDie -> {
                val pName = playerName(action.playerId)
                val rollText = if (action.sides == 2) {
                    val coin = if (action.result == 1) "HEADS" else "TAILS"
                    "Flipped a coin → $coin"
                } else {
                    "Rolled d${action.sides} → ${action.result}"
                }
                LogSpec(pName, rollText)
            }
            is GameAction.JoinSeat -> {
                LogSpec(action.playerName, "Joined seat (${action.playerId}) via P2P")
            }
        }

        return GameLogEntry(
            id = "${action.timestamp}_${after.actionLog.size}",
            turnNumber = after.turnNumber,
            phase = after.currentPhase,
            actorName = spec.actor,
            message = spec.message,
            mentionedCards = spec.refs,
            timestamp = action.timestamp,
            matchElapsedSeconds = if (action is GameAction.StartMatch) 0L else after.elapsedMatchSeconds,
            privateViewerPlayerId = spec.privateViewerPlayerId,
            privateMessage = spec.privateMessage,
            privateMentionedCards = spec.privateRefs
        )
    }

    private fun handleStartMatch(action: GameAction.StartMatch): MatchState {
        val random = Random(action.randomSeed)
        val processedCards = mutableListOf<CardInstance>()

        for (player in action.players) {
            val playerCards = action.initialCards.filter {
                it.ownerId == player.playerId && !it.isToken
            }.map {
                it.copy(
                    isTapped = false,
                    isFaceDown = false,
                    isTransformed = false,
                    counters = emptyMap(),
                    powerMod = 0,
                    toughnessMod = 0,
                    doesNotUntap = false,
                    annotation = null,
                    attachedToCardId = null
                )
            }

            val commandCards = playerCards
                .filter { it.zone == GameZone.COMMAND }
                .map { it.copy(zone = GameZone.COMMAND, controllerId = player.playerId) }

            val sideboardCards = playerCards
                .filter { it.zone == GameZone.SIDEBOARD }
                .map { it.copy(zone = GameZone.SIDEBOARD, controllerId = player.playerId) }

            val libraryPool = playerCards
                .filter { it.zone != GameZone.COMMAND && it.zone != GameZone.SIDEBOARD }
                .map { it.copy(zone = GameZone.LIBRARY, controllerId = player.playerId) }
                .shuffled(random)

            val handSize = action.startingHandSize.coerceAtLeast(0)
            val drawnHand = libraryPool.take(handSize).map { it.copy(zone = GameZone.HAND) }
            val remainingLibrary = libraryPool.drop(handSize)

            processedCards.addAll(commandCards)
            processedCards.addAll(sideboardCards)
            processedCards.addAll(drawnHand)
            processedCards.addAll(remainingLibrary)
        }

        val allDefaultColors = action.players.all { it.seatColorIndex == 0 }
        val resetPlayers = action.players.mapIndexed { idx, p ->
            p.copy(
                manaPool = emptyMap(),
                manaPoolLocked = false,
                stormCount = 0,
                commanderCastCount = 0,
                commanderCastCounts = emptyMap(),
                revealTopOfLibrary = false,
                seatColorIndex = if (allDefaultColors) idx % 4 else p.seatColorIndex
            )
        }
        val firstPlayerId = action.startingPlayerId
            ?.takeIf { candidate -> resetPlayers.any { it.playerId == candidate } }
            ?: resetPlayers.firstOrNull()?.playerId.orEmpty()
        return MatchState(
            matchId = action.matchId,
            players = resetPlayers,
            activePlayerId = firstPlayerId,
            currentPhase = TurnPhase.MAIN_1,
            turnNumber = 1,
            cards = processedCards,
            arrows = emptyList(),
            activeReveal = null,
            pendingControlRequest = null,
            pendingControlRequests = emptyList(),
            activePriorityAlert = null,
            activePriorityAlerts = emptyList(),
            concededPlayerIds = emptySet(),
            eliminationOrder = emptyList(),
            absentExemptPlayerIds = emptySet(),
            isMultiplayerMatch = action.isMultiplayerMatch,
            allowUndo = action.allowUndo,
            allowUndoDuringOtherTurns = action.allowUndoDuringOtherTurns,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleJoinSeat(state: MatchState, action: GameAction.JoinSeat): MatchState {
        val existingPlayer = state.playerById(action.playerId)
        val updatedPlayers = if (existingPlayer != null) {
            state.players.map { player ->
                if (player.playerId == action.playerId) {
                    player.copy(
                        name = action.playerName,
                        friendCode = action.friendCode ?: player.friendCode
                    )
                } else {
                    player
                }
            }
        } else {
            state.players + PlayerState(
                playerId = action.playerId,
                name = action.playerName,
                life = action.startingLife,
                friendCode = action.friendCode,
                seatColorIndex = state.players.size % 4
            )
        }

        val seatHasMidGameCards = state.cards.any {
            it.ownerId == action.playerId &&
                (it.zone == GameZone.BATTLEFIELD || it.zone == GameZone.GRAVEYARD || it.zone == GameZone.EXILE)
        }
        val shouldLoadDeck = action.deckCards.isNotEmpty() &&
            (action.replaceDeckIfFreshSeat && !seatHasMidGameCards && state.turnNumber <= 1 ||
                state.cards.none { it.ownerId == action.playerId })

        if (!shouldLoadDeck) {
            return state.copy(
                players = updatedPlayers,
                lastUpdatedTimestamp = action.timestamp
            )
        }

        val random = Random(action.randomSeed)
        val otherPlayersCards = state.cards.filterNot { it.ownerId == action.playerId }
        val normalizedIncoming = action.deckCards
            .filter { !it.isToken }
            .map {
                it.copy(
                    ownerId = action.playerId,
                    controllerId = action.playerId,
                    isTapped = false,
                    isFaceDown = false,
                    isTransformed = false,
                    counters = emptyMap(),
                    powerMod = 0,
                    toughnessMod = 0,
                    doesNotUntap = false,
                    annotation = null,
                    attachedToCardId = null
                )
            }

        val commandCards = normalizedIncoming
            .filter { it.zone == GameZone.COMMAND }
            .map { it.copy(zone = GameZone.COMMAND) }

        val sideboardCards = normalizedIncoming
            .filter { it.zone == GameZone.SIDEBOARD }
            .map { it.copy(zone = GameZone.SIDEBOARD) }

        val libraryPool = normalizedIncoming
            .filter { it.zone != GameZone.COMMAND && it.zone != GameZone.SIDEBOARD }
            .map { it.copy(zone = GameZone.LIBRARY) }
            .shuffled(random)

        val handSize = action.startingHandSize.coerceAtLeast(0)
        val drawnHand = libraryPool.take(handSize).map { it.copy(zone = GameZone.HAND) }
        val remainingLibrary = libraryPool.drop(handSize)

        val updatedCards = otherPlayersCards + commandCards + sideboardCards + drawnHand + remainingLibrary
        return state.copy(
            players = updatedPlayers,
            cards = updatedCards,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleDrawCard(state: MatchState, action: GameAction.DrawCard): MatchState {
        if (action.count <= 0) return state
        val libraryIdsToDraw = state.cards
            .asSequence()
            .filter { it.controllerId == action.playerId && it.zone == GameZone.LIBRARY }
            .take(action.count)
            .map { it.instanceId }
            .toSet()

        if (libraryIdsToDraw.isEmpty()) return state

        val updatedCards = state.cards.map { card ->
            if (card.instanceId in libraryIdsToDraw) {
                card.copy(
                    zone = GameZone.HAND,
                    controllerId = card.ownerId,
                    isTapped = false,
                    isFaceDown = false,
                    isTransformed = false,
                    counters = emptyMap(),
                    powerMod = 0,
                    toughnessMod = 0,
                    doesNotUntap = false,
                    annotation = null,
                    attachedToCardId = null
                )
            } else {
                card
            }
        }
        return state.copy(cards = updatedCards, lastUpdatedTimestamp = action.timestamp)
    }

    private fun handleMulligan(state: MatchState, action: GameAction.Mulligan): MatchState {
        val random = Random(action.randomSeed)
        val otherCards = state.cards.filterNot {
            it.controllerId == action.playerId &&
                (it.zone == GameZone.HAND || it.zone == GameZone.LIBRARY)
        }
        val combinedPool = state.cards.filter {
            it.controllerId == action.playerId &&
                (it.zone == GameZone.HAND || it.zone == GameZone.LIBRARY) &&
                !it.isToken
        }.map {
            it.copy(
                zone = GameZone.LIBRARY,
                controllerId = it.ownerId,
                isTapped = false,
                isFaceDown = false,
                isTransformed = false,
                counters = emptyMap(),
                powerMod = 0,
                toughnessMod = 0,
                doesNotUntap = false,
                annotation = null,
                attachedToCardId = null
            )
        }.shuffled(random)

        val handCount = action.handSize.coerceAtLeast(0)
        val newHand = combinedPool.take(handCount).map { it.copy(zone = GameZone.HAND) }
        val newLibrary = combinedPool.drop(handCount)

        return state.copy(
            cards = otherCards + newHand + newLibrary,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleMoveCard(state: MatchState, action: GameAction.MoveCard): MatchState {
        val targetCard = state.cards.firstOrNull { it.instanceId == action.instanceId } ?: return state
        val leavingBattlefield = targetCard.zone == GameZone.BATTLEFIELD && action.targetZone != GameZone.BATTLEFIELD

        val filteredArrows = if (action.targetZone !in ARROW_VALID_ZONES) {
            state.arrows.filterNot {
                it.sourceCardId == action.instanceId || it.targetId == action.instanceId
            }
        } else {
            state.arrows
        }

        val remainingControlRequests = state.effectiveControlRequests()
            .filterNot { it.cardInstanceId == action.instanceId }
        val clearedControlRequest = remainingControlRequests.lastOrNull()

        val castingCommander = targetCard.zone == GameZone.COMMAND &&
            (action.targetZone == GameZone.BATTLEFIELD || action.targetZone == GameZone.STACK)
        val castingToStack = targetCard.zone != GameZone.STACK &&
            targetCard.zone != GameZone.BATTLEFIELD &&
            action.targetZone == GameZone.STACK
        val casterId = action.newControllerId ?: targetCard.controllerId

        val updatedPlayers = if (castingCommander || castingToStack) {
            state.players.map { player ->
                var p = player
                if (castingCommander && p.playerId == targetCard.ownerId) {
                    val updatedCastMap = p.commanderCastCounts.toMutableMap()
                    updatedCastMap[targetCard.name] = (updatedCastMap[targetCard.name] ?: 0) + 1
                    p = p.copy(
                        commanderCastCount = p.commanderCastCount + 1,
                        commanderCastCounts = updatedCastMap
                    )
                }
                if (castingToStack && p.playerId == casterId) {
                    p = p.copy(stormCount = p.stormCount + 1)
                }
                p
            }
        } else {
            state.players
        }

        val remaining = state.cards
            .filterNot { it.instanceId == action.instanceId }
            .map { other ->
                if (leavingBattlefield && other.attachedToCardId == action.instanceId) {
                    other.copy(attachedToCardId = null)
                } else {
                    other
                }
            }

        if (targetCard.isToken && leavingBattlefield) {
            return state.copy(
                players = updatedPlayers,
                cards = remaining,
                arrows = filteredArrows,
                pendingControlRequest = clearedControlRequest,
                pendingControlRequests = remainingControlRequests,
                lastUpdatedTimestamp = action.timestamp
            )
        }

        val updatedCard = when (action.targetZone) {
            GameZone.BATTLEFIELD -> {
                val enteringBattlefield = targetCard.zone != GameZone.BATTLEFIELD
                val assignedRow = action.targetRow
                    ?: if (enteringBattlefield) {
                        if (action.isFaceDown) BattlefieldRow.FRONTLINE
                        else BattlefieldRow.defaultRowForTypeLine(targetCard.typeLine)
                    } else {
                        targetCard.row
                    }
                targetCard.copy(
                    zone = GameZone.BATTLEFIELD,
                    controllerId = action.newControllerId ?: targetCard.controllerId,
                    row = assignedRow,
                    isTapped = if (enteringBattlefield) action.enterTapped else targetCard.isTapped,
                    isFaceDown = if (enteringBattlefield) action.isFaceDown else targetCard.isFaceDown,
                    xPercent = (action.xPercent ?: targetCard.xPercent).coerceIn(0.05f, 0.95f),
                    yPercent = (action.yPercent ?: targetCard.yPercent).coerceIn(0.05f, 0.95f)
                )
            }
            GameZone.STACK -> {
                targetCard.copy(
                    zone = GameZone.STACK,
                    controllerId = action.newControllerId ?: targetCard.controllerId,
                    isTapped = false,
                    isFaceDown = action.isFaceDown,
                    isTransformed = false,
                    counters = emptyMap(),
                    powerMod = 0,
                    toughnessMod = 0,
                    doesNotUntap = false,
                    annotation = null,
                    attachedToCardId = null
                )
            }
            else -> {
                // Strict MTG rule: non-Battlefield, non-Stack zones ALWAYS belong to card.ownerId!
                targetCard.copy(
                    zone = action.targetZone,
                    controllerId = targetCard.ownerId,
                    isTapped = false,
                    isFaceDown = action.isFaceDown && action.targetZone == GameZone.EXILE,
                    isTransformed = false,
                    counters = emptyMap(),
                    powerMod = 0,
                    toughnessMod = 0,
                    doesNotUntap = false,
                    annotation = null,
                    attachedToCardId = null
                )
            }
        }

        val newCards = if (action.targetZone == GameZone.LIBRARY) {
            val libOwner = updatedCard.ownerId
            val offsetFromTop = action.libraryOffsetFromTop
            if (action.toBottomOfLibrary) {
                remaining + updatedCard
            } else if (offsetFromTop != null && offsetFromTop > 0) {
                val ownerLibrary = remaining.filter {
                    it.controllerId == libOwner && it.zone == GameZone.LIBRARY
                }.toMutableList()
                val nonOwnerLibrary = remaining.filterNot {
                    it.controllerId == libOwner && it.zone == GameZone.LIBRARY
                }
                val insertIndex = offsetFromTop.coerceIn(0, ownerLibrary.size)
                ownerLibrary.add(insertIndex, updatedCard)
                nonOwnerLibrary + ownerLibrary
            } else {
                listOf(updatedCard) + remaining
            }
        } else {
            remaining + updatedCard
        }

        return state.copy(
            players = updatedPlayers,
            cards = newCards,
            arrows = filteredArrows,
            pendingControlRequest = clearedControlRequest,
            pendingControlRequests = remainingControlRequests,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleMoveCardAndShuffle(
        state: MatchState,
        action: GameAction.MoveCardAndShuffle
    ): MatchState {
        val targetCard = state.cards.firstOrNull { it.instanceId == action.cardId } ?: return state
        val movedState = handleMoveCard(
            state,
            GameAction.MoveCard(
                instanceId = action.cardId,
                targetZone = action.targetZone,
                enterTapped = action.enterTapped,
                timestamp = action.timestamp
            )
        )
        return handleShuffleLibrary(
            movedState,
            GameAction.ShuffleLibrary(
                playerId = targetCard.ownerId,
                randomSeed = action.randomSeed,
                timestamp = action.timestamp
            )
        )
    }

    private fun handleTapCard(state: MatchState, action: GameAction.TapCard): MatchState {
        val updatedCards = state.cards.map { card ->
            if (card.instanceId == action.instanceId) {
                card.copy(isTapped = action.tapped ?: !card.isTapped)
            } else {
                card
            }
        }
        return state.copy(cards = updatedCards, lastUpdatedTimestamp = action.timestamp)
    }

    private fun handleUntapAll(state: MatchState, action: GameAction.UntapAll): MatchState {
        val updatedCards = state.cards.map { card ->
            if (card.controllerId == action.playerId &&
                card.zone == GameZone.BATTLEFIELD &&
                !card.doesNotUntap
            ) {
                card.copy(isTapped = false)
            } else {
                card
            }
        }
        return state.copy(cards = updatedCards, lastUpdatedTimestamp = action.timestamp)
    }

    private fun handleTransformCard(state: MatchState, action: GameAction.TransformCard): MatchState {
        val updatedCards = state.cards.map { card ->
            if (card.instanceId == action.instanceId) {
                if (action.toggleFaceDown) {
                    card.copy(isFaceDown = !card.isFaceDown)
                } else if (card.backImageUri != null) {
                    card.copy(isTransformed = !card.isTransformed)
                } else {
                    card.copy(isFaceDown = !card.isFaceDown)
                }
            } else {
                card
            }
        }
        return state.copy(cards = updatedCards, lastUpdatedTimestamp = action.timestamp)
    }

    private fun handleModifyCounter(state: MatchState, action: GameAction.ModifyCounter): MatchState {
        val opposingCounterPair = mapOf(
            "+1/+1" to "-1/-1",
            "-1/-1" to "+1/+1",
            "+1/+0" to "-1/+0",
            "-1/+0" to "+1/+0",
            "+0/+1" to "+0/-1",
            "+0/-1" to "+0/+1"
        )
        val updatedCards = state.cards.map { card ->
            if (card.instanceId == action.instanceId) {
                val updatedCounters = card.counters.toMutableMap()
                val oppositeType = opposingCounterPair[action.counterType]
                if (action.delta > 0 && oppositeType != null && (updatedCounters[oppositeType] ?: 0) > 0) {
                    var remainingToAdd = action.delta
                    val currentOpposite = updatedCounters[oppositeType] ?: 0
                    val cancelled = minOf(remainingToAdd, currentOpposite)
                    val nextOpposite = currentOpposite - cancelled
                    if (nextOpposite <= 0) {
                        updatedCounters.remove(oppositeType)
                    } else {
                        updatedCounters[oppositeType] = nextOpposite
                    }
                    remainingToAdd -= cancelled
                    if (remainingToAdd > 0) {
                        val nextTarget = (updatedCounters[action.counterType] ?: 0) + remainingToAdd
                        updatedCounters[action.counterType] = nextTarget
                    }
                } else {
                    val nextValue = (updatedCounters[action.counterType] ?: 0) + action.delta
                    if (nextValue <= 0) {
                        updatedCounters.remove(action.counterType)
                    } else {
                        updatedCounters[action.counterType] = nextValue
                    }
                }
                card.copy(counters = updatedCounters)
            } else {
                card
            }
        }
        return state.copy(cards = updatedCards, lastUpdatedTimestamp = action.timestamp)
    }

    private fun handleSpawnToken(state: MatchState, action: GameAction.SpawnToken): MatchState {
        val tokenCard = CardInstance(
            instanceId = action.instanceId,
            oracleId = action.oracleId,
            name = action.name,
            manaCost = action.manaCost,
            typeLine = action.typeLine,
            oracleText = action.oracleText,
            power = action.power,
            toughness = action.toughness,
            imageUri = action.imageUri,
            backImageUri = null,
            allPartsJson = null,
            ownerId = action.controllerId,
            controllerId = action.controllerId,
            zone = GameZone.BATTLEFIELD,
            isTapped = action.enterTapped,
            isToken = true,
            row = BattlefieldRow.defaultRowForTypeLine(action.typeLine)
        )
        return state.copy(
            cards = state.cards + tokenCard,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleCloneCard(state: MatchState, action: GameAction.CloneCard): MatchState {
        val source = state.cards.firstOrNull { it.instanceId == action.sourceCardId } ?: return state
        val controller = action.controllerId ?: source.controllerId
        val copyToken = source.copy(
            instanceId = action.newInstanceId,
            ownerId = controller,
            controllerId = controller,
            zone = GameZone.BATTLEFIELD,
            isTapped = false,
            isFaceDown = false,
            isToken = true,
            counters = emptyMap(),
            powerMod = 0,
            toughnessMod = 0,
            doesNotUntap = false,
            annotation = "Copy",
            attachedToCardId = null,
            row = BattlefieldRow.defaultRowForTypeLine(source.typeLine)
        )
        return state.copy(
            cards = state.cards + copyToken,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleAttachCard(state: MatchState, action: GameAction.AttachCard): MatchState {
        if (action.sourceCardId == action.targetCardId) return state
        val source = state.cards.firstOrNull { it.instanceId == action.sourceCardId } ?: return state
        if (source.zone != GameZone.BATTLEFIELD) return state

        val validTargetId = action.targetCardId?.takeIf { targetId ->
            state.cards.any {
                it.instanceId == targetId &&
                    it.zone == GameZone.BATTLEFIELD &&
                    it.attachedToCardId != action.sourceCardId
            }
        }
        val targetCard = validTargetId?.let { tid -> state.cards.firstOrNull { it.instanceId == tid } }

        val updatedCards = state.cards.map { card ->
            if (card.instanceId == action.sourceCardId) {
                val crossPlayerNote = if (targetCard != null && targetCard.controllerId != card.controllerId) {
                    "On: ${if (targetCard.isFaceDown) "Face-Down" else targetCard.name}"
                } else if (validTargetId == null && card.annotation?.startsWith("On: ") == true) {
                    null
                } else {
                    card.annotation
                }
                card.copy(
                    attachedToCardId = validTargetId,
                    annotation = crossPlayerNote,
                    row = if (targetCard != null && targetCard.controllerId == card.controllerId) {
                        targetCard.row
                    } else {
                        BattlefieldRow.defaultRowForTypeLine(card.typeLine)
                    }
                )
            } else {
                card
            }
        }
        return state.copy(
            cards = updatedCards,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleUpdateCardMetadata(
        state: MatchState,
        action: GameAction.UpdateCardMetadata
    ): MatchState {
        val updatedCards = state.cards.map { card ->
            if (card.instanceId == action.instanceId) {
                val nextPowerMod = if (action.resetTempPt) 0 else card.powerMod + action.powerModDelta
                val nextToughMod = if (action.resetTempPt) 0 else card.toughnessMod + action.toughnessModDelta
                val nextNoUntap = if (action.toggleDoesNotUntap) !card.doesNotUntap else card.doesNotUntap
                val nextAnnotation = if (action.updateAnnotation) {
                    action.setAnnotation?.trim()?.takeIf { it.isNotEmpty() }
                } else {
                    card.annotation
                }
                card.copy(
                    powerMod = nextPowerMod,
                    toughnessMod = nextToughMod,
                    doesNotUntap = nextNoUntap,
                    annotation = nextAnnotation
                )
            } else {
                card
            }
        }
        return state.copy(
            cards = updatedCards,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleUpdateLife(state: MatchState, action: GameAction.UpdateLife): MatchState {
        val updatedPlayers = state.players.map { player ->
            if (player.playerId == action.playerId) {
                player.copy(
                    life = player.life + action.delta,
                    poisonCounters = (player.poisonCounters + action.poisonDelta).coerceAtLeast(0)
                )
            } else {
                player
            }
        }
        return state.copy(players = updatedPlayers, lastUpdatedTimestamp = action.timestamp)
    }

    private fun handleUpdateCommanderDamage(
        state: MatchState,
        action: GameAction.UpdateCommanderDamage
    ): MatchState {
        val updatedPlayers = state.players.map { player ->
            if (player.playerId == action.playerId) {
                val updatedMap = player.commanderDamageReceived.toMutableMap()
                val oldVal = updatedMap[action.commanderName] ?: 0
                val newVal = (oldVal + action.delta).coerceAtLeast(0)
                val actualDelta = newVal - oldVal
                if (newVal == 0) {
                    updatedMap.remove(action.commanderName)
                } else {
                    updatedMap[action.commanderName] = newVal
                }
                player.copy(
                    life = if (action.alsoAdjustLife) player.life - actualDelta else player.life,
                    commanderDamageReceived = updatedMap
                )
            } else {
                player
            }
        }
        return state.copy(players = updatedPlayers, lastUpdatedTimestamp = action.timestamp)
    }

    private fun handleUpdateManaPool(
        state: MatchState,
        action: GameAction.UpdateManaPool
    ): MatchState {
        val updatedPlayers = state.players.map { player ->
            if (player.playerId == action.playerId) {
                when {
                    action.toggleLock -> player.copy(manaPoolLocked = !player.manaPoolLocked)
                    action.clearAll -> player.copy(manaPool = emptyMap())
                    else -> {
                        val pool = player.manaPool.toMutableMap()
                        val next = ((pool[action.symbol] ?: 0) + action.delta).coerceAtLeast(0)
                        if (next == 0) {
                            pool.remove(action.symbol)
                        } else {
                            pool[action.symbol] = next
                        }
                        player.copy(manaPool = pool)
                    }
                }
            } else {
                player
            }
        }
        return state.copy(players = updatedPlayers, lastUpdatedTimestamp = action.timestamp)
    }

    private fun handleUpdatePlayerCounters(
        state: MatchState,
        action: GameAction.UpdatePlayerCounters
    ): MatchState {
        val updatedPlayers = state.players.map { player ->
            if (player.playerId == action.playerId) {
                val nextCastCounts = if (action.commanderCastDelta != 0 && !action.commanderCastKey.isNullOrBlank()) {
                    val map = player.commanderCastCounts.toMutableMap()
                    val base = map[action.commanderCastKey] ?: 0
                    val updated = (base + action.commanderCastDelta).coerceAtLeast(0)
                    if (updated == 0) map.remove(action.commanderCastKey) else map[action.commanderCastKey] = updated
                    map
                } else {
                    player.commanderCastCounts
                }
                val nextCastCount = when {
                    action.commanderCastDelta != 0 && !action.commanderCastKey.isNullOrBlank() ->
                        nextCastCounts.values.sum()
                    else ->
                        (player.commanderCastCount + action.commanderCastDelta).coerceAtLeast(0)
                }
                player.copy(
                    energyCounters = (player.energyCounters + action.energyDelta).coerceAtLeast(0),
                    experienceCounters = (player.experienceCounters + action.experienceDelta).coerceAtLeast(0),
                    commanderCastCount = nextCastCount,
                    commanderCastCounts = nextCastCounts,
                    stormCount = (player.stormCount + action.stormDelta).coerceAtLeast(0),
                    revealTopOfLibrary = if (action.toggleRevealTopOfLibrary) {
                        !player.revealTopOfLibrary
                    } else {
                        player.revealTopOfLibrary
                    }
                )
            } else {
                player
            }
        }
        return state.copy(players = updatedPlayers, lastUpdatedTimestamp = action.timestamp)
    }

    private fun handleSetActiveStartingPlayer(
        state: MatchState,
        action: GameAction.SetActiveStartingPlayer
    ): MatchState {
        if (state.players.none { it.playerId == action.targetPlayerId }) return state
        return state.copy(
            activePlayerId = action.targetPlayerId,
            currentPhase = TurnPhase.MAIN_1,
            activePriorityAlert = null,
            activePriorityAlerts = emptyList(),
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleAdvancePhase(state: MatchState, action: GameAction.AdvancePhase): MatchState {
        if (state.players.isEmpty()) return state

        val nextPhase = when {
            action.passTurn -> TurnPhase.UNTAP
            action.targetPhase != null -> action.targetPhase
            else -> state.currentPhase.nextPhase()
        }
        val isNewTurn = action.passTurn || (action.targetPhase == null && nextPhase == TurnPhase.UNTAP)

        if (!isNewTurn) {
            var workingState = state
            if (nextPhase == TurnPhase.UNTAP && state.currentPhase != TurnPhase.UNTAP) {
                workingState = handleUntapAll(
                    workingState,
                    GameAction.UntapAll(playerId = state.activePlayerId, timestamp = action.timestamp)
                )
            } else if (nextPhase == TurnPhase.DRAW && state.currentPhase != TurnPhase.DRAW) {
                workingState = handleDrawCard(
                    workingState,
                    GameAction.DrawCard(
                        playerId = state.activePlayerId,
                        count = 1,
                        timestamp = action.timestamp
                    )
                )
            }
            val clearedPoolPlayers = workingState.players.map {
                if (it.manaPoolLocked) it else it.copy(manaPool = emptyMap())
            }
            return workingState.copy(
                players = clearedPoolPlayers,
                currentPhase = nextPhase,
                arrows = emptyList(),
                activePriorityAlert = null,
                activePriorityAlerts = emptyList(),
                lastUpdatedTimestamp = action.timestamp
            )
        }

        val activeSeats = state.players.filter { it.playerId !in state.concededPlayerIds }
            .ifEmpty { state.players }
        val currentIdx = activeSeats.indexOfFirst { it.playerId == state.activePlayerId }
        val nextPlayer = if (currentIdx >= 0) {
            activeSeats[(currentIdx + 1) % activeSeats.size]
        } else {
            // Active player just conceded; find the next non-conceded seat clockwise from their original slot
            val fullIdx = state.players.indexOfFirst { it.playerId == state.activePlayerId }.coerceAtLeast(0)
            var found: PlayerState? = null
            for (step in 1..state.players.size) {
                val candidate = state.players[(fullIdx + step) % state.players.size]
                if (candidate.playerId !in state.concededPlayerIds) {
                    found = candidate
                    break
                }
            }
            found ?: activeSeats.first()
        }
        val nextTurnNumber = state.turnNumber + 1

        val cleanedAndUntappedCards = state.cards.map { card ->
            val shouldUntap = card.controllerId == nextPlayer.playerId &&
                card.zone == GameZone.BATTLEFIELD &&
                !card.doesNotUntap
            card.copy(
                isTapped = if (shouldUntap) false else card.isTapped,
                powerMod = 0,
                toughnessMod = 0
            )
        }

        val resetTurnPlayers = state.players.map {
            it.copy(
                manaPool = if (it.manaPoolLocked) it.manaPool else emptyMap(),
                stormCount = 0
            )
        }

        return state.copy(
            players = resetTurnPlayers,
            activePlayerId = nextPlayer.playerId,
            currentPhase = TurnPhase.UNTAP,
            turnNumber = nextTurnNumber,
            cards = cleanedAndUntappedCards,
            arrows = emptyList(),
            activePriorityAlert = null,
            activePriorityAlerts = emptyList(),
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleShuffleLibrary(state: MatchState, action: GameAction.ShuffleLibrary): MatchState {
        val random = Random(action.randomSeed)
        val nonLibrary = state.cards.filterNot {
            it.controllerId == action.playerId && it.zone == GameZone.LIBRARY
        }
        val shuffledLibrary = state.cards.filter {
            it.controllerId == action.playerId && it.zone == GameZone.LIBRARY
        }.shuffled(random)

        return state.copy(
            cards = nonLibrary + shuffledLibrary,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleScryMillTop(state: MatchState, action: GameAction.ScryMillTop): MatchState {
        val playerLibrary = state.cards.filter {
            it.controllerId == action.playerId && it.zone == GameZone.LIBRARY
        }.toMutableList()
        val otherCards = state.cards.filterNot {
            it.controllerId == action.playerId && it.zone == GameZone.LIBRARY
        }.toMutableList()

        if (action.millCount > 0) {
            val milled = playerLibrary.take(action.millCount).map {
                it.copy(
                    zone = GameZone.GRAVEYARD,
                    controllerId = it.ownerId,
                    isTapped = false,
                    isFaceDown = false,
                    isTransformed = false,
                    counters = emptyMap(),
                    powerMod = 0,
                    toughnessMod = 0,
                    doesNotUntap = false,
                    annotation = null,
                    attachedToCardId = null
                )
            }
            repeat(milled.size) { playerLibrary.removeAt(0) }
            otherCards.addAll(milled)
        }

        if (action.putOnBottomInstanceIds.isNotEmpty() || action.keepOnTopInstanceIds.isNotEmpty()) {
            val affectedIds = (action.putOnBottomInstanceIds + action.keepOnBottomOrTopSet(action.keepOnTopInstanceIds))
            val byId = playerLibrary.filter { it.instanceId in affectedIds }.associateBy { it.instanceId }
            playerLibrary.removeAll { it.instanceId in affectedIds }

            val topOrdered = action.keepOnTopInstanceIds.mapNotNull { byId[it] }
            val bottomOrdered = action.putOnBottomInstanceIds.mapNotNull { byId[it] }
            playerLibrary.addAll(0, topOrdered)
            playerLibrary.addAll(bottomOrdered)
        }

        return state.copy(
            cards = otherCards + playerLibrary,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun GameAction.ScryMillTop.keepOnBottomOrTopSet(topIds: List<String>): Set<String> =
        (putOnBottomInstanceIds + topIds).toSet()

    private fun handleExileTopCards(
        state: MatchState,
        action: GameAction.ExileTopCards
    ): MatchState {
        if (action.count <= 0) return state
        val topIds = state.cards
            .asSequence()
            .filter { it.controllerId == action.playerId && it.zone == GameZone.LIBRARY }
            .take(action.count)
            .map { it.instanceId }
            .toSet()

        if (topIds.isEmpty()) return state

        val updatedCards = state.cards.map { card ->
            if (card.instanceId in topIds) {
                card.copy(
                    zone = GameZone.EXILE,
                    controllerId = card.ownerId,
                    isTapped = false,
                    isFaceDown = action.isFaceDown,
                    isTransformed = false,
                    counters = emptyMap(),
                    powerMod = 0,
                    toughnessMod = 0,
                    doesNotUntap = false,
                    annotation = null,
                    attachedToCardId = null
                )
            } else {
                card
            }
        }
        return state.copy(cards = updatedCards, lastUpdatedTimestamp = action.timestamp)
    }

    private fun handleDiscardRandom(
        state: MatchState,
        action: GameAction.DiscardRandom
    ): MatchState {
        if (action.count <= 0) return state
        val random = Random(action.randomSeed)
        val handCards = state.cards.filter {
            it.controllerId == action.playerId && it.zone == GameZone.HAND
        }
        if (handCards.isEmpty()) return state

        val chosenIds = handCards
            .shuffled(random)
            .take(action.count)
            .map { it.instanceId }
            .toSet()

        val updatedCards = state.cards.map { card ->
            if (card.instanceId in chosenIds) {
                card.copy(
                    zone = GameZone.GRAVEYARD,
                    controllerId = card.ownerId,
                    isTapped = false,
                    isFaceDown = false,
                    isTransformed = false,
                    counters = emptyMap(),
                    powerMod = 0,
                    toughnessMod = 0,
                    doesNotUntap = false,
                    annotation = null,
                    attachedToCardId = null
                )
            } else {
                card
            }
        }
        return state.copy(cards = updatedCards, lastUpdatedTimestamp = action.timestamp)
    }

    private fun handleRevealCards(
        state: MatchState,
        action: GameAction.RevealCards
    ): MatchState {
        val playerName = state.playerById(action.playerId)?.name ?: "Player"
        val idSet = action.cardInstanceIds.toSet()
        val refs = state.cards
            .filter { it.instanceId in idSet }
            .map { it.toLogCardRef() }
        val event = RevealedCardsEvent(
            eventId = "reveal_${action.timestamp}",
            revealerPlayerId = action.playerId,
            revealerName = playerName,
            title = action.title,
            cards = refs,
            dismissedByPlayerIds = emptySet(),
            timestamp = action.timestamp
        )
        return state.copy(
            activeReveal = event,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleDismissReveal(
        state: MatchState,
        action: GameAction.DismissReveal
    ): MatchState {
        val active = state.activeReveal ?: return state
        val nextDismissed = active.dismissedByPlayerIds + action.playerId
        val activePlayerIds = state.activeNonConcededPlayers().map { it.playerId }.toSet()
            .ifEmpty { state.players.map { it.playerId }.toSet() }
        val nextReveal = if (nextDismissed.containsAll(activePlayerIds)) {
            null
        } else {
            active.copy(dismissedByPlayerIds = nextDismissed)
        }
        return state.copy(
            activeReveal = nextReveal,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleSendPriorityAlert(
        state: MatchState,
        action: GameAction.SendPriorityAlert
    ): MatchState {
        val senderName = state.playerById(action.playerId)?.name ?: "Opponent"
        val alert = PriorityAlert(
            alertId = "prio_${action.playerId}_${action.timestamp}",
            senderPlayerId = action.playerId,
            senderName = senderName,
            message = action.message,
            timestamp = action.timestamp
        )
        val nextAlerts = state.effectivePriorityAlerts()
            .filterNot { it.senderPlayerId == action.playerId } + alert
        return state.copy(
            activePriorityAlert = nextAlerts.lastOrNull(),
            activePriorityAlerts = nextAlerts,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleDismissPriorityAlert(
        state: MatchState,
        action: GameAction.DismissPriorityAlert
    ): MatchState {
        val current = state.effectivePriorityAlerts()
        val remaining = when {
            action.alertId != null -> current.filterNot { it.alertId == action.alertId }
            action.senderPlayerId != null -> current.filterNot { it.senderPlayerId == action.senderPlayerId }
            else -> emptyList()
        }
        return state.copy(
            activePriorityAlert = remaining.lastOrNull(),
            activePriorityAlerts = remaining,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleRequestCardControl(
        state: MatchState,
        action: GameAction.RequestCardControl
    ): MatchState {
        val card = state.cards.firstOrNull { it.instanceId == action.cardId } ?: return state
        if (card.zone != GameZone.BATTLEFIELD || card.controllerId == action.requesterId) return state
        val requesterName = state.playerById(action.requesterId)?.name ?: "Opponent"
        val request = ControlRequest(
            requestId = "ctrl_${action.requesterId}_${action.timestamp}",
            requesterPlayerId = action.requesterId,
            requesterName = requesterName,
            cardInstanceId = card.instanceId,
            cardName = if (card.isFaceDown) "Face-Down Permanent" else card.name,
            currentControllerId = card.controllerId,
            timestamp = action.timestamp
        )
        val nextRequests = state.effectiveControlRequests().filterNot {
            it.cardInstanceId == card.instanceId && it.requesterPlayerId == action.requesterId
        } + request
        return state.copy(
            pendingControlRequest = nextRequests.lastOrNull(),
            pendingControlRequests = nextRequests,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleRespondControlRequest(
        state: MatchState,
        action: GameAction.RespondControlRequest
    ): MatchState {
        val currentRequests = state.effectiveControlRequests()
        val req = if (action.requestId != null) {
            currentRequests.firstOrNull { it.requestId == action.requestId }
        } else {
            currentRequests.firstOrNull { it.currentControllerId == action.responderId }
        } ?: return state
        if (req.currentControllerId != action.responderId) return state

        val remainingRequests = currentRequests.filterNot { it.requestId == req.requestId }
        val baseWithoutReq = state.copy(
            pendingControlRequest = remainingRequests.lastOrNull(),
            pendingControlRequests = remainingRequests,
            lastUpdatedTimestamp = action.timestamp
        )
        if (!action.accept) {
            return baseWithoutReq
        }
        val moved = handleMoveCard(
            baseWithoutReq,
            GameAction.MoveCard(
                instanceId = req.cardInstanceId,
                targetZone = GameZone.BATTLEFIELD,
                newControllerId = req.requesterPlayerId,
                timestamp = action.timestamp
            )
        )
        val postMoveRequests = moved.effectiveControlRequests().filterNot {
            it.requestId == req.requestId || it.cardInstanceId == req.cardInstanceId
        }
        return moved.copy(
            pendingControlRequest = postMoveRequests.lastOrNull(),
            pendingControlRequests = postMoveRequests,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleConcedePlayer(
        state: MatchState,
        action: GameAction.ConcedePlayer
    ): MatchState {
        val concededId = action.playerId
        val updatedConceded = state.concededPlayerIds + concededId
        val updatedOrder = if (concededId in state.eliminationOrder) {
            state.eliminationOrder
        } else {
            state.eliminationOrder + concededId
        }

        // MTG Rule 800.4a cleanup for multiplayer pods:
        // - Remove tokens owned by the conceded player
        // - Move permanents/spells owned by the conceded player off the battlefield/stack to EXILE
        // - Return stolen permanents controlled by the conceded player back to their owner's control
        val removedOrLeavingIds = state.cards
            .filter {
                it.ownerId == concededId &&
                    (it.zone == GameZone.BATTLEFIELD || it.zone == GameZone.STACK)
            }
            .map { it.instanceId }
            .toSet()

        val cleanedCards = state.cards.mapNotNull { card ->
            when {
                card.ownerId == concededId && card.isToken &&
                    (card.zone == GameZone.BATTLEFIELD || card.zone == GameZone.STACK) -> null
                card.ownerId == concededId &&
                    (card.zone == GameZone.BATTLEFIELD || card.zone == GameZone.STACK) -> {
                    card.copy(
                        zone = GameZone.EXILE,
                        controllerId = concededId,
                        isTapped = false,
                        isFaceDown = false,
                        isTransformed = false,
                        counters = emptyMap(),
                        powerMod = 0,
                        toughnessMod = 0,
                        doesNotUntap = false,
                        annotation = null,
                        attachedToCardId = null
                    )
                }
                card.controllerId == concededId && card.ownerId != concededId &&
                    card.zone == GameZone.BATTLEFIELD -> {
                    card.copy(
                        controllerId = card.ownerId,
                        attachedToCardId = card.attachedToCardId?.takeUnless { it in removedOrLeavingIds }
                    )
                }
                card.attachedToCardId != null && card.attachedToCardId in removedOrLeavingIds -> {
                    card.copy(attachedToCardId = null)
                }
                else -> card
            }
        }

        val cleanedArrows = state.arrows.filterNot { arrow ->
            arrow.sourceCardId in removedOrLeavingIds ||
                arrow.targetId in removedOrLeavingIds ||
                arrow.targetId == "PLAYER_$concededId"
        }

        val cleanedControlRequests = state.effectiveControlRequests().filterNot { req ->
            req.requesterPlayerId == concededId ||
                req.currentControllerId == concededId ||
                req.cardInstanceId in removedOrLeavingIds
        }

        val cleanedPriorityAlerts = state.effectivePriorityAlerts().filterNot { alert ->
            alert.senderPlayerId == concededId
        }

        val nextState = state.copy(
            cards = cleanedCards,
            arrows = cleanedArrows,
            pendingControlRequest = cleanedControlRequests.lastOrNull(),
            pendingControlRequests = cleanedControlRequests,
            activePriorityAlert = cleanedPriorityAlerts.lastOrNull(),
            activePriorityAlerts = cleanedPriorityAlerts,
            concededPlayerIds = updatedConceded,
            eliminationOrder = updatedOrder,
            absentExemptPlayerIds = state.absentExemptPlayerIds - concededId,
            lastUpdatedTimestamp = action.timestamp
        )
        val remainingPlayers = state.players.filter { it.playerId !in updatedConceded }
        return if (state.activePlayerId == concededId && remainingPlayers.isNotEmpty()) {
            handleAdvancePhase(
                nextState,
                GameAction.AdvancePhase(passTurn = true, timestamp = action.timestamp)
            )
        } else {
            nextState
        }
    }

    private fun handleSetPlayerAbsentExempt(
        state: MatchState,
        action: GameAction.SetPlayerAbsentExempt
    ): MatchState {
        val nextExempt = if (action.exempt) {
            state.absentExemptPlayerIds + action.playerId
        } else {
            state.absentExemptPlayerIds - action.playerId
        }
        return state.copy(
            absentExemptPlayerIds = nextExempt,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleAddArrow(state: MatchState, action: GameAction.AddArrow): MatchState {
        if (action.sourceCardId == action.targetId) return state
        val sourceCard = state.cards.firstOrNull { it.instanceId == action.sourceCardId } ?: return state
        if (sourceCard.zone !in ARROW_VALID_ZONES) return state

        val isPlayerTarget = action.targetId.startsWith("PLAYER_")
        if (!isPlayerTarget) {
            val targetCard = state.cards.firstOrNull { it.instanceId == action.targetId } ?: return state
            if (targetCard.zone !in ARROW_VALID_ZONES) return state
        }

        val withoutDuplicate = state.arrows.filterNot {
            it.sourceCardId == action.sourceCardId && it.targetId == action.targetId
        }
        val newArrow = TargetingArrow(
            arrowId = action.arrowId,
            sourceCardId = action.sourceCardId,
            targetId = action.targetId,
            colorHex = action.colorHex
        )
        return state.copy(
            arrows = withoutDuplicate + newArrow,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleRemoveArrowsFromCard(
        state: MatchState,
        action: GameAction.RemoveArrowsFromCard
    ): MatchState {
        val remaining = state.arrows.filterNot {
            it.sourceCardId == action.cardId || it.targetId == action.cardId
        }
        return state.copy(
            arrows = remaining,
            lastUpdatedTimestamp = action.timestamp
        )
    }

    private fun handleClearAllArrows(
        state: MatchState,
        action: GameAction.ClearAllArrows
    ): MatchState {
        return state.copy(
            arrows = emptyList(),
            lastUpdatedTimestamp = action.timestamp
        )
    }
}
