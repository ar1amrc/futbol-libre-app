package com.futbolencasa.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlValidatorTest {

    @Test
    fun allowsDefaultHomeUrlAndValidHttpsUrls() {
        assertEquals("https://futbol-libre.cam/", UrlValidator.DEFAULT_HOME_URL)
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

    @Test
    fun extractsSiteRootHandlingWwwSubdomainsCompoundSuffixesAndIpv4() {
        assertEquals("futbol-libre.cam", UrlValidator.extractSiteRoot("https://futbol-libre.cam/partido"))
        assertEquals("pirlotvlive.click", UrlValidator.extractSiteRoot("https://www.pirlotvlive.click/"))
        assertEquals("futbol-libre.cam", UrlValidator.extractSiteRoot("https://embed.cdn.futbol-libre.cam/watch"))
        assertEquals("librefutbol.com.es", UrlValidator.extractSiteRoot("https://www.librefutbol.com.es/en-vivo"))
        assertEquals("librefutbol.com.es", UrlValidator.extractSiteRootFromHost("TV.LibreFutbol.com.es"))
        assertEquals("1.2.3.4", UrlValidator.extractSiteRootFromHost("1.2.3.4"))

        assertNull(UrlValidator.extractSiteRootFromHost("com.es"))
        assertNull(UrlValidator.extractSiteRootFromHost("localhost"))
        assertNull(UrlValidator.extractSiteRoot("http://futbol-libre.cam/"))
        assertNull(UrlValidator.extractSiteRoot("about:blank"))
        assertNull(UrlValidator.extractSiteRoot(null))
    }

    @Test
    fun isSameSiteMatchesSameRootAndRejectsExternalOrCompoundSuffixLookalikes() {
        assertTrue(
            UrlValidator.isSameSite(
                "https://pirlotvlive.click/canal/1",
                "https://www.pirlotvlive.click/"
            )
        )
        assertTrue(
            UrlValidator.isSameSite(
                "https://embed.futbol-libre.cam/player",
                "https://futbol-libre.cam/"
            )
        )
        assertTrue(
            UrlValidator.isSameSite(
                "https://tv.librefutbol.com.es/live",
                "https://www.librefutbol.com.es/"
            )
        )

        assertFalse(UrlValidator.isSameSite("https://evil.com.es/", "https://librefutbol.com.es/"))
        assertFalse(UrlValidator.isSameSite("https://com.es/", "https://librefutbol.com.es/"))
        assertFalse(UrlValidator.isSameSite("https://evilfutbol-libre.cam/", "https://futbol-libre.cam/"))
        assertFalse(UrlValidator.isSameSite("https://futbol-libre.cam.evil.com/", "https://futbol-libre.cam/"))
        assertFalse(UrlValidator.isSameSite("https://bet365.com/", "https://futbol-libre.cam/"))
        assertFalse(UrlValidator.isSameSite("http://futbol-libre.cam/", "https://futbol-libre.cam/"))
        assertFalse(UrlValidator.isSameSite("about:blank", "https://futbol-libre.cam/"))
        assertFalse(UrlValidator.isSameSite("https://9.9.3.4/", "https://1.2.3.4/"))
    }
}
