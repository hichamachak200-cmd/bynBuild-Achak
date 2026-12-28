package com.achak.vpn.transport

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets

class PayloadException(message: String) : IOException(message)

object Payload {
    /**
     * Expands a user payload template. Supported placeholders:
     * [crlf] -> CRLF, [host] -> host, [port] -> port, [sni] -> sni (or host if null).
     * Unknown text is left untouched.
     */
    fun expand(template: String, host: String, port: Int, sni: String? = null): String =
        template
            .replace("[crlf]", "\r\n")
            .replace("[host]", host)
            .replace("[port]", port.toString())
            .replace("[sni]", sni ?: host)
}

object PayloadTransport {

    private const val MAX_HEADER_BYTES = 8192
    private val ACCEPTED_STATUS = setOf(101, 200)

    /**
     * Connects to the proxy, sends [payload], validates the HTTP status line
     * and returns the still-open socket.
     *
     * Headers are read one byte at a time so that bytes the server sends right
     * after the headers (for example the SSH banner) remain in the socket.
     */
    fun open(proxyHost: String, proxyPort: Int, payload: String, timeoutMs: Int = 10_000): Socket {
        val socket = Socket()
        try {
            socket.connect(InetSocketAddress(proxyHost, proxyPort), timeoutMs)
            socket.soTimeout = timeoutMs

            val out = socket.getOutputStream()
            out.write(payload.toByteArray(StandardCharsets.ISO_8859_1))
            out.flush()

            val headers = readHeaders(socket.getInputStream())
            val code = parseStatusCode(headers)
            if (code !in ACCEPTED_STATUS) {
                throw PayloadException("unexpected_status_$code")
            }

            socket.soTimeout = 0
            return socket
        } catch (e: Exception) {
            socket.close()
            throw e
        }
    }

    private fun readHeaders(input: InputStream): String {
        val buffer = ByteArrayOutputStream()
        while (buffer.size() < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b < 0) throw PayloadException("connection_closed_before_headers")
            buffer.write(b)
            if (buffer.size() >= 4) {
                val text = buffer.toString(StandardCharsets.ISO_8859_1.name())
                if (text.endsWith("\r\n\r\n")) return text
            }
        }
        throw PayloadException("headers_too_large")
    }

    internal fun parseStatusCode(headers: String): Int {
        val statusLine = headers.substringBefore("\r\n")
        val parts = statusLine.split(' ')
        if (parts.size < 2 || !parts[0].startsWith("HTTP/")) {
            throw PayloadException("invalid_status_line")
        }
        return parts[1].toIntOrNull() ?: throw PayloadException("invalid_status_code")
    }
}
