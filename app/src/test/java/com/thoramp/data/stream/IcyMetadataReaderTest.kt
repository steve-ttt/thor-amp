package com.thoramp.data.stream

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class IcyMetadataReaderTest {

    @Test
    fun refusesHttpUrlsEvenWhenTheServerWouldReturnIcyMetadata() = runBlocking {
        val hits = AtomicInteger(0)
        val server = startIcyServer(hits)
        try {
            val title = IcyMetadataReader.fetchTitle("http://127.0.0.1:${server.localPort}/stream")
            assertNull("ICY reader must refuse HTTP URLs, got $title", title)
            assertEquals("HTTP ICY URLs must be rejected before connecting", 0, hits.get())
        } finally {
            server.close()
        }
    }

    @Test
    fun refusesBlankNonHttpsAndCredentialedUrls() = runBlocking {
        assertNull(IcyMetadataReader.fetchTitle(""))
        assertNull(IcyMetadataReader.fetchTitle("ftp://radio.example.com/stream"))
        assertNull(IcyMetadataReader.fetchTitle("https://user:pass@radio.example.com/stream"))
    }

    private fun startIcyServer(hits: AtomicInteger): ServerSocket {
        val server = ServerSocket(0)
        thread(isDaemon = true) {
            try {
                server.accept().use { socket ->
                    hits.incrementAndGet()
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                    }
                    val icy = "StreamTitle='Secret Station';"
                    val metaLen = (icy.length + 15) / 16
                    val padded = icy.padEnd(metaLen * 16, '\u0000')
                    val body = ByteArray(16) + byteArrayOf(metaLen.toByte()) +
                        padded.toByteArray(Charsets.ISO_8859_1)
                    val headers = buildString {
                        append("HTTP/1.0 200 OK\r\n")
                        append("icy-metaint: 16\r\n")
                        append("Content-Length: ${body.size}\r\n")
                        append("Connection: close\r\n\r\n")
                    }
                    socket.getOutputStream().write(headers.toByteArray())
                    socket.getOutputStream().write(body)
                    socket.getOutputStream().flush()
                }
            } catch (_: Exception) {
                // Server closed by the test.
            }
        }
        return server
    }
}
