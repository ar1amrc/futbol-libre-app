package com.futbolencasa.tv.domain

import kotlin.math.min

enum class CursorDirection {
    UP,
    DOWN,
    LEFT,
    RIGHT
}

data class CursorState(
    val x: Float,
    val y: Float,
    val width: Int,
    val height: Int
)

data class CursorStepResult(
    val state: CursorState,
    val scrollYDelta: Int
)

object CursorController {

    const val BASE_STEP_PX = 24f
    const val ACCEL_PER_REPEAT_PX = 4f
    const val MAX_STEP_PX = 72f
    const val SCROLL_STEP_PX = 120
    const val INACTIVITY_HIDE_MS = 5_000L

    fun center(width: Int, height: Int): CursorState {
        val safeW = width.coerceAtLeast(0)
        val safeH = height.coerceAtLeast(0)
        return CursorState(
            x = safeW / 2f,
            y = safeH / 2f,
            width = safeW,
            height = safeH
        )
    }

    fun resize(state: CursorState, newWidth: Int, newHeight: Int): CursorState {
        val safeW = newWidth.coerceAtLeast(0)
        val safeH = newHeight.coerceAtLeast(0)
        if (safeW == 0 || safeH == 0) {
            return CursorState(0f, 0f, safeW, safeH)
        }
        if (state.width <= 0 || state.height <= 0) {
            return center(safeW, safeH)
        }
        return CursorState(
            x = state.x.coerceIn(0f, (safeW - 1).toFloat()),
            y = state.y.coerceIn(0f, (safeH - 1).toFloat()),
            width = safeW,
            height = safeH
        )
    }

    fun stepSize(repeatCount: Int): Float =
        min(MAX_STEP_PX, BASE_STEP_PX + repeatCount.coerceAtLeast(0) * ACCEL_PER_REPEAT_PX)

    fun move(
        state: CursorState,
        direction: CursorDirection,
        repeatCount: Int = 0
    ): CursorStepResult {
        if (state.width <= 0 || state.height <= 0) {
            val safeState = CursorState(
                x = 0f,
                y = 0f,
                width = state.width.coerceAtLeast(0),
                height = state.height.coerceAtLeast(0)
            )
            return CursorStepResult(safeState, scrollYDelta = 0)
        }

        val maxX = (state.width - 1).toFloat()
        val maxY = (state.height - 1).toFloat()
        val step = stepSize(repeatCount)

        return when (direction) {
            CursorDirection.LEFT -> CursorStepResult(
                state = state.copy(x = (state.x - step).coerceIn(0f, maxX)),
                scrollYDelta = 0
            )
            CursorDirection.RIGHT -> CursorStepResult(
                state = state.copy(x = (state.x + step).coerceAtLeast(0f).coerceAtMost(maxX)),
                scrollYDelta = 0
            )
            CursorDirection.UP -> {
                val rawY = state.y - step
                val scroll = if (rawY < 0f) -SCROLL_STEP_PX else 0
                CursorStepResult(
                    state = state.copy(y = rawY.coerceIn(0f, maxY)),
                    scrollYDelta = scroll
                )
            }
            CursorDirection.DOWN -> {
                val rawY = state.y + step
                val scroll = if (rawY > maxY) SCROLL_STEP_PX else 0
                CursorStepResult(
                    state = state.copy(y = rawY.coerceIn(0f, maxY)),
                    scrollYDelta = scroll
                )
            }
        }
    }
}
