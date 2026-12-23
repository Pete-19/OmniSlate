package com.omnislate.app.data.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicInteger

/**
 * Resilient multi-broker MQTT-over-WebSocket signaling client for OmniSlate.
 *
 * Connects simultaneously to two independent public TLS MQTT brokers (`broker.emqx.io` and
 * `broker.hivemq.com`) so signaling, friend requests, invites, and relay fallback have:
 * - Zero 250-message/day per-IP quota lockouts (unlike ntfy.sh).
 * - Automatic failover if either broker restarts or drops.
 * - Retained offline friend-request slots so requests sent while a friend is offline arrive
 *   the instant they open the app.
 */
internal class MqttWebSocketSignalClient(
    private val okHttpClient: OkHttpClient,
    private val scope: CoroutineScope,
    private val brokerUrls: List<String> = DEFAULT_BROKERS,
    private val onMessageReceived: (topic: String, payloadUtf8: String, retained: Boolean) -> Unit,
    private val onAnyBrokerConnected: () -> Unit = {}
) {
    private data class QueuedPublish(
        val topic: String,
        val payload: ByteArray,
        val retain: Boolean
    )

    private val desiredTopics = CopyOnWriteArraySet<String>()
    private val brokerSlots = ConcurrentHashMap<String, BrokerSlot>()
    private val packetIdGen = AtomicInteger(1)

    @Volatile private var clientIdPrefix: String = "os"
    @Volatile private var started: Boolean = false
    @Volatile private var closed = false

    private val _connectedBrokerCount = MutableStateFlow(0)
    val connectedBrokerCount: StateFlow<Int> = _connectedBrokerCount.asStateFlow()

    private inner class BrokerSlot(val url: String) {
        val decoder = Mqtt311Codec.StreamDecoder()
        val pendingQueue = ArrayDeque<QueuedPublish>()
        val queueLock = Any()

        @Volatile var webSocket: WebSocket? = null
        @Volatile var mqttReady: Boolean = false
        var reconnectJob: Job? = null
        var pingJob: Job? = null
        var reconnectAttempt: Int = 0

        @Synchronized
        fun connect() {
            if (!started) return
            reconnectJob?.cancel()
            pingJob?.cancel()
            mqttReady = false
            decoder.reset()
            updateConnectedCount()

            val old = webSocket
            webSocket = null
            runCatching { old?.close(1000, "Reconnecting") }

            val req = Request.Builder()
                .url(url)
                .header("Sec-WebSocket-Protocol", "mqtt")
                .build()

            val ws = okHttpClient.newWebSocket(
                req,
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        if (this@BrokerSlot.webSocket !== webSocket) return
                        val cid = "${clientIdPrefix}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
                        webSocket.send(Mqtt311Codec.encodeConnect(cid, KEEP_ALIVE_SECONDS).toByteString())
                    }

                    override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                        if (this@BrokerSlot.webSocket !== webSocket) return
                        val packets = runCatching {
                            decoder.appendAndDecode(bytes.toByteArray())
                        }.getOrDefault(emptyList())
                        for (pkt in packets) {
                            when (pkt) {
                                is Mqtt311Codec.DecodedPacket.ConnAck -> {
                                    if (pkt.returnCode == 0) {
                                        val wasZero = _connectedBrokerCount.value == 0
                                        mqttReady = true
                                        reconnectAttempt = 0
                                        updateConnectedCount()
                                        resubscribeAll(webSocket)
                                        flushPendingQueue(webSocket)
                                        startKeepAliveLoop(webSocket)
                                        if (wasZero) {
                                            onAnyBrokerConnected()
                                        }
                                    } else {
                                        scheduleReconnect()
                                    }
                                }
                                is Mqtt311Codec.DecodedPacket.Publish -> {
                                    val pub = pkt.publish
                                    val pid = pub.packetId
                                    if (pub.qos == 1 && pid != null) {
                                        webSocket.send(Mqtt311Codec.encodePubAck(pid).toByteString())
                                    }
                                    val text = String(pub.payload, Charsets.UTF_8)
                                    onMessageReceived(pub.topic, text, pub.retained)
                                }
                                else -> Unit
                            }
                        }
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        if (this@BrokerSlot.webSocket !== webSocket) return
                        mqttReady = false
                        pingJob?.cancel()
                        updateConnectedCount()
                        scheduleReconnect()
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        if (this@BrokerSlot.webSocket !== webSocket) return
                        mqttReady = false
                        pingJob?.cancel()
                        updateConnectedCount()
                        scheduleReconnect()
                    }
                }
            )
            webSocket = ws
        }

        private fun resubscribeAll(ws: WebSocket) {
            val topics = desiredTopics.toList()
            if (topics.isEmpty()) return
            ws.send(Mqtt311Codec.encodeSubscribe(nextPacketId(), topics).toByteString())
        }

        private fun flushPendingQueue(ws: WebSocket) {
            val items = synchronized(queueLock) {
                val copy = pendingQueue.toList()
                pendingQueue.clear()
                copy
            }
            for (item in items) {
                ws.send(Mqtt311Codec.encodePublish(item.topic, item.payload, item.retain).toByteString())
            }
        }

        private fun startKeepAliveLoop(ws: WebSocket) {
            pingJob?.cancel()
            pingJob = scope.launch {
                while (isActive && webSocket === ws && mqttReady) {
                    delay(PING_INTERVAL_MS)
                    if (webSocket !== ws || !mqttReady) break
                    val ok = runCatching {
                        ws.send(Mqtt311Codec.encodePingReq().toByteString())
                    }.getOrDefault(false)
                    if (!ok) {
                        mqttReady = false
                        updateConnectedCount()
                        scheduleReconnect()
                        break
                    }
                }
            }
        }

        private fun scheduleReconnect() {
            if (!started) return
            reconnectJob?.cancel()
            val delayMs = when (reconnectAttempt) {
                0 -> 1_000L
                1 -> 2_500L
                2 -> 5_000L
                else -> 8_000L
            }
            reconnectAttempt = (reconnectAttempt + 1).coerceAtMost(10)
            reconnectJob = scope.launch {
                delay(delayMs)
                if (started) connect()
            }
        }

        fun subscribe(topic: String) {
            val ws = webSocket
            if (ws != null && mqttReady) {
                ws.send(Mqtt311Codec.encodeSubscribe(nextPacketId(), listOf(topic)).toByteString())
            }
        }

        fun unsubscribe(topic: String) {
            val ws = webSocket
            if (ws != null && mqttReady) {
                ws.send(Mqtt311Codec.encodeUnsubscribe(nextPacketId(), listOf(topic)).toByteString())
            }
        }

        fun publish(topic: String, payload: ByteArray, retain: Boolean) {
            val ws = webSocket
            if (ws != null && mqttReady) {
                val sent = runCatching {
                    ws.send(Mqtt311Codec.encodePublish(topic, payload, retain).toByteString())
                }.getOrDefault(false)
                if (sent) return
            }
            synchronized(queueLock) {
                if (pendingQueue.size >= MAX_PENDING_QUEUE_SIZE) {
                    pendingQueue.removeFirst()
                }
                pendingQueue.addLast(QueuedPublish(topic, payload, retain))
            }
            if (started && webSocket == null) {
                connect()
            }
        }

        fun reconnectIfDisconnected() {
            if (!started) return
            if (!mqttReady) {
                reconnectAttempt = 0
                connect()
            }
        }

        @Synchronized
        fun close() {
            reconnectJob?.cancel()
            pingJob?.cancel()
            mqttReady = false
            val ws = webSocket
            webSocket = null
            synchronized(queueLock) { pendingQueue.clear() }
            ws?.cancel()
        }
    }

    @Synchronized
    fun close() {
        if (closed) return
        closed = true
        started = false
        brokerSlots.values.forEach { it.close() }
        brokerSlots.clear()
        desiredTopics.clear()
        _connectedBrokerCount.value = 0
    }

    @Synchronized
    fun start(identityTag: String) {
        if (closed) return
        val clean = identityTag.replace(Regex("[^A-Za-z0-9]"), "").lowercase().take(10).ifEmpty { "user" }
        clientIdPrefix = "os_$clean"
        val firstStart = !started
        started = true
        for (url in brokerUrls) {
            val slot = brokerSlots.getOrPut(url) { BrokerSlot(url) }
            if (firstStart || !slot.mqttReady) {
                slot.connect()
            }
        }
    }

    fun ensureConnected() {
        if (!started) return
        for (slot in brokerSlots.values) {
            slot.reconnectIfDisconnected()
        }
    }

    fun subscribe(topic: String) {
        if (closed || topic.isBlank()) return
        if (desiredTopics.add(topic)) {
            for (slot in brokerSlots.values) {
                slot.subscribe(topic)
            }
        }
    }

    fun unsubscribe(topic: String) {
        if (closed || topic.isBlank()) return
        if (desiredTopics.remove(topic)) {
            for (slot in brokerSlots.values) {
                slot.unsubscribe(topic)
            }
        }
    }

    fun publish(topic: String, payloadUtf8: String, retain: Boolean = false) {
        val bytes = payloadUtf8.toByteArray(Charsets.UTF_8)
        for (slot in brokerSlots.values) {
            slot.publish(topic, bytes, retain)
        }
    }

    fun clearRetained(topic: String) {
        for (slot in brokerSlots.values) {
            slot.publish(topic, ByteArray(0), retain = true)
        }
    }

    private fun nextPacketId(): Int {
        val id = packetIdGen.getAndIncrement() and 0xFFFF
        return if (id == 0) 1 else id
    }

    private fun updateConnectedCount() {
        _connectedBrokerCount.value = brokerSlots.values.count { it.mqttReady }
    }

    companion object {
        val DEFAULT_BROKERS = listOf(
            "wss://broker.emqx.io:8084/mqtt",
            "wss://test.mosquitto.org:8081/"
        )
        private const val KEEP_ALIVE_SECONDS = 30
        private const val PING_INTERVAL_MS = 22_000L
        private const val MAX_PENDING_QUEUE_SIZE = 32
    }
}
