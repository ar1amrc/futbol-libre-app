package com.futbolencasa.tv.domain

data class BackPressState(
    val isTracking: Boolean = false,
    val longPressTriggered: Boolean = false,
    val downAtMs: Long? = null
)

enum class BackPressDecision {
    START_TIMER,
    OPEN_MENU,
    SHORT_PRESS_ACTION,
    PASS_THROUGH,
    IGNORE
}

data class BackPressTransition(
    val state: BackPressState,
    val decision: BackPressDecision
)

object BackLongPressPolicy {

    const val LONG_PRESS_THRESHOLD_MS = 600L

    fun onBackDown(
        state: BackPressState,
        isMenuOpen: Boolean,
        isBlockingOverlayVisible: Boolean,
        nowMs: Long,
        repeatCount: Int = 0
    ): BackPressTransition {
        if (isMenuOpen || isBlockingOverlayVisible) {
            return if (repeatCount == 0) {
                BackPressTransition(reset(), BackPressDecision.SHORT_PRESS_ACTION)
            } else {
                BackPressTransition(state, BackPressDecision.IGNORE)
            }
        }

        if (repeatCount == 0 && !state.isTracking) {
            return BackPressTransition(
                state = BackPressState(
                    isTracking = true,
                    longPressTriggered = false,
                    downAtMs = nowMs
                ),
                decision = BackPressDecision.START_TIMER
            )
        }

        if (state.isTracking) {
            if (state.longPressTriggered) {
                return BackPressTransition(state, BackPressDecision.IGNORE)
            }
            val downAt = state.downAtMs
            if (downAt != null && nowMs >= downAt && (nowMs - downAt) >= LONG_PRESS_THRESHOLD_MS) {
                return BackPressTransition(
                    state = state.copy(longPressTriggered = true),
                    decision = BackPressDecision.OPEN_MENU
                )
            }
        }

        return BackPressTransition(state, BackPressDecision.IGNORE)
    }

    fun onLongPressTimeout(
        state: BackPressState,
        isMenuOpen: Boolean = false,
        isBlockingOverlayVisible: Boolean = false
    ): BackPressTransition {
        if (!state.isTracking || state.longPressTriggered || isMenuOpen || isBlockingOverlayVisible) {
            return BackPressTransition(state, BackPressDecision.IGNORE)
        }
        return BackPressTransition(
            state = state.copy(longPressTriggered = true),
            decision = BackPressDecision.OPEN_MENU
        )
    }

    fun onBackUp(state: BackPressState): BackPressTransition {
        if (!state.isTracking) {
            return BackPressTransition(reset(), BackPressDecision.PASS_THROUGH)
        }
        val decision = if (state.longPressTriggered) {
            BackPressDecision.IGNORE
        } else {
            BackPressDecision.SHORT_PRESS_ACTION
        }
        return BackPressTransition(reset(), decision)
    }

    fun reset(): BackPressState = BackPressState()
}
