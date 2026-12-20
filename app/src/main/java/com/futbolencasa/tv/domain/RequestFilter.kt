package com.futbolencasa.tv.domain

import com.futbolencasa.tv.domain.model.FilterDecision
import java.util.Locale

class RequestFilter(
    blocklist: AdBlocklist,
    allowedMirrorHosts: Set<String> = DEFAULT_ALLOWED_MIRROR_HOSTS
) {

    @Volatile
    private var activeBlocklist: AdBlocklist = blocklist

    @Volatile
    private var normalizedAllowedMirrors: Set<String> = normalizeHosts(allowedMirrorHosts)

    @Volatile
    private var sessionAllowedHosts: Set<String> = emptySet()

    private val sessionLock = Any()

    fun updateBlocklist(newBlocklist: AdBlocklist) {
        activeBlocklist = newBlocklist
    }

    fun updateAllowedMirrorHosts(allowedMirrorHosts: Set<String>) {
        normalizedAllowedMirrors = normalizeHosts(allowedMirrorHosts)
    }

    fun allowSessionHost(host: String?) {
        val normalized = normalizeSessionHost(host) ?: return
        synchronized(sessionLock) {
            if (normalized !in sessionAllowedHosts) {
                sessionAllowedHosts = sessionAllowedHosts + normalized
            }
        }
    }

    fun revokeSessionHost(host: String?) {
        val normalized = normalizeSessionHost(host) ?: return
        synchronized(sessionLock) {
            val targetSet = setOf(normalized)
            sessionAllowedHosts = sessionAllowedHosts.filterNotTo(HashSet()) { existing ->
                existing == normalized ||
                    AdBlocklist.matchesHost(existing, targetSet) ||
                    AdBlocklist.matchesHost(normalized, setOf(existing))
            }
        }
    }

    fun clearSessionAllowedHosts() {
        synchronized(sessionLock) {
            sessionAllowedHosts = emptySet()
        }
    }

    fun decideResource(rawUrl: String?, isAdBlockEnabled: Boolean): FilterDecision {
        if (!isAdBlockEnabled) {
            return FilterDecision.ALLOW
        }
        val host = UrlValidator.extractHost(rawUrl) ?: return FilterDecision.ALLOW
        val currentBlocklist = activeBlocklist
        if (currentBlocklist.isBlocked(host)) {
            return FilterDecision.BLOCK
        }
        if (!isAllowedMirrorOrSessionHost(host) && isKnownAdUrlPattern(rawUrl)) {
            return FilterDecision.BLOCK
        }
        return FilterDecision.ALLOW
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
        if (!isAllowedMirrorOrSessionHost(host) && isKnownAdUrlPattern(rawUrl)) {
            return FilterDecision.BLOCK
        }
        if (isForMainFrame && !isAllowedMirrorOrSessionHost(host)) {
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
        if (isAdBlockEnabled && !isAllowedMirrorOrSessionHost(host) && isKnownAdUrlPattern(targetUrl)) {
            return FilterDecision.BLOCK
        }
        if (!UrlValidator.isSameSite(targetUrl, currentMainUrl) &&
            !isAllowedMirrorOrSessionHost(host)
        ) {
            return FilterDecision.BLOCK
        }
        return FilterDecision.ALLOW
    }

    fun decideMirrorEntryRedirect(
        rawUrl: String?,
        isAdBlockEnabled: Boolean,
        currentHopCount: Int
    ): FilterDecision {
        if (currentHopCount >= MirrorRedirectPolicy.MAX_ENTRY_REDIRECT_HOPS) {
            return FilterDecision.BLOCK
        }
        if (UrlValidator.isBlockedNavigationUrl(rawUrl)) {
            return FilterDecision.BLOCK
        }
        val host = UrlValidator.extractHost(rawUrl) ?: return FilterDecision.BLOCK
        if (isAdBlockEnabled &&
            (activeBlocklist.isBlocked(host) ||
                (!isAllowedMirrorOrSessionHost(host) && isKnownAdUrlPattern(rawUrl)))
        ) {
            return FilterDecision.BLOCK
        }
        return FilterDecision.ALLOW
    }

    fun isKnownAdUrlPattern(rawUrl: String?): Boolean = Companion.isKnownAdUrlPattern(rawUrl)

    fun isEligibleExternalLinkCandidate(
        rawUrl: String?,
        currentMainUrl: String?,
        isUserGesture: Boolean,
        isAdBlockEnabled: Boolean
    ): Boolean {
        if (!isUserGesture || UrlValidator.isBlockedNavigationUrl(rawUrl)) {
            return false
        }
        val host = UrlValidator.extractHost(rawUrl) ?: return false
        if (isAdBlockEnabled && (activeBlocklist.isBlocked(host) || isKnownAdUrlPattern(rawUrl))) {
            return false
        }
        if (UrlValidator.isSameSite(rawUrl, currentMainUrl)) {
            return false
        }
        return !isAllowedMirrorOrSessionHost(host)
    }

    private fun isAllowedMirrorOrSessionHost(host: String): Boolean =
        AdBlocklist.matchesHost(host, normalizedAllowedMirrors) ||
            AdBlocklist.matchesHost(host, sessionAllowedHosts)

    private fun normalizeSessionHost(host: String?): String? {
        val normalized = AdBlocklist.normalizeDomain(host) ?: return null
        val withoutWww = normalized.removePrefix("www.")
        return if (normalized.startsWith("www.") && withoutWww.contains('.')) {
            withoutWww
        } else {
            normalized
        }
    }

    private fun normalizeHosts(hosts: Set<String>): Set<String> =
        hosts.mapNotNullTo(HashSet()) { AdBlocklist.normalizeDomain(it) }

    companion object {
        private val AD_URL_SIGNATURES: List<String> = listOf(
            "sub3=invoke_layer",
            "invoke_layer",
            "/jump/next.php",
            "click?trvid=",
            "/q3yj0q0s",
            "&scrwidth=",
            "/aclib.js",
            "/script/suurl",
            "js_build=iclick",
            "/pixel/ase",
            "/ut/hb.php",
            "?uido=",
            "&uido=",
            "/invoke.js",
            "/sfp.js"
        )

        fun isKnownAdUrlPattern(rawUrl: String?): Boolean {
            val lower = rawUrl?.lowercase(Locale.ROOT) ?: return false
            return AD_URL_SIGNATURES.any { lower.contains(it) }
        }

        val DEFAULT_ALLOWED_MIRROR_HOSTS: Set<String> = setOf(
            "futbolvivo.tv",
            "tarjetaroja.pics",
            "tarjetaroja.loan",
            "futbolalvivo.com",
            "futbollibregd.net",
            "futbollibre.ws",
            "librefutbol.com.es",
            "tarjetarojaonline.club",
            "tarjetaroja.blog",
            "pirlotv.la",
            "pirlotvonline.co",
            "pirlotvonine.net",
            "pirlotvlive.click",
            "pirlotvweb.online",
            "rojadirectaenvivotv.uno",
            "rojadirectatv.direct",
            "rojadirectatv.city",
            "rojadirectatvlive.click",
            "rojadirectaya.com",
            "rojadirectv.co",
            "rojadirectv.sbs",
            "pelotas.pro",
            "pelotalibretv.my",
            "vivogoal.space",
            "vivogol.space"
        )
    }
}
