package com.omnislate.app

import com.omnislate.app.data.network.LanSockets
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanSocketsTest {
    @Test fun shutdownUnblocksListenersAndRejectsLateSockets() {
        val sockets = LanSockets()
        val address = InetAddress.getLoopbackAddress()
        val pool = Executors.newFixedThreadPool(2)
        try {
            val tcp = ServerSocket(0, 1, address)
            assertTrue(sockets.track(tcp))
            val udp = DatagramSocket(0, address)
            assertTrue(sockets.track(udp))
            val ready = CountDownLatch(2)
            val accept = pool.submit<Boolean> {
                ready.countDown()
                runCatching { tcp.accept().close() }.exceptionOrNull() is SocketException
            }
            val receive = pool.submit<Boolean> {
                ready.countDown()
                runCatching { udp.receive(DatagramPacket(ByteArray(1), 1)) }.exceptionOrNull() is SocketException
            }
            assertTrue(ready.await(3, SECONDS))
            sockets.close()
            sockets.close()
            assertTrue(accept.get(3, SECONDS))
            assertTrue(receive.get(3, SECONDS))
            DatagramSocket(null).use {
                assertFalse(sockets.track(it))
                assertTrue(it.isClosed)
            }
        } finally {
            sockets.close()
            pool.shutdownNow()
        }
    }
}
