package com.m7md.wallrotator.core.model

import androidx.compose.runtime.Immutable

enum class ClockLayout {
    HORIZONTAL,
    VERTICAL_STACKED,
    ANALOG_CLASSIC,
    ANALOG_MINIMAL,
    DUAL;

    val isAnalog: Boolean
        get() = this == ANALOG_CLASSIC || this == ANALOG_MINIMAL
}

enum class SecondHandMode { SWEEP, TICK }

/**
 * The 8 iOS lock-screen font styles. [fontResName] is a file in res/font/ downloaded at
 * build time; when missing, the renderer falls back to [fallbackFamily].
 */
enum class ClockFontStyle(
    val fontResName: String,
    val defaultWeight: Int,
    val minWeight: Int,
    val maxWeight: Int,
    val supportsWidthAxis: Boolean,
    val outlined: Boolean,
    val fallbackFamily: String,
) {
    BOLD("clock_flex", 800, 100, 1000, true, false, "sans-serif-black"),
    LIGHT("clock_flex", 200, 100, 1000, true, false, "sans-serif-thin"),
    ROUNDED("clock_rounded", 800, 200, 1000, false, false, "sans-serif-medium"),
    STENCIL("clock_stencil", 400, 400, 400, false, false, "sans-serif-black"),
    SERIF("clock_serif", 500, 400, 900, false, false, "serif"),
    SERIF_HEAVY("clock_serif", 900, 400, 900, false, false, "serif"),
    SLAB("clock_slab", 700, 100, 900, false, false, "serif"),
    RAILS("clock_flex", 700, 100, 1000, true, true, "sans-serif-black"),
}

/** Positions are fractions of the screen (0..1) of the clock center. */
@Immutable
data class ClockSettings(
    val layout: ClockLayout = ClockLayout.HORIZONTAL,
    val font: ClockFontStyle = ClockFontStyle.BOLD,
    val weight: Int = ClockFontStyle.BOLD.defaultWeight,
    val sizeScale: Float = 1f,
    val stretch: Float = 1f,
    val color: Int = DEFAULT_COLOR,
    val alpha: Float = 1f,
    val positionX: Float = 0.5f,
    val positionY: Float = 0.2f,
    val secondHand: SecondHandMode = SecondHandMode.SWEEP,
    val showSeconds: Boolean = true,
    val showDate: Boolean = true,
    val use24Hour: Boolean = false,
    val secondaryZoneId: String = DEFAULT_SECONDARY_ZONE,
    val reactToNotifications: Boolean = true,
) {
    fun normalized(): ClockSettings = copy(
        weight = weight.coerceIn(font.minWeight, font.maxWeight),
        sizeScale = sizeScale.coerceIn(SIZE_MIN, SIZE_MAX),
        stretch = stretch.coerceIn(STRETCH_MIN, STRETCH_MAX),
        alpha = alpha.coerceIn(ALPHA_MIN, ALPHA_MAX),
        positionX = positionX.coerceIn(0f, 1f),
        positionY = positionY.coerceIn(0f, 1f),
        secondaryZoneId = secondaryZoneId.ifBlank { DEFAULT_SECONDARY_ZONE },
    )

    fun withFont(newFont: ClockFontStyle): ClockSettings =
        copy(font = newFont, weight = newFont.defaultWeight).normalized()

    val needsContinuousFrames: Boolean
        get() = layout.isAnalog && showSeconds && secondHand == SecondHandMode.SWEEP

    companion object {
        const val DEFAULT_COLOR: Int = -0x1
        const val DEFAULT_SECONDARY_ZONE: String = "Asia/Riyadh"
        const val SIZE_MIN: Float = 0.5f
        const val SIZE_MAX: Float = 1.8f
        const val STRETCH_MIN: Float = 0.6f
        const val STRETCH_MAX: Float = 2.0f
        const val ALPHA_MIN: Float = 0.2f
        const val ALPHA_MAX: Float = 1f
        const val NOTIFICATION_SCALE: Float = 0.75f
    }
}
