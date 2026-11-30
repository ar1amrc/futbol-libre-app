package com.futbolencasa.tv.domain.model

import com.futbolencasa.tv.domain.CursorDirection

sealed class RemoteAction {
    data object NavigateBack : RemoteAction()
    data object ExitFullscreen : RemoteAction()
    data object WarnExit : RemoteAction()
    data object ExitApp : RemoteAction()
    data object OpenMenu : RemoteAction()
    data object CloseMenu : RemoteAction()
    data object Reload : RemoteAction()
    data object ToggleCursor : RemoteAction()
    data class MoveCursor(val direction: CursorDirection, val repeatCount: Int) : RemoteAction()
    data object ClickCursor : RemoteAction()
    data object PassThrough : RemoteAction()
}
