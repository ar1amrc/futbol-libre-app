package com.futbolencasa.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdBlocklistTest {

    @Test
    fun parsesLinesIgnoringCommentsBlankLinesAndInvalidTokens() {
        val blocklist = AdBlocklist.fromLines(
            listOf(
                "",
                "   ",
                "# Comentario de bloque",
                "  DoubleClick.Net.  ",
                ".ads.example.com # comentario inline",
                "invalidtokenwithoutdot",
                "has spaces.com",
                "popads.net"
            )
        )

        assertEquals(3, blocklist.size)
        assertTrue(blocklist.isBlocked("doubleclick.net"))
        assertTrue(blocklist.isBlocked("ads.example.com"))
        assertTrue(blocklist.isBlocked("popads.net"))
    }

    @Test
    fun matchesExactDomainAndMultilevelSubdomainsWithoutFalsePositives() {
        val blocklist = AdBlocklist.fromLines(listOf("doubleclick.net", "ads.example.com"))

        assertTrue(blocklist.isBlocked("doubleclick.net"))
        assertTrue(blocklist.isBlocked("pagead.doubleclick.net"))
        assertTrue(blocklist.isBlocked("a.b.doubleclick.net"))
        assertTrue(blocklist.isBlocked("DOUBLECLICK.NET."))

        assertFalse(blocklist.isBlocked("notdoubleclick.net"))
        assertFalse(blocklist.isBlocked("myads.example.com"))
        assertFalse(blocklist.isBlocked("example.com"))
        assertFalse(blocklist.isBlocked(null))
        assertFalse(blocklist.isBlocked(""))
        assertFalse(blocklist.isBlocked("   "))
    }

    @Test
    fun emptyBlocklistBlocksNothing() {
        val empty = AdBlocklist.empty()
        assertEquals(0, empty.size)
        assertFalse(empty.isBlocked("doubleclick.net"))
        assertFalse(empty.isBlocked("ads.example.com"))
    }

    @Test
    fun fromDomainsAndWithoutProtectedMirrorsPreserveMirrorAccess() {
        val blocklist = AdBlocklist.fromDomains(
            listOf(
                "futbol-libre.app",
                "www.futbol-libre.app",
                "ads.futbol-libre.app",
                "doubleclick.net",
                "custom-mirror.example"
            )
        )

        val safe = blocklist.withoutProtectedMirrors(
            setOf("www.futbol-libre.app", "custom-mirror.example")
        )

        assertFalse(safe.isBlocked("www.futbol-libre.app"))
        assertFalse(safe.isBlocked("futbol-libre.app"))
        assertFalse(safe.isBlocked("custom-mirror.example"))
        assertTrue(safe.isBlocked("ads.futbol-libre.app"))
        assertTrue(safe.isBlocked("doubleclick.net"))
    }
}
