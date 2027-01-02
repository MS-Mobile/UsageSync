package com.msmobile.usagesync.drive

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.Closeable
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.channels.ClosedByInterruptException
import java.nio.channels.ServerSocketChannel

/** Waits on this computer for the browser to come back from Google's consent page. */
class LoopbackReceiver : Closeable {
    // The socket of a channel, because interrupting the thread ends its wait. A plain ServerSocket would go on waiting.
    private val server = ServerSocketChannel.open().bind(InetSocketAddress(HOST, 0)).socket().apply { soTimeout = TIMEOUT_MS }
    val redirectUri = "http://$HOST:${server.localPort}"

    /** The code Google sent for [state], or null when the user refused. Throws IOException after five minutes. */
    fun awaitCode(state: String): String? {
        while (true) {
            // Anything else, such as the browser asking for an icon, is answered and skipped.
            val url = answerNext() ?: continue
            if (url.queryParameter("state") == state) return url.queryParameter("code")
        }
    }

    private fun answerNext(): HttpUrl? = accept().use { socket ->
        socket.soTimeout = READ_TIMEOUT_MS
        try {
            val request = socket.getInputStream().bufferedReader().readLine().orEmpty()
            val body = "You can close this tab and go back to UsageSync."
            socket.getOutputStream().write(
                "HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body"
                    .encodeToByteArray(),
            )
            "$redirectUri${request.split(' ').getOrNull(1).orEmpty()}".toHttpUrlOrNull()
        } catch (_: IOException) {
            null
        }
    }

    private fun accept(): Socket = try {
        server.accept()
    } catch (_: ClosedByInterruptException) {
        throw InterruptedException()
    }

    override fun close() = server.close()

    private companion object {
        const val HOST = "127.0.0.1"
        const val TIMEOUT_MS = 5 * 60 * 1000
        const val READ_TIMEOUT_MS = 5_000
    }
}
