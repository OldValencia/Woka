package com.woka.feature.editor.shell

import java.util.Locale

/** `mm:ss.mmm`, or `h:mm:ss.mmm` for a film longer than an hour, so every time in it reads alike. */
internal fun gifTime(ms: Long, withHours: Boolean = false): String =
    if (withHours) {
        String.format(Locale.ROOT, "%d:%02d:%02d.%03d", ms / 3_600_000, ms / 60_000 % 60, ms / 1_000 % 60, ms % 1_000)
    } else {
        String.format(Locale.ROOT, "%02d:%02d.%03d", ms / 60_000, ms / 1_000 % 60, ms % 1_000)
    }

private val gifTimePattern = Regex("(?:(?:(\\d{1,6}):)?(\\d{1,10}):)?(\\d{1,10})(?:[.](\\d{1,3}))?")

/** Seconds, `m:ss` or `h:mm:ss`, each with optional milliseconds; a bounded unit past 59 is refused. */
internal fun parseGifTime(text: String): Long? {
    val match = gifTimePattern.matchEntire(text.trim()) ?: return null
    val (hoursText, minutesText, secondsText, fraction) = match.destructured
    val hours = hoursText.toLongOrNull() ?: 0L
    val minutes = minutesText.toLongOrNull() ?: 0L
    val seconds = secondsText.toLong()
    if (minutesText.isNotEmpty() && seconds >= 60) return null
    if (hoursText.isNotEmpty() && minutes >= 60) return null
    return hours * 3_600_000 + minutes * 60_000 + seconds * 1_000 + fraction.padEnd(3, '0').toLong()
}
