package com.futbolencasa.tv.domain

import com.futbolencasa.tv.domain.model.RemoteAction
import com.futbolencasa.tv.domain.model.RemoteKey

data class ViewerKeyState(
    val isMenuOpen: Boolean,
    val isErrorVisible: Boolean,
    val canGoBack: Boolean,
    val lastRootBackPressMs: Long?,
    val isFullscreenVideo: Boolean = false,
    val isCursorEnabled: Boolean = false
)

data class KeyMappingResult(
    val action: RemoteAction,
    val nextLastRootBackPressMs: Long?
)

object RemoteKeyMapper {

    const val DEFAULT_EXIT_WINDOW_MS = 2_000L

    fun map(
        key: RemoteKey,
        state: ViewerKeyState,
        nowMs: Long,
        exitWindowMs: Long = DEFAULT_EXIT_WINDOW_MS,
        repeatCount: Int = 0
    ): KeyMappingResult {
        if (state.isMenuOpen) {
            val action = when (key) {
                RemoteKey.BACK, RemoteKey.MENU -> RemoteAction.CloseMenu
                else -> RemoteAction.PassThrough
            }
            return KeyMappingResult(action = action, nextLastRootBackPressMs = null)
        }

        if (state.isFullscreenVideo && key == RemoteKey.BACK) {
            return KeyMappingResult(RemoteAction.ExitFullscreen, null)
        }

        if (key == RemoteKey.FAST_FORWARD) {
            val action = if (state.isErrorVisible) {
                RemoteAction.PassThrough
            } else {
                RemoteAction.ToggleCursor
            }
            return KeyMappingResult(action, state.lastRootBackPressMs)
        }

        return when (key) {
            RemoteKey.MENU -> KeyMappingResult(RemoteAction.OpenMenu, null)
            RemoteKey.REWIND -> KeyMappingResult(RemoteAction.Reload, null)
            RemoteKey.BACK -> mapBackKey(state, nowMs, exitWindowMs)
            RemoteKey.UP, RemoteKey.DOWN, RemoteKey.LEFT, RemoteKey.RIGHT -> {
                if (state.isCursorEnabled && !state.isErrorVisible) {
                    KeyMappingResult(
                        RemoteAction.MoveCursor(key.toCursorDirection(), repeatCount),
                        state.lastRootBackPressMs
                    )
                } else {
                    KeyMappingResult(RemoteAction.PassThrough, state.lastRootBackPressMs)
                }
            }
            RemoteKey.CENTER -> {
                if (state.isCursorEnabled && !state.isErrorVisible) {
                    KeyMappingResult(RemoteAction.ClickCursor, state.lastRootBackPressMs)
                } else {
                    KeyMappingResult(RemoteAction.PassThrough, state.lastRootBackPressMs)
                }
            }
            else -> KeyMappingResult(RemoteAction.PassThrough, state.lastRootBackPressMs)
        }
    }

    private fun mapBackKey(
        state: ViewerKeyState,
        nowMs: Long,
        exitWindowMs: Long
    ): KeyMappingResult {
        if (state.canGoBack) {
            return KeyMappingResult(RemoteAction.NavigateBack, null)
        }
        val previous = state.lastRootBackPressMs
        val isWithinWindow = previous != null &&
            nowMs >= previous &&
            (nowMs - previous) <= exitWindowMs
        return if (isWithinWindow) {
            KeyMappingResult(RemoteAction.ExitApp, null)
        } else {
            KeyMappingResult(RemoteAction.WarnExit, nowMs)
        }
    }

    private fun RemoteKey.toCursorDirection(): CursorDirection = when (this) {
        RemoteKey.UP -> CursorDirection.UP
        RemoteKey.DOWN -> CursorDirection.DOWN
        RemoteKey.LEFT -> CursorDirection.LEFT
        RemoteKey.RIGHT -> CursorDirection.RIGHT
        else -> throw IllegalArgumentException("Unsupported direction key: $this")
    }
}
