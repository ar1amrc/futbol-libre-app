package com.futbolencasa.tv.domain

import java.net.URI
import java.util.Locale

object UrlValidator {

    const val DEFAULT_HOME_URL = "https://futbol-libre.cam/"

    private val COMPOUND_PUBLIC_SUFFIXES: Set<String> = setOf(
        "com.es", "nom.es", "org.es", "gob.es", "edu.es",
        "co.uk", "org.uk", "ac.uk",
        "com.ar", "com.mx", "com.co", "com.pe", "com.br", "com.uy", "com.cl", "com.ec", "com.ve", "com.py", "com.bo",
        "com.au", "net.au", "org.au", "co.nz",
        "com.tr", "com.ua", "co.jp", "co.in", "com.cn", "com.tw", "com.hk", "com.sg"
    )

    fun isAllowedHttpsUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank() || rawUrl.any { it.isWhitespace() }) {
            return false
        }
        return try {
            val uri = URI(rawUrl)
            val scheme = uri.scheme
            val host = uri.host
            scheme != null &&
                scheme.equals("https", ignoreCase = true) &&
                !host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun normalizeUserInputUrl(rawInput: String?): String? {
        val trimmed = rawInput?.trim() ?: return null
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) {
            return null
        }

        val candidate = if (trimmed.contains("://")) {
            if (!trimmed.startsWith("https://", ignoreCase = true)) {
                return null
            }
            "https://" + trimmed.substring(8)
        } else {
            if (trimmed.startsWith("/")) {
                return null
            }
            val firstSep = trimmed.indexOfAny(charArrayOf('/', '?', '#'))
            val authority = if (firstSep >= 0) trimmed.substring(0, firstSep) else trimmed
            val colonIdx = authority.indexOf(':')
            if (colonIdx >= 0) {
                val portStr = authority.substring(colonIdx + 1)
                val port = portStr.toIntOrNull()
                if (port == null || port !in 1..65535) {
                    return null
                }
            }
            "https://$trimmed"
        }

        return try {
            val uri = URI(candidate)
            if (uri.scheme?.equals("https", ignoreCase = true) != true) {
                return null
            }
            if (uri.userInfo != null) {
                return null
            }
            val host = uri.host?.lowercase(Locale.ROOT) ?: return null
            if (host.isBlank() ||
                !host.contains('.') ||
                host.startsWith('.') ||
                host.endsWith('.') ||
                host.contains("..")
            ) {
                return null
            }
            val port = uri.port
            if (port != -1 && port !in 1..65535) {
                return null
            }
            val portPart = if (port != -1) ":$port" else ""
            val pathPart = uri.rawPath.orEmpty()
            val queryPart = uri.rawQuery?.let { "?$it" }.orEmpty()
            val fragmentPart = uri.rawFragment?.let { "#$it" }.orEmpty()
            val normalized = "https://$host$portPart$pathPart$queryPart$fragmentPart"
            if (isAllowedHttpsUrl(normalized)) normalized else null
        } catch (_: Exception) {
            null
        }
    }

    fun canonicalKey(rawUrl: String?): String? {
        val normalized = normalizeUserInputUrl(rawUrl) ?: return null
        return try {
            val uri = URI(normalized)
            val host = uri.host?.lowercase(Locale.ROOT) ?: return null
            val port = uri.port
            val portPart = if (port != -1 && port != 443) ":$port" else ""
            val rawPath = uri.rawPath.orEmpty()
            val pathPart = if (rawPath == "/") "" else rawPath
            val queryPart = uri.rawQuery?.let { "?$it" }.orEmpty()
            val fragmentPart = uri.rawFragment?.let { "#$it" }.orEmpty()
            "https://$host$portPart$pathPart$queryPart$fragmentPart"
        } catch (_: Exception) {
            null
        }
    }

    fun extractHost(rawUrl: String?): String? {
        if (rawUrl.isNullOrBlank() || rawUrl.any { it.isWhitespace() }) {
            return null
        }
        return try {
            URI(rawUrl).host?.takeIf { it.isNotBlank() }?.lowercase(Locale.ROOT)
        } catch (_: Exception) {
            null
        }
    }

    fun extractSiteRoot(rawUrl: String?): String? {
        if (!isAllowedHttpsUrl(rawUrl)) {
            return null
        }
        return extractSiteRootFromHost(extractHost(rawUrl))
    }

    fun extractSiteRootFromHost(host: String?): String? {
        val cleaned = host?.trim()?.trim('.')?.lowercase(Locale.ROOT) ?: return null
        if (cleaned.isEmpty() || cleaned.any { it.isWhitespace() } || cleaned.contains("..")) {
            return null
        }
        val labels = cleaned.split('.')
        if (labels.size < 2 || labels.any { it.isEmpty() }) {
            return null
        }
        if (labels.size == 4 && labels.all { label -> label.all { it.isDigit() } }) {
            return cleaned
        }
        val lastTwo = "${labels[labels.size - 2]}.${labels[labels.size - 1]}"
        if (lastTwo in COMPOUND_PUBLIC_SUFFIXES) {
            if (labels.size < 3) {
                return null
            }
            return "${labels[labels.size - 3]}.$lastTwo"
        }
        return lastTwo
    }

    fun isSameSite(urlA: String?, urlB: String?): Boolean {
        val rootA = extractSiteRoot(urlA) ?: return false
        val rootB = extractSiteRoot(urlB) ?: return false
        return rootA == rootB
    }

    fun isBlockedNavigationUrl(rawUrl: String?): Boolean = !isAllowedHttpsUrl(rawUrl)

    fun isHttpErrorStatus(statusCode: Int): Boolean = statusCode >= 400
}
