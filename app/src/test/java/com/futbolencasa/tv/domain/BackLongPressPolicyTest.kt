package com.futbolencasa.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackLongPressPolicyTest {

    @Test
    fun shortPressStartsTimerAndTriggersShortActionOnRelease() {
        val down = BackLongPressPolicy.onBackDown(
            state = BackLongPressPolicy.reset(),
            isMenuOpen = false,
            isBlockingOverlayVisible = false,
            nowMs = 1_000L,
            repeatCount = 0
        )
        assertEquals(BackPressDecision.START_TIMER, down.decision)
        assertTrue(down.state.isTracking)
        assertFalse(down.state.longPressTriggered)

        val repeatBeforeThreshold = BackLongPressPolicy.onBackDown(
            state = down.state,
            isMenuOpen = false,
            isBlockingOverlayVisible = false,
            nowMs = 1_599L,
            repeatCount = 1
        )
        assertEquals(BackPressDecision.IGNORE, repeatBeforeThreshold.decision)

        val up = BackLongPressPolicy.onBackUp(repeatBeforeThreshold.state)
        assertEquals(BackPressDecision.SHORT_PRESS_ACTION, up.decision)
        assertFalse(up.state.isTracking)
        assertFalse(up.state.longPressTriggered)
    }

    @Test
    fun longPressViaTimerOpensMenuAndSuppressesRelease() {
        val down = BackLongPressPolicy.onBackDown(
            state = BackLongPressPolicy.reset(),
            isMenuOpen = false,
            isBlockingOverlayVisible = false,
            nowMs = 2_000L,
            repeatCount = 0
        )
        val timeout = BackLongPressPolicy.onLongPressTimeout(down.state)
        assertEquals(BackPressDecision.OPEN_MENU, timeout.decision)
        assertTrue(timeout.state.longPressTriggered)

        val duplicateRepeat = BackLongPressPolicy.onBackDown(
            state = timeout.state,
            isMenuOpen = false,
            isBlockingOverlayVisible = false,
            nowMs = 2_700L,
            repeatCount = 2
        )
        assertEquals(BackPressDecision.IGNORE, duplicateRepeat.decision)

        val up = BackLongPressPolicy.onBackUp(duplicateRepeat.state)
        assertEquals(BackPressDecision.IGNORE, up.decision)
        assertFalse(up.state.isTracking)
    }

    @Test
    fun longPressViaKeyRepeatAtThresholdOpensMenuOnceAndSuppressesTimerAndRelease() {
        val down = BackLongPressPolicy.onBackDown(
            state = BackLongPressPolicy.reset(),
            isMenuOpen = false,
            isBlockingOverlayVisible = false,
            nowMs = 5_000L,
            repeatCount = 0
        )
        val repeatAtThreshold = BackLongPressPolicy.onBackDown(
            state = down.state,
            isMenuOpen = false,
            isBlockingOverlayVisible = false,
            nowMs = 5_600L,
            repeatCount = 3
        )
        assertEquals(BackPressDecision.OPEN_MENU, repeatAtThreshold.decision)
        assertTrue(repeatAtThreshold.state.longPressTriggered)

        val lateTimeout = BackLongPressPolicy.onLongPressTimeout(repeatAtThreshold.state)
        assertEquals(BackPressDecision.IGNORE, lateTimeout.decision)

        val up = BackLongPressPolicy.onBackUp(lateTimeout.state)
        assertEquals(BackPressDecision.IGNORE, up.decision)
    }

    @Test
    fun openMenuOrBlockingOverlayExecutesShortPressImmediatelyWithoutTimer() {
        val menuDown = BackLongPressPolicy.onBackDown(
            state = BackLongPressPolicy.reset(),
            isMenuOpen = true,
            isBlockingOverlayVisible = false,
            nowMs = 1_000L,
            repeatCount = 0
        )
        assertEquals(BackPressDecision.SHORT_PRESS_ACTION, menuDown.decision)
        assertFalse(menuDown.state.isTracking)

        val overlayDown = BackLongPressPolicy.onBackDown(
            state = BackLongPressPolicy.reset(),
            isMenuOpen = false,
            isBlockingOverlayVisible = true,
            nowMs = 1_000L,
            repeatCount = 0
        )
        assertEquals(BackPressDecision.SHORT_PRESS_ACTION, overlayDown.decision)

        val repeatWhileOpen = BackLongPressPolicy.onBackDown(
            state = BackLongPressPolicy.reset(),
            isMenuOpen = true,
            isBlockingOverlayVisible = false,
            nowMs = 1_700L,
            repeatCount = 1
        )
        assertEquals(BackPressDecision.IGNORE, repeatWhileOpen.decision)
    }

    @Test
    fun untrackedUpPassesThroughAndTimeoutWhileIdleOrMenuOpenIsIgnored() {
        assertEquals(BackPressDecision.PASS_THROUGH, BackLongPressPolicy.onBackUp(BackLongPressPolicy.reset()).decision)
        assertEquals(BackPressDecision.IGNORE, BackLongPressPolicy.onLongPressTimeout(BackLongPressPolicy.reset()).decision)

        val tracking = BackLongPressPolicy.onBackDown(
            state = BackLongPressPolicy.reset(),
            isMenuOpen = false,
            isBlockingOverlayVisible = false,
            nowMs = 100L
        ).state
        assertEquals(
            BackPressDecision.IGNORE,
            BackLongPressPolicy.onLongPressTimeout(tracking, isMenuOpen = true).decision
        )
    }
}
