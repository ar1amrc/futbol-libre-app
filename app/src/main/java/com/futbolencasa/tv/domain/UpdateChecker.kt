package com.futbolencasa.tv.domain

import com.futbolencasa.tv.domain.model.AvailableUpdate
import com.futbolencasa.tv.domain.model.GitHubRelease
import com.futbolencasa.tv.domain.model.ReleaseAsset
import com.futbolencasa.tv.domain.model.SemanticVersion
import com.futbolencasa.tv.domain.model.UpdateCheckOutcome
import java.util.Locale

object UpdateChecker {

    const val DEFAULT_REPO_WEB_URL = "https://github.com/ar1amrc/futbol-libre-app"

    val ALLOWED_GITHUB_HOSTS: Set<String> = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "raw.githubusercontent.com"
    )

    private val CHECKSUM_LINE_REGEX = Regex("^([0-9a-fA-F]{64})\\s+\\*?(.+)$")
    private val HEX_64_REGEX = Regex("^[0-9a-fA-F]{64}$")

    fun parseVersion(raw: String?): SemanticVersion? {
        val trimmed = raw?.trim() ?: return null
        if (trimmed.isEmpty()) {
            return null
        }
        val clean = if (trimmed.startsWith("v", ignoreCase = true)) {
            trimmed.substring(1)
        } else {
            trimmed
        }
        val parts = clean.split('.')
        if (parts.size != 3) {
            return null
        }
        val nums = parts.map { part ->
            if (part.isEmpty() || !part.all { it in '0'..'9' }) {
                return null
            }
            part.toIntOrNull() ?: return null
        }
        return SemanticVersion(nums[0], nums[1], nums[2])
    }

    fun isAllowedGitHubUrl(rawUrl: String?): Boolean {
        if (!UrlValidator.isAllowedHttpsUrl(rawUrl)) {
            return false
        }
        val host = UrlValidator.extractHost(rawUrl) ?: return false
        return host in ALLOWED_GITHUB_HOSTS
    }

    fun parseReleaseTagFromRedirectUrl(locationUrl: String?): String? {
        if (!isAllowedGitHubUrl(locationUrl) || UrlValidator.extractHost(locationUrl) != "github.com") {
            return null
        }
        val cleanPath = locationUrl!!.substringBefore('#').substringBefore('?')
        val marker = "/releases/tag/"
        val markerIndex = cleanPath.indexOf(marker)
        if (markerIndex < 0) {
            return null
        }
        val candidate = cleanPath.substring(markerIndex + marker.length).trimEnd('/')
        if (candidate.isEmpty() || candidate.contains('/')) {
            return null
        }
        val parsed = parseVersion(candidate) ?: return null
        return "v${parsed.asString()}"
    }

    fun buildFallbackRelease(
        tagName: String?,
        repoBaseUrl: String = DEFAULT_REPO_WEB_URL
    ): GitHubRelease? {
        val ver = parseVersion(tagName) ?: return null
        if (!isAllowedGitHubUrl(repoBaseUrl) || UrlValidator.extractHost(repoBaseUrl) != "github.com") {
            return null
        }
        val tag = "v${ver.asString()}"
        val base = repoBaseUrl.trimEnd('/')
        val apkName = "futbol-en-casa-$tag.apk"
        return GitHubRelease(
            tagName = tag,
            name = tag,
            body = "",
            isDraft = false,
            isPrerelease = false,
            assets = listOf(
                ReleaseAsset(
                    name = apkName,
                    downloadUrl = "$base/releases/download/$tag/$apkName",
                    sizeBytes = -1L
                ),
                ReleaseAsset(
                    name = "SHA256SUMS.txt",
                    downloadUrl = "$base/releases/download/$tag/SHA256SUMS.txt",
                    sizeBytes = -1L
                )
            )
        )
    }

    fun evaluateRelease(
        currentVersionRaw: String?,
        release: GitHubRelease,
        skippedVersionRaw: String?,
        isManualCheck: Boolean
    ): UpdateCheckOutcome {
        if (release.isDraft || release.isPrerelease) {
            return UpdateCheckOutcome.InvalidRelease
        }
        val currentVersion = parseVersion(currentVersionRaw) ?: return UpdateCheckOutcome.InvalidRelease
        val latestVersion = parseVersion(release.tagName) ?: return UpdateCheckOutcome.InvalidRelease

        if (latestVersion <= currentVersion) {
            return UpdateCheckOutcome.UpToDate(currentVersion, latestVersion)
        }

        if (!isManualCheck && skippedVersionRaw != null) {
            val skippedVersion = parseVersion(skippedVersionRaw)
            if (skippedVersion != null && skippedVersion >= latestVersion) {
                return UpdateCheckOutcome.Ignored(skippedVersion)
            }
        }

        val safeApks = release.assets.filter { asset ->
            asset.name.lowercase(Locale.ROOT).endsWith(".apk") &&
                isAllowedGitHubUrl(asset.downloadUrl)
        }
        if (safeApks.isEmpty()) {
            return UpdateCheckOutcome.InvalidRelease
        }

        val expectedApkName = "futbol-en-casa-v${latestVersion.asString()}.apk"
        val apkAsset = safeApks.firstOrNull { it.name.equals(expectedApkName, ignoreCase = true) }
            ?: safeApks.first()

        val checksumsAsset = release.assets.firstOrNull { asset ->
            asset.name.equals("SHA256SUMS.txt", ignoreCase = true) &&
                isAllowedGitHubUrl(asset.downloadUrl)
        }

        return UpdateCheckOutcome.UpdateAvailable(
            AvailableUpdate(
                currentVersion = currentVersion,
                newVersion = latestVersion,
                tagName = "v${latestVersion.asString()}",
                apkName = apkAsset.name,
                apkUrl = apkAsset.downloadUrl,
                apkSizeBytes = apkAsset.sizeBytes,
                checksumsUrl = checksumsAsset?.downloadUrl,
                releaseNotesSummary = summarizeNotes(release.body)
            )
        )
    }

    fun parseExpectedSha256(checksumsContent: String?, targetAssetName: String): String? {
        if (checksumsContent.isNullOrBlank() || targetAssetName.isBlank()) {
            return null
        }
        checksumsContent.lineSequence().forEach { rawLine ->
            val match = CHECKSUM_LINE_REGEX.matchEntire(rawLine.trim()) ?: return@forEach
            val hex = match.groupValues[1].lowercase(Locale.ROOT)
            val fileName = match.groupValues[2].trim().substringAfterLast('/')
            if (fileName.equals(targetAssetName, ignoreCase = true)) {
                return hex
            }
        }
        return null
    }

    fun verifySha256(expectedHex: String?, actualHex: String?): Boolean {
        if (expectedHex.isNullOrBlank() || actualHex.isNullOrBlank()) {
            return false
        }
        if (!HEX_64_REGEX.matches(expectedHex) || !HEX_64_REGEX.matches(actualHex)) {
            return false
        }
        return expectedHex.equals(actualHex, ignoreCase = true)
    }

    fun summarizeNotes(
        rawBody: String?,
        maxLines: Int = DEFAULT_MAX_NOTE_LINES,
        maxChars: Int = DEFAULT_MAX_NOTE_CHARS
    ): String {
        if (rawBody.isNullOrBlank()) {
            return ""
        }
        val cleanedLines = rawBody.lineSequence()
            .map { line ->
                line.trim()
                    .replace(Regex("^#{1,6}\\s+"), "")
                    .replace("`", "")
                    .trim()
            }
            .filter { it.isNotEmpty() }
            .toList()

        if (cleanedLines.isEmpty()) {
            return ""
        }

        val limitedLines = cleanedLines.take(maxLines)
        val joined = limitedLines.joinToString("\n")
        val truncatedByLines = cleanedLines.size > maxLines
        return when {
            joined.length > maxChars -> {
                val sliceLimit = (maxChars - 1).coerceAtLeast(1)
                joined.substring(0, sliceLimit).trimEnd() + "…"
            }
            truncatedByLines -> {
                val base = if (joined.length + 1 <= maxChars) {
                    joined
                } else {
                    joined.substring(0, (maxChars - 1).coerceAtLeast(1)).trimEnd()
                }
                "$base…"
            }
            else -> joined
        }
    }

    fun shouldShowAutoPrompt(
        isFullscreenVideo: Boolean,
        isMenuOpen: Boolean,
        @Suppress("UNUSED_PARAMETER") isErrorVisible: Boolean,
        isSettingsOpen: Boolean,
        isDismissedThisSession: Boolean
    ): Boolean = !isFullscreenVideo &&
        !isMenuOpen &&
        !isSettingsOpen &&
        !isDismissedThisSession

    private const val DEFAULT_MAX_NOTE_LINES = 7
    private const val DEFAULT_MAX_NOTE_CHARS = 380
}
