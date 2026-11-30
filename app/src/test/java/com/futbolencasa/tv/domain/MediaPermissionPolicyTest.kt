package com.futbolencasa.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaPermissionPolicyTest {

    @Test
    fun grantsProtectedMediaIdOnlyWhenRequested() {
        val allowed = MediaPermissionPolicy.allowedResources(
            arrayOf(MediaPermissionPolicy.PROTECTED_MEDIA_ID)
        )
        assertEquals(listOf(MediaPermissionPolicy.PROTECTED_MEDIA_ID), allowed)
    }

    @Test
    fun filtersOutCameraMicrophoneAndUnknownResources() {
        val allowed = MediaPermissionPolicy.allowedResources(
            arrayOf(
                "android.webkit.resource.VIDEO_CAPTURE",
                MediaPermissionPolicy.PROTECTED_MEDIA_ID,
                "android.webkit.resource.AUDIO_CAPTURE",
                "android.webkit.resource.MIDI_SYSEX"
            )
        )
        assertEquals(listOf(MediaPermissionPolicy.PROTECTED_MEDIA_ID), allowed)
    }

    @Test
    fun returnsEmptyListWhenProtectedMediaIdIsNotRequested() {
        assertEquals(
            emptyList<String>(),
            MediaPermissionPolicy.allowedResources(
                arrayOf(
                    "android.webkit.resource.VIDEO_CAPTURE",
                    "android.webkit.resource.AUDIO_CAPTURE"
                )
            )
        )
        assertEquals(emptyList<String>(), MediaPermissionPolicy.allowedResources(emptyArray()))
    }
}
