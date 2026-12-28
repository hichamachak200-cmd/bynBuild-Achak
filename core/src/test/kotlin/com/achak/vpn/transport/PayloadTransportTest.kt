package com.achak.vpn.transport

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket

class PayloadTransportTest {

    private fun readRequestHeaders(s: Socket): String {
        val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.ISO_8859_1))
        val lines = ArrayList<String>()
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
            lines.add(line)
        }
        return lines.joinToString("\n")
    }

    @Test
    fun expandsPlaceholders() {
        val out = Payload.expand(
            "GET / HTTP/1.1[crlf]Host: [host][crlf][crlf]",
            "example.com",
            443
        )
        assertEquals("GET / HTTP/1.1\r\nHost: example.com\r\n\r\n", out)
    }

    @Test
    fun sendsPayloadAndKeepsBannerAfterHeaders() {
        ServerSocket(0).use { server ->
            server.soTimeout = 5000
            var received = ""
            val serverThread = Thread {
                server.accept().use { s ->
                    received = readRequestHeaders(s)
                    s.getOutputStream().write(
                        ("HTTP/1.1 101 Switching Protocols\r\n" +
                            "Upgrade: websocket\r\n\r\n" +
                            "SSH-2.0-test\r\n").toByteArray(Charsets.ISO_8859_1)
                    )
                }
            }
            serverThread.start()

            val payload = Payload.expand(
                "GET / HTTP/1.1[crlf]Host: [host][crlf][crlf]",
                "example.com",
                443
            )
            val socket = PayloadTransport.open("127.0.0.1", server.localPort, payload, 3000)
            socket.use {
                val banner = BufferedReader(
                    InputStreamReader(it.getInputStream(), Charsets.ISO_8859_1)
                ).readLine()
                assertEquals("SSH-2.0-test", banner)
            }
            serverThread.join()
            assertTrue(received.startsWith("GET / HTTP/1.1"))
            assertTrue(received.contains("Host: example.com"))
        }
    }

    @Test
    fun rejectsNonAcceptedStatus() {
        ServerSocket(0).use { server ->
            server.soTimeout = 5000
            val serverThread = Thread {
                server.accept().use { s ->
                    readRequestHeaders(s)
                    s.getOutputStream().write("HTTP/1.1 403 Forbidden\r\n\r\n".toByteArray())
                }
            }
            serverThread.start()

            assertThrows(PayloadException::class.java) {
                PayloadTransport.open("127.0.0.1", server.localPort, "GET / HTTP/1.1\r\n\r\n", 3000)
            }
            serverThread.join()
        }
    }

    @Test
    fun parsesStatusCode() {
        assertEquals(101, PayloadTransport.parseStatusCode("HTTP/1.1 101 Switching Protocols\r\n\r\n"))
        assertThrows(PayloadException::class.java) {
            PayloadTransport.parseStatusCode("SSH-2.0-banner\r\n\r\n")
        }
    }
}
