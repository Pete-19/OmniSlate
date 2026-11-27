package com.phaseshift.app.data.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

@Serializable
data class IceCandidateDto(
    val sdpMid: String,
    val sdpMLineIndex: Int,
    val sdp: String
)

@Serializable
data class SignalingPayload(
    val type: String, // "offer" or "answer"
    val sdp: String,
    val candidates: List<IceCandidateDto> = emptyList(),
    val seatPlayerId: String? = null,
    val matchId: String? = null
)

object SignalingCodec {

    const val CODE_PREFIX = "ARENA1:"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /**
     * Serializes a [SignalingPayload] (SDP + gathered ICE candidates) into JSON,
     * compresses it with GZIP, and encodes it as a compact URL-safe Base64 invite code (`ARENA1:<base64>`).
     */
    fun encode(payload: SignalingPayload): String {
        val rawJson = json.encodeToString(payload)
        val compressedBytes = ByteArrayOutputStream().use { byteStream ->
            GZIPOutputStream(byteStream).use { gzip ->
                gzip.write(rawJson.toByteArray(Charsets.UTF_8))
            }
            byteStream.toByteArray()
        }
        val base64 = Base64.getUrlEncoder().withoutPadding().encodeToString(compressedBytes)
        return "$CODE_PREFIX$base64"
    }

    /**
     * Decodes a compressed `ARENA1:<base64>` invite code back into a [SignalingPayload].
     */
    fun decode(encodedCode: String): SignalingPayload {
        val clean = encodedCode
            .trim()
            .removePrefix(CODE_PREFIX)
            .replace("\\s+".toRegex(), "")
        require(clean.isNotEmpty()) { "Invite code is empty." }

        val compressedBytes = try {
            Base64.getUrlDecoder().decode(clean)
        } catch (_: IllegalArgumentException) {
            Base64.getDecoder().decode(clean)
        }

        val decompressedJson = ByteArrayInputStream(compressedBytes).use { byteIn ->
            GZIPInputStream(byteIn).bufferedReader(Charsets.UTF_8).use { reader ->
                reader.readText()
            }
        }
        return json.decodeFromString<SignalingPayload>(decompressedJson)
    }
}
