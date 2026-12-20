package com.futbolencasa.tv.domain

import com.futbolencasa.tv.domain.model.Mirror
import java.util.Locale

sealed class RemoteMirrorsValidationResult {
    data class Valid(
        val normalizedText: String,
        val urls: List<String>
    ) : RemoteMirrorsValidationResult()

    data object Invalid : RemoteMirrorsValidationResult()
}

object MirrorCatalogManager {

    const val REMOTE_MIRRORS_URL =
        "https://raw.githubusercontent.com/ar1amrc/futbol-libre-app/main/app/src/main/assets/mirrors.txt"
    const val AUTO_SYNC_INTERVAL_MS = 24L * 60L * 60L * 1000L
    const val AUTO_HEALTH_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L
    const val MAX_REMOTE_BYTES = 64 * 1024
    const val MIN_VALID_REMOTE_MIRRORS = 1

    fun shouldAutoRun(
        lastEpochMs: Long?,
        nowEpochMs: Long,
        intervalMs: Long = AUTO_SYNC_INTERVAL_MS
    ): Boolean {
        if (lastEpochMs == null || lastEpochMs <= 0L) {
            return true
        }
        if (nowEpochMs < lastEpochMs) {
            return true
        }
        return (nowEpochMs - lastEpochMs) >= intervalMs
    }

    fun parseLines(lines: Sequence<String>): List<String> {
        val seenKeys = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith('#')) {
                return@forEach
            }
            val normalized = UrlValidator.normalizeUserInputUrl(trimmed) ?: return@forEach
            val key = UrlValidator.canonicalKey(normalized) ?: return@forEach
            if (seenKeys.add(key)) {
                result.add(normalized)
            }
        }
        return result
    }

    fun validateRemoteContent(rawContent: String?): RemoteMirrorsValidationResult {
        if (rawContent.isNullOrBlank()) {
            return RemoteMirrorsValidationResult.Invalid
        }
        if (rawContent.toByteArray(Charsets.UTF_8).size > MAX_REMOTE_BYTES) {
            return RemoteMirrorsValidationResult.Invalid
        }
        val lower = rawContent.lowercase(Locale.ROOT)
        if (lower.contains("<!doctype") ||
            lower.contains("<html") ||
            lower.contains("<head") ||
            lower.contains("<body")
        ) {
            return RemoteMirrorsValidationResult.Invalid
        }

        val parsedUrls = parseLines(rawContent.lineSequence())
        if (parsedUrls.size < MIN_VALID_REMOTE_MIRRORS) {
            return RemoteMirrorsValidationResult.Invalid
        }
        return RemoteMirrorsValidationResult.Valid(
            normalizedText = serializeUrls(parsedUrls),
            urls = parsedUrls
        )
    }

    fun buildEffectiveBaseMirrors(
        builtInUrls: List<String>,
        cachedRemoteText: String?
    ): List<Mirror> {
        val remote = validateRemoteContent(cachedRemoteText)
        val urls = when {
            remote is RemoteMirrorsValidationResult.Valid -> remote.urls
            else -> parseLines(builtInUrls.asSequence())
        }
        if (urls.isEmpty()) {
            return MirrorSelector.BUILT_IN_MIRRORS
        }
        return urls.mapIndexed { index, url ->
            Mirror(
                url = url,
                label = if (index == 0) "Principal" else "Alternativa $index",
                isBuiltIn = true
            )
        }
    }

    fun buildEffectiveCatalog(
        baseMirrors: List<Mirror>,
        customUrls: List<String>,
        hiddenDeadUrls: Set<String>
    ): List<Mirror> {
        val effectiveBase = baseMirrors.ifEmpty { MirrorSelector.BUILT_IN_MIRRORS }
        val fullCatalog = MirrorSelector.buildCatalog(customUrls, effectiveBase)
        val hiddenKeys = hiddenDeadUrls.mapNotNullTo(HashSet()) { UrlValidator.canonicalKey(it) }
        val visible = if (hiddenKeys.isEmpty()) {
            fullCatalog
        } else {
            fullCatalog.filterNot { mirror ->
                val key = UrlValidator.canonicalKey(mirror.url)
                key != null && key in hiddenKeys
            }
        }
        return visible.ifEmpty {
            listOf(effectiveBase.firstOrNull() ?: MirrorSelector.BUILT_IN_MIRRORS.first())
        }
    }

    fun parseStoredUrls(serialized: String?): List<String> {
        if (serialized.isNullOrBlank()) {
            return emptyList()
        }
        return parseLines(serialized.lineSequence())
    }

    fun serializeUrls(urls: List<String>): String = parseLines(urls.asSequence()).joinToString("\n")
}
