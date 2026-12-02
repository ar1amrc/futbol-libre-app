package com.futbolencasa.tv.domain

import com.futbolencasa.tv.domain.model.FilterDecision

class RequestFilter(
    blocklist: AdBlocklist,
    allowedMirrorHosts: Set<String> = DEFAULT_ALLOWED_MIRROR_HOSTS
) {

    @Volatile
    private var activeBlocklist: AdBlocklist = blocklist

    @Volatile
    private var normalizedAllowedMirrors: Set<String> = normalizeHosts(allowedMirrorHosts)

    fun updateBlocklist(newBlocklist: AdBlocklist) {
        activeBlocklist = newBlocklist
    }

    fun updateAllowedMirrorHosts(allowedMirrorHosts: Set<String>) {
        normalizedAllowedMirrors = normalizeHosts(allowedMirrorHosts)
    }

    fun decideResource(rawUrl: String?, isAdBlockEnabled: Boolean): FilterDecision {
        if (!isAdBlockEnabled) {
            return FilterDecision.ALLOW
        }
        val host = UrlValidator.extractHost(rawUrl) ?: return FilterDecision.ALLOW
        val currentBlocklist = activeBlocklist
        return if (currentBlocklist.isBlocked(host)) {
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
        val currentBlocklist = activeBlocklist
        if (currentBlocklist.isBlocked(host)) {
            return FilterDecision.BLOCK
        }
        val allowedMirrors = normalizedAllowedMirrors
        if (isForMainFrame && !AdBlocklist.matchesHost(host, allowedMirrors)) {
            return FilterDecision.BLOCK
        }
        return FilterDecision.ALLOW
    }

    fun decideNewWindow(
        targetUrl: String?,
        currentMainUrl: String?,
        isUserGesture: Boolean,
        isAdBlockEnabled: Boolean
    ): FilterDecision {
        if (!isUserGesture) {
            return FilterDecision.BLOCK
        }
        if (UrlValidator.isBlockedNavigationUrl(targetUrl)) {
            return FilterDecision.BLOCK
        }
        val host = UrlValidator.extractHost(targetUrl) ?: return FilterDecision.BLOCK
        if (isAdBlockEnabled && activeBlocklist.isBlocked(host)) {
            return FilterDecision.BLOCK
        }
        if (!UrlValidator.isSameSite(targetUrl, currentMainUrl) &&
            !AdBlocklist.matchesHost(host, normalizedAllowedMirrors)
        ) {
            return FilterDecision.BLOCK
        }
        return FilterDecision.ALLOW
    }

    private fun normalizeHosts(hosts: Set<String>): Set<String> =
        hosts.mapNotNullTo(HashSet()) { AdBlocklist.normalizeDomain(it) }

    companion object {
        val DEFAULT_ALLOWED_MIRROR_HOSTS: Set<String> = setOf(
            "futbol-libre.cam",
            "futbolvivo.tv",
            "futbollibregd.net",
            "librefutbol.com.es",
            "tarjetaroja.pics",
            "tarjetarojaonline.club",
            "pirlotv.la",
            "pirlotvonline.co",
            "pirlotvlive.click",
            "rojadirectaenvivotv.uno",
            "rojadirectatv.city",
            "rojadirectaya.com",
            "rojadirectv.co",
            "pelotas.pro",
            "futbol-libre.app",
            "vivogoal.space"
        )
    }
}
