package com.futbolencasa.tv.domain

import com.futbolencasa.tv.domain.model.Mirror

enum class MirrorValidationError {
    EMPTY,
    INVALID_OR_INSECURE,
    DUPLICATE,
    PROTECTED_BUILT_IN,
    NOT_FOUND
}

sealed class MirrorMutationResult {
    data class Success(
        val customUrls: List<String>,
        val updatedActiveUrl: String?,
        val savedMirror: Mirror?
    ) : MirrorMutationResult()

    data class Failure(val error: MirrorValidationError) : MirrorMutationResult()
}

object MirrorSelector {

    val BUILT_IN_MIRRORS: List<Mirror> = listOf(
        Mirror(
            url = UrlValidator.DEFAULT_HOME_URL,
            label = "Principal",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://tarjetaroja.pics/",
            label = "Alternativa 1",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://tarjetaroja.loan/",
            label = "Alternativa 2",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://futbolalvivo.com/",
            label = "Alternativa 3",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://futbollibregd.net/",
            label = "Alternativa 4",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://futbollibre.ws/",
            label = "Alternativa 5",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://librefutbol.com.es/",
            label = "Alternativa 6",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://tarjetarojaonline.club/",
            label = "Alternativa 7",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://tarjetaroja.blog/",
            label = "Alternativa 8",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://pirlotv.la/home.php",
            label = "Alternativa 9",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://pirlotvonline.co/",
            label = "Alternativa 10",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://pirlotvonine.net/",
            label = "Alternativa 11",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://www.pirlotvlive.click/",
            label = "Alternativa 12",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://www.pirlotvweb.online/",
            label = "Alternativa 13",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://rojadirectaenvivotv.uno/",
            label = "Alternativa 14",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://rojadirectatv.direct/",
            label = "Alternativa 15",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://www.rojadirectatv.city/",
            label = "Alternativa 16",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://www.rojadirectatvlive.click/",
            label = "Alternativa 17",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://rojadirectaya.com/",
            label = "Alternativa 18",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://www.rojadirectv.co/",
            label = "Alternativa 19",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://www.rojadirectv.sbs/",
            label = "Alternativa 20",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://pelotas.pro/",
            label = "Alternativa 21",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://pelotalibretv.my/",
            label = "Alternativa 22",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://vivogoal.space/",
            label = "Alternativa 23",
            isBuiltIn = true
        ),
        Mirror(
            url = "https://vivogol.space/",
            label = "Alternativa 24",
            isBuiltIn = true
        )
    )

    private val builtInKeys: Set<String> =
        BUILT_IN_MIRRORS.mapNotNullTo(HashSet()) { UrlValidator.canonicalKey(it.url) }

    fun parseStoredCustomUrls(
        serialized: String?,
        baseMirrors: List<Mirror> = BUILT_IN_MIRRORS
    ): List<String> {
        if (serialized.isNullOrBlank()) {
            return emptyList()
        }
        val seenKeys = keysFor(baseMirrors).toMutableSet()
        val result = mutableListOf<String>()
        serialized.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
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

    fun serializeCustomUrls(urls: List<String>): String = urls.joinToString("\n")

    fun buildCatalog(
        rawCustomUrls: List<String>,
        baseMirrors: List<Mirror> = BUILT_IN_MIRRORS
    ): List<Mirror> {
        val effectiveBase = baseMirrors.ifEmpty { BUILT_IN_MIRRORS }
        val catalog = effectiveBase.toMutableList()
        val seenKeys = keysFor(effectiveBase).toMutableSet()
        rawCustomUrls.forEach { rawUrl ->
            val normalized = UrlValidator.normalizeUserInputUrl(rawUrl) ?: return@forEach
            val key = UrlValidator.canonicalKey(normalized) ?: return@forEach
            if (seenKeys.add(key)) {
                catalog.add(toCustomMirror(normalized))
            }
        }
        return catalog
    }

    fun resolveActiveMirror(mirrors: List<Mirror>, savedActiveUrl: String?): Mirror {
        val fallback = mirrors.firstOrNull() ?: BUILT_IN_MIRRORS.first()
        val targetKey = UrlValidator.canonicalKey(savedActiveUrl) ?: return fallback
        return mirrors.firstOrNull { UrlValidator.canonicalKey(it.url) == targetKey } ?: fallback
    }

    fun next(mirrors: List<Mirror>, currentUrl: String?): Mirror {
        if (mirrors.isEmpty()) {
            return BUILT_IN_MIRRORS.first()
        }
        val targetKey = UrlValidator.canonicalKey(currentUrl)
        val currentIndex = if (targetKey == null) {
            -1
        } else {
            mirrors.indexOfFirst { UrlValidator.canonicalKey(it.url) == targetKey }
        }
        return if (currentIndex < 0) {
            mirrors.first()
        } else {
            mirrors[(currentIndex + 1) % mirrors.size]
        }
    }

    fun allowedHosts(mirrors: List<Mirror>): Set<String> =
        mirrors.mapNotNullTo(LinkedHashSet()) { mirror ->
            val host = UrlValidator.extractHost(mirror.url) ?: return@mapNotNullTo null
            normalizeAllowedHost(host)
        }

    private fun normalizeAllowedHost(host: String): String {
        val withoutWww = host.removePrefix("www.")
        return if (host.startsWith("www.") && withoutWww.contains('.')) withoutWww else host
    }

    fun addCustomMirror(
        rawCustomUrls: List<String>,
        rawInput: String?,
        baseMirrors: List<Mirror> = BUILT_IN_MIRRORS
    ): MirrorMutationResult {
        if (rawInput.isNullOrBlank()) {
            return MirrorMutationResult.Failure(MirrorValidationError.EMPTY)
        }
        val normalized = UrlValidator.normalizeUserInputUrl(rawInput)
            ?: return MirrorMutationResult.Failure(MirrorValidationError.INVALID_OR_INSECURE)
        val newKey = UrlValidator.canonicalKey(normalized)
            ?: return MirrorMutationResult.Failure(MirrorValidationError.INVALID_OR_INSECURE)

        val catalog = buildCatalog(rawCustomUrls, baseMirrors)
        if (catalog.any { UrlValidator.canonicalKey(it.url) == newKey }) {
            return MirrorMutationResult.Failure(MirrorValidationError.DUPLICATE)
        }

        val updatedCustomUrls = catalog.filter { !it.isBuiltIn }.map { it.url } + normalized
        return MirrorMutationResult.Success(
            customUrls = updatedCustomUrls,
            updatedActiveUrl = null,
            savedMirror = toCustomMirror(normalized)
        )
    }

    fun editCustomMirror(
        rawCustomUrls: List<String>,
        currentActiveUrl: String?,
        originalUrl: String,
        rawNewInput: String?,
        baseMirrors: List<Mirror> = BUILT_IN_MIRRORS
    ): MirrorMutationResult {
        val effectiveBaseKeys = keysFor(baseMirrors.ifEmpty { BUILT_IN_MIRRORS })
        val originalKey = UrlValidator.canonicalKey(originalUrl)
        if (originalKey != null && originalKey in effectiveBaseKeys) {
            return MirrorMutationResult.Failure(MirrorValidationError.PROTECTED_BUILT_IN)
        }

        val customList = cleanCustomList(rawCustomUrls, baseMirrors).toMutableList()
        val targetIndex = if (originalKey == null) {
            -1
        } else {
            customList.indexOfFirst { UrlValidator.canonicalKey(it) == originalKey }
        }
        if (targetIndex < 0) {
            return MirrorMutationResult.Failure(MirrorValidationError.NOT_FOUND)
        }

        if (rawNewInput.isNullOrBlank()) {
            return MirrorMutationResult.Failure(MirrorValidationError.EMPTY)
        }
        val normalized = UrlValidator.normalizeUserInputUrl(rawNewInput)
            ?: return MirrorMutationResult.Failure(MirrorValidationError.INVALID_OR_INSECURE)
        val newKey = UrlValidator.canonicalKey(normalized)
            ?: return MirrorMutationResult.Failure(MirrorValidationError.INVALID_OR_INSECURE)

        if (newKey in effectiveBaseKeys) {
            return MirrorMutationResult.Failure(MirrorValidationError.DUPLICATE)
        }
        val collidesWithOtherCustom = customList.withIndex().any { (index, url) ->
            index != targetIndex && UrlValidator.canonicalKey(url) == newKey
        }
        if (collidesWithOtherCustom) {
            return MirrorMutationResult.Failure(MirrorValidationError.DUPLICATE)
        }

        customList[targetIndex] = normalized
        val activeKey = UrlValidator.canonicalKey(currentActiveUrl)
        val updatedActiveUrl = if (activeKey != null && activeKey == originalKey) {
            normalized
        } else {
            null
        }
        return MirrorMutationResult.Success(
            customUrls = customList,
            updatedActiveUrl = updatedActiveUrl,
            savedMirror = toCustomMirror(normalized)
        )
    }

    fun deleteCustomMirror(
        rawCustomUrls: List<String>,
        currentActiveUrl: String?,
        targetUrl: String,
        baseMirrors: List<Mirror> = BUILT_IN_MIRRORS
    ): MirrorMutationResult {
        val effectiveBase = baseMirrors.ifEmpty { BUILT_IN_MIRRORS }
        val effectiveBaseKeys = keysFor(effectiveBase)
        val targetKey = UrlValidator.canonicalKey(targetUrl)
        if (targetKey != null && targetKey in effectiveBaseKeys) {
            return MirrorMutationResult.Failure(MirrorValidationError.PROTECTED_BUILT_IN)
        }

        val customList = cleanCustomList(rawCustomUrls, effectiveBase).toMutableList()
        val targetIndex = if (targetKey == null) {
            -1
        } else {
            customList.indexOfFirst { UrlValidator.canonicalKey(it) == targetKey }
        }
        if (targetIndex < 0) {
            return MirrorMutationResult.Failure(MirrorValidationError.NOT_FOUND)
        }

        customList.removeAt(targetIndex)
        val activeKey = UrlValidator.canonicalKey(currentActiveUrl)
        val updatedActiveUrl = if (activeKey != null && activeKey == targetKey) {
            effectiveBase.first().url
        } else {
            null
        }
        return MirrorMutationResult.Success(
            customUrls = customList,
            updatedActiveUrl = updatedActiveUrl,
            savedMirror = null
        )
    }

    private fun keysFor(mirrors: List<Mirror>): Set<String> =
        if (mirrors === BUILT_IN_MIRRORS) {
            builtInKeys
        } else {
            mirrors.mapNotNullTo(HashSet()) { UrlValidator.canonicalKey(it.url) }
        }

    private fun cleanCustomList(
        rawCustomUrls: List<String>,
        baseMirrors: List<Mirror> = BUILT_IN_MIRRORS
    ): List<String> = buildCatalog(rawCustomUrls, baseMirrors).filter { !it.isBuiltIn }.map { it.url }

    private fun toCustomMirror(normalizedUrl: String): Mirror = Mirror(
        url = normalizedUrl,
        label = UrlValidator.extractHost(normalizedUrl) ?: normalizedUrl,
        isBuiltIn = false
    )
}
