package com.omnislate.app.data.network

import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.platform.PlatformLock
import com.omnislate.app.platform.currentEpochMillis
import com.omnislate.app.platform.gzipCompress
import com.omnislate.app.platform.gzipDecompress
import com.omnislate.app.platform.randomUuidString
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@Serializable
sealed interface NetworkEnvelope {
    val envelopeId: String

    /**
     * Sent by a Guest peer to the authoritative Host whenever the Guest performs a game action.
     */
    @Serializable
    data class ActionRequest(
        val senderPlayerId: String,
        val action: GameAction,
        /** Optional client-local id so the Guest can reconcile optimistic pending actions without rubber-banding. */
        val clientActionId: String? = null,
        override val envelopeId: String = randomUuidString()
    ) : NetworkEnvelope

    /**
     * Compact authoritative action broadcast by Host for routine moves (~200-400 bytes instead of
     * a full 200-400 card snapshot). Guests apply [action] deterministically via `GameReducer.reduce`.
     */
    @Serializable
    data class AppliedAction(
        val matchId: String,
        val seq: Long,
        val actorPlayerId: String,
        val action: GameAction,
        val clientActionId: String? = null,
        val elapsedMatchSeconds: Long = 0L,
        /** Number of undo snapshots currently available on the authoritative Host. */
        val undoDepth: Int = 0,
        override val envelopeId: String = randomUuidString()
    ) : NetworkEnvelope

    /**
     * Broadcast by the authoritative Host to all connected Guest peers whenever a full state sync
     * is required (`StartMatch`, `JoinSeat`, `SyncRequest`, undo revert, or saved match resume).
     */
    @Serializable
    data class StateSnapshot(
        val matchState: MatchState,
        /** Monotonically increasing per Host so Guests can drop stale / out-of-order snapshots. */
        val seq: Long = 0L,
        /** Map of seatPlayerId -> most recently processed clientActionId from that Guest. */
        val lastAckedClientActionIds: Map<String, String> = emptyMap(),
        /** Number of undo snapshots currently available on the authoritative Host. */
        val undoDepth: Int = 0,
        /** When true (e.g. after an undo revert), Guests discard optimistic in-flight actions. */
        val clearPendingActions: Boolean = false,
        override val envelopeId: String = randomUuidString()
    ) : NetworkEnvelope

    /**
     * Sent by a Guest peer to the authoritative Host to undo the last action in the match.
     */
    @Serializable
    data class UndoRequest(
        val senderPlayerId: String,
        override val envelopeId: String = randomUuidString()
    ) : NetworkEnvelope

    /**
     * Sent by a Guest when it wants the Host to re-send the full current [MatchState]
     * (e.g. after reconnecting or if it detects a sequence gap in [AppliedAction]).
     */
    @Serializable
    data class SyncRequest(
        val senderPlayerId: String,
        val senderFriendCode: String? = null,
        val matchId: String? = null,
        override val envelopeId: String = randomUuidString()
    ) : NetworkEnvelope

    /**
     * Broadcasts live tabletop presence (`inTabletop = true/false`) so the match pauses
     * whenever any active (non-conceded) player leaves the tabletop, backgrounds the app, or disconnects.
     */
    @Serializable
    data class PeerPresenceUpdate(
        val senderPlayerId: String,
        val matchId: String? = null,
        val isPresentAtTable: Boolean,
        val knownPresentPlayerIds: Set<String> = emptySet(),
        val stateSeq: Long = 0L,
        val elapsedMatchSeconds: Long = 0L,
        override val envelopeId: String = randomUuidString()
    ) : NetworkEnvelope

    /**
     * Broadcast by the Host in Pre-Match and Post-Match Rooms so all seats see live rules,
     * public deck summaries, Ready states, series scoreboard, d20 rolls, and room chat.
     */
    @Serializable
    data class RoomStateSnapshot(
        val roomState: LobbyRoomState,
        val seq: Long = 0L,
        val returnToRoomScreen: Boolean = false,
        val roomClosed: Boolean = false,
        override val envelopeId: String = randomUuidString()
    ) : NetworkEnvelope

    /**
     * Sent by a Guest in the Room whenever they load/switch decks, toggle Ready, roll a d20,
     * send a room chat / status message, or leave the room.
     */
    @Serializable
    data class GuestRoomUpdate(
        val senderPlayerId: String,
        val displayName: String,
        val isReady: Boolean = false,
        val deckSummary: PublicDeckSummary? = null,
        val deckCards: List<CardInstance> = emptyList(),
        val updateDeck: Boolean = false,
        val rollResult: Int? = null,
        val chatMessage: String? = null,
        val leaveRoom: Boolean = false,
        val senderFriendCode: String? = null,
        val localSavedMatchId: String? = null,
        val localSavedStateVersion: Long? = null,
        val localSavedTurnNumber: Int? = null,
        val localSavedTimestamp: Long? = null,
        override val envelopeId: String = randomUuidString()
    ) : NetworkEnvelope
}

enum class SnapshotDisposition { REPLACE, RECEIPT_ONLY, IGNORE }

fun NetworkEnvelope.StateSnapshot.disposition(matchId: String?, lastSeq: Long): SnapshotDisposition =
    when {
        matchState.matchId != matchId || seq > lastSeq || (seq == 0L && lastSeq == 0L) -> SnapshotDisposition.REPLACE
        seq == lastSeq && !clearPendingActions -> SnapshotDisposition.RECEIPT_ONLY
        else -> SnapshotDisposition.IGNORE
    }

@OptIn(ExperimentalEncodingApi::class)
object NetworkEnvelopeCodec {

    private val urlBase64NoPad = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)
    private val stdBase64OptionalPad = Base64.Default.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        classDiscriminator = "envelopeType"
    }

    fun encodeToGzipBytes(envelope: NetworkEnvelope): ByteArray {
        val jsonText = json.encodeToString(NetworkEnvelope.serializer(), envelope)
        return gzipCompress(jsonText.encodeToByteArray())
    }

    /**
     * Single-pass encode producing both GZIP bytes (for WebRTC DataChannels) and URL-safe Base64
     * (for LAN TCP / relay), avoiding redundant JSON serialization & compression.
     */
    fun encodeToGzipAndBase64(envelope: NetworkEnvelope): Pair<ByteArray, String> {
        val gz = encodeToGzipBytes(envelope)
        val b64 = urlBase64NoPad.encode(gz)
        return gz to b64
    }

    fun decodeFromBytes(bytes: ByteArray, isGzipped: Boolean): NetworkEnvelope {
        val jsonText = if (isGzipped) {
            gzipDecompress(bytes).decodeToString()
        } else {
            bytes.decodeToString()
        }
        return json.decodeFromString(NetworkEnvelope.serializer(), jsonText)
    }

    fun encodeToBase64Gzip(envelope: NetworkEnvelope): String {
        val gz = encodeToGzipBytes(envelope)
        return urlBase64NoPad.encode(gz)
    }

    fun decodeFromBase64Gzip(base64: String): NetworkEnvelope {
        val clean = base64.trim()
        val bytes = try {
            urlBase64NoPad.decode(clean)
        } catch (_: IllegalArgumentException) {
            stdBase64OptionalPad.decode(clean)
        }
        return decodeFromBytes(bytes, isGzipped = true)
    }
}

/**
 * Splits large binary payloads (e.g., 4-player Commander snapshots) into <= 14 KB frames so
 * WebRTC SCTP DataChannels never drop messages exceeding SCTP max-message-size.
 * Unchunked raw GZIP payloads (starting with 0x1F 0x8B) pass through transparently.
 */
object DataChannelChunkCodec {
    private val MAGIC = byteArrayOf('P'.code.toByte(), 'S'.code.toByte(), 'C'.code.toByte(), 'K'.code.toByte())
    private const val HEADER_SIZE = 12 // 4 magic + 4 groupId + 2 index + 2 total
    const val DEFAULT_MAX_CHUNK_BYTES = 14_000
    private val counterLock = PlatformLock()
    private var nextGroupId = 1

    fun encodeFrames(payload: ByteArray, maxChunkBytes: Int = DEFAULT_MAX_CHUNK_BYTES): List<ByteArray> {
        if (payload.size <= maxChunkBytes) return listOf(payload)
        val groupId = counterLock.withLock {
            nextGroupId += 1
            nextGroupId
        }
        val totalChunks = (payload.size + maxChunkBytes - 1) / maxChunkBytes
        val frames = ArrayList<ByteArray>(totalChunks)
        var offset = 0
        var index = 0
        while (offset < payload.size) {
            val len = minOf(maxChunkBytes, payload.size - offset)
            val frame = ByteArray(HEADER_SIZE + len)
            MAGIC.copyInto(frame, destinationOffset = 0)
            writeIntBE(frame, 4, groupId)
            writeShortBE(frame, 8, index)
            writeShortBE(frame, 10, totalChunks)
            payload.copyInto(frame, destinationOffset = HEADER_SIZE, startIndex = offset, endIndex = offset + len)
            frames.add(frame)
            offset += len
            index++
        }
        return frames
    }

    fun isChunkedFrame(frame: ByteArray): Boolean {
        return frame.size >= HEADER_SIZE &&
            frame[0] == MAGIC[0] &&
            frame[1] == MAGIC[1] &&
            frame[2] == MAGIC[2] &&
            frame[3] == MAGIC[3]
    }

    private fun writeIntBE(dest: ByteArray, offset: Int, value: Int) {
        dest[offset] = ((value ushr 24) and 0xFF).toByte()
        dest[offset + 1] = ((value ushr 16) and 0xFF).toByte()
        dest[offset + 2] = ((value ushr 8) and 0xFF).toByte()
        dest[offset + 3] = (value and 0xFF).toByte()
    }

    private fun writeShortBE(dest: ByteArray, offset: Int, value: Int) {
        dest[offset] = ((value ushr 8) and 0xFF).toByte()
        dest[offset + 1] = (value and 0xFF).toByte()
    }

    private fun readIntBE(src: ByteArray, offset: Int): Int {
        return ((src[offset].toInt() and 0xFF) shl 24) or
            ((src[offset + 1].toInt() and 0xFF) shl 16) or
            ((src[offset + 2].toInt() and 0xFF) shl 8) or
            (src[offset + 3].toInt() and 0xFF)
    }

    private fun readUShortBE(src: ByteArray, offset: Int): Int {
        return ((src[offset].toInt() and 0xFF) shl 8) or
            (src[offset + 1].toInt() and 0xFF)
    }

    class Reassembler(private val maxPendingGroups: Int = 32) {
        private data class PendingGroup(
            val totalChunks: Int,
            val chunks: MutableMap<Int, ByteArray> = mutableMapOf(),
            val createdMs: Long = currentEpochMillis()
        )

        private val lock = PlatformLock()
        private val groups = mutableMapOf<Int, PendingGroup>()

        /**
         * Accepts a raw DataChannel frame and returns the complete reassembled payload once all
         * chunks have arrived (or returns [frame] immediately if it is an unchunked message).
         */
        fun accept(frame: ByteArray): ByteArray? {
            if (!isChunkedFrame(frame)) return frame
            val groupId = readIntBE(frame, 4)
            val index = readUShortBE(frame, 8)
            val total = readUShortBE(frame, 10)
            if (total <= 0 || index >= total) return null

            val body = frame.copyOfRange(HEADER_SIZE, frame.size)

            return lock.withLock {
                if (groups.size > maxPendingGroups) {
                    val cutoff = currentEpochMillis() - 15_000L
                    val iterator = groups.entries.iterator()
                    while (iterator.hasNext()) {
                        if (iterator.next().value.createdMs < cutoff) {
                            iterator.remove()
                        }
                    }
                }

                val group = groups.getOrPut(groupId) { PendingGroup(totalChunks = total) }
                group.chunks[index] = body
                if (group.chunks.size < group.totalChunks) return@withLock null

                groups.remove(groupId)
                val totalLen = (0 until group.totalChunks).sumOf { group.chunks[it]?.size ?: return@withLock null }
                val out = ByteArray(totalLen)
                var pos = 0
                for (i in 0 until group.totalChunks) {
                    val part = group.chunks[i] ?: return@withLock null
                    part.copyInto(out, destinationOffset = pos)
                    pos += part.size
                }
                out
            }
        }

        fun clear() = lock.withLock {
            groups.clear()
        }
    }
}
