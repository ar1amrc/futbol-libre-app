package com.futbolencasa.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MirrorHealthEvaluatorTest {

    @Test
    fun classifyHttpStatusTreats2xxAndAntiBotAsAliveAnd404Or5xxAsDead() {
        assertEquals(MirrorProbeStatus.ALIVE, MirrorHealthEvaluator.classifyHttpStatus(200))
        assertEquals(MirrorProbeStatus.ALIVE, MirrorHealthEvaluator.classifyHttpStatus(204))
        assertEquals(MirrorProbeStatus.ALIVE, MirrorHealthEvaluator.classifyHttpStatus(403))
        assertEquals(MirrorProbeStatus.ALIVE, MirrorHealthEvaluator.classifyHttpStatus(405))
        assertEquals(MirrorProbeStatus.ALIVE, MirrorHealthEvaluator.classifyHttpStatus(429))

        assertEquals(MirrorProbeStatus.DEAD, MirrorHealthEvaluator.classifyHttpStatus(400))
        assertEquals(MirrorProbeStatus.DEAD, MirrorHealthEvaluator.classifyHttpStatus(404))
        assertEquals(MirrorProbeStatus.DEAD, MirrorHealthEvaluator.classifyHttpStatus(410))
        assertEquals(MirrorProbeStatus.DEAD, MirrorHealthEvaluator.classifyHttpStatus(500))
        assertEquals(MirrorProbeStatus.DEAD, MirrorHealthEvaluator.classifyHttpStatus(503))
    }

    @Test
    fun sanitizeDiscoveredRedirectAcceptsCleanNewDomainAndRejectsAdsSameSiteAndDuplicates() {
        val blocklist = AdBlocklist.fromLines(listOf("popads.net", "evil-redirect.com"))
        val existingUrls = listOf("https://futbolvivo.tv/", "https://tarjetaroja.pics/")
        val existingHosts = setOf("futbolvivo.tv", "tarjetaroja.pics")

        assertEquals(
            "https://nuevo-futbol.example/",
            MirrorHealthEvaluator.sanitizeDiscoveredRedirect(
                originUrl = "https://futbolvivo.tv/",
                finalUrl = "https://nuevo-futbol.example/partidos?x=1",
                existingCatalogUrls = existingUrls,
                existingAllowedHosts = existingHosts,
                adBlocklist = blocklist
            )
        )
        assertNull(
            MirrorHealthEvaluator.sanitizeDiscoveredRedirect(
                originUrl = "https://futbolvivo.tv/",
                finalUrl = "https://www.futbolvivo.tv/inicio",
                existingCatalogUrls = existingUrls,
                existingAllowedHosts = existingHosts,
                adBlocklist = blocklist
            )
        )
        assertNull(
            MirrorHealthEvaluator.sanitizeDiscoveredRedirect(
                originUrl = "https://futbolvivo.tv/",
                finalUrl = "https://sub.popads.net/click",
                existingCatalogUrls = existingUrls,
                existingAllowedHosts = existingHosts,
                adBlocklist = blocklist
            )
        )
        assertNull(
            MirrorHealthEvaluator.sanitizeDiscoveredRedirect(
                originUrl = "https://futbolvivo.tv/",
                finalUrl = "https://clean-looking.example/jump/next.php?id=1",
                existingCatalogUrls = existingUrls,
                existingAllowedHosts = existingHosts,
                adBlocklist = blocklist
            )
        )
        assertNull(
            MirrorHealthEvaluator.sanitizeDiscoveredRedirect(
                originUrl = "https://futbolvivo.tv/",
                finalUrl = "https://tarjetaroja.pics/home",
                existingCatalogUrls = existingUrls,
                existingAllowedHosts = existingHosts,
                adBlocklist = blocklist
            )
        )
        assertNull(
            MirrorHealthEvaluator.sanitizeDiscoveredRedirect(
                originUrl = "https://futbolvivo.tv/",
                finalUrl = "http://insecure-new.example/",
                existingCatalogUrls = existingUrls,
                existingAllowedHosts = existingHosts,
                adBlocklist = blocklist
            )
        )
    }

    @Test
    fun evaluateWithWarpOnHidesDeadAndTimedOutBuiltInsRemovesDeadCustomAndAddsCleanRedirects() {
        val outcomes = listOf(
            MirrorProbeOutcome("https://a.example/", isBuiltIn = true, status = MirrorProbeStatus.ALIVE, httpStatus = 200),
            MirrorProbeOutcome(
                "https://b.example/",
                isBuiltIn = true,
                status = MirrorProbeStatus.REDIRECTED,
                redirectedToUrl = "https://b-new.example/agenda",
                httpStatus = 200
            ),
            MirrorProbeOutcome("https://c.example/", isBuiltIn = true, status = MirrorProbeStatus.DEAD, httpStatus = 404),
            MirrorProbeOutcome("https://d.example/", isBuiltIn = true, status = MirrorProbeStatus.TIMEOUT_OR_BLOCKED),
            MirrorProbeOutcome("https://custom-dead.example/", isBuiltIn = false, status = MirrorProbeStatus.DEAD, httpStatus = 502)
        )

        val plan = MirrorHealthEvaluator.evaluate(
            outcomes = outcomes,
            isWarpConnected = true,
            existingCatalogUrls = outcomes.map { it.mirrorUrl },
            existingAllowedHosts = setOf("a.example", "b.example", "c.example", "d.example", "custom-dead.example"),
            adBlocklist = AdBlocklist.empty()
        )

        assertEquals(5, plan.totalChecked)
        assertEquals(2, plan.aliveCount)
        assertEquals(2, plan.deadCount)
        assertEquals(1, plan.timeoutCount)
        assertFalse(plan.skippedHidingDueToWarpOff)
        assertEquals(listOf("https://c.example/", "https://d.example/"), plan.urlsToHideBuiltIn)
        assertEquals(listOf("https://custom-dead.example/"), plan.customUrlsToRemove)
        assertEquals(listOf("https://b-new.example/"), plan.discoveredUrlsToAdd)
    }

    @Test
    fun evaluateWithWarpOffDoesNotHideTimeoutsAndSkipsAllHidingWhenOverHalfFail() {
        val minorityTimeout = listOf(
            MirrorProbeOutcome("https://a.example/", isBuiltIn = true, status = MirrorProbeStatus.ALIVE),
            MirrorProbeOutcome("https://b.example/", isBuiltIn = true, status = MirrorProbeStatus.ALIVE),
            MirrorProbeOutcome("https://c.example/", isBuiltIn = true, status = MirrorProbeStatus.ALIVE),
            MirrorProbeOutcome("https://d.example/", isBuiltIn = true, status = MirrorProbeStatus.DEAD),
            MirrorProbeOutcome("https://e.example/", isBuiltIn = true, status = MirrorProbeStatus.TIMEOUT_OR_BLOCKED)
        )
        val minorityPlan = MirrorHealthEvaluator.evaluate(
            outcomes = minorityTimeout,
            isWarpConnected = false,
            existingCatalogUrls = minorityTimeout.map { it.mirrorUrl },
            existingAllowedHosts = emptySet(),
            adBlocklist = AdBlocklist.empty()
        )
        assertEquals(listOf("https://d.example/"), minorityPlan.urlsToHideBuiltIn)
        assertTrue(minorityPlan.skippedHidingDueToWarpOff)

        val majorityBlocked = listOf(
            MirrorProbeOutcome("https://a.example/", isBuiltIn = true, status = MirrorProbeStatus.ALIVE),
            MirrorProbeOutcome("https://b.example/", isBuiltIn = true, status = MirrorProbeStatus.DEAD),
            MirrorProbeOutcome("https://c.example/", isBuiltIn = true, status = MirrorProbeStatus.TIMEOUT_OR_BLOCKED),
            MirrorProbeOutcome("https://d.example/", isBuiltIn = true, status = MirrorProbeStatus.TIMEOUT_OR_BLOCKED)
        )
        val majorityPlan = MirrorHealthEvaluator.evaluate(
            outcomes = majorityBlocked,
            isWarpConnected = false,
            existingCatalogUrls = majorityBlocked.map { it.mirrorUrl },
            existingAllowedHosts = emptySet(),
            adBlocklist = AdBlocklist.empty()
        )
        assertTrue(majorityPlan.urlsToHideBuiltIn.isEmpty())
        assertTrue(majorityPlan.customUrlsToRemove.isEmpty())
        assertTrue(majorityPlan.skippedHidingDueToWarpOff)
    }

    @Test
    fun evaluateNeverLeavesCatalogEmptyWhenAllMirrorsFail() {
        val outcomes = listOf(
            MirrorProbeOutcome("https://only1.example/", isBuiltIn = true, status = MirrorProbeStatus.DEAD),
            MirrorProbeOutcome("https://only2.example/", isBuiltIn = true, status = MirrorProbeStatus.TIMEOUT_OR_BLOCKED)
        )

        val plan = MirrorHealthEvaluator.evaluate(
            outcomes = outcomes,
            isWarpConnected = true,
            existingCatalogUrls = outcomes.map { it.mirrorUrl },
            existingAllowedHosts = emptySet(),
            adBlocklist = AdBlocklist.empty()
        )

        assertEquals(1, plan.urlsToHideBuiltIn.size)
        assertEquals(listOf("https://only2.example/"), plan.urlsToHideBuiltIn)
    }
}
