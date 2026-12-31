package com.vozreader.app.ui.components

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** "vừa xong", "5 phút trước", "hôm qua"... */
fun relativeTime(ms: Long, now: Long = System.currentTimeMillis()): String {
    val minutes = (now - ms) / 60_000
    if (minutes < 1) return "vừa xong"
    if (minutes < 60) return "$minutes phút trước"
    val hours = minutes / 60
    val today = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    if (ms >= today) return "$hours giờ trước"
    if (ms >= today - 86_400_000L) return "hôm qua"
    val days = (today - ms) / 86_400_000L + 1
    if (days < 7) return "$days ngày trước"
    return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(ms))
}
