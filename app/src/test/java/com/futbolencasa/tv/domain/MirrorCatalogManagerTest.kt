package com.futbolencasa.tv.domain

import com.futbolencasa.tv.domain.model.Mirror
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MirrorCatalogManagerTest {

    @Test
    fun shouldAutoRunHandlesNullPastClockSkewAndElapsedInterval() {
        val interval = MirrorCatalogManager.AUTO_SYNC_INTERVAL_MS
        assertTrue(MirrorCatalogManager.shouldAutoRun(null, 10_000L, interval))
        assertTrue(MirrorCatalogManager.shouldAutoRun(0L, 10_000L, interval))
        assertTrue(MirrorCatalogManager.shouldAutoRun(50_000L, 10_000L, interval))
        assertFalse(MirrorCatalogManager.shouldAutoRun(10_000L, 10_000L + interval - 1L, interval))
        assertTrue(MirrorCatalogManager.shouldAutoRun(10_000L, 10_000L + interval, interval))
    }

    @Test
    fun parseLinesIgnoresCommentsBlanksInvalidUrlsAndDeduplicatesPreservingOrder() {
        val lines = sequenceOf(
            "# Comentario",
            "",
            "   ",
            "http://inseguro.example/",
            "https://FutbolVivo.TV/",
            "futbolvivo.tv",
            "tarjetaroja.pics/",
            "no-valido",
            "https://nuevo.example/live",
            "https://NUEVO.example/live"
        )

        val parsed = MirrorCatalogManager.parseLines(lines)
        assertEquals(
            listOf(
                "https://futbolvivo.tv/",
                "https://tarjetaroja.pics/",
                "https://nuevo.example/live"
            ),
            parsed
        )
    }

    @Test
    fun validateRemoteContentRejectsEmptyOversizedHtmlAndInvalidOnlyPayloads() {
        assertEquals(
            RemoteMirrorsValidationResult.Invalid,
            MirrorCatalogManager.validateRemoteContent(null)
        )
        assertEquals(
            RemoteMirrorsValidationResult.Invalid,
            MirrorCatalogManager.validateRemoteContent("   \n# solo comentario")
        )
        assertEquals(
            RemoteMirrorsValidationResult.Invalid,
            MirrorCatalogManager.validateRemoteContent("<!DOCTYPE html><html><body>https://futbolvivo.tv/</body></html>")
        )
        assertEquals(
            RemoteMirrorsValidationResult.Invalid,
            MirrorCatalogManager.validateRemoteContent("http://insegura.example/\nftp://otro.example/")
        )

        val oversized = "https://ejemplo.com/\n".repeat(4000)
        assertTrue(oversized.toByteArray(Charsets.UTF_8).size > MirrorCatalogManager.MAX_REMOTE_BYTES)
        assertEquals(
            RemoteMirrorsValidationResult.Invalid,
            MirrorCatalogManager.validateRemoteContent(oversized)
        )
    }

    @Test
    fun validateRemoteContentNormalizesAndAcceptsValidList() {
        val raw = """
            # Lista remota
            futbolvivo.tv
            https://espejo-remoto.example/
            https://FUTBOLVIVO.TV/
            http://bloqueado.example/
        """.trimIndent()

        val result = MirrorCatalogManager.validateRemoteContent(raw)
        assertTrue(result is RemoteMirrorsValidationResult.Valid)
        val valid = result as RemoteMirrorsValidationResult.Valid
        assertEquals(
            listOf("https://futbolvivo.tv", "https://espejo-remoto.example/"),
            valid.urls
        )
        assertEquals(
            "https://futbolvivo.tv\nhttps://espejo-remoto.example/",
            valid.normalizedText
        )
    }

    @Test
    fun buildEffectiveBaseMirrorsPrefersValidRemoteAndLabelsPrincipalThenAlternatives() {
        val builtIn = listOf("https://futbolvivo.tv/", "https://tarjetaroja.pics/")
        val remote = "https://remoto1.example/\nhttps://remoto2.example/\nhttps://remoto3.example/"

        val fromRemote = MirrorCatalogManager.buildEffectiveBaseMirrors(builtIn, remote)
        assertEquals(
            listOf(
                Mirror("https://remoto1.example/", "Principal", isBuiltIn = true),
                Mirror("https://remoto2.example/", "Alternativa 1", isBuiltIn = true),
                Mirror("https://remoto3.example/", "Alternativa 2", isBuiltIn = true)
            ),
            fromRemote
        )

        val fallback = MirrorCatalogManager.buildEffectiveBaseMirrors(builtIn, "<html>error</html>")
        assertEquals(
            listOf(
                Mirror("https://futbolvivo.tv/", "Principal", isBuiltIn = true),
                Mirror("https://tarjetaroja.pics/", "Alternativa 1", isBuiltIn = true)
            ),
            fallback
        )

        val ultimateFallback = MirrorCatalogManager.buildEffectiveBaseMirrors(emptyList(), null)
        assertEquals(MirrorSelector.BUILT_IN_MIRRORS, ultimateFallback)
    }

    @Test
    fun buildEffectiveCatalogHidesDeadUrlsAndNeverReturnsEmptyCatalog() {
        val base = listOf(
            Mirror("https://uno.example/", "Principal", isBuiltIn = true),
            Mirror("https://dos.example/", "Alternativa 1", isBuiltIn = true)
        )
        val custom = listOf("https://tres.example/")

        val filtered = MirrorCatalogManager.buildEffectiveCatalog(
            baseMirrors = base,
            customUrls = custom,
            hiddenDeadUrls = setOf("https://UNO.example")
        )
        assertEquals(
            listOf(
                Mirror("https://dos.example/", "Alternativa 1", isBuiltIn = true),
                Mirror("https://tres.example/", "tres.example", isBuiltIn = false)
            ),
            filtered
        )

        val allHidden = MirrorCatalogManager.buildEffectiveCatalog(
            baseMirrors = base,
            customUrls = custom,
            hiddenDeadUrls = setOf("https://uno.example/", "https://dos.example/", "https://tres.example/")
        )
        assertEquals(1, allHidden.size)
        assertEquals("https://uno.example/", allHidden.first().url)
    }

    @Test
    fun parseAndSerializeStoredUrlsRoundTripsNormalizedUniqueUrls() {
        val serialized = MirrorCatalogManager.serializeUrls(
            listOf("FUTBOLVIVO.TV", "https://futbolvivo.tv/", "http://bad.example/", "https://otro.example/")
        )
        assertEquals("https://futbolvivo.tv\nhttps://otro.example/", serialized)
        assertEquals(
            listOf("https://futbolvivo.tv", "https://otro.example/"),
            MirrorCatalogManager.parseStoredUrls(serialized)
        )
        assertTrue(MirrorCatalogManager.parseStoredUrls(null).isEmpty())
    }
}
