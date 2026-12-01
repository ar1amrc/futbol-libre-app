package com.futbolencasa.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopUserAgentTest {

    @Test
    fun convertsFireTvWebViewUserAgentToDesktopPreservingChromiumVersion() {
        val fireTvUa = "Mozilla/5.0 (Linux; Android 11; AFTKA Build/RS8149; wv) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/120.0.6099.230 Mobile Safari/537.36"

        val desktopUa = DesktopUserAgent.toDesktop(fireTvUa)

        assertTrue(desktopUa.contains("(X11; Linux x86_64)"))
        assertTrue(desktopUa.contains("Chrome/120.0.6099.230"))
        assertFalse(desktopUa.contains("Android"))
        assertFalse(desktopUa.contains("wv"))
        assertFalse(desktopUa.contains("Mobile"))
        assertFalse(desktopUa.contains("Version/4.0"))
        assertFalse(desktopUa.contains("  "))
    }

    @Test
    fun returnsFallbackWhenUserAgentIsBlankNullOrInvalid() {
        assertEquals(DesktopUserAgent.FALLBACK_DESKTOP_USER_AGENT, DesktopUserAgent.toDesktop(null))
        assertEquals(DesktopUserAgent.FALLBACK_DESKTOP_USER_AGENT, DesktopUserAgent.toDesktop(""))
        assertEquals(DesktopUserAgent.FALLBACK_DESKTOP_USER_AGENT, DesktopUserAgent.toDesktop("   "))
        assertEquals(DesktopUserAgent.FALLBACK_DESKTOP_USER_AGENT, DesktopUserAgent.toDesktop("CustomAgent/1.0"))
    }

    @Test
    fun preservesDesktopUserAgentWithoutDuplicateSpaces() {
        val alreadyDesktop = "Mozilla/5.0 (X11; Linux x86_64)  AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0   Safari/537.36"
        val result = DesktopUserAgent.toDesktop(alreadyDesktop)

        assertEquals(
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
            result
        )
    }

    @Test
    fun convertsGoogleTvShieldXiaomiAndAospTvBoxUserAgentsWithoutWvToken() {
        val tvAgents = listOf(
            "Mozilla/5.0 (Linux; Android 12; Chromecast Build/STTE.240615.007; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/128.0.6613.88 Safari/537.36",
            "Mozilla/5.0 (Linux; Android 11; SHIELD Android TV Build/RQ1A.210105.003; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/125.0.0.0 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 10; MIBOX4 Build/PI; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/119.0.0.0 Safari/537.36",
            "Mozilla/5.0 (Linux; Android 13; TV BOX wv) AppleWebKit/537.36 (KHTML, like Gecko) wv Chrome/130.0.0.0 Safari/537.36"
        )

        tvAgents.forEach { ua ->
            val desktop = DesktopUserAgent.toDesktop(ua)
            assertTrue(desktop.contains("(X11; Linux x86_64)"))
            assertFalse(desktop.contains("Android"))
            assertFalse(desktop.contains("wv"))
            assertFalse(desktop.contains("Mobile"))
            assertFalse(desktop.contains("Version/"))
            assertFalse(desktop.contains("  "))
        }
    }
}
