package com.m7md.wallrotator.engine

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/** Damped harmonic spring, integrated in fixed sub-steps (stable on 60/90/120 Hz). */
class ClockSpring(
    private val stiffness: Float,
    dampingRatio: Float,
    initial: Float = 0f,
) {
    private val damping: Float = 2f * dampingRatio * sqrt(stiffness)

    var value: Float = initial
        private set

    var velocity: Float = 0f
        private set

    var target: Float = initial

    val isSettled: Boolean
        get() = abs(value - target) < SETTLE_EPSILON && abs(velocity) < SETTLE_EPSILON

    fun snapTo(newValue: Float) {
        value = newValue
        target = newValue
        velocity = 0f
    }

    fun finish() {
        snapTo(target)
    }

    /** @return true while still moving. */
    fun step(dtSeconds: Float): Boolean {
        if (isSettled) {
            value = target
            velocity = 0f
            return false
        }
        var remaining = dtSeconds.coerceIn(0f, MAX_STEP_SECONDS)
        while (remaining > 0f) {
            val h = min(remaining, SUB_STEP_SECONDS)
            val force = -stiffness * (value - target) - damping * velocity
            velocity += force * h
            value += velocity * h
            remaining -= h
        }
        if (isSettled) {
            value = target
            velocity = 0f
            return false
        }
        return true
    }

    private companion object {
        const val SETTLE_EPSILON = 0.0015f
        const val SUB_STEP_SECONDS = 1f / 240f
        const val MAX_STEP_SECONDS = 1f / 15f
    }
}
