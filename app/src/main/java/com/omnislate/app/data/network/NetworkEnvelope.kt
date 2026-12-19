package com.omnislate.app.data.network

import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.MatchState
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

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
        override val envelopeId: String = UUID.randomUUID().toString()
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
        override val envelopeId: String = UUID.randomUUID().toString()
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
        override val envelopeId: String = UUID.randomUUID().toString()
    ) : NetworkEnvelope

    /**
     * Sent by a Guest peer to the authoritative Host to undo the last action in the match.
     */
    @Serializable
    data class UndoRequest(
        val senderPlayerId: String,
        override val envelopeId: String = UUID.randomUUID().toString()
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
        override val envelopeId: String = UUID.randomUUID().toString()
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
        override val envelopeId: String = UUID.randomUUID().toString()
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
        override val envelopeId: String = UUID.randomUUID().toString()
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
        override val envelopeId: String = UUID.randomUUID().toString()
    ) : NetworkEnvelope
}

internal enum class SnapshotDisposition { REPLACE, RECEIPT_ONLY, IGNORE }

internal fun NetworkEnvelope.StateSnapshot.disposition(matchId: String?, lastSeq: Long): SnapshotDisposition =
    when {
        matchState.matchId != matchId || seq > lastSeq || (seq == 0L && lastSeq == 0L) -> SnapshotDisposition.REPLACE
        seq == lastSeq && !clearPendingActions -> SnapshotDisposition.RECEIPT_ONLY
        else -> SnapshotDisposition.IGNORE
    }

object NetworkEnvelopeCodec {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        classDiscriminator = "envelopeType"
    }

    fun encodeToGzipBytes(envelope: NetworkEnvelope): ByteArray {
        val jsonText = json.encodeToString(NetworkEnvelope.serializer(), envelope)
        return ByteArrayOutputStream().use { byteOut ->
            GZIPOutputStream(byteOut).use { gzip ->
                gzip.write(jsonText.toByteArray(Charsets.UTF_8))
            }
            byteOut.toByteArray()
        }
    }

    /**
     * Single-pass encode producing both GZIP bytes (for WebRTC DataChannels) and URL-safe Base64
     * (for LAN TCP / relay), avoiding redundant JSON serialization & compression.
     */
    fun encodeToGzipAndBase64(envelope: NetworkEnvelope): Pair<ByteArray, String> {
        val gz = encodeToGzipBytes(envelope)
        val b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(gz)
        return gz to b64
    }

    fun decodeFromBytes(bytes: ByteArray, isGzipped: Boolean): NetworkEnvelope {
        val jsonText = if (isGzipped) {
            ByteArrayInputStream(bytes).use { byteIn ->
                GZIPInputStream(byteIn).bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        } else {
            bytes.toString(Charsets.UTF_8)
        }
        return json.decodeFromString(NetworkEnvelope.serializer(), jsonText)
    }

    fun encodeToBase64Gzip(envelope: NetworkEnvelope): String {
        val gz = encodeToGzipBytes(envelope)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(gz)
    }

    fun decodeFromBase64Gzip(base64: String): NetworkEnvelope {
        val clean = base64.trim()
        val bytes = try {
            Base64.getUrlDecoder().decode(clean)
        } catch (_: IllegalArgumentException) {
            Base64.getDecoder().decode(clean)
        }
        return decodeFromBytes(bytes, isGzipped = true)
    }
}

/**
 * Splits large binary payloads (e.g., 4-player Commander snapshots) into <= 14 KB frames so
 * WebRTC SCTP DataChannels never drop messages exceeding Android's SCTP max-message-size.
 * Unchunked raw GZIP payloads (starting with 0x1F 0x8B) pass through transparently.
 */
object DataChannelChunkCodec {
    private val MAGIC = byteArrayOf('P'.code.toByte(), 'S'.code.toByte(), 'C'.code.toByte(), 'K'.code.toByte())
    private const val HEADER_SIZE = 12 // 4 magic + 4 groupId + 2 index + 2 total
    const val DEFAULT_MAX_CHUNK_BYTES = 14_000
    private val nextGroupId = AtomicInteger(1)

    fun encodeFrames(payload: ByteArray, maxChunkBytes: Int = DEFAULT_MAX_CHUNK_BYTES): List<ByteArray> {
        if (payload.size <= maxChunkBytes) return listOf(payload)
        val groupId = nextGroupId.incrementAndGet()
        val totalChunks = (payload.size + maxChunkBytes - 1) / maxChunkBytes
        val frames = ArrayList<ByteArray>(totalChunks)
        var offset = 0
        var index = 0
        while (offset < payload.size) {
            val len = minOf(maxChunkBytes, payload.size - offset)
            val buf = ByteBuffer.allocate(HEADER_SIZE + len)
            buf.put(MAGIC)
            buf.putInt(groupId)
            buf.putShort(index.toShort())
            buf.putShort(totalChunks.toShort())
            buf.put(payload, offset, len)
            frames.add(buf.array())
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

    class Reassembler(private val maxPendingGroups: Int = 32) {
        private data class PendingGroup(
            val totalChunks: Int,
            val chunks: ConcurrentHashMap<Int, ByteArray> = ConcurrentHashMap(),
            val createdMs: Long = System.currentTimeMillis()
        )

        private val groups = ConcurrentHashMap<Int, PendingGroup>()

        /**
         * Accepts a raw DataChannel frame and returns the complete reassembled payload once all
         * chunks have arrived (or returns [frame] immediately if it is an unchunked message).
         */
        fun accept(frame: ByteArray): ByteArray? {
            if (!isChunkedFrame(frame)) return frame
            val buf = ByteBuffer.wrap(frame)
            buf.position(4)
            val groupId = buf.int
            val index = buf.short.toInt() and 0xFFFF
            val total = buf.short.toInt() and 0xFFFF
            if (total <= 0 || index >= total) return null

            val body = ByteArray(frame.size - HEADER_SIZE)
            buf.get(body)

            if (groups.size > maxPendingGroups) {
                val cutoff = System.currentTimeMillis() - 15_000L
                groups.entries.removeIf { it.value.createdMs < cutoff }
            }

            val group = groups.computeIfAbsent(groupId) { PendingGroup(totalChunks = total) }
            group.chunks[index] = body
            if (group.chunks.size < group.totalChunks) return null

            groups.remove(groupId)
            val totalLen = (0 until group.totalChunks).sumOf { group.chunks[it]?.size ?: return null }
            val out = ByteArray(totalLen)
            var pos = 0
            for (i in 0 until group.totalChunks) {
                val part = group.chunks[i] ?: return null
                System.arraycopy(part, 0, out, pos, part.size)
                pos += part.size
            }
            return out
        }

        fun clear() {
            groups.clear()
        }
    }
}
