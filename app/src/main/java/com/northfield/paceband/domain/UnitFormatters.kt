package com.northfield.paceband.domain

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object UnitFormatters {
    fun formatDuration(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val seconds = safe % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatSignedDuration(deltaSeconds: Long): String {
        val sign = if (deltaSeconds < 0L) "-" else "+"
        return "$sign${formatDuration(abs(deltaSeconds))}"
    }

    fun formatPace(secPerKm: Double, useMetric: Boolean): String {
        val converted = if (useMetric) secPerKm else secPerKm * (VdotEngine.METERS_PER_MILE / 1000.0)
        val total = converted.roundToLong().coerceAtLeast(60L)
        val min = total / 60L
        val sec = total % 60L
        val suffix = if (useMetric) "/km" else "/mi"
        return String.format(Locale.US, "%d:%02d%s", min, sec, suffix)
    }

    fun formatPaceShort(secPerKm: Double, useMetric: Boolean): String {
        val converted = if (useMetric) secPerKm else secPerKm * (VdotEngine.METERS_PER_MILE / 1000.0)
        val total = converted.roundToLong().coerceAtLeast(60L)
        return String.format(Locale.US, "%d:%02d", total / 60L, total % 60L)
    }

    fun formatDistance(distanceMeters: Double, useMetric: Boolean): String {
        return if (useMetric) {
            String.format(Locale.US, "%.2f km", distanceMeters / 1000.0)
        } else {
            String.format(Locale.US, "%.2f mi", distanceMeters / VdotEngine.METERS_PER_MILE)
        }
    }

    fun formatDecimal(value: Double, decimals: Int): String =
        String.format(Locale.US, "%.${decimals}f", value)

    fun formatSignedPercent(value: Double): String {
        val sign = if (value >= 0.0) "+" else ""
        return String.format(Locale.US, "%s%.1f%%", sign, value)
    }
}
