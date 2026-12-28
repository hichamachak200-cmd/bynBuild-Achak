package com.achak.vpn.profile

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class SshProfileTest {

    private fun base(
        host: String = "ssh.example.com",
        port: Int = 22,
        user: String = "alice",
        proxyHost: String? = null,
        proxyPort: Int? = null,
    ) = SshProfile(
        name = "Test",
        host = host,
        port = port,
        username = user,
        proxyHost = proxyHost,
        proxyPort = proxyPort,
    )

    @Test
    fun acceptsValidProfile() {
        val p = base()
        assertEquals("ssh.example.com", p.host)
        assertEquals(SshProfile.AuthMethod.PASSWORD, p.authMethod)
    }

    @Test
    fun acceptsIpv4Host() {
        base(host = "203.0.113.7")
    }

    @Test
    fun rejectsBadHost() {
        assertThrows(IllegalArgumentException::class.java) { base(host = "bad host!") }
        assertThrows(IllegalArgumentException::class.java) { base(host = "") }
    }

    @Test
    fun rejectsBadPortAndUser() {
        assertThrows(IllegalArgumentException::class.java) { base(port = 0) }
        assertThrows(IllegalArgumentException::class.java) { base(port = 70000) }
        assertThrows(IllegalArgumentException::class.java) { base(user = "  ") }
    }

    @Test
    fun proxyRequiresBothHostAndPort() {
        assertThrows(IllegalArgumentException::class.java) { base(proxyHost = "p.example.com") }
        assertThrows(IllegalArgumentException::class.java) { base(proxyPort = 8080) }
        base(proxyHost = "p.example.com", proxyPort = 8080)
    }

    @Test
    fun rejectsOversizedPayload() {
        assertThrows(IllegalArgumentException::class.java) {
            SshProfile(
                name = "x", host = "a.com", port = 22, username = "u",
                payloadTemplate = "A".repeat(SshProfile.MAX_PAYLOAD + 1),
            )
        }
    }
}
