package com.omnislate.app.data.network

import com.omnislate.app.platform.randomUuidString

/**
 * Pure-Kotlin multiplatform MQTT 3.1.1 wire codec for WebSocket binary frames.
 * Shared across Android, iOS, and Desktop for bit-identical broker signaling.
 */
object Mqtt311Codec {

    class DecodedPublish(
        val topic: String,
        val payload: ByteArray,
        val qos: Int,
        val retained: Boolean,
        val packetId: Int?
    )

    sealed interface DecodedPacket {
        data class ConnAck(val returnCode: Int) : DecodedPacket
        data class Publish(val publish: DecodedPublish) : DecodedPacket
        data object SubAck : DecodedPacket
        data object UnsubAck : DecodedPacket
        data object PingResp : DecodedPacket
        data class Other(val packetType: Int) : DecodedPacket
    }

    fun encodeConnect(clientId: String, keepAliveSeconds: Int = 30): ByteArray {
        val cleanClientId = clientId.replace(Regex("[^A-Za-z0-9_-]"), "").take(23)
            .ifEmpty { "os_${randomUuidString().take(8)}" }
        val body = ByteBufferBuilder(32 + cleanClientId.length).apply {
            writeUtf8String("MQTT")
            writeByte(0x04) // Protocol Level 4 (MQTT 3.1.1)
            writeByte(0x02) // Connect Flags: Clean Session = 1
            val ka = keepAliveSeconds.coerceIn(5, 65535)
            writeByte((ka ushr 8) and 0xFF)
            writeByte(ka and 0xFF)
            writeUtf8String(cleanClientId)
        }.toByteArray()
        return wrapFixedHeader(0x10, body)
    }

    fun encodeSubscribe(packetId: Int, topics: List<String>): ByteArray {
        val body = ByteBufferBuilder(64).apply {
            val pid = packetId and 0xFFFF
            writeByte((pid ushr 8) and 0xFF)
            writeByte(pid and 0xFF)
            for (topic in topics) {
                writeUtf8String(topic)
                writeByte(0x00) // QoS 0
            }
        }.toByteArray()
        return wrapFixedHeader(0x82, body)
    }

    fun encodeUnsubscribe(packetId: Int, topics: List<String>): ByteArray {
        val body = ByteBufferBuilder(64).apply {
            val pid = packetId and 0xFFFF
            writeByte((pid ushr 8) and 0xFF)
            writeByte(pid and 0xFF)
            for (topic in topics) {
                writeUtf8String(topic)
            }
        }.toByteArray()
        return wrapFixedHeader(0xA2, body)
    }

    fun encodePublish(topic: String, payload: ByteArray, retain: Boolean = false): ByteArray {
        val body = ByteBufferBuilder(topic.length + 2 + payload.size).apply {
            writeUtf8String(topic)
            writeBytes(payload)
        }.toByteArray()
        val headerFlags = if (retain) 0x31 else 0x30
        return wrapFixedHeader(headerFlags, body)
    }

    fun encodePubAck(packetId: Int): ByteArray = byteArrayOf(
        0x40,
        0x02,
        ((packetId ushr 8) and 0xFF).toByte(),
        (packetId and 0xFF).toByte()
    )

    fun encodePingReq(): ByteArray = byteArrayOf(0xC0.toByte(), 0x00)

    fun encodeDisconnect(): ByteArray = byteArrayOf(0xE0.toByte(), 0x00)

    /**
     * Stateful incremental parser that safely handles multiple MQTT packets inside a single
     * WebSocket frame OR a single large MQTT packet split across multiple frames.
     */
    class StreamDecoder {
        private var buffer = ByteArray(0)

        fun appendAndDecode(chunk: ByteArray): List<DecodedPacket> {
            if (chunk.isEmpty()) return emptyList()
            val combined = ByteArray(buffer.size + chunk.size)
            buffer.copyInto(combined, destinationOffset = 0)
            chunk.copyInto(combined, destinationOffset = buffer.size)
            buffer = combined

            val out = mutableListOf<DecodedPacket>()
            var offset = 0
            while (offset < buffer.size) {
                if (buffer.size - offset < 2) break
                val firstByte = buffer[offset].toInt() and 0xFF
                val packetType = firstByte ushr 4

                var multiplier = 1
                var remainingLength = 0
                var lenBytes = 0
                var completeLen = false
                while (offset + 1 + lenBytes < buffer.size && lenBytes < 4) {
                    val encodedByte = buffer[offset + 1 + lenBytes].toInt() and 0xFF
                    remainingLength += (encodedByte and 0x7F) * multiplier
                    lenBytes++
                    if ((encodedByte and 0x80) == 0) {
                        completeLen = true
                        break
                    }
                    multiplier *= 128
                }
                if (!completeLen) break

                val headerSize = 1 + lenBytes
                val totalPacketSize = headerSize + remainingLength
                if (buffer.size - offset < totalPacketSize) break

                val bodyStart = offset + headerSize
                val bodyEnd = bodyStart + remainingLength
                when (packetType) {
                    2 -> { // CONNACK
                        val rc = if (remainingLength >= 2) buffer[bodyStart + 1].toInt() and 0xFF else 0xFF
                        out.add(DecodedPacket.ConnAck(rc))
                    }
                    3 -> { // PUBLISH
                        val qos = (firstByte ushr 1) and 0x03
                        val retained = (firstByte and 0x01) != 0
                        if (remainingLength >= 2) {
                            val topicLen = ((buffer[bodyStart].toInt() and 0xFF) shl 8) or
                                (buffer[bodyStart + 1].toInt() and 0xFF)
                            val topicStart = bodyStart + 2
                            val topicEnd = topicStart + topicLen
                            if (topicEnd <= bodyEnd) {
                                val topic = buffer.decodeToString(topicStart, topicEnd)
                                var payloadStart = topicEnd
                                var packetId: Int? = null
                                if (qos > 0 && payloadStart + 2 <= bodyEnd) {
                                    packetId = ((buffer[payloadStart].toInt() and 0xFF) shl 8) or
                                        (buffer[payloadStart + 1].toInt() and 0xFF)
                                    payloadStart += 2
                                }
                                val payload = if (bodyEnd > payloadStart) {
                                    buffer.copyOfRange(payloadStart, bodyEnd)
                                } else {
                                    ByteArray(0)
                                }
                                out.add(
                                    DecodedPacket.Publish(
                                        DecodedPublish(
                                            topic = topic,
                                            payload = payload,
                                            qos = qos,
                                            retained = retained,
                                            packetId = packetId
                                        )
                                    )
                                )
                            }
                        }
                    }
                    9 -> out.add(DecodedPacket.SubAck)
                    11 -> out.add(DecodedPacket.UnsubAck)
                    13 -> out.add(DecodedPacket.PingResp)
                    else -> out.add(DecodedPacket.Other(packetType))
                }
                offset += totalPacketSize
            }

            buffer = if (offset == 0) {
                buffer
            } else if (offset >= buffer.size) {
                ByteArray(0)
            } else {
                buffer.copyOfRange(offset, buffer.size)
            }
            return out
        }

        fun reset() {
            buffer = ByteArray(0)
        }
    }

    private fun wrapFixedHeader(headerByte: Int, body: ByteArray): ByteArray {
        val out = ByteBufferBuilder(body.size + 5)
        out.writeByte(headerByte)
        var x = body.size
        do {
            var encoded = x % 128
            x /= 128
            if (x > 0) encoded = encoded or 0x80
            out.writeByte(encoded)
        } while (x > 0)
        out.writeBytes(body)
        return out.toByteArray()
    }

    private class ByteBufferBuilder(initialCapacity: Int = 32) {
        private var buf = ByteArray(initialCapacity.coerceAtLeast(16))
        private var size = 0

        private fun ensureCapacity(extra: Int) {
            val needed = size + extra
            if (needed <= buf.size) return
            var nextCap = buf.size * 2
            while (nextCap < needed) nextCap *= 2
            buf = buf.copyOf(nextCap)
        }

        fun writeByte(value: Int) {
            ensureCapacity(1)
            buf[size++] = (value and 0xFF).toByte()
        }

        fun writeBytes(bytes: ByteArray) {
            if (bytes.isEmpty()) return
            ensureCapacity(bytes.size)
            bytes.copyInto(buf, destinationOffset = size)
            size += bytes.size
        }

        fun writeUtf8String(value: String) {
            val bytes = value.encodeToByteArray()
            writeByte((bytes.size ushr 8) and 0xFF)
            writeByte(bytes.size and 0xFF)
            writeBytes(bytes)
        }

        fun toByteArray(): ByteArray = buf.copyOf(size)
    }
}
