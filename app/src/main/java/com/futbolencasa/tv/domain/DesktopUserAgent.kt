package com.futbolencasa.tv.domain

object DesktopUserAgent {

    const val FALLBACK_DESKTOP_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private val ANDROID_PLATFORM_REGEX = Regex("\\([^)]*Android[^)]*\\)")
    private val VERSION_TOKEN_REGEX = Regex("\\bVersion/\\d+(?:\\.\\d+)*\\b")
    private val WV_TOKEN_REGEX = Regex("\\bwv\\b")
    private val MOBILE_TOKEN_REGEX = Regex("\\bMobile\\b")
    private val MULTI_SPACE_REGEX = Regex("\\s{2,}")

    fun toDesktop(defaultUa: String?): String {
        if (defaultUa.isNullOrBlank() || !defaultUa.contains("Mozilla/")) {
            return FALLBACK_DESKTOP_USER_AGENT
        }
        return defaultUa
            .replace(ANDROID_PLATFORM_REGEX, "(X11; Linux x86_64)")
            .replace(VERSION_TOKEN_REGEX, "")
            .replace(WV_TOKEN_REGEX, "")
            .replace(MOBILE_TOKEN_REGEX, "")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }
}
