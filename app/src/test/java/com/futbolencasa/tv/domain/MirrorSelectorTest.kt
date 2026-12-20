package com.futbolencasa.tv.domain

import com.futbolencasa.tv.domain.model.Mirror
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MirrorSelectorTest {

    @Test
    fun builtInCatalogContainsTwentyFiveProtectedMirrorsInExpectedOrder() {
        val catalog = MirrorSelector.buildCatalog(emptyList())

        assertEquals(
            listOf(
                Mirror("https://futbolvivo.tv/", "Principal", isBuiltIn = true),
                Mirror("https://tarjetaroja.pics/", "Alternativa 1", isBuiltIn = true),
                Mirror("https://tarjetaroja.loan/", "Alternativa 2", isBuiltIn = true),
                Mirror("https://futbolalvivo.com/", "Alternativa 3", isBuiltIn = true),
                Mirror("https://futbollibregd.net/", "Alternativa 4", isBuiltIn = true),
                Mirror("https://futbollibre.ws/", "Alternativa 5", isBuiltIn = true),
                Mirror("https://librefutbol.com.es/", "Alternativa 6", isBuiltIn = true),
                Mirror("https://tarjetarojaonline.club/", "Alternativa 7", isBuiltIn = true),
                Mirror("https://tarjetaroja.blog/", "Alternativa 8", isBuiltIn = true),
                Mirror("https://pirlotv.la/home.php", "Alternativa 9", isBuiltIn = true),
                Mirror("https://pirlotvonline.co/", "Alternativa 10", isBuiltIn = true),
                Mirror("https://pirlotvonine.net/", "Alternativa 11", isBuiltIn = true),
                Mirror("https://www.pirlotvlive.click/", "Alternativa 12", isBuiltIn = true),
                Mirror("https://www.pirlotvweb.online/", "Alternativa 13", isBuiltIn = true),
                Mirror("https://rojadirectaenvivotv.uno/", "Alternativa 14", isBuiltIn = true),
                Mirror("https://rojadirectatv.direct/", "Alternativa 15", isBuiltIn = true),
                Mirror("https://www.rojadirectatv.city/", "Alternativa 16", isBuiltIn = true),
                Mirror("https://www.rojadirectatvlive.click/", "Alternativa 17", isBuiltIn = true),
                Mirror("https://rojadirectaya.com/", "Alternativa 18", isBuiltIn = true),
                Mirror("https://www.rojadirectv.co/", "Alternativa 19", isBuiltIn = true),
                Mirror("https://www.rojadirectv.sbs/", "Alternativa 20", isBuiltIn = true),
                Mirror("https://pelotas.pro/", "Alternativa 21", isBuiltIn = true),
                Mirror("https://pelotalibretv.my/", "Alternativa 22", isBuiltIn = true),
                Mirror("https://vivogoal.space/", "Alternativa 23", isBuiltIn = true),
                Mirror("https://vivogol.space/", "Alternativa 24", isBuiltIn = true)
            ),
            catalog
        )
    }

    @Test
    fun parseStoredCustomUrlsIgnoresBlankCorruptAndNonHttpsLines() {
        val raw = """
            
            http://insegura.example
            javascript:alert(1)
            no_es_dominio
            ejemplo.com/agenda
            https://OtroEspejo.TV/
            https://ejemplo.com/agenda
        """.trimIndent()

        val parsed = MirrorSelector.parseStoredCustomUrls(raw)
        assertEquals(
            listOf("https://ejemplo.com/agenda", "https://otroespejo.tv/"),
            parsed
        )
        assertEquals(
            "https://ejemplo.com/agenda\nhttps://otroespejo.tv/",
            MirrorSelector.serializeCustomUrls(parsed)
        )
    }

    @Test
    fun buildCatalogAppendsValidCustomMirrorsAndDeduplicatesAgainstBuiltIns() {
        val catalog = MirrorSelector.buildCatalog(
            listOf(
                "https://FutbolVivo.TV",
                "nuevo-espejo.example/partidos",
                "https://NUEVO-ESPEJO.example/partidos"
            )
        )

        assertEquals(26, catalog.size)
        assertEquals(
            Mirror("https://nuevo-espejo.example/partidos", "nuevo-espejo.example", isBuiltIn = false),
            catalog[25]
        )
        assertFalse(catalog[25].isBuiltIn)
    }

    @Test
    fun resolveActiveMirrorMatchesCanonicalUrlOrFallsBackToPrincipal() {
        val catalog = MirrorSelector.buildCatalog(listOf("custom.example/vivo"))

        assertEquals(catalog[0], MirrorSelector.resolveActiveMirror(catalog, "futbolvivo.tv"))
        assertEquals(catalog[1], MirrorSelector.resolveActiveMirror(catalog, "tarjetaroja.pics"))
        assertEquals(catalog[25], MirrorSelector.resolveActiveMirror(catalog, "https://CUSTOM.example/vivo"))
        assertEquals(catalog[0], MirrorSelector.resolveActiveMirror(catalog, null))
        assertEquals(catalog[0], MirrorSelector.resolveActiveMirror(catalog, "https://eliminada.example/"))
        assertEquals(catalog[0], MirrorSelector.resolveActiveMirror(catalog, "http://invalida.example"))
    }

    @Test
    fun nextCyclesThroughAllMirrorsAndWrapsAround() {
        val catalog = MirrorSelector.buildCatalog(listOf("custom.example"))

        for (index in 0 until catalog.lastIndex) {
            assertEquals(catalog[index + 1], MirrorSelector.next(catalog, catalog[index].url))
        }
        assertEquals(catalog[0], MirrorSelector.next(catalog, catalog.last().url))
        assertEquals(catalog[0], MirrorSelector.next(catalog, "https://desconocida.example"))
    }

    @Test
    fun allowedHostsExtractsLowercaseApexHostsFromAllMirrors() {
        val catalog = MirrorSelector.buildCatalog(listOf("https://TV.MiEspejo.Example/live"))

        assertEquals(
            setOf(
                "futbolvivo.tv",
                "tarjetaroja.pics",
                "tarjetaroja.loan",
                "futbolalvivo.com",
                "futbollibregd.net",
                "futbollibre.ws",
                "librefutbol.com.es",
                "tarjetarojaonline.club",
                "tarjetaroja.blog",
                "pirlotv.la",
                "pirlotvonline.co",
                "pirlotvonine.net",
                "pirlotvlive.click",
                "pirlotvweb.online",
                "rojadirectaenvivotv.uno",
                "rojadirectatv.direct",
                "rojadirectatv.city",
                "rojadirectatvlive.click",
                "rojadirectaya.com",
                "rojadirectv.co",
                "rojadirectv.sbs",
                "pelotas.pro",
                "pelotalibretv.my",
                "vivogoal.space",
                "vivogol.space",
                "tv.miespejo.example"
            ),
            MirrorSelector.allowedHosts(catalog)
        )
    }

    @Test
    fun addCustomMirrorValidatesHttpsAndPreventsDuplicates() {
        val empty = MirrorSelector.addCustomMirror(emptyList(), "   ")
        assertEquals(MirrorMutationResult.Failure(MirrorValidationError.EMPTY), empty)

        val insecure = MirrorSelector.addCustomMirror(emptyList(), "http://ejemplo.com")
        assertEquals(MirrorMutationResult.Failure(MirrorValidationError.INVALID_OR_INSECURE), insecure)

        val invalid = MirrorSelector.addCustomMirror(emptyList(), "hola")
        assertEquals(MirrorMutationResult.Failure(MirrorValidationError.INVALID_OR_INSECURE), invalid)

        val duplicateBuiltIn = MirrorSelector.addCustomMirror(emptyList(), "https://FutbolVivo.TV")
        assertEquals(MirrorMutationResult.Failure(MirrorValidationError.DUPLICATE), duplicateBuiltIn)

        val added = MirrorSelector.addCustomMirror(emptyList(), "mi-espejo.example/hoy")
        assertTrue(added is MirrorMutationResult.Success)
        val success = added as MirrorMutationResult.Success
        assertEquals(listOf("https://mi-espejo.example/hoy"), success.customUrls)
        assertNull(success.updatedActiveUrl)
        assertEquals("mi-espejo.example", success.savedMirror?.label)

        val duplicateCustom = MirrorSelector.addCustomMirror(success.customUrls, "https://MI-ESPEJO.example/hoy")
        assertEquals(MirrorMutationResult.Failure(MirrorValidationError.DUPLICATE), duplicateCustom)
    }

    @Test
    fun editCustomMirrorProtectsBuiltInsHandlesCollisionsAndUpdatesActiveUrl() {
        val custom = listOf("https://uno.example/", "https://dos.example/")

        val builtInAttempt = MirrorSelector.editCustomMirror(
            rawCustomUrls = custom,
            currentActiveUrl = "https://uno.example/",
            originalUrl = "https://futbolvivo.tv/",
            rawNewInput = "otro.example"
        )
        assertEquals(MirrorMutationResult.Failure(MirrorValidationError.PROTECTED_BUILT_IN), builtInAttempt)

        val collision = MirrorSelector.editCustomMirror(
            rawCustomUrls = custom,
            currentActiveUrl = "https://uno.example/",
            originalUrl = "https://uno.example/",
            rawNewInput = "dos.example"
        )
        assertEquals(MirrorMutationResult.Failure(MirrorValidationError.DUPLICATE), collision)

        val activeEdited = MirrorSelector.editCustomMirror(
            rawCustomUrls = custom,
            currentActiveUrl = "https://uno.example/",
            originalUrl = "https://uno.example/",
            rawNewInput = "uno-nuevo.example/futbol"
        )
        assertTrue(activeEdited is MirrorMutationResult.Success)
        val activeSuccess = activeEdited as MirrorMutationResult.Success
        assertEquals(listOf("https://uno-nuevo.example/futbol", "https://dos.example/"), activeSuccess.customUrls)
        assertEquals("https://uno-nuevo.example/futbol", activeSuccess.updatedActiveUrl)

        val inactiveEdited = MirrorSelector.editCustomMirror(
            rawCustomUrls = activeSuccess.customUrls,
            currentActiveUrl = "https://uno-nuevo.example/futbol",
            originalUrl = "https://dos.example/",
            rawNewInput = "https://dos.example/"
        )
        assertTrue(inactiveEdited is MirrorMutationResult.Success)
        assertNull((inactiveEdited as MirrorMutationResult.Success).updatedActiveUrl)

        val missing = MirrorSelector.editCustomMirror(
            rawCustomUrls = custom,
            currentActiveUrl = null,
            originalUrl = "https://no-existe.example/",
            rawNewInput = "nuevo.example"
        )
        assertEquals(MirrorMutationResult.Failure(MirrorValidationError.NOT_FOUND), missing)
    }

    @Test
    fun deleteCustomMirrorProtectsBuiltInsAndFallsBackToPrincipalWhenActiveDeleted() {
        val custom = listOf("https://uno.example/", "https://dos.example/")

        val builtInAttempt = MirrorSelector.deleteCustomMirror(
            rawCustomUrls = custom,
            currentActiveUrl = "https://tarjetaroja.loan/",
            targetUrl = "https://tarjetaroja.loan/"
        )
        assertEquals(MirrorMutationResult.Failure(MirrorValidationError.PROTECTED_BUILT_IN), builtInAttempt)

        val deleteActive = MirrorSelector.deleteCustomMirror(
            rawCustomUrls = custom,
            currentActiveUrl = "https://uno.example/",
            targetUrl = "https://uno.example/"
        )
        assertTrue(deleteActive is MirrorMutationResult.Success)
        val deleteActiveSuccess = deleteActive as MirrorMutationResult.Success
        assertEquals(listOf("https://dos.example/"), deleteActiveSuccess.customUrls)
        assertEquals(UrlValidator.DEFAULT_HOME_URL, deleteActiveSuccess.updatedActiveUrl)

        val deleteInactive = MirrorSelector.deleteCustomMirror(
            rawCustomUrls = deleteActiveSuccess.customUrls,
            currentActiveUrl = UrlValidator.DEFAULT_HOME_URL,
            targetUrl = "https://dos.example/"
        )
        assertTrue(deleteInactive is MirrorMutationResult.Success)
        val deleteInactiveSuccess = deleteInactive as MirrorMutationResult.Success
        assertTrue(deleteInactiveSuccess.customUrls.isEmpty())
        assertNull(deleteInactiveSuccess.updatedActiveUrl)

        val missing = MirrorSelector.deleteCustomMirror(
            rawCustomUrls = emptyList(),
            currentActiveUrl = UrlValidator.DEFAULT_HOME_URL,
            targetUrl = "https://uno.example/"
        )
        assertEquals(MirrorMutationResult.Failure(MirrorValidationError.NOT_FOUND), missing)
    }
}
