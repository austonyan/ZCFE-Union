package com.union.campus

import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Concurrent loopback-only HTTP fixture. Closing interrupts handlers and closes active sockets. */
internal class LocalHttp075Fixture(private val route: (Request) -> Response) : AutoCloseable {
    data class Request(val method: String, val target: String, val headers: Map<String, String>, val body: String) {
        val path get() = target.substringBefore('?')
    }
    data class Response(val body: String, val status: Int = 200, val headers: List<String> = emptyList())
    private val listener = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    val root = "http://127.0.0.1:${listener.localPort}"
    private val sockets = ConcurrentHashMap.newKeySet<Socket>()
    private val handlers = Executors.newCachedThreadPool { work ->
        Thread(work, "local-http-075-handler").apply { isDaemon = true }
    }
    private val acceptor = thread(isDaemon = true, name = "local-http-075-accept") {
        while (!listener.isClosed) {
            try {
                val socket = listener.accept()
                sockets += socket
                handlers.execute {
                    try {
                        socket.use { connection ->
                            connection.soTimeout = 10_000
                            val input = connection.getInputStream().bufferedReader(Charsets.UTF_8)
                            val line = input.readLine()?.split(' ') ?: return@use
                            val headers = linkedMapOf<String, String>()
                            while (true) {
                                val header = input.readLine() ?: break
                                if (header.isEmpty()) break
                                headers[header.substringBefore(':').lowercase()] = header.substringAfter(':').trim()
                            }
                            val chars = CharArray(headers["content-length"]?.toIntOrNull() ?: 0)
                            var read = 0
                            while (read < chars.size) {
                                val count = input.read(chars, read, chars.size - read)
                                check(count >= 0) { "incomplete fixture request" }
                                read += count
                            }
                            val response = route(Request(line[0], line[1], headers, String(chars)))
                            val bytes = response.body.toByteArray(Charsets.UTF_8)
                            val head = buildString {
                                append("HTTP/1.1 ${response.status} Fixture\r\n")
                                append("Content-Type: text/html; charset=utf-8\r\n")
                                response.headers.forEach { append(it).append("\r\n") }
                                append("Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n")
                            }
                            connection.getOutputStream().apply {
                                write(head.toByteArray(Charsets.UTF_8)); write(bytes); flush()
                            }
                        }
                    } catch (_: java.io.IOException) {
                        // Cancellation/fixture close can close a pending client socket.
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                    } finally {
                        sockets -= socket
                    }
                }
            } catch (_: java.net.SocketException) {
                if (!listener.isClosed) throw IllegalStateException("fixture listener failed")
            }
        }
    }

    override fun close() {
        listener.close()
        sockets.forEach { runCatching { it.close() } }
        handlers.shutdownNow()
        acceptor.join(2_000)
        check(handlers.awaitTermination(2, TimeUnit.SECONDS)) { "fixture handlers did not terminate" }
        check(!acceptor.isAlive) { "fixture acceptor did not terminate" }
    }
}

internal fun CountDownLatch.await075() = check(await(10, TimeUnit.SECONDS)) { "fixture latch timed out" }
