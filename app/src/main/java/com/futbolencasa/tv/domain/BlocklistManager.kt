package com.futbolencasa.tv.domain

import java.net.URI
import java.util.Locale

enum class BlocklistDomainError {
    EMPTY,
    INVALID_FORMAT,
    DUPLICATE,
    PROTECTED_MIRROR,
    NOT_FOUND
}

sealed class BlocklistMutationResult {
    data class Success(
        val customDomains: List<String>,
        val affectedDomain: String
    ) : BlocklistMutationResult()

    data class Failure(val error: BlocklistDomainError) : BlocklistMutationResult()
}

sealed class RemoteBlocklistValidationResult {
    data class Valid(
        val normalizedText: String,
        val domainCount: Int
    ) : RemoteBlocklistValidationResult()

    data object Invalid : RemoteBlocklistValidationResult()
}

object BlocklistManager {

    const val REMOTE_BLOCKLIST_URL =
        "https://raw.githubusercontent.com/ar1amrc/futbol-libre-app/main/app/src/main/assets/ad_blocklist.txt"
    const val AUTO_SYNC_INTERVAL_MS = 24L * 60L * 60L * 1000L
    const val MAX_REMOTE_BYTES = 512 * 1024
    const val MIN_VALID_REMOTE_DOMAINS = 10

    fun shouldAutoSync(
        lastSyncEpochMs: Long?,
        nowEpochMs: Long,
        intervalMs: Long = AUTO_SYNC_INTERVAL_MS
    ): Boolean {
        if (lastSyncEpochMs == null || lastSyncEpochMs <= 0L) {
            return true
        }
        if (nowEpochMs < lastSyncEpochMs) {
            return true
        }
        return (nowEpochMs - lastSyncEpochMs) >= intervalMs
    }

    fun extractUserDomain(rawInput: String?): String? {
        val trimmed = rawInput?.trim() ?: return null
        if (trimmed.isEmpty() ||
            trimmed.any { it.isWhitespace() } ||
            trimmed.contains('<') ||
            trimmed.contains('>')
        ) {
            return null
        }

        val rawHost: String = if (trimmed.contains("://")) {
            if (!trimmed.startsWith("https://", ignoreCase = true) &&
                !trimmed.startsWith("http://", ignoreCase = true)
            ) {
                return null
            }
            try {
                val uri = URI(trimmed)
                if (uri.userInfo != null) {
                    return null
                }
                uri.host ?: return null
            } catch (_: Exception) {
                return null
            }
        } else {
            if (trimmed.startsWith("/")) {
                return null
            }
            val firstSep = trimmed.indexOfAny(charArrayOf('/', '?', '#'))
            val authority = if (firstSep >= 0) trimmed.substring(0, firstSep) else trimmed
            val colonIndex = authority.indexOf(':')
            if (colonIndex >= 0) {
                val portStr = authority.substring(colonIndex + 1)
                val port = portStr.toIntOrNull()
                if (port == null || port !in 1..65535) {
                    return null
                }
                authority.substring(0, colonIndex)
            } else {
                authority
            }
        }

        val normalized = rawHost.trim('.').lowercase(Locale.ROOT)
        return normalized.takeIf(::isValidDomain)
    }

    fun isProtectedMirrorDomain(domain: String, mirrorHosts: Set<String>): Boolean {
        val normalizedDomain = AdBlocklist.normalizeDomain(domain) ?: return false
        val normalizedMirrors = mirrorHosts.mapNotNullTo(HashSet()) { AdBlocklist.normalizeDomain(it) }
        if (normalizedMirrors.isEmpty()) {
            return false
        }
        val singleDomainSet = setOf(normalizedDomain)
        return normalizedMirrors.any { mirrorHost ->
            AdBlocklist.matchesHost(mirrorHost, singleDomainSet)
        }
    }

    fun validateRemoteContent(
        rawContent: String?,
        mirrorHosts: Set<String>
    ): RemoteBlocklistValidationResult {
        if (rawContent.isNullOrBlank()) {
            return RemoteBlocklistValidationResult.Invalid
        }
        if (rawContent.toByteArray(Charsets.UTF_8).size > MAX_REMOTE_BYTES) {
            return RemoteBlocklistValidationResult.Invalid
        }
        val lower = rawContent.lowercase(Locale.ROOT)
        if (lower.contains("<!doctype") ||
            lower.contains("<html") ||
            lower.contains("<head") ||
            lower.contains("<body")
        ) {
            return RemoteBlocklistValidationResult.Invalid
        }

        val parsed = AdBlocklist.fromLines(rawContent.lineSequence())
        val validOnly = AdBlocklist.fromDomains(parsed.domains.filter(::isValidDomain))
        val safeDomains = validOnly.withoutProtectedMirrors(mirrorHosts).domains
        if (safeDomains.size < MIN_VALID_REMOTE_DOMAINS) {
            return RemoteBlocklistValidationResult.Invalid
        }

        val normalizedText = safeDomains.sorted().joinToString("\n")
        return RemoteBlocklistValidationResult.Valid(
            normalizedText = normalizedText,
            domainCount = safeDomains.size
        )
    }

    fun buildEffectiveBlocklist(
        builtIn: AdBlocklist,
        cachedRemoteText: String?,
        customDomains: List<String>,
        mirrorHosts: Set<String>
    ): AdBlocklist {
        val remoteDomains = when (val validation = validateRemoteContent(cachedRemoteText, mirrorHosts)) {
            is RemoteBlocklistValidationResult.Valid ->
                AdBlocklist.fromLines(validation.normalizedText.lineSequence()).domains
            RemoteBlocklistValidationResult.Invalid -> emptySet()
        }
        val normalizedCustom = customDomains.mapNotNull(::extractUserDomain)
        return AdBlocklist.fromDomains(builtIn.domains + remoteDomains + normalizedCustom)
            .withoutProtectedMirrors(mirrorHosts)
    }

    fun addCustomDomain(
        existingCustomDomains: List<String>,
        activeBaseDomains: Set<String>,
        rawInput: String?,
        mirrorHosts: Set<String>
    ): BlocklistMutationResult {
        if (rawInput.isNullOrBlank()) {
            return BlocklistMutationResult.Failure(BlocklistDomainError.EMPTY)
        }
        val normalizedDomain = extractUserDomain(rawInput)
            ?: return BlocklistMutationResult.Failure(BlocklistDomainError.INVALID_FORMAT)

        if (isProtectedMirrorDomain(normalizedDomain, mirrorHosts)) {
            return BlocklistMutationResult.Failure(BlocklistDomainError.PROTECTED_MIRROR)
        }

        val currentCustom = normalizeCustomList(existingCustomDomains)
        val normalizedBase = activeBaseDomains.mapNotNullTo(HashSet()) { AdBlocklist.normalizeDomain(it) }
        if (normalizedDomain in currentCustom || normalizedDomain in normalizedBase) {
            return BlocklistMutationResult.Failure(BlocklistDomainError.DUPLICATE)
        }

        return BlocklistMutationResult.Success(
            customDomains = currentCustom + normalizedDomain,
            affectedDomain = normalizedDomain
        )
    }

    fun deleteCustomDomain(
        existingCustomDomains: List<String>,
        targetDomain: String
    ): BlocklistMutationResult {
        val normalizedTarget = extractUserDomain(targetDomain)
            ?: return BlocklistMutationResult.Failure(BlocklistDomainError.NOT_FOUND)
        val currentCustom = normalizeCustomList(existingCustomDomains)
        if (normalizedTarget !in currentCustom) {
            return BlocklistMutationResult.Failure(BlocklistDomainError.NOT_FOUND)
        }
        return BlocklistMutationResult.Success(
            customDomains = currentCustom.filterNot { it == normalizedTarget },
            affectedDomain = normalizedTarget
        )
    }

    fun parseStoredCustomDomains(serialized: String?): List<String> {
        if (serialized.isNullOrBlank()) {
            return emptyList()
        }
        return normalizeCustomList(serialized.lineSequence().toList())
    }

    fun serializeCustomDomains(domains: List<String>): String =
        normalizeCustomList(domains).joinToString("\n")

    private fun normalizeCustomList(domains: List<String>): List<String> {
        val seen = LinkedHashSet<String>()
        for (raw in domains) {
            val clean = extractUserDomain(raw) ?: continue
            seen.add(clean)
        }
        return seen.toList()
    }

    internal fun isValidDomain(domain: String): Boolean {
        if (domain.isEmpty() || domain.length > 253 || !domain.contains('.') || domain.contains("..")) {
            return false
        }
        val labels = domain.split('.')
        if (labels.size < 2) {
            return false
        }
        for (label in labels) {
            if (label.isEmpty() || label.length > 63) {
                return false
            }
            val first = label.first()
            val last = label.last()
            if (!isAsciiAlnum(first) || !isAsciiAlnum(last)) {
                return false
            }
            if (!label.all { isAsciiAlnum(it) || it == '-' }) {
                return false
            }
        }
        val tld = labels.last()
        return tld.length >= 2 && tld.any { it in 'a'..'z' }
    }

    private fun isAsciiAlnum(ch: Char): Boolean = ch in 'a'..'z' || ch in '0'..'9'
}
