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
        KeyEvent.KEYCODE_NUMPAD_ENTER -> RemoteKey.CENTER
        KeyEvent.KEYCODE_BACK -> RemoteKey.BACK
        KeyEvent.KEYCODE_MENU -> RemoteKey.MENU
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> RemoteKey.PLAY_PAUSE
        KeyEvent.KEYCODE_MEDIA_REWIND -> RemoteKey.REWIND
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> RemoteKey.FAST_FORWARD
        else -> RemoteKey.OTHER
    }
}
