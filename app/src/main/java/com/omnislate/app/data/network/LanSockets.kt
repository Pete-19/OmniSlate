package com.omnislate.app.data.network

import java.io.Closeable

/** Coroutine cancellation alone won't interrupt accept(), receive(), connect() or readLine(). */
internal class LanSockets : Closeable {
    private val sockets = mutableSetOf<Closeable>()
    private var closed = false

    /** Register before blocking, including sockets accepted concurrently with shutdown. */
    fun track(socket: Closeable): Boolean {
        synchronized(this) {
            if (!closed) {
                sockets.add(socket)
                return true
            }
        }
        runCatching { socket.close() }
        return false
    }

    fun release(socket: Closeable) {
        if (synchronized(this) { sockets.remove(socket) }) runCatching { socket.close() }
    }

    override fun close() {
        val active = synchronized(this) {
            closed = true
            sockets.toList().also { sockets.clear() }
        }
        active.forEach { runCatching { it.close() } }
    }
}
