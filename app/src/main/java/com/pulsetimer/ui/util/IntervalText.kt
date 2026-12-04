package com.pulsetimer.ui.util

import com.pulsetimer.data.entity.IntervalEntity

/**
 * Длительность так, как в макете: «10 с», «1 мин 20 с».
 * Единицы отделены неразрывным пробелом, чтобы не переносились.
 */
fun formatIntervalDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val rest = safe % 60
    return when {
        hours > 0 && minutes > 0 -> "$hours\u00A0ч $minutes\u00A0мин"
        hours > 0 -> "$hours\u00A0ч"
        minutes > 0 && rest > 0 -> "$minutes\u00A0мин $rest\u00A0с"
        minutes > 0 -> "$minutes\u00A0мин"
        else -> "$safe\u00A0с"
    }
}

/** Сводка под карточкой и в модалке: «5 интервалов · 1 мин 20 с». */
fun intervalSummary(intervals: List<IntervalEntity>): String {
    val total = intervals.sumOf { it.durationSeconds }
    return "${intervals.size} ${intervalsWord(intervals.size)} · " +
        formatIntervalDuration(total)
}

/** Русская форма слова «интервал» для счётчика. */
fun intervalsWord(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..14 -> "интервалов"
        mod10 == 1 -> "интервал"
        mod10 in 2..4 -> "интервала"
        else -> "интервалов"
    }
}
