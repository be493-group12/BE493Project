package com.group12.vela.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 75 000 ms -> "1:15". */
fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

/** "Nov 12, 2:05 PM" in the tablet's language. */
fun formatDateTime(timeMs: Long): String =
    SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(timeMs))

/** "14:05:09.250" for log lines. */
fun formatClock(timeMs: Long): String =
    SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(timeMs))

/** 1 572 864 -> "1.5 MB". */
fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> String.format(Locale.US, "%.1f GB", bytes / 1e9)
    bytes >= 1_000_000L -> String.format(Locale.US, "%.1f MB", bytes / 1e6)
    bytes >= 1_000L -> String.format(Locale.US, "%.0f kB", bytes / 1e3)
    else -> "$bytes B"
}

/** 0.684 -> "68%". */
fun formatPercent(fraction: Float): String = "${Math.round(fraction.coerceIn(0f, 1f) * 100f)}%"
