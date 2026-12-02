package com.civicsense.app.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatDateTime(millis: Long): String =
    if (millis <= 0) "—" else SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(millis))

fun formatAge(millis: Long, now: Long = System.currentTimeMillis()): String {
    val mins = ((now - millis) / 60_000).coerceAtLeast(0)
    return when {
        mins < 60 -> "${mins}m ago"
        mins < 60 * 24 -> "${mins / 60}h ago"
        else -> "${mins / (60 * 24)}d ago"
    }
}
