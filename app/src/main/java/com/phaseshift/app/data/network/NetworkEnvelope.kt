package com.phaseshift.app.data.network

import com.phaseshift.app.game.model.CardInstance
import com.phaseshift.app.game.model.GameAction
import com.phaseshift.app.game.model.MatchState
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.UUID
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
        override val envelopeId: String = UUID.randomUUID().toString()
    ) : NetworkEnvelope

    /**
     * Broadcast by the authoritative Host to all connected Guest peers whenever `GameReducer`
     * produces a new [MatchState] or when a saved multiplayer match is resumed.
     */
    @Serializable
    data class StateSnapshot(
        val matchState: MatchState,
        /** Monotonically increasing per Host so Guests can drop stale / out-of-order snapshots. */
        val seq: Long = 0L,
        override val envelopeId: String = UUID.randomUUID().toString()
    ) : NetworkEnvelope

    /**
     * Sent by a Guest when it wants the Host to re-send the full current [MatchState]
     * (e.g. after reconnecting or if it suspects it missed an update).
     */
    @Serializable
    data class SyncRequest(
        val senderPlayerId: String,
        override val envelopeId: String = UUID.randomUUID().toString()
    ) : NetworkEnvelope

    /**
     * Broadcasts live tabletop presence (`inTabletop = true/false`) so the match pauses
     * whenever any player leaves the tabletop, backgrounds the app, or disconnects.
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
        override val envelopeId: String = UUID.randomUUID().toString()
    ) : NetworkEnvelope
}

object NetworkEnvelopeCodec {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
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
