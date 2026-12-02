package com.futbolencasa.tv.domain

import java.net.URI
import java.util.Locale

data class PendingRedirectCandidate(
    val originMirrorUrl: String,
    val resolvedUrl: String,
    val resolvedHost: String
)

object MirrorRedirectPolicy {

    const val MAX_ENTRY_REDIRECT_HOPS = 3
    const val CONFIRM_MODAL_DELAY_MS = 3_000L

    fun toRootMirrorUrl(rawUrl: String?): String? {
        if (!UrlValidator.isAllowedHttpsUrl(rawUrl)) {
            return null
        }
        return try {
            val uri = URI(rawUrl)
            val host = uri.host?.takeIf { it.isNotBlank() }?.lowercase(Locale.ROOT) ?: return null
            val port = uri.port
            val portPart = if (port != -1 && port != 443) ":$port" else ""
            "https://$host$portPart/"
        } catch (_: Exception) {
            null
        }
    }

    fun shouldOfferConfirmation(
        originMirrorUrl: String?,
        finalUrl: String?,
        catalogAllowedHosts: Set<String>,
        dismissedHosts: Set<String>
    ): PendingRedirectCandidate? {
        val resolvedUrl = toRootMirrorUrl(finalUrl) ?: return null
        val resolvedHost = UrlValidator.extractHost(resolvedUrl) ?: return null
        if (!originMirrorUrl.isNullOrBlank() && UrlValidator.isSameSite(originMirrorUrl, resolvedUrl)) {
            return null
        }
        val normalizedCatalog = catalogAllowedHosts.mapNotNullTo(HashSet()) {
            AdBlocklist.normalizeDomain(it)
        }
        if (AdBlocklist.matchesHost(resolvedHost, normalizedCatalog)) {
            return null
        }
        val normalizedDismissed = dismissedHosts.mapNotNullTo(HashSet()) {
            AdBlocklist.normalizeDomain(it)
        }
        if (AdBlocklist.matchesHost(resolvedHost, normalizedDismissed)) {
            return null
        }
        return PendingRedirectCandidate(
            originMirrorUrl = originMirrorUrl.orEmpty(),
            resolvedUrl = resolvedUrl,
            resolvedHost = resolvedHost
        )
    }

    fun shouldShowModalNow(
        isFullscreenVideo: Boolean,
        isMenuOpen: Boolean,
        isErrorVisible: Boolean,
        isUpdateVisible: Boolean,
        isSettingsOpen: Boolean
    ): Boolean = !isFullscreenVideo &&
        !isMenuOpen &&
        !isErrorVisible &&
        !isUpdateVisible &&
        !isSettingsOpen
}
