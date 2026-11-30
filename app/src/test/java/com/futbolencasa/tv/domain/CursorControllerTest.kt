package com.futbolencasa.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CursorControllerTest {

    @Test
    fun centerPlacesCursorAtViewportMiddleAndClampsNegativeDimensions() {
        assertEquals(
            CursorState(x = 960f, y = 540f, width = 1920, height = 1080),
            CursorController.center(1920, 1080)
        )
        assertEquals(
            CursorState(x = 0f, y = 0f, width = 0, height = 0),
            CursorController.center(-100, -50)
        )
    }

    @Test
    fun resizeCentersFromZeroAndClampsExistingCoordinates() {
        val fromZero = CursorController.resize(CursorState(0f, 0f, 0, 0), 1920, 1080)
        assertEquals(CursorState(960f, 540f, 1920, 1080), fromZero)

        val clamped = CursorController.resize(CursorState(1800f, 1000f, 1920, 1080), 1280, 720)
        assertEquals(CursorState(1279f, 719f, 1280, 720), clamped)

        val zeroTarget = CursorController.resize(CursorState(500f, 500f, 1920, 1080), 0, 0)
        assertEquals(CursorState(0f, 0f, 0, 0), zeroTarget)
    }

    @Test
    fun stepSizeAcceleratesWithRepeatCountAndCapsAtMax() {
        assertEquals(CursorController.BASE_STEP_PX, CursorController.stepSize(-1), 0.001f)
        assertEquals(CursorController.BASE_STEP_PX, CursorController.stepSize(0), 0.001f)
        assertEquals(28f, CursorController.stepSize(1), 0.001f)
        assertEquals(44f, CursorController.stepSize(5), 0.001f)
        assertEquals(CursorController.MAX_STEP_PX, CursorController.stepSize(100), 0.001f)
    }

    @Test
    fun moveUpdatesCoordinatesClampsHorizontalEdgesAndScrollsOnVerticalEdges() {
        val center = CursorController.center(1920, 1080)

        val right = CursorController.move(center, CursorDirection.RIGHT, repeatCount = 0)
        assertEquals(984f, right.state.x, 0.001f)
        assertEquals(540f, right.state.y, 0.001f)
        assertEquals(0, right.scrollYDelta)

        val leftEdge = CursorController.move(
            CursorState(10f, 540f, 1920, 1080),
            CursorDirection.LEFT
        )
        assertEquals(0f, leftEdge.state.x, 0.001f)
        assertEquals(0, leftEdge.scrollYDelta)

        val rightEdge = CursorController.move(
            CursorState(1910f, 540f, 1920, 1080),
            CursorDirection.RIGHT
        )
        assertEquals(1919f, rightEdge.state.x, 0.001f)
        assertEquals(0, rightEdge.scrollYDelta)

        val topEdge = CursorController.move(
            CursorState(960f, 10f, 1920, 1080),
            CursorDirection.UP
        )
        assertEquals(0f, topEdge.state.y, 0.001f)
        assertEquals(-CursorController.SCROLL_STEP_PX, topEdge.scrollYDelta)

        val bottomEdge = CursorController.move(
            CursorState(960f, 1070f, 1920, 1080),
            CursorDirection.DOWN
        )
        assertEquals(1079f, bottomEdge.state.y, 0.001f)
        assertEquals(CursorController.SCROLL_STEP_PX, bottomEdge.scrollYDelta)

        val zeroViewport = CursorController.move(CursorState(0f, 0f, 0, 0), CursorDirection.DOWN)
        assertEquals(CursorState(0f, 0f, 0, 0), zeroViewport.state)
        assertEquals(0, zeroViewport.scrollYDelta)
    }
}
