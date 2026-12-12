package com.futbolencasa.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExternalWindowPromptPolicyTest {

    @Test
    fun firstAttemptIsSilentAndSecondWithinWindowTriggersPrompt() {
        val state0 = ExternalAttemptState()
        val firstUrl = "https://newplayer.space/match?id=1"
        val secondUrl = "https://www.newplayer.space/watch?id=2"

        val first = ExternalWindowPromptPolicy.onBlockedExternalAttempt(
            state = state0,
            targetUrl = firstUrl,
            nowMs = 1_000L,
            dismissedHosts = emptySet()
        )
        assertNull(first.promptCandidate)
        assertEquals("newplayer.space", first.nextState.lastSiteRoot)
        assertEquals(1_000L, first.nextState.lastAttemptMs)

        val second = ExternalWindowPromptPolicy.onBlockedExternalAttempt(
            state = first.nextState,
            targetUrl = secondUrl,
            nowMs = 1_000L + ExternalWindowPromptPolicy.DOUBLE_CLICK_WINDOW_MS,
            dismissedHosts = emptySet()
        )
        assertEquals(
            PendingExternalLinkCandidate(
                targetUrl = secondUrl,
                rootMirrorUrl = "https://www.newplayer.space/",
                host = "www.newplayer.space"
            ),
            second.promptCandidate
        )
        assertNull(second.nextState.lastSiteRoot)
        assertEquals(0L, second.nextState.lastAttemptMs)
    }

    @Test
    fun attemptAfterWindowExpiryOrDifferentSiteResetsTrackingWithoutPrompt() {
        val first = ExternalWindowPromptPolicy.onBlockedExternalAttempt(
            state = ExternalAttemptState(),
            targetUrl = "https://alpha-stream.example/1",
            nowMs = 1_000L,
            dismissedHosts = emptySet()
        )

        val expired = ExternalWindowPromptPolicy.onBlockedExternalAttempt(
            state = first.nextState,
            targetUrl = "https://alpha-stream.example/2",
            nowMs = 1_000L + ExternalWindowPromptPolicy.DOUBLE_CLICK_WINDOW_MS + 1L,
            dismissedHosts = emptySet()
        )
        assertNull(expired.promptCandidate)
        assertEquals("alpha-stream.example", expired.nextState.lastSiteRoot)
        assertEquals(13_001L, expired.nextState.lastAttemptMs)

        val switchedSite = ExternalWindowPromptPolicy.onBlockedExternalAttempt(
            state = expired.nextState,
            targetUrl = "https://beta-stream.example/1",
            nowMs = 14_000L,
            dismissedHosts = emptySet()
        )
        assertNull(switchedSite.promptCandidate)
        assertEquals("beta-stream.example", switchedSite.nextState.lastSiteRoot)
        assertEquals(14_000L, switchedSite.nextState.lastAttemptMs)
    }

    @Test
    fun dismissedHostsAndInvalidUrlsNeverPrompt() {
        val dismissed = setOf("newplayer.space")

        val firstDismissed = ExternalWindowPromptPolicy.onBlockedExternalAttempt(
            state = ExternalAttemptState(),
            targetUrl = "https://sub.newplayer.space/1",
            nowMs = 2_000L,
            dismissedHosts = dismissed
        )
        assertNull(firstDismissed.promptCandidate)

        val secondDismissed = ExternalWindowPromptPolicy.onBlockedExternalAttempt(
            state = firstDismissed.nextState,
            targetUrl = "https://sub.newplayer.space/2",
            nowMs = 4_000L,
            dismissedHosts = dismissed
        )
        assertNull(secondDismissed.promptCandidate)

        val invalidFirst = ExternalWindowPromptPolicy.onBlockedExternalAttempt(
            state = ExternalAttemptState(),
            targetUrl = "http://insecure.example/match",
            nowMs = 5_000L,
            dismissedHosts = emptySet()
        )
        val invalidSecond = ExternalWindowPromptPolicy.onBlockedExternalAttempt(
            state = invalidFirst.nextState,
            targetUrl = "http://insecure.example/match",
            nowMs = 6_000L,
            dismissedHosts = emptySet()
        )
        assertNull(invalidFirst.promptCandidate)
        assertNull(invalidSecond.promptCandidate)
    }
}
