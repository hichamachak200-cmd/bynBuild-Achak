package com.achak.vpn.profile

/**
 * Validated SSH-over-payload profile. Passwords and keys are NOT stored here;
 * the storage layer keeps them in Android Keystore and references them by [secretId].
 */
data class SshProfile(
    val name: String,
    val host: String,
    val port: Int,
    val username: String,
    val authMethod: AuthMethod = AuthMethod.PASSWORD,
    val secretId: String? = null,
    val payloadTemplate: String? = null,
    val proxyHost: String? = null,
    val proxyPort: Int? = null,
    val sni: String? = null,
) {

    enum class AuthMethod { PASSWORD, PRIVATE_KEY }

    init {
        require(name.isNotBlank() && name.length <= MAX_NAME) { "invalid_name" }
        require(HOST_RE.matches(host)) { "invalid_host" }
        require(port in 1..65535) { "invalid_port" }
        require(username.isNotBlank() && username.length <= MAX_USER) { "invalid_username" }
        require(secretId == null || secretId.isNotBlank()) { "invalid_secret_ref" }
        require(payloadTemplate == null || payloadTemplate.length <= MAX_PAYLOAD) { "payload_too_long" }
        require(payloadTemplate == null || payloadTemplate.none { it == '\u0000' }) { "payload_has_nul" }
        if (proxyHost != null) {
            require(HOST_RE.matches(proxyHost)) { "invalid_proxy_host" }
            require(proxyPort != null && proxyPort in 1..65535) { "invalid_proxy_port" }
        } else {
            require(proxyPort == null) { "proxy_port_without_host" }
        }
        require(sni == null || HOST_RE.matches(sni)) { "invalid_sni" }
    }

    companion object {
        const val MAX_NAME = 64
        const val MAX_USER = 64
        const val MAX_PAYLOAD = 8192

        // Hostname or IPv4 literal. IPv6 literals are intentionally not accepted yet.
        private val HOST_RE = Regex(
            "^(?=.{1,253}$)([A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?)(\\.[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?)*$"
        )
    }
}
