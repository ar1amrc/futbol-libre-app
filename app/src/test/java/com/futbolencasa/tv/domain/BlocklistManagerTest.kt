package com.futbolencasa.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlocklistManagerTest {

    private val defaultMirrors = RequestFilter.DEFAULT_ALLOWED_MIRROR_HOSTS

    @Test
    fun shouldAutoSyncRespectsNeverSyncedElapsedAndClockRollback() {
        val now = 10_000_000_000L
        assertTrue(BlocklistManager.shouldAutoSync(null, now))
        assertTrue(BlocklistManager.shouldAutoSync(0L, now))
        assertTrue(BlocklistManager.shouldAutoSync(now - BlocklistManager.AUTO_SYNC_INTERVAL_MS, now))
        assertTrue(BlocklistManager.shouldAutoSync(now - BlocklistManager.AUTO_SYNC_INTERVAL_MS - 1L, now))
        assertTrue(BlocklistManager.shouldAutoSync(now + 1_000L, now))

        assertFalse(BlocklistManager.shouldAutoSync(now - BlocklistManager.AUTO_SYNC_INTERVAL_MS + 1_000L, now))
    }

    @Test
    fun extractUserDomainNormalizesDomainsAndUrlsAndRejectsInvalidInputs() {
        assertEquals("ads.ejemplo.com", BlocklistManager.extractUserDomain("Ads.Ejemplo.COM"))
        assertEquals("tracker.net", BlocklistManager.extractUserDomain("  .Tracker.Net. "))
        assertEquals(
            "pop.ejemplo.com",
            BlocklistManager.extractUserDomain("https://Pop.Ejemplo.COM:8443/path/pop.js?a=1")
        )
        assertEquals(
            "banner.ejemplo.es",
            BlocklistManager.extractUserDomain("http://Banner.Ejemplo.ES/ad")
        )

        assertNull(BlocklistManager.extractUserDomain(null))
        assertNull(BlocklistManager.extractUserDomain(""))
        assertNull(BlocklistManager.extractUserDomain("   "))
        assertNull(BlocklistManager.extractUserDomain("has spaces.com"))
        assertNull(BlocklistManager.extractUserDomain("localhost"))
        assertNull(BlocklistManager.extractUserDomain("bad..domain.com"))
        assertNull(BlocklistManager.extractUserDomain("<script>ads.com</script>"))
        assertNull(BlocklistManager.extractUserDomain("javascript:alert(1)"))
    }

    @Test
    fun validateRemoteContentAcceptsValidListExcludingMirrorsAndRejectsCorruptPayloads() {
        val validPayload = buildString {
            appendLine("# Lista remota de prueba")
            appendLine("futbol-libre.app")
            appendLine("custom-mirror.tv")
            for (i in 1..12) {
                appendLine("ad-domain-$i.com")
            }
        }

        val validResult = BlocklistManager.validateRemoteContent(
            rawContent = validPayload,
            mirrorHosts = defaultMirrors + "custom-mirror.tv"
        )
        assertTrue(validResult is RemoteBlocklistValidationResult.Valid)
        val valid = validResult as RemoteBlocklistValidationResult.Valid
        assertEquals(12, valid.domainCount)
        assertFalse(valid.normalizedText.contains("futbol-libre.app"))
        assertFalse(valid.normalizedText.contains("custom-mirror.tv"))

        assertEquals(
            RemoteBlocklistValidationResult.Invalid,
            BlocklistManager.validateRemoteContent(null, defaultMirrors)
        )
        assertEquals(
            RemoteBlocklistValidationResult.Invalid,
            BlocklistManager.validateRemoteContent("   ", defaultMirrors)
        )
        assertEquals(
            RemoteBlocklistValidationResult.Invalid,
            BlocklistManager.validateRemoteContent("<!DOCTYPE html><html><body>404</body></html>", defaultMirrors)
        )
        assertEquals(
            RemoteBlocklistValidationResult.Invalid,
            BlocklistManager.validateRemoteContent("a.com\nb.com\nc.com", defaultMirrors)
        )

        val oversized = buildString {
            var index = 0
            while (length <= BlocklistManager.MAX_REMOTE_BYTES + 32) {
                appendLine("oversized-ad-network-$index.com")
                index++
            }
        }
        assertEquals(
            RemoteBlocklistValidationResult.Invalid,
            BlocklistManager.validateRemoteContent(oversized, defaultMirrors)
        )
    }

    @Test
    fun buildEffectiveBlocklistUsesValidRemoteOrBuiltInPlusCustomAndStripsMirrors() {
        val builtIn = AdBlocklist.fromLines(listOf("builtin-ad.com", "futbol-libre.app"))
        val remoteText = (1..12).joinToString("\n") { "remote-ad-$it.com" }

        val effectiveFromRemote = BlocklistManager.buildEffectiveBlocklist(
            builtIn = builtIn,
            cachedRemoteText = remoteText,
            customDomains = listOf("custom-tracker.net", "futbol-libre.app"),
            mirrorHosts = defaultMirrors
        )
        assertTrue(effectiveFromRemote.isBlocked("remote-ad-1.com"))
        assertTrue(effectiveFromRemote.isBlocked("custom-tracker.net"))
        assertFalse(effectiveFromRemote.isBlocked("builtin-ad.com"))
        assertFalse(effectiveFromRemote.isBlocked("futbol-libre.app"))

        val effectiveFallback = BlocklistManager.buildEffectiveBlocklist(
            builtIn = builtIn,
            cachedRemoteText = "<html>error</html>",
            customDomains = listOf("custom-tracker.net"),
            mirrorHosts = defaultMirrors
        )
        assertTrue(effectiveFallback.isBlocked("builtin-ad.com"))
        assertTrue(effectiveFallback.isBlocked("custom-tracker.net"))
        assertFalse(effectiveFallback.isBlocked("futbol-libre.app"))
    }

    @Test
    fun addAndDeleteCustomDomainEnforceValidationAndProtectMirrors() {
        val activeBase = setOf("doubleclick.net", "popads.net")
        val existing = listOf("mi-anuncio.com")

        assertEquals(
            BlocklistMutationResult.Failure(BlocklistDomainError.EMPTY),
            BlocklistManager.addCustomDomain(existing, activeBase, "   ", defaultMirrors)
        )
        assertEquals(
            BlocklistMutationResult.Failure(BlocklistDomainError.INVALID_FORMAT),
            BlocklistManager.addCustomDomain(existing, activeBase, "sinpunto", defaultMirrors)
        )
        assertEquals(
            BlocklistMutationResult.Failure(BlocklistDomainError.DUPLICATE),
            BlocklistManager.addCustomDomain(existing, activeBase, "MI-ANUNCIO.COM", defaultMirrors)
        )
        assertEquals(
            BlocklistMutationResult.Failure(BlocklistDomainError.DUPLICATE),
            BlocklistManager.addCustomDomain(existing, activeBase, "https://doubleclick.net/js", defaultMirrors)
        )
        assertEquals(
            BlocklistMutationResult.Failure(BlocklistDomainError.PROTECTED_MIRROR),
            BlocklistManager.addCustomDomain(existing, activeBase, "https://futbol-libre.app/x", defaultMirrors)
        )
        assertEquals(
            BlocklistMutationResult.Failure(BlocklistDomainError.PROTECTED_MIRROR),
            BlocklistManager.addCustomDomain(
                existing,
                activeBase,
                "espejo.ejemplo",
                defaultMirrors + "www.espejo.ejemplo"
            )
        )

        val added = BlocklistManager.addCustomDomain(
            existing,
            activeBase,
            "https://NuevaPubli.COM/banner.js",
            defaultMirrors
        )
        assertEquals(
            BlocklistMutationResult.Success(listOf("mi-anuncio.com", "nuevapubli.com"), "nuevapubli.com"),
            added
        )

        assertEquals(
            BlocklistMutationResult.Failure(BlocklistDomainError.NOT_FOUND),
            BlocklistManager.deleteCustomDomain(existing, "no-existe.com")
        )
        assertEquals(
            BlocklistMutationResult.Success(emptyList(), "mi-anuncio.com"),
            BlocklistManager.deleteCustomDomain(existing, "MI-ANUNCIO.COM")
        )
    }

    @Test
    fun serializeAndParseCustomDomainsRoundTripSafely() {
        val serialized = BlocklistManager.serializeCustomDomains(
            listOf("  AdOne.com ", "adone.com", "invalid", "https://adtwo.net/a")
        )
        assertEquals("adone.com\nadtwo.net", serialized)
        assertEquals(
            listOf("adone.com", "adtwo.net"),
            BlocklistManager.parseStoredCustomDomains("adone.com\n\n<bad>\nadtwo.net")
        )
    }
}
