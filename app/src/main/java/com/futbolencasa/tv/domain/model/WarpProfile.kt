package com.futbolencasa.tv.domain.model

enum class WarpProfileSource {
    AUTO_REGISTERED,
    IMPORTED
}

enum class WarpTunnelState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class WarpProfile(
    val privateKey: String,
    val addressV4: String,
    val addressV6: String? = null,
    val dnsServers: List<String> = listOf("1.1.1.1", "1.0.0.1"),
    val mtu: Int = 1280,
    val peerPublicKey: String,
    val allowedIps: List<String> = listOf("0.0.0.0/0"),
    val endpoint: String,
    val source: WarpProfileSource
)
