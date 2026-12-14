package com.pulsetimer.ui.util

/**
 * Компактная длительность для KPI-плиток: `MM:SS`, а от часа — `H:MM:SS`.
 *
 * В плитку истории попадает треть ширины экрана, поэтому формат без единиц
 * («45:30» вместо «45 мин 30 с») гарантированно влезает в одну строку.
 * Часы печатаются без ведущего нуля — так значение короче на один символ.
 */
fun formatCompactDuration(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val seconds = safe % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
