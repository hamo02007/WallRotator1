package com.m7md.wallrotator.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockSpringTest {

    @Test
    fun springSettlesOnTarget() {
        val spring = ClockSpring(stiffness = 260f, dampingRatio = 0.62f)
        spring.target = 1f
        repeat(240) { spring.step(1f / 60f) }
        assertTrue(spring.isSettled)
        assertEquals(1f, spring.value, 0.0001f)
    }

    @Test
    fun criticallyDampedSpringNeverOvershoots() {
        val spring = ClockSpring(stiffness = 320f, dampingRatio = 1f)
        spring.target = 1f
        repeat(240) {
            spring.step(1f / 60f)
            assertTrue(spring.value <= 1.0001f)
        }
    }
}
