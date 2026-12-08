package com.m7md.wallrotator.core.model

import androidx.compose.runtime.Immutable

/** When the lock-screen wallpaper should change. */
@Immutable
sealed interface RotationTrigger {

    /** Every N minutes. < 15 → AlarmManager, >= 15 → WorkManager periodic work. */
    data class Every(val minutes: Int) : RotationTrigger {
        companion object {
            const val MIN_MINUTES: Int = 1
            const val MAX_MINUTES: Int = 1440
            const val WORK_MANAGER_THRESHOLD: Int = 15

            fun of(minutes: Int): Every = Every(minutes.coerceIn(MIN_MINUTES, MAX_MINUTES))
        }
    }

    /** Every time the screen turns on (handled by the wallpaper engine). */
    data object OnScreenOn : RotationTrigger
}

/** SHUFFLE never repeats an item until the whole cycle is shown. */
enum class RotationMode { SEQUENTIAL, SHUFFLE }

@Immutable
data class RotationSettings(
    val enabled: Boolean = false,
    val trigger: RotationTrigger = RotationTrigger.Every(15),
    val mode: RotationMode = RotationMode.SEQUENTIAL,
)
