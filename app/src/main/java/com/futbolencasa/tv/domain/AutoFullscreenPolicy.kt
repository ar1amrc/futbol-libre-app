package com.futbolencasa.tv.domain

data class AutoFullscreenState(
    val isEnabled: Boolean = true,
    val suppressedForCurrentPage: Boolean = false,
    val triggeredForCurrentPage: Boolean = false
)

data class AutoFullscreenDecision(
    val shouldTrigger: Boolean,
    val nextState: AutoFullscreenState
)

object AutoFullscreenPolicy {

    const val TRIGGER_DELAY_MS = 350L

    fun onPlaybackDetected(
        state: AutoFullscreenState,
        isFullscreenActive: Boolean,
        isMenuOpen: Boolean,
        isErrorVisible: Boolean
    ): AutoFullscreenDecision {
        val canTrigger = state.isEnabled &&
            !state.suppressedForCurrentPage &&
            !state.triggeredForCurrentPage &&
            !isFullscreenActive &&
            !isMenuOpen &&
            !isErrorVisible

        return if (canTrigger) {
            AutoFullscreenDecision(
                shouldTrigger = true,
                nextState = state.copy(triggeredForCurrentPage = true)
            )
        } else {
            AutoFullscreenDecision(
                shouldTrigger = false,
                nextState = state
            )
        }
    }

    fun onManualFullscreenExit(state: AutoFullscreenState): AutoFullscreenState =
        state.copy(suppressedForCurrentPage = true)

    fun onPageReset(state: AutoFullscreenState): AutoFullscreenState =
        state.copy(
            suppressedForCurrentPage = false,
            triggeredForCurrentPage = false
        )

    fun onToggleEnabled(state: AutoFullscreenState): AutoFullscreenState =
        state.copy(isEnabled = !state.isEnabled)
}
