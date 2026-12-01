package com.futbolencasa.tv.domain

import java.util.Locale

class AdBlocklist private constructor(
    private val blockedDomains: Set<String>
) {

    val size: Int
        get() = blockedDomains.size

    val domains: Set<String>
        get() = blockedDomains

    fun isBlocked(host: String?): Boolean = matchesHost(host, blockedDomains)

    fun withoutProtectedMirrors(mirrorHosts: Set<String>): AdBlocklist {
        if (mirrorHosts.isEmpty() || blockedDomains.isEmpty()) {
            return this
        }
        val normalizedMirrors = mirrorHosts.mapNotNullTo(HashSet()) { normalizeDomain(it) }
        if (normalizedMirrors.isEmpty()) {
            return this
        }
        val filtered = blockedDomains.filterNotTo(HashSet()) { blockedDomain ->
            val singleDomainSet = setOf(blockedDomain)
            normalizedMirrors.any { mirrorHost -> matchesHost(mirrorHost, singleDomainSet) }
        }
        return if (filtered.size == blockedDomains.size) this else AdBlocklist(filtered)
    }

    companion object {
        fun fromDomains(domains: Iterable<String>): AdBlocklist {
            val normalized = HashSet<String>()
            for (domain in domains) {
                val clean = normalizeDomain(domain)
                if (clean != null) {
                    normalized.add(clean)
                }
            }
            return AdBlocklist(normalized)
        }
        fun fromLines(lines: Sequence<String>): AdBlocklist {
            val domains = HashSet<String>()
            for (line in lines) {
                val withoutComment = line.substringBefore('#')
                val normalized = normalizeDomain(withoutComment)
                if (normalized != null) {
                    domains.add(normalized)
                }
            }
            return AdBlocklist(domains)
        }

        fun fromLines(lines: Iterable<String>): AdBlocklist = fromLines(lines.asSequence())

        fun empty(): AdBlocklist = AdBlocklist(emptySet())

        internal fun normalizeDomain(raw: String?): String? {
            if (raw.isNullOrBlank()) {
                return null
            }
            val cleaned = raw.trim().trim('.').lowercase(Locale.ROOT)
            if (cleaned.isEmpty() ||
                !cleaned.contains('.') ||
                cleaned.contains("..") ||
                cleaned.any { it.isWhitespace() }
            ) {
                return null
            }
            return cleaned
        }

        internal fun matchesHost(host: String?, domainSet: Set<String>): Boolean {
            if (domainSet.isEmpty()) {
                return false
            }
            var current = normalizeDomain(host) ?: return false
            while (true) {
                if (current in domainSet) {
                    return true
                }
                val dotIndex = current.indexOf('.')
                if (dotIndex < 0 || dotIndex == current.length - 1) {
                    return false
                }
                current = current.substring(dotIndex + 1)
            }
        }
    }
}
