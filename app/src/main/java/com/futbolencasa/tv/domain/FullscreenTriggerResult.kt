package com.futbolencasa.tv.domain

import java.util.Locale

enum class FullscreenTriggerResult {
    ARMED,
    ALREADY_FULLSCREEN,
    NOT_FOUND;

    companion object {
        fun fromJsResult(raw: String?): FullscreenTriggerResult {
            val normalized = raw
                ?.trim()
                ?.trim('"')
                ?.uppercase(Locale.ROOT)
                ?: return NOT_FOUND

            return when (normalized) {
                "ARMED" -> ARMED
                "ALREADY_FULLSCREEN" -> ALREADY_FULLSCREEN
                else -> NOT_FOUND
            }
        }
    }
}
