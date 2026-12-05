package com.pulsetimer.data.backup

import com.pulsetimer.data.entity.IntervalEntity
import com.pulsetimer.data.entity.SessionIntervalLogEntity
import com.pulsetimer.data.entity.SessionLogEntity
import com.pulsetimer.data.entity.TemplateEntity

/**
 * Тренировка, готовая к вставке.
 *
 * Интервалы хранятся в виде снимка: `templateId` появится только после того,
 * как база выдаст id новой тренировки.
 */
data class PlannedTemplate(
    val template: TemplateEntity,
    val intervals: List<BackupInterval>
)

/** План импорта тренировок: только записи, которых ещё нет в базе. */
data class WorkoutImportPlan(val templates: List<PlannedTemplate>)

/** Запись истории, готовая к вставке, со связанным `templateId`. */
data class PlannedSession(
    val log: SessionLogEntity,
    val intervals: List<BackupSessionInterval>
)

/** План импорта истории. */
data class HistoryImportPlan(
    val sessions: List<PlannedSession>,
    /** Сколько записей удалось связать с существующей тренировкой по имени. */
    val linkedToTemplates: Int
)

/** Итог импорта тренировок для сообщения пользователю. */
data class WorkoutImportReport(
    val templatesAdded: Int,
    val templatesSkipped: Int,
    val intervalsAdded: Int
)

/** Итог импорта истории для сообщения пользователю. */
data class HistoryImportReport(
    val sessionsAdded: Int,
    val sessionsSkipped: Int,
    val linkedToTemplates: Int
)

/**
 * Строит план импорта тренировок.
 *
 * Правила:
 *  - ничего не перезаписывается: все записи получают новые id;
 *  - дубликат определяется по содержимому (имя, описание, состав интервалов),
 *    поэтому повторный импорт того же файла ничего не добавляет;
 *  - порядок из файла сохраняется: первая тренировка файла встаёт выше всех
 *    новых, последняя — ниже них, но выше уже существующих.
 *
 * @param firstSortOrder значение `max(sortOrder) + 1`, посчитанное базой.
 */
fun planWorkoutImport(
    backup: WorkoutsBackup,
    existingTemplates: List<TemplateEntity>,
    existingIntervals: List<IntervalEntity>,
    firstSortOrder: Int
): WorkoutImportPlan {
    val intervalsByTemplate = existingIntervals.groupBy { it.templateId }
    val known = existingTemplates.mapTo(mutableSetOf()) { template ->
        templateFingerprint(template, intervalsByTemplate[template.id].orEmpty())
    }
    // add() возвращает false для дубля — так отсекаются и повторы внутри файла.
    val fresh = backup.templates.filter { known.add(it.fingerprint()) }
    val topSortOrder = firstSortOrder + fresh.lastIndex
    return WorkoutImportPlan(
        templates = fresh.mapIndexed { index, template ->
            PlannedTemplate(
                template = template.toEntity(sortOrder = topSortOrder - index),
                intervals = template.intervals
            )
        }
    )
}

/**
 * Строит план импорта истории.
 *
 * `templateId` из файла не берётся: на другом устройстве он бессмыслен.
 * Связь восстанавливается по имени тренировки — если такая тренировка уже
 * есть (или импортирована раньше), «Повторить тренировку» продолжит работать.
 */
fun planHistoryImport(
    backup: HistoryBackup,
    existingLogs: List<SessionLogEntity>,
    templates: List<TemplateEntity>
): HistoryImportPlan {
    val known = existingLogs.mapTo(mutableSetOf()) { sessionFingerprint(it) }
    val templatesByName = templates.groupBy { it.name.trim().lowercase() }
    val planned = mutableListOf<PlannedSession>()
    var linked = 0

    backup.sessions.forEach { session ->
        if (!known.add(session.fingerprint())) return@forEach
        val match = templatesByName[session.templateName.trim().lowercase()]?.firstOrNull()
        if (match != null) linked++
        planned += PlannedSession(
            log = session.toEntity(templateId = match?.id ?: 0L),
            intervals = session.intervals
        )
    }

    return HistoryImportPlan(sessions = planned, linkedToTemplates = linked)
}

/**
 * Преобразование снимка в сущность.
 *
 * Медиафайлы не переносятся: `content://` URI действуют только на исходном
 * устройстве, поэтому мелодия сбрасывается, а медиа-фон заменяется цветом —
 * иначе карточка ссылалась бы на недоступный файл.
 */
internal fun BackupTemplate.toEntity(sortOrder: Int): TemplateEntity = TemplateEntity(
    name = name,
    description = description,
    createdAt = createdAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
    sortOrder = sortOrder,
    iconEmoji = iconEmoji,
    iconKey = iconKey,
    backgroundType = "COLOR",
    backgroundValue = if (backgroundType == "COLOR") backgroundValue else "",
    audioUri = null,
    vibrationPatternId = vibrationPatternId
)

internal fun BackupInterval.toEntity(templateId: Long, orderIndex: Int): IntervalEntity =
    IntervalEntity(
        templateId = templateId,
        name = name,
        durationSeconds = durationSeconds,
        colorHex = colorHex,
        orderIndex = orderIndex,
        iconEmoji = iconEmoji,
        backgroundType = "COLOR",
        backgroundValue = if (backgroundType == "COLOR") backgroundValue else "",
        audioUri = null,
        vibrationPatternId = vibrationPatternId
    )

internal fun BackupSession.toEntity(templateId: Long): SessionLogEntity = SessionLogEntity(
    templateId = templateId,
    templateName = templateName,
    startedAt = startedAt,
    completedAt = completedAt,
    totalDurationSeconds = totalDurationSeconds,
    plannedDurationSeconds = plannedDurationSeconds,
    completedIntervals = completedIntervals,
    totalIntervals = totalIntervals,
    lastIntervalIndex = lastIntervalIndex,
    interrupted = interrupted,
    iconKey = iconKey
)

internal fun BackupSessionInterval.toEntity(
    sessionLogId: Long,
    orderIndex: Int
): SessionIntervalLogEntity = SessionIntervalLogEntity(
    sessionLogId = sessionLogId,
    name = name,
    iconEmoji = iconEmoji,
    colorHex = colorHex,
    plannedSeconds = plannedSeconds,
    actualSeconds = actualSeconds,
    orderIndex = orderIndex,
    wasSkipped = wasSkipped
)

// --- Отпечатки содержимого ---

/**
 * Разделитель частей отпечатка: код `\u0001` не встречается в пользовательском
 * тексте, поэтому склейка полей не может дать ложное совпадение.
 */
private const val FINGERPRINT_SEPARATOR = "\u0001"

/** Отпечаток тренировки из файла: имя, описание и состав интервалов. */
internal fun BackupTemplate.fingerprint(): String = buildString {
    append(name.trim().lowercase())
    append(FINGERPRINT_SEPARATOR)
    append(description.trim().lowercase())
    append(FINGERPRINT_SEPARATOR)
    intervals.forEach { interval ->
        append(interval.name.trim().lowercase()).append(':')
        append(interval.durationSeconds).append(':')
        append(interval.colorHex.uppercase()).append(';')
    }
}

/** Отпечаток тренировки из базы — в том же формате, что [fingerprint]. */
internal fun templateFingerprint(
    template: TemplateEntity,
    intervals: List<IntervalEntity>
): String = buildString {
    append(template.name.trim().lowercase())
    append(FINGERPRINT_SEPARATOR)
    append(template.description.trim().lowercase())
    append(FINGERPRINT_SEPARATOR)
    intervals.forEach { interval ->
        append(interval.name.trim().lowercase()).append(':')
        append(interval.durationSeconds).append(':')
        append(interval.colorHex.uppercase()).append(';')
    }
}

/**
 * Отпечаток сессии: имя тренировки, время старта и завершения, длительность.
 *
 * Две реальные тренировки с одинаковым именем не могут стартовать в одну и ту
 * же миллисекунду, поэтому отпечаток безопасно использовать для дедупликации.
 */
internal fun BackupSession.fingerprint(): String = sessionFingerprint(
    templateName = templateName,
    startedAt = startedAt,
    completedAt = completedAt,
    totalDurationSeconds = totalDurationSeconds
)

internal fun sessionFingerprint(log: SessionLogEntity): String = sessionFingerprint(
    templateName = log.templateName,
    startedAt = log.startedAt,
    completedAt = log.completedAt,
    totalDurationSeconds = log.totalDurationSeconds
)

private fun sessionFingerprint(
    templateName: String,
    startedAt: Long,
    completedAt: Long?,
    totalDurationSeconds: Int
): String = listOf(
    templateName.trim().lowercase(),
    startedAt.toString(),
    completedAt?.toString() ?: "-",
    totalDurationSeconds.toString()
).joinToString(FINGERPRINT_SEPARATOR)
