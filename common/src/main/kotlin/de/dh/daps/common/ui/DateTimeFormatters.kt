package de.dh.daps.common.ui

import android.content.Context
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import de.dh.daps.common.R as CommonR

/**
 * Non-Composable / Backend formatting functions for dates and times.
 * Located in module `:common` to be accessible across all modules including backend/infrastructure services.
 */

/**
 * Formats a [Timestamp] as a time string ("HH:mm").
 *
 * @example time(Timestamp(1700000000000)) -> "14:30"
 */
fun time(timestamp: Timestamp): String {
    val localTime = Instant.ofEpochMilli(timestamp.ms)
        .atZone(ZoneId.systemDefault())
        .toLocalTime()
    return time(localTime)
}

/**
 * Formats a [LocalTime] as a time string ("HH:mm").
 *
 * @example time(LocalTime.of(14, 30)) -> "14:30"
 */
fun time(time: LocalTime): String {
    return String.format(Locale.getDefault(), "%02d:%02d", time.hour, time.minute)
}

/**
 * Formats a [LocalTime] as a time string ("HH:mm"). Alias for [time].
 *
 * @example formatTime(LocalTime.of(14, 30)) -> "14:30"
 */
fun formatTime(time: LocalTime): String = time(time)

/**
 * Formats a [Timestamp] as a time string ("HH:mm"). Alias for [time].
 *
 * @example formatTime(Timestamp(1700000000000)) -> "14:30"
 */
fun formatTime(timestamp: Timestamp): String = time(timestamp)

/**
 * Formats a [LocalDateTime] as a short date-time string using the localized pattern from string resources.
 *
 * @example formatShortDateTime(dateTime, context) -> "14.11.26, 14:30"
 */
fun formatShortDateTime(dateTime: LocalDateTime, context: Context): String {
    val pattern = context.getString(CommonR.string.short_date_time_format)
    return dateTime.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
}

/**
 * Formats a nullable [Timestamp] as a short date-time string using the localized pattern from string resources.
 *
 * @example formatShortDateTime(timestamp, context) -> "14.11.26, 14:30"
 * @example formatShortDateTime(null, context) -> "-"
 */
fun formatShortDateTime(timestamp: Timestamp?, context: Context, default: String = "-"): String {
    return if (timestamp != null && timestamp.isValid()) {
        val ldt = Instant.ofEpochMilli(timestamp.ms)
            .atZone(ZoneId.systemDefault())
            .toLocalDateTime()
        formatShortDateTime(ldt, context)
    } else default
}

/**
 * Formats a [LocalDate] as a short date string using the localized pattern from string resources.
 *
 * @example formatShortDate(date, context) -> "14.11.26"
 */
fun formatShortDate(date: LocalDate, context: Context): String {
    val pattern = context.getString(CommonR.string.short_date_format)
    return date.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
}

/**
 * Formats a nullable [LocalDate] as a short date string using the localized pattern from string resources.
 *
 * @example formatShortDate(date, context) -> "14.11.26"
 * @example formatShortDate(null, context) -> "-"
 */
fun formatShortDate(date: LocalDate?, context: Context, default: String = "-"): String {
    return date?.let { formatShortDate(it, context) } ?: default
}

/**
 * Formats [Minutes] into a localized duration string (e.g. "30 Min.", "2 Std. 15 Min.").
 *
 * @example formatDuration(Minutes(30), context) -> "30 Min."
 */
fun formatDuration(minutes: Minutes, context: Context): String {
    val totalMin = minutes.value.toInt()
    if (totalMin == 0) {
        return context.getString(CommonR.string.duration_minutes_zero_format)
    }
    val hours = totalMin / 60
    val remMinutes = totalMin % 60
    return when {
        hours > 0 && remMinutes > 0 -> context.getString(CommonR.string.duration_hours_and_minutes_format, hours, remMinutes)
        hours > 0 -> context.getString(CommonR.string.duration_hours_format, hours)
        else -> context.getString(CommonR.string.duration_minutes_format, remMinutes)
    }
}