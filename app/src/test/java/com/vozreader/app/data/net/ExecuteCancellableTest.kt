package com.vozreader.app.data.net

import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExecuteCancellableTest {
    private val http = OkHttpClient.Builder().readTimeout(30, TimeUnit.SECONDS).build()

    private fun callTo(server: ServerSocket) =
        http.newCall(Request.Builder().url("http://127.0.0.1:${server.localPort}/").build())

    private fun server() = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))

    @Test
    fun huyCoroutineThiNgatKetNoi() = runBlocking {
        server().use { server ->
            // Nhận kết nối rồi im lặng: không ngắt được thì phải chờ hết 30 giây.
            val accepted = CountDownLatch(1)
            thread(isDaemon = true) { runCatching { server.accept(); accepted.countDown() } }
            val call = callTo(server)
            val job = launch(Dispatchers.IO) { call.executeCancellable { it.body.string() } }
            withContext(Dispatchers.IO) { assertTrue(accepted.await(5, TimeUnit.SECONDS)) }
            withTimeout(5_000) { job.cancelAndJoin() }
            assertTrue(call.isCanceled())
        }
    }

    @Test
    fun traVeNoiDung() = runBlocking {
        server().use { server ->
            thread(isDaemon = true) {
                runCatching {
                    server.accept().use { s ->
                        val input = s.getInputStream().bufferedReader()
                        while (!input.readLine().isNullOrEmpty()) { /* bỏ qua header */ }
                        s.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 2\r\n\r\nok".toByteArray())
                    }
                }
            }
            val body = withContext(Dispatchers.IO) { callTo(server).executeCancellable { it.body.string() } }
            assertEquals("ok", body)
        }
    }
}
