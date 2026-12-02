package com.futbolencasa.tv.domain

import com.futbolencasa.tv.domain.model.WarpProfile
import com.futbolencasa.tv.domain.model.WarpProfileSource
import java.util.Base64
import java.util.Locale

enum class WarpConfigError {
    EMPTY,
    INVALID_PRIVATE_KEY,
    MISSING_ADDRESS,
    INVALID_ADDRESS,
    INVALID_PUBLIC_KEY,
    INVALID_ENDPOINT,
    INVALID_MTU
}

sealed class WarpConfigParseResult {
    data class Success(val profile: WarpProfile) : WarpConfigParseResult()
    data class Failure(val error: WarpConfigError) : WarpConfigParseResult()
}

object WireGuardConfigCodec {

    const val DEFAULT_ENDPOINT = "162.159.192.1:2408"
    const val CLOUDFLARE_WARP_PUBLIC_KEY = "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo="
    const val DEFAULT_MTU = 1280
    const val MIN_MTU = 1280
    const val MAX_MTU = 1500
    const val KEEPALIVE_SECONDS = 25

    val DEFAULT_DNS: List<String> = listOf("1.1.1.1", "1.0.0.1")
    val DEFAULT_ALLOWED_IPS: List<String> = listOf("0.0.0.0/0")
    val PRESET_ENDPOINTS: List<String> = listOf(
        "162.159.192.1:2408",
        "162.159.192.1:500",
        "162.159.192.1:1701",
        "162.159.192.1:4500",
        "162.159.193.1:2408",
        "engage.cloudflareclient.com:2408"
    )

    fun isValidWireGuardKey(raw: String?): Boolean {
        val trimmed = raw?.trim() ?: return false
        if (trimmed.length != 44) {
            return false
        }
        return try {
            val decoded = Base64.getDecoder().decode(trimmed)
            decoded.size == 32 && Base64.getEncoder().encodeToString(decoded) == trimmed
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    fun normalizeEndpoint(raw: String?): String? {
        val trimmed = raw?.trim() ?: return null
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) {
            return null
        }
        val colonIndex = trimmed.lastIndexOf(':')
        if (colonIndex <= 0 || colonIndex == trimmed.lastIndex) {
            return null
        }
        val rawHost = trimmed.substring(0, colonIndex).trim('.')
        val portStr = trimmed.substring(colonIndex + 1)
        val port = portStr.toIntOrNull() ?: return null
        if (port !in 1..65535) {
            return null
        }
        val hostLower = rawHost.lowercase(Locale.ROOT)
        val isValidHost = isValidIpv4(hostLower) || BlocklistManager.isValidDomain(hostLower)
        return if (isValidHost) "$hostLower:$port" else null
    }

    fun isValidIpv4Cidr(raw: String): Boolean {
        val parts = raw.trim().split('/')
        if (parts.size != 2) {
            return false
        }
        val prefix = parts[1].toIntOrNull() ?: return false
        return prefix in 0..32 && isValidIpv4(parts[0])
    }

    fun isValidIpv6Cidr(raw: String): Boolean {
        val parts = raw.trim().split('/')
        if (parts.size != 2) {
            return false
        }
        val prefix = parts[1].toIntOrNull() ?: return false
        return prefix in 0..128 && isValidIpv6Address(parts[0])
    }

    fun validateProfile(profile: WarpProfile): WarpConfigParseResult {
        if (!isValidWireGuardKey(profile.privateKey)) {
            return WarpConfigParseResult.Failure(WarpConfigError.INVALID_PRIVATE_KEY)
        }
        val cleanV4 = profile.addressV4.trim()
        if (cleanV4.isEmpty()) {
            return WarpConfigParseResult.Failure(WarpConfigError.MISSING_ADDRESS)
        }
        if (!isValidIpv4Cidr(cleanV4)) {
            return WarpConfigParseResult.Failure(WarpConfigError.INVALID_ADDRESS)
        }
        val cleanV6 = profile.addressV6?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanV6 != null && !isValidIpv6Cidr(cleanV6)) {
            return WarpConfigParseResult.Failure(WarpConfigError.INVALID_ADDRESS)
        }
        if (profile.mtu !in MIN_MTU..MAX_MTU) {
            return WarpConfigParseResult.Failure(WarpConfigError.INVALID_MTU)
        }
        if (!isValidWireGuardKey(profile.peerPublicKey)) {
            return WarpConfigParseResult.Failure(WarpConfigError.INVALID_PUBLIC_KEY)
        }
        val normalizedEndpoint = normalizeEndpoint(profile.endpoint)
            ?: return WarpConfigParseResult.Failure(WarpConfigError.INVALID_ENDPOINT)

        val cleanDns = profile.dnsServers.map { it.trim() }.filter { it.isNotEmpty() }
            .ifEmpty { DEFAULT_DNS }
        val cleanAllowedIps = profile.allowedIps.map { it.trim() }.filter { it.isNotEmpty() }
            .ifEmpty { DEFAULT_ALLOWED_IPS }

        return WarpConfigParseResult.Success(
            profile.copy(
                privateKey = profile.privateKey.trim(),
                addressV4 = cleanV4,
                addressV6 = cleanV6,
                dnsServers = cleanDns,
                peerPublicKey = profile.peerPublicKey.trim(),
                allowedIps = cleanAllowedIps,
                endpoint = normalizedEndpoint
            )
        )
    }

    fun parseConf(
        rawConf: String?,
        source: WarpProfileSource = WarpProfileSource.IMPORTED
    ): WarpConfigParseResult {
        if (rawConf.isNullOrBlank()) {
            return WarpConfigParseResult.Failure(WarpConfigError.EMPTY)
        }

        var currentSection = ""
        var privateKey = ""
        var rawAddress = ""
        var rawDns = ""
        var rawMtu = ""
        var peerPublicKey = ""
        var rawAllowedIps = ""
        var rawEndpoint = ""

        for (rawLine in rawConf.lineSequence()) {
            val cleaned = stripComment(rawLine).trim()
            if (cleaned.isEmpty()) {
                continue
            }
            if (cleaned.startsWith("[") && cleaned.endsWith("]")) {
                currentSection = cleaned.substring(1, cleaned.length - 1).trim().lowercase(Locale.ROOT)
                continue
            }
            val eqIndex = cleaned.indexOf('=')
            if (eqIndex <= 0) {
                continue
            }
            val key = cleaned.substring(0, eqIndex).trim().lowercase(Locale.ROOT)
            val value = cleaned.substring(eqIndex + 1).trim()
            when (currentSection) {
                "interface" -> when (key) {
                    "privatekey" -> privateKey = value
                    "address" -> rawAddress = value
                    "dns" -> rawDns = value
                    "mtu" -> rawMtu = value
                }
                "peer" -> when (key) {
                    "publickey" -> if (peerPublicKey.isEmpty()) peerPublicKey = value
                    "allowedips" -> if (rawAllowedIps.isEmpty()) rawAllowedIps = value
                    "endpoint" -> if (rawEndpoint.isEmpty()) rawEndpoint = value
                }
            }
        }

        if (!isValidWireGuardKey(privateKey)) {
            return WarpConfigParseResult.Failure(WarpConfigError.INVALID_PRIVATE_KEY)
        }
        if (rawAddress.isBlank()) {
            return WarpConfigParseResult.Failure(WarpConfigError.MISSING_ADDRESS)
        }

        val addresses = rawAddress.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (addresses.isEmpty()) {
            return WarpConfigParseResult.Failure(WarpConfigError.MISSING_ADDRESS)
        }

        var addressV4: String? = null
        var addressV6: String? = null
        for (addr in addresses) {
            when {
                isValidIpv4Cidr(addr) -> if (addressV4 == null) addressV4 = addr
                isValidIpv6Cidr(addr) -> if (addressV6 == null) addressV6 = addr
                else -> return WarpConfigParseResult.Failure(WarpConfigError.INVALID_ADDRESS)
            }
        }
        if (addressV4 == null) {
            return WarpConfigParseResult.Failure(WarpConfigError.INVALID_ADDRESS)
        }

        val mtu = if (rawMtu.isBlank()) {
            DEFAULT_MTU
        } else {
            val parsed = rawMtu.toIntOrNull()
            if (parsed == null || parsed !in MIN_MTU..MAX_MTU) {
                return WarpConfigParseResult.Failure(WarpConfigError.INVALID_MTU)
            }
            parsed
        }

        if (!isValidWireGuardKey(peerPublicKey)) {
            return WarpConfigParseResult.Failure(WarpConfigError.INVALID_PUBLIC_KEY)
        }
        val normalizedEndpoint = normalizeEndpoint(rawEndpoint)
            ?: return WarpConfigParseResult.Failure(WarpConfigError.INVALID_ENDPOINT)

        val dnsServers = rawDns.split(',')
            .map { it.trim() }
            .filter { isValidIpv4(it) || isValidIpv6Address(it) }
            .ifEmpty { DEFAULT_DNS }

        val allowedIps = rawAllowedIps.split(',')
            .map { it.trim() }
            .filter { isValidIpv4Cidr(it) || isValidIpv6Cidr(it) }
            .ifEmpty { DEFAULT_ALLOWED_IPS }

        return validateProfile(
            WarpProfile(
                privateKey = privateKey,
                addressV4 = addressV4,
                addressV6 = addressV6,
                dnsServers = dnsServers,
                mtu = mtu,
                peerPublicKey = peerPublicKey,
                allowedIps = allowedIps,
                endpoint = normalizedEndpoint,
                source = source
            )
        )
    }

    fun renderWireGuardConfig(profile: WarpProfile, includedPackageName: String): String {
        val cleanPackage = includedPackageName.trim()
        val effectiveAllowedIps = profile.allowedIps.ifEmpty { DEFAULT_ALLOWED_IPS }
        val hasIpv6Route = effectiveAllowedIps.any { isValidIpv6Cidr(it) }
        val addresses = listOfNotNull(
            profile.addressV4.trim().takeIf { it.isNotEmpty() },
            if (hasIpv6Route) profile.addressV6?.trim()?.takeIf { it.isNotEmpty() } else null
        ).joinToString(", ")
        val dnsLine = profile.dnsServers.ifEmpty { DEFAULT_DNS }.joinToString(", ")
        val allowedLine = effectiveAllowedIps.joinToString(", ")

        return buildString {
            appendLine("[Interface]")
            appendLine("PrivateKey = ${profile.privateKey.trim()}")
            appendLine("Address = $addresses")
            appendLine("DNS = $dnsLine")
            appendLine("MTU = ${profile.mtu}")
            if (cleanPackage.isNotEmpty()) {
                appendLine("IncludedApplications = $cleanPackage")
            }
            appendLine()
            appendLine("[Peer]")
            appendLine("PublicKey = ${profile.peerPublicKey.trim()}")
            appendLine("AllowedIPs = $allowedLine")
            appendLine("Endpoint = ${profile.endpoint.trim()}")
            appendLine("PersistentKeepalive = $KEEPALIVE_SECONDS")
        }
    }

    fun withUpdatedEndpoint(profile: WarpProfile, rawEndpoint: String?): WarpConfigParseResult {
        val normalized = normalizeEndpoint(rawEndpoint)
            ?: return WarpConfigParseResult.Failure(WarpConfigError.INVALID_ENDPOINT)
        return validateProfile(profile.copy(endpoint = normalized))
    }

    private fun stripComment(line: String): String {
        val hashIdx = line.indexOf('#')
        val semiIdx = line.indexOf(';')
        val cutIndex = when {
            hashIdx >= 0 && semiIdx >= 0 -> minOf(hashIdx, semiIdx)
            hashIdx >= 0 -> hashIdx
            semiIdx >= 0 -> semiIdx
            else -> -1
        }
        return if (cutIndex >= 0) line.substring(0, cutIndex) else line
    }

    internal fun isValidIpv4(ip: String): Boolean {
        val parts = ip.split('.')
        if (parts.size != 4) {
            return false
        }
        return parts.all { part ->
            if (part.isEmpty() || part.length > 3 || !part.all { it in '0'..'9' }) {
                return@all false
            }
            val value = part.toIntOrNull() ?: return@all false
            value in 0..255
        }
    }

    private fun isValidIpv6Address(ip: String): Boolean {
        val trimmed = ip.trim()
        if (trimmed.isEmpty() || !trimmed.contains(':')) {
            return false
        }
        val doubleColonCount = Regex("::").findAll(trimmed).count()
        if (doubleColonCount > 1) {
            return false
        }
        val groups = trimmed.split(':')
        if (groups.size > 8 || (doubleColonCount == 0 && groups.size != 8)) {
            return false
        }
        return groups.all { group ->
            group.isEmpty() || (group.length <= 4 && group.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' })
        }
    }
}
