package com.omnislate.app.ui.session

import com.omnislate.app.data.local.CardDao
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.data.remote.ScryfallOracleSyncer
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.LinkedCardPartDto
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class TokenController(
    private val scope: CoroutineScope,
    private val cardDao: CardDao,
    private val oracleSyncer: ScryfallOracleSyncer,
    private val dispatchAction: (GameAction) -> Unit
) {
    suspend fun searchTokens(query: String): List<OracleCard> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        val ptRegex = Regex("""^([0-9*+]+)/([0-9*+]+)$""")
        val words = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        val ptToken = words.firstOrNull { ptRegex.matches(it) }
        val textWords = words.filterNot { it == ptToken }
        val primaryQuery = textWords.firstOrNull().orEmpty()

        val localRaw = cardDao.searchTokens(primaryQuery, limit = 140)
        val filteredLocal = if (words.size <= 1 && ptToken == null) {
            localRaw
        } else {
            val ptMatch = ptToken?.let { ptRegex.matchEntire(it) }
            val wantedPower = ptMatch?.groupValues?.get(1)
            val wantedToughness = ptMatch?.groupValues?.get(2)
            localRaw.filter { card ->
                val ptOk = if (wantedPower != null && wantedToughness != null) {
                    card.power.equals(wantedPower, ignoreCase = true) &&
                        card.toughness.equals(wantedToughness, ignoreCase = true)
                } else {
                    true
                }
                val textOk = textWords.all { word ->
                    card.name.contains(word, ignoreCase = true) ||
                        card.typeLine.contains(word, ignoreCase = true) ||
                        (card.oracleText?.contains(word, ignoreCase = true) == true)
                }
                ptOk && textOk
            }
        }

        if (filteredLocal.isNotEmpty()) {
            return@withContext filteredLocal.take(60)
        }
        if (trimmed.isNotEmpty()) {
            return@withContext oracleSyncer.searchTokensOnline(trimmed).take(60)
        }
        emptyList()
    }

    fun spawnOracleToken(
        controllerId: String,
        tokenCard: OracleCard,
        count: Int = 1,
        enterTapped: Boolean = false
    ) {
        val safeCount = count.coerceIn(1, 20)
        repeat(safeCount) {
            dispatchAction(
                GameAction.SpawnToken(
                    instanceId = UUID.randomUUID().toString(),
                    controllerId = controllerId,
                    name = tokenCard.name,
                    manaCost = tokenCard.manaCost,
                    typeLine = tokenCard.typeLine.ifBlank { "Token" },
                    oracleText = tokenCard.oracleText,
                    power = tokenCard.power?.takeIf { it.isNotBlank() },
                    toughness = tokenCard.toughness?.takeIf { it.isNotBlank() },
                    imageUri = tokenCard.imageUriNormal,
                    oracleId = tokenCard.oracleId,
                    enterTapped = enterTapped
                )
            )
        }
    }

    fun spawnCustomTokens(
        controllerId: String,
        name: String,
        typeLine: String,
        power: String?,
        toughness: String?,
        oracleText: String? = null,
        count: Int = 1,
        enterTapped: Boolean = false
    ) {
        scope.launch {
            val cleanName = name.trim().ifEmpty { "Token" }
            val oracleMatch = withContext(Dispatchers.IO) {
                cardDao.searchTokens(cleanName, limit = 10)
                    .firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
                    ?: cardDao.findCardByName(cleanName)
                    ?: cardDao.findCardByName(cleanName.removeSuffix(" Token").trim())
            }
            val safeCount = count.coerceIn(1, 20)
            repeat(safeCount) {
                dispatchAction(
                    GameAction.SpawnToken(
                        instanceId = UUID.randomUUID().toString(),
                        controllerId = controllerId,
                        name = cleanName,
                        manaCost = oracleMatch?.manaCost,
                        typeLine = typeLine.ifBlank { oracleMatch?.typeLine ?: "Token" },
                        oracleText = oracleText ?: oracleMatch?.oracleText,
                        power = power?.takeIf { it.isNotBlank() },
                        toughness = toughness?.takeIf { it.isNotBlank() },
                        imageUri = oracleMatch?.imageUriNormal,
                        oracleId = oracleMatch?.oracleId ?: "token_${cleanName.lowercase()}",
                        enterTapped = enterTapped
                    )
                )
            }
        }
    }

    fun spawnLinkedTokenForCard(sourceCard: CardInstance) {
        scope.launch {
            val parts = sourceCard.allPartsJson?.let { rawJson ->
                runCatching {
                    ScryfallOracleSyncer.defaultJson.decodeFromString<List<LinkedCardPartDto>>(rawJson)
                }.getOrDefault(emptyList())
            }.orEmpty()

            val tokenPart = parts.firstOrNull {
                it.component.equals("token", ignoreCase = true) ||
                    (!it.name.equals(sourceCard.name, ignoreCase = true) && it.name.isNotBlank())
            }

            val tokenOracle = tokenPart?.name?.let { cardDao.findCardByName(it) }
            val tokenName = tokenOracle?.name ?: tokenPart?.name ?: "${sourceCard.name} Token"
            val tokenTypeLine = tokenOracle?.typeLine
                ?: tokenPart?.typeLine
                ?: "Token Creature — Spirit"
            val tokenPower = tokenOracle?.power ?: "1"
            val tokenToughness = tokenOracle?.toughness ?: "1"

            dispatchAction(
                GameAction.SpawnToken(
                    instanceId = UUID.randomUUID().toString(),
                    controllerId = sourceCard.controllerId,
                    name = tokenName,
                    manaCost = tokenOracle?.manaCost,
                    typeLine = tokenTypeLine,
                    oracleText = tokenOracle?.oracleText,
                    power = tokenPower,
                    toughness = tokenToughness,
                    imageUri = tokenOracle?.imageUriNormal,
                    oracleId = tokenOracle?.oracleId ?: "token_${tokenName.lowercase()}"
                )
            )
        }
    }
}
