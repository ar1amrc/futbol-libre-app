package com.futbolencasa.tv.ui

import android.view.KeyEvent
import com.futbolencasa.tv.domain.model.RemoteKey

object KeyEventAdapter {

    fun fromKeyCode(keyCode: Int): RemoteKey = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP -> RemoteKey.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> RemoteKey.DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> RemoteKey.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> RemoteKey.RIGHT
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BUTTON_A -> RemoteKey.CENTER
        KeyEvent.KEYCODE_BACK,
        KeyEvent.KEYCODE_ESCAPE,
        KeyEvent.KEYCODE_BUTTON_B -> RemoteKey.BACK
        KeyEvent.KEYCODE_MENU,
        KeyEvent.KEYCODE_INFO,
        KeyEvent.KEYCODE_SETTINGS,
        KeyEvent.KEYCODE_GUIDE,
        KeyEvent.KEYCODE_BOOKMARK,
        KeyEvent.KEYCODE_BUTTON_START,
        KeyEvent.KEYCODE_BUTTON_X -> RemoteKey.MENU
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> RemoteKey.PLAY_PAUSE
        KeyEvent.KEYCODE_MEDIA_REWIND,
        KeyEvent.KEYCODE_F5,
        KeyEvent.KEYCODE_REFRESH,
        KeyEvent.KEYCODE_PROG_RED -> RemoteKey.REWIND
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
        KeyEvent.KEYCODE_PROG_BLUE,
        KeyEvent.KEYCODE_PROG_YELLOW -> RemoteKey.FAST_FORWARD
        else -> RemoteKey.OTHER
    }

    fun isBackEquivalent(keyCode: Int): Boolean =
        keyCode == KeyEvent.KEYCODE_BACK ||
            keyCode == KeyEvent.KEYCODE_ESCAPE ||
            keyCode == KeyEvent.KEYCODE_BUTTON_B
}
