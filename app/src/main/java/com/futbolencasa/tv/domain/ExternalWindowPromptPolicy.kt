package com.futbolencasa.tv.domain

data class ExternalAttemptState(
    val lastSiteRoot: String? = null,
    val lastAttemptMs: Long = 0L
)

data class PendingExternalLinkCandidate(
    val targetUrl: String,
    val rootMirrorUrl: String,
    val host: String
)

data class ExternalAttemptOutcome(
    val nextState: ExternalAttemptState,
    val promptCandidate: PendingExternalLinkCandidate?
)

object ExternalWindowPromptPolicy {

    const val DOUBLE_CLICK_WINDOW_MS = 12_000L

    fun onBlockedExternalAttempt(
        state: ExternalAttemptState,
        targetUrl: String?,
        nowMs: Long,
        dismissedHosts: Set<String>
    ): ExternalAttemptOutcome {
        val rootMirrorUrl = MirrorRedirectPolicy.toRootMirrorUrl(targetUrl)
            ?: return ExternalAttemptOutcome(ExternalAttemptState(), null)
        val host = UrlValidator.extractHost(rootMirrorUrl)
            ?: return ExternalAttemptOutcome(ExternalAttemptState(), null)
        val siteRoot = UrlValidator.extractSiteRoot(rootMirrorUrl)
            ?: return ExternalAttemptOutcome(ExternalAttemptState(), null)

        val normalizedDismissed = dismissedHosts.mapNotNullTo(HashSet()) {
            AdBlocklist.normalizeDomain(it)
        }
        if (AdBlocklist.matchesHost(host, normalizedDismissed)) {
            return ExternalAttemptOutcome(ExternalAttemptState(), null)
        }

        val elapsed = nowMs - state.lastAttemptMs
        val isRepeatedAttempt = state.lastSiteRoot == siteRoot &&
            elapsed >= 0L &&
            elapsed <= DOUBLE_CLICK_WINDOW_MS

        if (isRepeatedAttempt) {
            return ExternalAttemptOutcome(
                nextState = ExternalAttemptState(),
                promptCandidate = PendingExternalLinkCandidate(
                    targetUrl = targetUrl!!,
                    rootMirrorUrl = rootMirrorUrl,
                    host = host
                )
            )
        }

        return ExternalAttemptOutcome(
            nextState = ExternalAttemptState(
                lastSiteRoot = siteRoot,
                lastAttemptMs = nowMs
            ),
            promptCandidate = null
        )
    }
}
