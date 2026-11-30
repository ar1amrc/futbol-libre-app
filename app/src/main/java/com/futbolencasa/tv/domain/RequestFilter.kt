package com.futbolencasa.tv.domain

import com.futbolencasa.tv.domain.model.FilterDecision

class RequestFilter(
    private val blocklist: AdBlocklist,
    allowedMirrorHosts: Set<String> = DEFAULT_ALLOWED_MIRROR_HOSTS
) {

    @Volatile
    private var normalizedAllowedMirrors: Set<String> = normalizeHosts(allowedMirrorHosts)

    fun updateAllowedMirrorHosts(allowedMirrorHosts: Set<String>) {
        normalizedAllowedMirrors = normalizeHosts(allowedMirrorHosts)
    }

    fun decideResource(rawUrl: String?, isAdBlockEnabled: Boolean): FilterDecision {
        if (!isAdBlockEnabled) {
            return FilterDecision.ALLOW
        }
        val host = UrlValidator.extractHost(rawUrl) ?: return FilterDecision.ALLOW
        return if (blocklist.isBlocked(host)) {
            FilterDecision.BLOCK
        } else {
            FilterDecision.ALLOW
        }
    }

    fun decideNavigation(
        rawUrl: String?,
        isForMainFrame: Boolean,
        isAdBlockEnabled: Boolean
    ): FilterDecision {
        if (UrlValidator.isBlockedNavigationUrl(rawUrl)) {
            return FilterDecision.BLOCK
        }
        if (!isAdBlockEnabled) {
            return FilterDecision.ALLOW
        }
        val host = UrlValidator.extractHost(rawUrl) ?: return FilterDecision.BLOCK
        if (blocklist.isBlocked(host)) {
            return FilterDecision.BLOCK
        }
        val allowedMirrors = normalizedAllowedMirrors
        if (isForMainFrame && !AdBlocklist.matchesHost(host, allowedMirrors)) {
            return FilterDecision.BLOCK
        }
        return FilterDecision.ALLOW
    }

    private fun normalizeHosts(hosts: Set<String>): Set<String> =
        hosts.mapNotNullTo(HashSet()) { AdBlocklist.normalizeDomain(it) }

    companion object {
        val DEFAULT_ALLOWED_MIRROR_HOSTS: Set<String> = setOf(
            "futbol-libre.app",
            "futbolvivo.tv",
            "futbol-libre.cam"
        )
    }
}
