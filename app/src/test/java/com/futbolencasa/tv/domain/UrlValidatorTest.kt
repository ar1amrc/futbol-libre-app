package com.futbolencasa.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlValidatorTest {

    @Test
    fun allowsDefaultHomeUrlAndValidHttpsUrls() {
        assertTrue(UrlValidator.isAllowedHttpsUrl(UrlValidator.DEFAULT_HOME_URL))
        assertTrue(UrlValidator.isAllowedHttpsUrl("HTTPS://FutbolVivo.tv/partidos?dia=hoy#vivo"))
    }

    @Test
    fun blocksInsecureSchemesMalformedAndBlankUrls() {
        val blocked = listOf(
            null,
            "",
            "   ",
            "http://futbol-libre.app/futbollibre",
            "intent://scan/#Intent;scheme=zxing;end",
            "market://details?id=com.example",
            "file:///android_asset/index.html",
            "javascript:alert(1)",
            "data:text/html,<h1>hola</h1>",
            "about:blank",
            "https:///sin-host",
            "https://futbol-libre.app/con espacios"
        )
        blocked.forEach { url ->
            assertFalse("Debe bloquear: $url", UrlValidator.isAllowedHttpsUrl(url))
            assertTrue("isBlockedNavigationUrl debe ser true para: $url", UrlValidator.isBlockedNavigationUrl(url))
        }
    }

    @Test
    fun extractsLowercaseHostOrNullWhenInvalid() {
        assertEquals("futbol-libre.app", UrlValidator.extractHost("https://Futbol-Libre.App/futbollibre"))
        assertEquals("futbolvivo.tv", UrlValidator.extractHost("https://futbolvivo.tv/"))
        assertNull(UrlValidator.extractHost(null))
        assertNull(UrlValidator.extractHost(""))
        assertNull(UrlValidator.extractHost("https:///path"))
        assertNull(UrlValidator.extractHost("javascript:void(0)"))
        assertNull(UrlValidator.extractHost("https://bad host/path"))
    }

    @Test
    fun detectsHttpErrorStatusesStartingAt400() {
        assertFalse(UrlValidator.isHttpErrorStatus(200))
        assertFalse(UrlValidator.isHttpErrorStatus(399))
        assertTrue(UrlValidator.isHttpErrorStatus(400))
        assertTrue(UrlValidator.isHttpErrorStatus(404))
        assertTrue(UrlValidator.isHttpErrorStatus(500))
    }

    @Test
    fun normalizesUserInputUrlsWithAndWithoutHttpsPrefix() {
        assertEquals("https://futbolvivo.tv/", UrlValidator.normalizeUserInputUrl("  FutbolVivo.TV/  "))
        assertEquals("https://ejemplo.com/agenda", UrlValidator.normalizeUserInputUrl("ejemplo.com/agenda"))
        assertEquals(
            "https://sub.ejemplo.com:8443/live?id=1#top",
            UrlValidator.normalizeUserInputUrl("HTTPS://Sub.Ejemplo.COM:8443/live?id=1#top")
        )
        assertEquals("https://ejemplo.com:8443/live", UrlValidator.normalizeUserInputUrl("ejemplo.com:8443/live"))
    }

    @Test
    fun rejectsInvalidOrInsecureUserInputUrls() {
        val rejected = listOf(
            null,
            "",
            "   ",
            "http://futbolvivo.tv",
            "ftp://ejemplo.com",
            "javascript:alert(1)",
            "data:text/html,hi",
            "file:///etc/hosts",
            "intent://scan",
            "about:blank",
            "hola",
            "https://user@ejemplo.com",
            "https://con espacios.com",
            "/ruta-relativa"
        )
        rejected.forEach { input ->
            assertNull("Debe rechazar entrada: $input", UrlValidator.normalizeUserInputUrl(input))
        }
    }

    @Test
    fun canonicalKeyNormalizesCaseAndRootTrailingSlash() {
        assertEquals(
            UrlValidator.canonicalKey("https://FutbolVivo.TV/"),
            UrlValidator.canonicalKey("futbolvivo.tv")
        )
        val mainKey = UrlValidator.canonicalKey("https://futbol-libre.app/futbollibre")
        val otherKey = UrlValidator.canonicalKey("https://futbol-libre.app/otro")
        assertTrue(mainKey != null && otherKey != null && mainKey != otherKey)
    }
}
