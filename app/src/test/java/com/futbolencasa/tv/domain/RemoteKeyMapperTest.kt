package com.futbolencasa.tv.domain

import com.futbolencasa.tv.domain.model.RemoteAction
import com.futbolencasa.tv.domain.model.RemoteKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteKeyMapperTest {

    @Test
    fun whenMenuIsOpenBackAndMenuCloseItAndOthersPassThrough() {
        val state = ViewerKeyState(
            isMenuOpen = true,
            isErrorVisible = false,
            canGoBack = true,
            lastRootBackPressMs = 1_000L
        )

        val backRes = RemoteKeyMapper.map(RemoteKey.BACK, state, nowMs = 1_500L)
        assertEquals(RemoteAction.CloseMenu, backRes.action)
        assertNull(backRes.nextLastRootBackPressMs)

        val menuRes = RemoteKeyMapper.map(RemoteKey.MENU, state, nowMs = 1_500L)
        assertEquals(RemoteAction.CloseMenu, menuRes.action)
        assertNull(menuRes.nextLastRootBackPressMs)

        listOf(RemoteKey.UP, RemoteKey.DOWN, RemoteKey.CENTER, RemoteKey.REWIND).forEach { key ->
            val res = RemoteKeyMapper.map(key, state, nowMs = 1_500L)
            assertEquals(RemoteAction.PassThrough, res.action)
            assertNull(res.nextLastRootBackPressMs)
        }
    }

    @Test
    fun whenErrorIsVisibleMenuRewindDpadAndDoubleBackBehaveCorrectly() {
        val baseState = ViewerKeyState(
            isMenuOpen = false,
            isErrorVisible = true,
            canGoBack = false,
            lastRootBackPressMs = null
        )

        assertEquals(RemoteAction.OpenMenu, RemoteKeyMapper.map(RemoteKey.MENU, baseState, 1_000L).action)
        assertEquals(RemoteAction.Reload, RemoteKeyMapper.map(RemoteKey.REWIND, baseState, 1_000L).action)

        listOf(RemoteKey.UP, RemoteKey.DOWN, RemoteKey.LEFT, RemoteKey.RIGHT, RemoteKey.CENTER).forEach { key ->
            assertEquals(RemoteAction.PassThrough, RemoteKeyMapper.map(key, baseState, 1_000L).action)
        }

        val firstBack = RemoteKeyMapper.map(RemoteKey.BACK, baseState, 5_000L)
        assertEquals(RemoteAction.WarnExit, firstBack.action)
        assertEquals(5_000L, firstBack.nextLastRootBackPressMs)

        val secondBack = RemoteKeyMapper.map(
            RemoteKey.BACK,
            baseState.copy(lastRootBackPressMs = firstBack.nextLastRootBackPressMs),
            7_000L
        )
        assertEquals(RemoteAction.ExitApp, secondBack.action)
        assertNull(secondBack.nextLastRootBackPressMs)
    }

    @Test
    fun normalViewerHandlesMenuRewindAndBackWithHistory() {
        val stateWithHistory = ViewerKeyState(
            isMenuOpen = false,
            isErrorVisible = false,
            canGoBack = true,
            lastRootBackPressMs = 900L
        )

        assertEquals(RemoteAction.OpenMenu, RemoteKeyMapper.map(RemoteKey.MENU, stateWithHistory, 1_000L).action)
        assertEquals(RemoteAction.Reload, RemoteKeyMapper.map(RemoteKey.REWIND, stateWithHistory, 1_000L).action)

        val backResult = RemoteKeyMapper.map(RemoteKey.BACK, stateWithHistory, 1_000L)
        assertEquals(RemoteAction.NavigateBack, backResult.action)
        assertNull(backResult.nextLastRootBackPressMs)
    }

    @Test
    fun rootBackDoublePressWindowEdgesAndNegativeClockJump() {
        val first = RemoteKeyMapper.map(
            RemoteKey.BACK,
            ViewerKeyState(isMenuOpen = false, isErrorVisible = false, canGoBack = false, lastRootBackPressMs = null),
            nowMs = 10_000L
        )
        assertEquals(RemoteAction.WarnExit, first.action)
        assertEquals(10_000L, first.nextLastRootBackPressMs)

        val rooted = ViewerKeyState(
            isMenuOpen = false,
            isErrorVisible = false,
            canGoBack = false,
            lastRootBackPressMs = 10_000L
        )

        // Exact 0ms, 1500ms, 2000ms -> ExitApp
        listOf(10_000L, 11_500L, 12_000L).forEach { t ->
            val res = RemoteKeyMapper.map(RemoteKey.BACK, rooted, nowMs = t)
            assertEquals("Debe salir en t=$t", RemoteAction.ExitApp, res.action)
            assertNull(res.nextLastRootBackPressMs)
        }

        // 2001ms -> expired, WarnExit again
        val expired = RemoteKeyMapper.map(RemoteKey.BACK, rooted, nowMs = 12_001L)
        assertEquals(RemoteAction.WarnExit, expired.action)
        assertEquals(12_001L, expired.nextLastRootBackPressMs)

        // Negative clock jump -> WarnExit
        val negativeJump = RemoteKeyMapper.map(RemoteKey.BACK, rooted, nowMs = 9_999L)
        assertEquals(RemoteAction.WarnExit, negativeJump.action)
        assertEquals(9_999L, negativeJump.nextLastRootBackPressMs)
    }

    @Test
    fun otherKeysPassThroughPreservingLastRootBackPress() {
        val state = ViewerKeyState(
            isMenuOpen = false,
            isErrorVisible = false,
            canGoBack = false,
            lastRootBackPressMs = 4_200L
        )

        listOf(
            RemoteKey.UP,
            RemoteKey.DOWN,
            RemoteKey.LEFT,
            RemoteKey.RIGHT,
            RemoteKey.CENTER,
            RemoteKey.PLAY_PAUSE,
            RemoteKey.OTHER
        ).forEach { key ->
            val res = RemoteKeyMapper.map(key, state, nowMs = 4_500L)
            assertEquals(RemoteAction.PassThrough, res.action)
            assertEquals(4_200L, res.nextLastRootBackPressMs)
        }
    }

    @Test
    fun fullscreenVideoBackExitsFullscreenWhileMenuTakesPriority() {
        val fullscreenState = ViewerKeyState(
            isMenuOpen = false,
            isErrorVisible = false,
            canGoBack = true,
            lastRootBackPressMs = 500L,
            isFullscreenVideo = true
        )

        val backRes = RemoteKeyMapper.map(RemoteKey.BACK, fullscreenState, nowMs = 1_000L)
        assertEquals(RemoteAction.ExitFullscreen, backRes.action)
        assertNull(backRes.nextLastRootBackPressMs)

        val menuRes = RemoteKeyMapper.map(RemoteKey.MENU, fullscreenState, nowMs = 1_000L)
        assertEquals(RemoteAction.OpenMenu, menuRes.action)
        assertNull(menuRes.nextLastRootBackPressMs)

        val menuAndFullscreen = fullscreenState.copy(isMenuOpen = true)
        val closeMenuRes = RemoteKeyMapper.map(RemoteKey.BACK, menuAndFullscreen, nowMs = 1_000L)
        assertEquals(RemoteAction.CloseMenu, closeMenuRes.action)
        assertNull(closeMenuRes.nextLastRootBackPressMs)
    }

    @Test
    fun cursorModeMapsDpadCenterAndFastForwardWhilePreservingNavigationAndOverlayPriority() {
        val disabledState = ViewerKeyState(
            isMenuOpen = false,
            isErrorVisible = false,
            canGoBack = true,
            lastRootBackPressMs = 900L,
            isCursorEnabled = false
        )
        listOf(RemoteKey.UP, RemoteKey.DOWN, RemoteKey.LEFT, RemoteKey.RIGHT, RemoteKey.CENTER).forEach { key ->
            assertEquals(RemoteAction.PassThrough, RemoteKeyMapper.map(key, disabledState, 1_000L).action)
        }
        assertEquals(RemoteAction.ToggleCursor, RemoteKeyMapper.map(RemoteKey.FAST_FORWARD, disabledState, 1_000L).action)

        val enabledState = disabledState.copy(isCursorEnabled = true)
        assertEquals(
            RemoteAction.MoveCursor(CursorDirection.UP, 5),
            RemoteKeyMapper.map(RemoteKey.UP, enabledState, 1_000L, repeatCount = 5).action
        )
        assertEquals(
            RemoteAction.MoveCursor(CursorDirection.RIGHT, 2),
            RemoteKeyMapper.map(RemoteKey.RIGHT, enabledState, 1_000L, repeatCount = 2).action
        )
        val clickRes = RemoteKeyMapper.map(RemoteKey.CENTER, enabledState, 1_000L)
        assertEquals(RemoteAction.ClickCursor, clickRes.action)
        assertEquals(900L, clickRes.nextLastRootBackPressMs)
        assertEquals(RemoteAction.ToggleCursor, RemoteKeyMapper.map(RemoteKey.FAST_FORWARD, enabledState, 1_000L).action)
        assertEquals(RemoteAction.NavigateBack, RemoteKeyMapper.map(RemoteKey.BACK, enabledState, 1_000L).action)
        assertEquals(RemoteAction.OpenMenu, RemoteKeyMapper.map(RemoteKey.MENU, enabledState, 1_000L).action)
        assertEquals(RemoteAction.Reload, RemoteKeyMapper.map(RemoteKey.REWIND, enabledState, 1_000L).action)

        val fullscreenCursor = enabledState.copy(isFullscreenVideo = true)
        assertEquals(
            RemoteAction.MoveCursor(CursorDirection.DOWN, 1),
            RemoteKeyMapper.map(RemoteKey.DOWN, fullscreenCursor, 1_000L, repeatCount = 1).action
        )
        assertEquals(RemoteAction.ClickCursor, RemoteKeyMapper.map(RemoteKey.CENTER, fullscreenCursor, 1_000L).action)
        assertEquals(RemoteAction.ToggleCursor, RemoteKeyMapper.map(RemoteKey.FAST_FORWARD, fullscreenCursor, 1_000L).action)
        assertEquals(RemoteAction.ExitFullscreen, RemoteKeyMapper.map(RemoteKey.BACK, fullscreenCursor, 1_000L).action)

        val menuOpenCursor = enabledState.copy(isMenuOpen = true)
        listOf(RemoteKey.UP, RemoteKey.CENTER, RemoteKey.FAST_FORWARD).forEach { key ->
            assertEquals(RemoteAction.PassThrough, RemoteKeyMapper.map(key, menuOpenCursor, 1_000L).action)
        }

        val errorOpenCursor = enabledState.copy(isErrorVisible = true)
        listOf(RemoteKey.UP, RemoteKey.CENTER, RemoteKey.FAST_FORWARD).forEach { key ->
            assertEquals(RemoteAction.PassThrough, RemoteKeyMapper.map(key, errorOpenCursor, 1_000L).action)
        }
    }
}
