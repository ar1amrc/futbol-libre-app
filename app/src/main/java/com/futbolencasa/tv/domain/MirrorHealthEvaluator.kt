package com.futbolencasa.tv.domain

enum class MirrorProbeStatus {
    ALIVE,
    REDIRECTED,
    DEAD,
    TIMEOUT_OR_BLOCKED
}

data class MirrorProbeOutcome(
    val mirrorUrl: String,
    val isBuiltIn: Boolean,
    val status: MirrorProbeStatus,
    val redirectedToUrl: String? = null,
    val httpStatus: Int? = null
)

data class MirrorHealthPlan(
    val totalChecked: Int,
    val aliveCount: Int,
    val deadCount: Int,
    val timeoutCount: Int,
    val urlsToHideBuiltIn: List<String>,
    val customUrlsToRemove: List<String>,
    val discoveredUrlsToAdd: List<String>,
    val skippedHidingDueToWarpOff: Boolean
)

object MirrorHealthEvaluator {

    private val ALIVE_ANTI_BOT_CODES: Set<Int> = setOf(403, 405, 429)

    fun classifyHttpStatus(statusCode: Int): MirrorProbeStatus = when {
        statusCode in 200..299 -> MirrorProbeStatus.ALIVE
        statusCode in ALIVE_ANTI_BOT_CODES -> MirrorProbeStatus.ALIVE
        else -> MirrorProbeStatus.DEAD
    }

    fun sanitizeDiscoveredRedirect(
        originUrl: String,
        finalUrl: String?,
        existingCatalogUrls: List<String>,
        existingAllowedHosts: Set<String>,
        adBlocklist: AdBlocklist
    ): String? {
        val candidateRoot = MirrorRedirectPolicy.toRootMirrorUrl(finalUrl) ?: return null
        val candidateHost = UrlValidator.extractHost(candidateRoot) ?: return null

        if (UrlValidator.isSameSite(originUrl, candidateRoot)) {
            return null
        }
        if (adBlocklist.isBlocked(candidateHost)) {
            return null
        }
        if (RequestFilter.isKnownAdUrlPattern(finalUrl) || RequestFilter.isKnownAdUrlPattern(candidateRoot)) {
            return null
        }

        val candidateKey = UrlValidator.canonicalKey(candidateRoot) ?: return null
        val existingKeys = existingCatalogUrls.mapNotNullTo(HashSet()) { UrlValidator.canonicalKey(it) }
        if (candidateKey in existingKeys) {
            return null
        }
        val normalizedAllowed = existingAllowedHosts.mapNotNullTo(HashSet()) {
            AdBlocklist.normalizeDomain(it)
        }
        if (AdBlocklist.matchesHost(candidateHost, normalizedAllowed)) {
            return null
        }
        return candidateRoot
    }

    fun evaluate(
        outcomes: List<MirrorProbeOutcome>,
        isWarpConnected: Boolean,
        existingCatalogUrls: List<String>,
        existingAllowedHosts: Set<String>,
        adBlocklist: AdBlocklist
    ): MirrorHealthPlan {
        if (outcomes.isEmpty()) {
            return MirrorHealthPlan(
                totalChecked = 0,
                aliveCount = 0,
                deadCount = 0,
                timeoutCount = 0,
                urlsToHideBuiltIn = emptyList(),
                customUrlsToRemove = emptyList(),
                discoveredUrlsToAdd = emptyList(),
                skippedHidingDueToWarpOff = false
            )
        }

        val aliveCount = outcomes.count {
            it.status == MirrorProbeStatus.ALIVE || it.status == MirrorProbeStatus.REDIRECTED
        }
        val deadCount = outcomes.count { it.status == MirrorProbeStatus.DEAD }
        val timeoutCount = outcomes.count { it.status == MirrorProbeStatus.TIMEOUT_OR_BLOCKED }

        val discoveredUrls = mutableListOf<String>()
        val seenCatalogUrls = existingCatalogUrls.toMutableList()
        val seenAllowedHosts = existingAllowedHosts.toMutableSet()
        outcomes.forEach { outcome ->
            if (outcome.status == MirrorProbeStatus.REDIRECTED) {
                val clean = sanitizeDiscoveredRedirect(
                    originUrl = outcome.mirrorUrl,
                    finalUrl = outcome.redirectedToUrl,
                    existingCatalogUrls = seenCatalogUrls,
                    existingAllowedHosts = seenAllowedHosts,
                    adBlocklist = adBlocklist
                )
                if (clean != null) {
                    discoveredUrls.add(clean)
                    seenCatalogUrls.add(clean)
                    UrlValidator.extractHost(clean)?.let { host ->
                        seenAllowedHosts.add(host)
                    }
                }
            }
        }

        val totalFailures = deadCount + timeoutCount
        val majorityFailedWithoutWarp = !isWarpConnected && totalFailures * 2 > outcomes.size
        val skippedHidingDueToWarpOff = !isWarpConnected && (timeoutCount > 0 || majorityFailedWithoutWarp)

        val urlsToHideBuiltIn = mutableListOf<String>()
        val customUrlsToRemove = mutableListOf<String>()
        if (!majorityFailedWithoutWarp) {
            outcomes.forEach { outcome ->
                val shouldHide = when (outcome.status) {
                    MirrorProbeStatus.DEAD -> true
                    MirrorProbeStatus.TIMEOUT_OR_BLOCKED -> isWarpConnected
                    MirrorProbeStatus.ALIVE, MirrorProbeStatus.REDIRECTED -> false
                }
                if (shouldHide) {
                    if (outcome.isBuiltIn) {
                        urlsToHideBuiltIn.add(outcome.mirrorUrl)
                    } else {
                        customUrlsToRemove.add(outcome.mirrorUrl)
                    }
                }
            }
        }

        // Salvaguarda: nunca dejar el catálogo vacío.
        val remainingCount = outcomes.size - urlsToHideBuiltIn.size - customUrlsToRemove.size + discoveredUrls.size
        if (remainingCount <= 0) {
            if (urlsToHideBuiltIn.isNotEmpty()) {
                urlsToHideBuiltIn.removeAt(0)
            } else if (customUrlsToRemove.isNotEmpty()) {
                customUrlsToRemove.removeAt(0)
            }
        }

        return MirrorHealthPlan(
            totalChecked = outcomes.size,
            aliveCount = aliveCount,
            deadCount = deadCount,
            timeoutCount = timeoutCount,
            urlsToHideBuiltIn = urlsToHideBuiltIn,
            customUrlsToRemove = customUrlsToRemove,
            discoveredUrlsToAdd = discoveredUrls,
            skippedHidingDueToWarpOff = skippedHidingDueToWarpOff
        )
    }
}
