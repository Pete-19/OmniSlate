package com.phaseshift.app.data.remote

import com.phaseshift.app.data.local.CardDao
import com.phaseshift.app.data.local.OracleCard
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.contentLength
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.jvm.javaio.toInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import java.io.FilterInputStream
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

sealed interface SyncProgress {
    data object Idle : SyncProgress
    data object FetchingMetadata : SyncProgress
    data class Streaming(
        val cardsSynced: Int,
        val bytesRead: Long,
        val totalBytes: Long?
    ) : SyncProgress {
        val fraction: Float?
            get() = totalBytes?.takeIf { it > 0L }?.let {
                (bytesRead.toFloat() / it.toFloat()).coerceIn(0f, 1f)
            }
    }
    data object RebuildingSearchIndex : SyncProgress
    data class Completed(
        val totalCards: Int,
        val updatedAt: String? = null,
        val downloadUri: String? = null
    ) : SyncProgress
    data class Error(val message: String, val cause: Throwable? = null) : SyncProgress
}

@Serializable
data class ScryfallBulkDataDto(
    @SerialName("jsonl_download_uri")
    val jsonlDownloadUri: String,
    @SerialName("compressed_size")
    val compressedSize: Long? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class ScryfallImageUrisDto(
    @SerialName("normal")
    val normal: String? = null,
    @SerialName("large")
    val large: String? = null,
    @SerialName("png")
    val png: String? = null,
    @SerialName("small")
    val small: String? = null
) {
    val preferredUri: String?
        get() = normal ?: large ?: png ?: small
}

@Serializable
data class ScryfallCardFaceDto(
    @SerialName("oracle_id")
    val oracleId: String? = null,
    @SerialName("name")
    val name: String? = null,
    @SerialName("mana_cost")
    val manaCost: String? = null,
    @SerialName("type_line")
    val typeLine: String? = null,
    @SerialName("oracle_text")
    val oracleText: String? = null,
    @SerialName("power")
    val power: String? = null,
    @SerialName("toughness")
    val toughness: String? = null,
    @SerialName("image_uris")
    val imageUris: ScryfallImageUrisDto? = null
)

@Serializable
data class CardPrintingOption(
    val scryfallId: String = "",
    val setCode: String,
    val setName: String,
    val collectorNumber: String = "",
    val releasedAt: String? = null,
    val artist: String? = null,
    val rarity: String? = null,
    val treatmentLabel: String? = null,
    val imageUriNormal: String,
    val backImageUri: String? = null
) {
    val shortBadgeLabel: String
        get() = if (collectorNumber.isNotBlank()) {
            "${setCode.uppercase()} #$collectorNumber"
        } else {
            setCode.uppercase()
        }
}

@Serializable
data class ScryfallSearchListDto(
    @SerialName("data")
    val data: List<ScryfallCardDto> = emptyList(),
    @SerialName("has_more")
    val hasMore: Boolean = false,
    @SerialName("next_page")
    val nextPage: String? = null
)

@Serializable
data class ScryfallCardDto(
    @SerialName("id")
    val id: String = "",
    @SerialName("oracle_id")
    val oracleId: String? = null,
    @SerialName("name")
    val name: String,
    @SerialName("mana_cost")
    val manaCost: String? = null,
    @SerialName("cmc")
    val cmc: Double = 0.0,
    @SerialName("type_line")
    val typeLine: String? = null,
    @SerialName("oracle_text")
    val oracleText: String? = null,
    @SerialName("power")
    val power: String? = null,
    @SerialName("toughness")
    val toughness: String? = null,
    @SerialName("set")
    val setCode: String? = null,
    @SerialName("set_name")
    val setName: String? = null,
    @SerialName("collector_number")
    val collectorNumber: String? = null,
    @SerialName("released_at")
    val releasedAt: String? = null,
    @SerialName("artist")
    val artist: String? = null,
    @SerialName("rarity")
    val rarity: String? = null,
    @SerialName("full_art")
    val fullArt: Boolean = false,
    @SerialName("border_color")
    val borderColor: String? = null,
    @SerialName("frame_effects")
    val frameEffects: List<String>? = null,
    @SerialName("image_uris")
    val imageUris: ScryfallImageUrisDto? = null,
    @SerialName("card_faces")
    val cardFaces: List<ScryfallCardFaceDto>? = null,
    @SerialName("all_parts")
    val allParts: JsonArray? = null
) {
    fun toPrintingOption(): CardPrintingOption? {
        val frontFace = cardFaces?.firstOrNull()
        val backFace = cardFaces?.getOrNull(1)
        val frontImage = imageUris?.preferredUri ?: frontFace?.imageUris?.preferredUri ?: return null
        val backImage = backFace?.imageUris?.preferredUri
        val code = setCode?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: "SET"
        val sName = setName?.trim()?.takeIf { it.isNotEmpty() } ?: code

        val treatments = buildList {
            if (borderColor.equals("borderless", ignoreCase = true)) add("Borderless")
            if (fullArt && !contains("Borderless")) add("Full Art")
            frameEffects?.forEach { effect ->
                when (effect.lowercase()) {
                    "showcase" -> add("Showcase")
                    "extendedart" -> add("Extended Art")
                    "etched" -> add("Etched")
                    "inverted" -> add("Inverted")
                    "retro" -> add("Retro Frame")
                }
            }
        }

        return CardPrintingOption(
            scryfallId = id,
            setCode = code,
            setName = sName,
            collectorNumber = collectorNumber.orEmpty(),
            releasedAt = releasedAt,
            artist = artist,
            rarity = rarity?.replaceFirstChar { it.uppercase() },
            treatmentLabel = treatments.takeIf { it.isNotEmpty() }?.joinToString(" • "),
            imageUriNormal = frontImage,
            backImageUri = backImage
        )
    }

    fun toEntity(): OracleCard? {
        val resolvedOracleId = oracleId
            ?: cardFaces?.firstOrNull()?.oracleId
            ?: id.takeIf { it.isNotBlank() }
            ?: return null

        val frontFace = cardFaces?.firstOrNull()
        val backFace = cardFaces?.getOrNull(1)

        val resolvedManaCost = manaCost ?: frontFace?.manaCost
        val resolvedTypeLine = typeLine ?: frontFace?.typeLine ?: ""
        val resolvedOracleText = oracleText ?: cardFaces
            ?.mapNotNull { it.oracleText?.takeIf(String::isNotBlank) }
            ?.takeIf { it.isNotEmpty() }
            ?.joinToString("\n//\n")
        val resolvedPower = power ?: frontFace?.power
        val resolvedToughness = toughness ?: frontFace?.toughness
        val resolvedFrontImage = imageUris?.preferredUri ?: frontFace?.imageUris?.preferredUri
        val resolvedBackImage = backFace?.imageUris?.preferredUri
        val resolvedAllPartsJson = allParts?.toString()

        return OracleCard(
            oracleId = resolvedOracleId,
            name = name,
            manaCost = resolvedManaCost,
            cmc = cmc,
            typeLine = resolvedTypeLine,
            oracleText = resolvedOracleText,
            power = resolvedPower,
            toughness = resolvedToughness,
            imageUriNormal = resolvedFrontImage,
            backImageUri = resolvedBackImage,
            allPartsJson = resolvedAllPartsJson
        )
    }
}

class ScryfallOracleSyncer(
    private val cardDao: CardDao,
    private val json: Json = defaultJson,
    private val httpClient: HttpClient = createDefaultHttpClient(json)
) {
    private val printingsCache = java.util.concurrent.ConcurrentHashMap<String, List<CardPrintingOption>>()
    private val tokenSearchCache = java.util.concurrent.ConcurrentHashMap<String, List<OracleCard>>()

    suspend fun searchTokensOnline(rawQuery: String): List<OracleCard> = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val clean = rawQuery.trim()
        val cacheKey = clean.lowercase()
        tokenSearchCache[cacheKey]?.let { cached ->
            if (cached.isNotEmpty()) return@withContext cached
        }
        val scryfallQuery = if (clean.isEmpty()) {
            "(t:token or t:emblem)"
        } else {
            "(t:token or t:emblem) $clean"
        }
        val encoded = java.net.URLEncoder.encode(scryfallQuery, "UTF-8")
        val url = "https://api.scryfall.com/cards/search?q=$encoded&unique=cards&order=released&dir=desc"
        val results = runCatching {
            val response: ScryfallSearchListDto = httpClient.get(url) {
                header(HttpHeaders.UserAgent, SCRYFALL_USER_AGENT)
                header(HttpHeaders.Accept, SCRYFALL_ACCEPT_HEADER)
            }.body()
            response.data
                .mapNotNull { it.toEntity() }
                .distinctBy { it.oracleId }
        }.getOrDefault(emptyList())

        if (results.isNotEmpty()) {
            tokenSearchCache[cacheKey] = results
        }
        results
    }

    suspend fun fetchPrintingsForCard(
        cardName: String,
        oracleId: String? = null
    ): List<CardPrintingOption> = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val cleanName = cardName.trim()
        if (cleanName.isEmpty()) return@withContext emptyList()
        val cacheKey = (oracleId?.takeIf { it.length >= 20 && !it.startsWith("fallback_") && !it.startsWith("mock_") }
            ?: cleanName.lowercase())
        printingsCache[cacheKey]?.let { cached ->
            if (cached.isNotEmpty()) return@withContext cached
        }

        val hasValidUuidOracleId = !oracleId.isNullOrBlank() &&
            oracleId.length >= 30 &&
            !oracleId.startsWith("fallback_") &&
            !oracleId.startsWith("mock_")

        val queriesToTry = buildList {
            if (hasValidUuidOracleId) {
                add("oracleid:$oracleId")
            }
            add("!\"$cleanName\"")
            if (cleanName.contains("//")) {
                val front = cleanName.substringBefore("//").trim()
                if (front.isNotEmpty()) add("!\"$front\"")
            }
        }

        for (rawQuery in queriesToTry) {
            val encodedQuery = java.net.URLEncoder.encode(rawQuery, "UTF-8")
            val url = "https://api.scryfall.com/cards/search?q=$encodedQuery&unique=prints&order=released&dir=desc"
            val collected = runCatching {
                val firstPage: ScryfallSearchListDto = httpClient.get(url) {
                    header(HttpHeaders.UserAgent, SCRYFALL_USER_AGENT)
                    header(HttpHeaders.Accept, SCRYFALL_ACCEPT_HEADER)
                }.body()
                val allDtos = ArrayList<ScryfallCardDto>(firstPage.data.size * 2)
                allDtos.addAll(firstPage.data)
                if (firstPage.hasMore && !firstPage.nextPage.isNullOrBlank()) {
                    runCatching {
                        val secondPage: ScryfallSearchListDto = httpClient.get(firstPage.nextPage) {
                            header(HttpHeaders.UserAgent, SCRYFALL_USER_AGENT)
                            header(HttpHeaders.Accept, SCRYFALL_ACCEPT_HEADER)
                        }.body()
                        allDtos.addAll(secondPage.data)
                    }
                }
                allDtos.mapNotNull { it.toPrintingOption() }
                    .distinctBy { "${it.setCode}_${it.collectorNumber}_${it.imageUriNormal}" }
            }.getOrNull().orEmpty()

            if (collected.isNotEmpty()) {
                printingsCache[cacheKey] = collected
                return@withContext collected
            }
        }
        emptyList()
    }

    suspend fun fetchBulkMetadata(): ScryfallBulkDataDto = kotlinx.coroutines.withContext(Dispatchers.IO) {
        httpClient
            .get(ORACLE_BULK_METADATA_URL) {
                header(HttpHeaders.UserAgent, SCRYFALL_USER_AGENT)
                header(HttpHeaders.Accept, SCRYFALL_ACCEPT_HEADER)
            }
            .body()
    }

    fun syncOracleCards(prefetchedMetadata: ScryfallBulkDataDto? = null): Flow<SyncProgress> = flow {
        emit(SyncProgress.FetchingMetadata)
        try {
            val bulkMetadata: ScryfallBulkDataDto = prefetchedMetadata ?: httpClient
                .get(ORACLE_BULK_METADATA_URL) {
                    header(HttpHeaders.UserAgent, SCRYFALL_USER_AGENT)
                    header(HttpHeaders.Accept, SCRYFALL_ACCEPT_HEADER)
                }
                .body()

            var syncedCount = 0

            httpClient.prepareGet(bulkMetadata.jsonlDownloadUri) {
                header(HttpHeaders.UserAgent, SCRYFALL_USER_AGENT)
                header(HttpHeaders.Accept, SCRYFALL_ACCEPT_HEADER)
            }.execute { response ->
                val expectedBytes = response.contentLength() ?: bulkMetadata.compressedSize
                emit(
                    SyncProgress.Streaming(
                        cardsSynced = 0,
                        bytesRead = 0L,
                        totalBytes = expectedBytes
                    )
                )

                val channel = response.bodyAsChannel()
                val countingStream = ByteCountingInputStream(channel.toInputStream())

                GZIPInputStream(countingStream, 64 * 1024)
                    .bufferedReader(Charsets.UTF_8)
                    .useLines { lines ->
                        val buffer = ArrayList<OracleCard>(BATCH_CHUNK_SIZE)
                        for (line in lines) {
                            if (line.isBlank()) continue
                            val cardDto = json.decodeFromString<ScryfallCardDto>(line)
                            val entity = cardDto.toEntity() ?: continue
                            buffer.add(entity)
                            if (buffer.size >= BATCH_CHUNK_SIZE) {
                                cardDao.upsertBatch(buffer)
                                syncedCount += buffer.size
                                buffer.clear()
                                emit(
                                    SyncProgress.Streaming(
                                        cardsSynced = syncedCount,
                                        bytesRead = countingStream.bytesRead,
                                        totalBytes = expectedBytes
                                    )
                                )
                            }
                        }

                        if (buffer.isNotEmpty()) {
                            cardDao.upsertBatch(buffer)
                            syncedCount += buffer.size
                            buffer.clear()
                            emit(
                                SyncProgress.Streaming(
                                    cardsSynced = syncedCount,
                                    bytesRead = countingStream.bytesRead,
                                    totalBytes = expectedBytes
                                )
                            )
                        }
                    }
            }

            emit(SyncProgress.RebuildingSearchIndex)
            cardDao.rebuildFts()
            emit(
                SyncProgress.Completed(
                    totalCards = syncedCount,
                    updatedAt = bulkMetadata.updatedAt,
                    downloadUri = bulkMetadata.jsonlDownloadUri
                )
            )
        } catch (t: Throwable) {
            emit(
                SyncProgress.Error(
                    message = t.localizedMessage ?: "Failed to sync Oracle cards",
                    cause = t
                )
            )
        }
    }.flowOn(Dispatchers.IO)

    private class ByteCountingInputStream(inStream: InputStream) : FilterInputStream(inStream) {
        @Volatile
        var bytesRead: Long = 0L
            private set

        override fun read(): Int {
            val b = super.read()
            if (b != -1) {
                bytesRead++
            }
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val count = super.read(b, off, len)
            if (count > 0) {
                bytesRead += count
            }
            return count
        }
    }

    companion object {
        const val ORACLE_BULK_METADATA_URL = "https://api.scryfall.com/bulk-data/oracle-cards"
        const val SCRYFALL_USER_AGENT = "PhaseShift/1.0"
        const val SCRYFALL_ACCEPT_HEADER = "application/json"
        const val BATCH_CHUNK_SIZE = 500

        /**
         * Returns `true` only when the local database already has cards AND its recorded Scryfall
         * bulk snapshot (`updatedAt`, or fallback `jsonlDownloadUri`) matches [remoteMetadata].
         */
        fun isLocalDatabaseUpToDate(
            localCardCount: Int,
            lastSyncedUpdatedAt: String?,
            lastSyncedDownloadUri: String?,
            remoteMetadata: ScryfallBulkDataDto
        ): Boolean {
            if (localCardCount <= 0) return false
            val remoteUpdatedAt = remoteMetadata.updatedAt?.trim()?.takeIf { it.isNotEmpty() }
            if (remoteUpdatedAt != null) {
                val savedUpdatedAt = lastSyncedUpdatedAt?.trim()?.takeIf { it.isNotEmpty() } ?: return false
                return savedUpdatedAt.equals(remoteUpdatedAt, ignoreCase = true)
            }
            val remoteUri = remoteMetadata.jsonlDownloadUri.trim()
            val savedUri = lastSyncedDownloadUri?.trim()?.takeIf { it.isNotEmpty() } ?: return false
            return savedUri == remoteUri
        }

        val defaultJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

        fun createDefaultHttpClient(json: Json = defaultJson): HttpClient {
            return HttpClient(OkHttp) {
                expectSuccess = true
                engine {
                    config {
                        connectTimeout(30, TimeUnit.SECONDS)
                        readTimeout(120, TimeUnit.SECONDS)
                    }
                }
                install(ContentNegotiation) {
                    json(json)
                }
                defaultRequest {
                    header(HttpHeaders.UserAgent, SCRYFALL_USER_AGENT)
                    header(HttpHeaders.Accept, SCRYFALL_ACCEPT_HEADER)
                }
            }
        }
    }
}
