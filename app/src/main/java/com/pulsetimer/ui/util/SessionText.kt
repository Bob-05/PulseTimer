package com.pulsetimer.ui.util

import android.text.format.DateFormat
import com.pulsetimer.data.entity.SessionLogEntity
import java.util.Date

/**
 * Текст статуса сессии.
 *
 * `completedAt != null` — тренировка дошла до конца штатно.
 * Иначе смотрим на `interrupted`: true — сервис был убит системой или
 * вытеснен новой тренировкой, false — пользователь нажал «Стоп».
 */
fun sessionStatusText(log: SessionLogEntity): String = when {
    log.completedAt != null -> "Тренировка завершена"
    log.interrupted -> "Прервана системой"
    else -> "Остановлена пользователем"
}

/** Короткий статус для строки истории: одно слово. */
fun sessionStatusShort(log: SessionLogEntity): String = when {
    log.completedAt != null -> "завершена"
    log.interrupted -> "прервана"
    else -> "остановлена"
}

/** Дата и время в привычном формате: `04.12.2026 18:40`. */
fun formatTimestamp(timestamp: Long): String =
    DateFormat.format("dd.MM.yyyy HH:mm", Date(timestamp)).toString()

/** Дата и время без года в строке истории: `04.12 · 18:40`. */
fun formatShortTimestamp(timestamp: Long): String =
    DateFormat.format("dd.MM · HH:mm", Date(timestamp)).toString()
