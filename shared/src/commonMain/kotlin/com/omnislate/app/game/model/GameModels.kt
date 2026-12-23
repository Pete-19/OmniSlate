package com.omnislate.app.game.model

import com.omnislate.app.platform.currentEpochMillis
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class TurnPhase(
    val label: String,
    val shortLabel: String,
    val railLabel: String = shortLabel
) {
    UNTAP("Untap Step", "UNTAP", "UTP"),
    UPKEEP("Upkeep Step", "UPKEEP", "UPK"),
    DRAW("Draw Step", "DRAW", "DRW"),
    MAIN_1("Precombat Main", "MAIN 1", "M1"),
    COMBAT_BEGIN("Begin Combat", "COMBAT", "CMB"),
    ATTACKERS("Declare Attackers", "ATK", "ATK"),
    BLOCKERS("Declare Blockers", "BLK", "BLK"),
    DAMAGE("Combat Damage", "DMG", "DMG"),
    MAIN_2("Postcombat Main", "MAIN 2", "M2"),
    END("End Step", "END", "END");

    val isCombatStep: Boolean
        get() = this == COMBAT_BEGIN || this == ATTACKERS || this == BLOCKERS || this == DAMAGE

    fun nextPhase(): TurnPhase {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

@Serializable
enum class GameZone(val displayName: String) {
    LIBRARY("Library"),
    HAND("Hand"),
    BATTLEFIELD("Battlefield"),
    GRAVEYARD("Graveyard"),
    EXILE("Exile"),
    COMMAND("Command Zone"),
    STACK("Stack"),
    SIDEBOARD("Sideboard")
}

@Serializable
enum class BattlefieldRow {
    FRONTLINE,
    BACKLINE;

    companion object {
        fun defaultRowForTypeLine(typeLine: String): BattlefieldRow {
            val lower = typeLine.lowercase()
            return if (
                lower.contains("creature") ||
                lower.contains("planeswalker") ||
                lower.contains("battle") ||
                lower.contains("vehicle")
            ) {
                FRONTLINE
            } else {
                BACKLINE
            }
        }
    }
}

@Serializable
data class PlayerState(
    val playerId: String,
    val name: String,
    val life: Int = 40,
    val poisonCounters: Int = 0,
    val commanderDamageReceived: Map<String, Int> = emptyMap(),
    val manaPool: Map<String, Int> = emptyMap(),
    val manaPoolLocked: Boolean = false,
    val energyCounters: Int = 0,
    val experienceCounters: Int = 0,
    val commanderCastCount: Int = 0,
    val commanderCastCounts: Map<String, Int> = emptyMap(),
    val stormCount: Int = 0,
    val revealTopOfLibrary: Boolean = false,
    val friendCode: String? = null,
    val seatColorIndex: Int = 0
) {
    val commanderTax: Int
        get() = commanderCastCount * 2

    fun castCountForCommander(commanderKey: String, isSingleCommander: Boolean): Int {
        return commanderCastCounts[commanderKey]
            ?: if (isSingleCommander) commanderCastCount else 0
    }

    val totalFloatingMana: Int
        get() = manaPool.values.sum()
}

@Serializable
data class CardInstance(
    val instanceId: String,
    val oracleId: String,
    val name: String,
    val manaCost: String? = null,
    val typeLine: String,
    val oracleText: String? = null,
    val power: String? = null,
    val toughness: String? = null,
    val imageUri: String? = null,
    val backImageUri: String? = null,
    val allPartsJson: String? = null,
    val ownerId: String,
    val controllerId: String,
    val zone: GameZone,
    val isTapped: Boolean = false,
    val isFaceDown: Boolean = false,
    val isTransformed: Boolean = false,
    val isToken: Boolean = false,
    val isCommander: Boolean = false,
    val counters: Map<String, Int> = emptyMap(),
    val row: BattlefieldRow = BattlefieldRow.defaultRowForTypeLine(typeLine),
    val xPercent: Float = 0.5f,
    val yPercent: Float = 0.5f,
    val powerMod: Int = 0,
    val toughnessMod: Int = 0,
    val doesNotUntap: Boolean = false,
    val annotation: String? = null,
    val attachedToCardId: String? = null
) {
    val activeImageUri: String?
        get() = when {
            isFaceDown -> null
            isTransformed && backImageUri != null -> backImageUri
            else -> imageUri
        }

    val plusOneCounters: Int
        get() = (counters["+1/+1"] ?: 0) - (counters["-1/-1"] ?: 0)

    val permanentPowerCounters: Int
        get() = plusOneCounters +
            (counters["+1/+0"] ?: 0) - (counters["-1/+0"] ?: 0)

    val permanentToughnessCounters: Int
        get() = plusOneCounters +
            (counters["+0/+1"] ?: 0) - (counters["+0/-1"] ?: 0)

    val totalPowerDelta: Int
        get() = permanentPowerCounters + powerMod

    val totalToughnessDelta: Int
        get() = permanentToughnessCounters + toughnessMod

    /**
     * Returns true if [viewerPlayerId] is allowed to see the real front/back card identity
     * (name, oracle text, mana cost, artwork).
     */
    fun canViewerSeeIdentity(
        viewerPlayerId: String,
        isMultiplayer: Boolean,
        ownerRevealsTopCard: Boolean = false,
        isTopOfLibrary: Boolean = false
    ): Boolean {
        if (!isMultiplayer) {
            return !isFaceDown || controllerId == viewerPlayerId || ownerId == viewerPlayerId
        }
        return when {
            isFaceDown -> controllerId == viewerPlayerId || ownerId == viewerPlayerId
            zone == GameZone.HAND -> controllerId == viewerPlayerId || ownerId == viewerPlayerId
            zone == GameZone.SIDEBOARD -> controllerId == viewerPlayerId || ownerId == viewerPlayerId
            zone == GameZone.LIBRARY -> {
                if (isTopOfLibrary && ownerRevealsTopCard) true
                else controllerId == viewerPlayerId || ownerId == viewerPlayerId
            }
            else -> true
        }
    }

    fun toLogCardRef(): LogCardRef = LogCardRef(
        instanceId = instanceId,
        name = name,
        oracleId = oracleId,
        manaCost = manaCost,
        typeLine = typeLine,
        oracleText = oracleText,
        power = power,
        toughness = toughness,
        imageUri = if (isTransformed && backImageUri != null) backImageUri else imageUri,
        backImageUri = backImageUri
    )

    fun formattedPowerToughness(): String? {
        if (isFaceDown) {
            return if (zone == GameZone.BATTLEFIELD) {
                val p = 2 + totalPowerDelta
                val t = 2 + totalToughnessDelta
                "$p/$t"
            } else {
                null
            }
        }
        val pDelta = totalPowerDelta
        val tDelta = totalToughnessDelta
        val cleanP = power?.trim()?.takeIf { it.isNotEmpty() }
        val cleanT = toughness?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanP == null && cleanT == null && pDelta == 0 && tDelta == 0) {
            return null
        }
        val baseP = cleanP ?: "0"
        val baseT = cleanT ?: "0"
        val pInt = baseP.toIntOrNull() ?: Regex("-?\\d+").find(baseP)?.value?.toIntOrNull()
        val tInt = baseT.toIntOrNull() ?: Regex("-?\\d+").find(baseT)?.value?.toIntOrNull()
        return if (pInt != null && tInt != null) {
            "${pInt + pDelta}/${tInt + tDelta}"
        } else if (pDelta != 0 || tDelta != 0) {
            "${(pInt ?: 0) + pDelta}/${(tInt ?: 0) + tDelta}"
        } else {
            "$baseP/$baseT"
        }
    }
}

@Serializable
data class LogCardRef(
    val instanceId: String,
    val name: String,
    val oracleId: String = "",
    val manaCost: String? = null,
    val typeLine: String = "",
    val oracleText: String? = null,
    val power: String? = null,
    val toughness: String? = null,
    val imageUri: String? = null,
    val backImageUri: String? = null
) {
    fun toPreviewCardInstance(ownerId: String = "log_preview"): CardInstance = CardInstance(
        instanceId = instanceId,
        oracleId = oracleId,
        name = name,
        manaCost = manaCost,
        typeLine = typeLine,
        oracleText = oracleText,
        power = power,
        toughness = toughness,
        imageUri = imageUri,
        backImageUri = backImageUri,
        ownerId = ownerId,
        controllerId = ownerId,
        zone = GameZone.BATTLEFIELD
    )
}

@Serializable
data class RevealedCardsEvent(
    val eventId: String,
    val revealerPlayerId: String,
    val revealerName: String,
    val title: String,
    val cards: List<LogCardRef>,
    val dismissedByPlayerIds: Set<String> = emptySet(),
    val timestamp: Long = currentEpochMillis()
)

@Serializable
data class ControlRequest(
    val requestId: String,
    val requesterPlayerId: String,
    val requesterName: String,
    val cardInstanceId: String,
    val cardName: String,
    val currentControllerId: String,
    val timestamp: Long = currentEpochMillis()
)

@Serializable
data class PriorityAlert(
    val alertId: String,
    val senderPlayerId: String,
    val senderName: String,
    val message: String = "Holds priority / In response!",
    val timestamp: Long = currentEpochMillis()
)

@Serializable
data class TargetingArrow(
    val arrowId: String,
    val sourceCardId: String,
    val targetId: String,
    val colorHex: Long = 0xFFEF4444
)

@Serializable
data class GameLogEntry(
    val id: String,
    val turnNumber: Int,
    val phase: TurnPhase,
    val actorName: String,
    val message: String,
    val mentionedCards: List<LogCardRef> = emptyList(),
    val timestamp: Long = currentEpochMillis(),
    val matchElapsedSeconds: Long = 0L,
    /** Player ID allowed to see [privateMessage] and [privateMentionedCards] (e.g. drawn card names). */
    val privateViewerPlayerId: String? = null,
    val privateMessage: String? = null,
    val privateMentionedCards: List<LogCardRef> = emptyList()
) {
    fun hasPrivateDetailsFor(viewerPlayerId: String): Boolean =
        !privateMessage.isNullOrBlank() && privateViewerPlayerId == viewerPlayerId

    fun visibleMessageFor(viewerPlayerId: String): String {
        return if (hasPrivateDetailsFor(viewerPlayerId)) {
            privateMessage!!
        } else {
            message
        }
    }

    fun visibleMentionedCardsFor(viewerPlayerId: String): List<LogCardRef> {
        return if (privateMentionedCards.isNotEmpty() && privateViewerPlayerId == viewerPlayerId) {
            privateMentionedCards
        } else {
            mentionedCards
        }
    }
}

@Serializable
data class MatchState(
    val matchId: String,
    val players: List<PlayerState>,
    val activePlayerId: String,
    val currentPhase: TurnPhase = TurnPhase.MAIN_1,
    val turnNumber: Int = 1,
    val cards: List<CardInstance>,
    val arrows: List<TargetingArrow> = emptyList(),
    val actionLog: List<GameLogEntry> = emptyList(),
    val activeReveal: RevealedCardsEvent? = null,
    val pendingControlRequest: ControlRequest? = null,
    val pendingControlRequests: List<ControlRequest> = emptyList(),
    val activePriorityAlert: PriorityAlert? = null,
    val activePriorityAlerts: List<PriorityAlert> = emptyList(),
    val concededPlayerIds: Set<String> = emptySet(),
    val eliminationOrder: List<String> = emptyList(),
    val absentExemptPlayerIds: Set<String> = emptySet(),
    val isMultiplayerMatch: Boolean = false,
    val allowUndo: Boolean = true,
    val allowUndoDuringOtherTurns: Boolean = true,
    val hostPlayerId: String? = null,
    val stateVersion: Long = 0L,
    val elapsedMatchSeconds: Long = 0L,
    val lastUpdatedTimestamp: Long = currentEpochMillis()
) {
    fun canPlayerUndo(playerId: String, isMultiplayer: Boolean): Boolean {
        if (!isMultiplayer) return true
        if (!allowUndo) return false
        if (allowUndoDuringOtherTurns) return true
        return activePlayerId == playerId
    }

    fun playerById(playerId: String): PlayerState? =
        players.firstOrNull { it.playerId == playerId }

    fun effectiveHostPlayerId(): String? =
        hostPlayerId?.takeIf { id -> players.any { it.playerId == id } }
            ?: players.firstOrNull()?.playerId

    fun playerByFriendCode(friendCode: String?): PlayerState? {
        val normalized = friendCode?.uppercase()?.replace(Regex("[^A-Z0-9]"), "")
            ?.takeIf { it.isNotEmpty() } ?: return null
        return players.firstOrNull { player ->
            val playerCode = player.friendCode?.uppercase()?.replace(Regex("[^A-Z0-9]"), "")
            !playerCode.isNullOrEmpty() && playerCode == normalized
        }
    }

    fun cardsInZone(controllerId: String, zone: GameZone): List<CardInstance> =
        cards.filter { it.controllerId == controllerId && it.zone == zone }

    fun stackCards(): List<CardInstance> =
        cards.filter { it.zone == GameZone.STACK }

    fun effectivePriorityAlerts(): List<PriorityAlert> {
        if (activePriorityAlerts.isNotEmpty()) return activePriorityAlerts
        return listOfNotNull(activePriorityAlert)
    }

    fun effectiveControlRequests(): List<ControlRequest> {
        if (pendingControlRequests.isNotEmpty()) return pendingControlRequests
        return listOfNotNull(pendingControlRequest)
    }

    fun activeNonConcededPlayers(): List<PlayerState> =
        players.filter { it.playerId !in concededPlayerIds }
}

fun formatMatchTimer(totalSeconds: Long): String {
    val clamped = totalSeconds.coerceAtLeast(0L)
    val hours = clamped / 3600L
    val minutes = (clamped % 3600L) / 60L
    val seconds = clamped % 60L
    val mm = minutes.toString().padStart(2, '0')
    val ss = seconds.toString().padStart(2, '0')
    return if (hours > 0L) {
        "$hours:$mm:$ss"
    } else {
        "$mm:$ss"
    }
}

@Serializable
data class LinkedCardPartDto(
    @SerialName("id")
    val id: String = "",
    @SerialName("component")
    val component: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("type_line")
    val typeLine: String? = null
)
