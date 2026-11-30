package com.futbolencasa.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoFullscreenPolicyTest {

    @Test
    fun initialStateHasAutoFullscreenEnabledAndEligible() {
        val state = AutoFullscreenState()
        assertTrue(state.isEnabled)
        assertFalse(state.suppressedForCurrentPage)
        assertFalse(state.triggeredForCurrentPage)
    }

    @Test
    fun onPlaybackDetectedTriggersOncePerPageWhenEligible() {
        val initial = AutoFullscreenState()

        val first = AutoFullscreenPolicy.onPlaybackDetected(
            state = initial,
            isFullscreenActive = false,
            isMenuOpen = false,
            isErrorVisible = false
        )
        assertTrue(first.shouldTrigger)
        assertTrue(first.nextState.triggeredForCurrentPage)

        val second = AutoFullscreenPolicy.onPlaybackDetected(
            state = first.nextState,
            isFullscreenActive = false,
            isMenuOpen = false,
            isErrorVisible = false
        )
        assertFalse(second.shouldTrigger)
        assertEquals(first.nextState, second.nextState)
    }

    @Test
    fun doesNotTriggerWhenDisabledAlreadyFullscreenOrOverlayVisible() {
        val enabled = AutoFullscreenState()
        val disabled = enabled.copy(isEnabled = false)

        val whenDisabled = AutoFullscreenPolicy.onPlaybackDetected(
            state = disabled,
            isFullscreenActive = false,
            isMenuOpen = false,
            isErrorVisible = false
        )
        assertFalse(whenDisabled.shouldTrigger)
        assertFalse(whenDisabled.nextState.triggeredForCurrentPage)

        val whenFullscreen = AutoFullscreenPolicy.onPlaybackDetected(
            state = enabled,
            isFullscreenActive = true,
            isMenuOpen = false,
            isErrorVisible = false
        )
        assertFalse(whenFullscreen.shouldTrigger)
        assertFalse(whenFullscreen.nextState.triggeredForCurrentPage)

        val whenMenuOpen = AutoFullscreenPolicy.onPlaybackDetected(
            state = enabled,
            isFullscreenActive = false,
            isMenuOpen = true,
            isErrorVisible = false
        )
        assertFalse(whenMenuOpen.shouldTrigger)
        assertFalse(whenMenuOpen.nextState.triggeredForCurrentPage)

        val whenErrorVisible = AutoFullscreenPolicy.onPlaybackDetected(
            state = enabled,
            isFullscreenActive = false,
            isMenuOpen = false,
            isErrorVisible = true
        )
        assertFalse(whenErrorVisible.shouldTrigger)
        assertFalse(whenErrorVisible.nextState.triggeredForCurrentPage)
    }

    @Test
    fun manualExitSuppressesLoopUntilPageReset() {
        val triggered = AutoFullscreenState(isEnabled = true, triggeredForCurrentPage = true)
        val suppressed = AutoFullscreenPolicy.onManualFullscreenExit(triggered)

        assertTrue(suppressed.suppressedForCurrentPage)

        val blocked = AutoFullscreenPolicy.onPlaybackDetected(
            state = suppressed,
            isFullscreenActive = false,
            isMenuOpen = false,
            isErrorVisible = false
        )
        assertFalse(blocked.shouldTrigger)

        val reset = AutoFullscreenPolicy.onPageReset(suppressed)
        assertTrue(reset.isEnabled)
        assertFalse(reset.suppressedForCurrentPage)
        assertFalse(reset.triggeredForCurrentPage)

        val afterReset = AutoFullscreenPolicy.onPlaybackDetected(
            state = reset,
            isFullscreenActive = false,
            isMenuOpen = false,
            isErrorVisible = false
        )
        assertTrue(afterReset.shouldTrigger)
    }

    @Test
    fun toggleEnabledPreservesOtherStateFields() {
        val state = AutoFullscreenState(
            isEnabled = true,
            suppressedForCurrentPage = true,
            triggeredForCurrentPage = false
        )
        val toggledOff = AutoFullscreenPolicy.onToggleEnabled(state)
        assertFalse(toggledOff.isEnabled)
        assertTrue(toggledOff.suppressedForCurrentPage)
        assertFalse(toggledOff.triggeredForCurrentPage)

        val toggledOn = AutoFullscreenPolicy.onToggleEnabled(toggledOff)
        assertTrue(toggledOn.isEnabled)
        assertTrue(toggledOn.suppressedForCurrentPage)
    }

    @Test
    fun parsesJsTriggerResultsSafely() {
        assertEquals(FullscreenTriggerResult.ARMED, FullscreenTriggerResult.fromJsResult("\"ARMED\""))
        assertEquals(FullscreenTriggerResult.ARMED, FullscreenTriggerResult.fromJsResult("  \"armed\"  "))
        assertEquals(
            FullscreenTriggerResult.ALREADY_FULLSCREEN,
            FullscreenTriggerResult.fromJsResult("\"ALREADY_FULLSCREEN\"")
        )
        assertEquals(FullscreenTriggerResult.NOT_FOUND, FullscreenTriggerResult.fromJsResult("\"NOT_FOUND\""))
        assertEquals(FullscreenTriggerResult.NOT_FOUND, FullscreenTriggerResult.fromJsResult("null"))
        assertEquals(FullscreenTriggerResult.NOT_FOUND, FullscreenTriggerResult.fromJsResult(null))
        assertEquals(FullscreenTriggerResult.NOT_FOUND, FullscreenTriggerResult.fromJsResult(""))
        assertEquals(FullscreenTriggerResult.NOT_FOUND, FullscreenTriggerResult.fromJsResult("unexpected"))
    }
}
