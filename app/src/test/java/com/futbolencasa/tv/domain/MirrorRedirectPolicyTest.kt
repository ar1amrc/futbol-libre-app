package com.futbolencasa.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MirrorRedirectPolicyTest {

    @Test
    fun toRootMirrorUrlNormalizesValidHttpsUrlsAndRejectsInvalidOnes() {
        assertEquals(
            "https://futbollibrelat.net/",
            MirrorRedirectPolicy.toRootMirrorUrl("https://FutbolLibreLat.NET/es/agenda?id=1#top")
        )
        assertEquals(
            "https://futbollibrelat.net/",
            MirrorRedirectPolicy.toRootMirrorUrl("https://futbollibrelat.net:443/home")
        )
        assertEquals(
            "https://futbollibrelat.net:8443/",
            MirrorRedirectPolicy.toRootMirrorUrl("https://futbollibrelat.net:8443/home")
        )

        assertNull(MirrorRedirectPolicy.toRootMirrorUrl("http://futbollibrelat.net/"))
        assertNull(MirrorRedirectPolicy.toRootMirrorUrl("about:blank"))
        assertNull(MirrorRedirectPolicy.toRootMirrorUrl("javascript:alert(1)"))
        assertNull(MirrorRedirectPolicy.toRootMirrorUrl("   "))
        assertNull(MirrorRedirectPolicy.toRootMirrorUrl(null))
    }

    @Test
    fun shouldOfferConfirmationReturnsCandidateOnlyForNewExternalUnseenRedirect() {
        val catalogHosts = RequestFilter.DEFAULT_ALLOWED_MIRROR_HOSTS
        val dismissed = setOf("descartada.example")

        val candidate = MirrorRedirectPolicy.shouldOfferConfirmation(
            originMirrorUrl = "https://futbollibregd.net/",
            finalUrl = "https://futbollibrelat.net/home?from=gd",
            catalogAllowedHosts = catalogHosts,
            dismissedHosts = dismissed
        )
        assertEquals(
            PendingRedirectCandidate(
                originMirrorUrl = "https://futbollibregd.net/",
                resolvedUrl = "https://futbollibrelat.net/",
                resolvedHost = "futbollibrelat.net"
            ),
            candidate
        )

        // Redirección dentro del mismo sitio (p. ej. apex -> www): no mostrar modal.
        assertNull(
            MirrorRedirectPolicy.shouldOfferConfirmation(
                originMirrorUrl = "https://pirlotv.la/home.php",
                finalUrl = "https://www.pirlotv.la/agenda",
                catalogAllowedHosts = catalogHosts,
                dismissedHosts = dismissed
            )
        )

        // Redirección hacia otro espejo ya conocido del catálogo: no mostrar modal.
        assertNull(
            MirrorRedirectPolicy.shouldOfferConfirmation(
                originMirrorUrl = "https://futbollibregd.net/",
                finalUrl = "https://www.futbol-libre.cam/partidos",
                catalogAllowedHosts = catalogHosts,
                dismissedHosts = dismissed
            )
        )

        // Host ya descartado o gestionado en esta sesión: no volver a preguntar.
        assertNull(
            MirrorRedirectPolicy.shouldOfferConfirmation(
                originMirrorUrl = "https://futbollibregd.net/",
                finalUrl = "https://sub.descartada.example/vivo",
                catalogAllowedHosts = catalogHosts,
                dismissedHosts = dismissed
            )
        )

        // URL inválida o no HTTPS.
        assertNull(
            MirrorRedirectPolicy.shouldOfferConfirmation(
                originMirrorUrl = "https://futbollibregd.net/",
                finalUrl = "http://futbollibrelat.net/",
                catalogAllowedHosts = catalogHosts,
                dismissedHosts = dismissed
            )
        )
    }

    @Test
    fun shouldShowModalNowRequiresAllBlockingOverlaysAndFullscreenToBeInactive() {
        assertTrue(
            MirrorRedirectPolicy.shouldShowModalNow(
                isFullscreenVideo = false,
                isMenuOpen = false,
                isErrorVisible = false,
                isUpdateVisible = false,
                isSettingsOpen = false
            )
        )
        assertFalse(
            MirrorRedirectPolicy.shouldShowModalNow(
                isFullscreenVideo = true,
                isMenuOpen = false,
                isErrorVisible = false,
                isUpdateVisible = false,
                isSettingsOpen = false
            )
        )
        assertFalse(
            MirrorRedirectPolicy.shouldShowModalNow(
                isFullscreenVideo = false,
                isMenuOpen = true,
                isErrorVisible = false,
                isUpdateVisible = false,
                isSettingsOpen = false
            )
        )
        assertFalse(
            MirrorRedirectPolicy.shouldShowModalNow(
                isFullscreenVideo = false,
                isMenuOpen = false,
                isErrorVisible = true,
                isUpdateVisible = false,
                isSettingsOpen = false
            )
        )
        assertFalse(
            MirrorRedirectPolicy.shouldShowModalNow(
                isFullscreenVideo = false,
                isMenuOpen = false,
                isErrorVisible = false,
                isUpdateVisible = true,
                isSettingsOpen = false
            )
        )
        assertFalse(
            MirrorRedirectPolicy.shouldShowModalNow(
                isFullscreenVideo = false,
                isMenuOpen = false,
                isErrorVisible = false,
                isUpdateVisible = false,
                isSettingsOpen = true
            )
        )
    }
}
