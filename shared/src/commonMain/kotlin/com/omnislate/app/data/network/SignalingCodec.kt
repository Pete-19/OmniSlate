package com.omnislate.app.data.network

import com.omnislate.app.platform.gzipCompress
import com.omnislate.app.platform.gzipDecompress
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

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

@OptIn(ExperimentalEncodingApi::class)
object SignalingCodec {

    const val CODE_PREFIX = "ARENA1:"

    private val urlBase64NoPad = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)
    private val stdBase64OptionalPad = Base64.Default.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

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
        val compressedBytes = gzipCompress(rawJson.encodeToByteArray())
        val base64 = urlBase64NoPad.encode(compressedBytes)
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
            urlBase64NoPad.decode(clean)
        } catch (_: IllegalArgumentException) {
            stdBase64OptionalPad.decode(clean)
        }

        val decompressedJson = gzipDecompress(compressedBytes).decodeToString()
        return json.decodeFromString<SignalingPayload>(decompressedJson)
    }
}
