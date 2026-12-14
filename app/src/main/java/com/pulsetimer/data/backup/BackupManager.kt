package com.pulsetimer.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.pulsetimer.data.database.AppDatabase
import com.pulsetimer.data.entity.IntervalEntity
import com.pulsetimer.data.entity.SessionIntervalLogEntity
import com.pulsetimer.data.entity.SessionLogEntity
import com.pulsetimer.data.entity.TemplateEntity
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Предельный размер файла резервной копии: защита от случайного OOM. */
const val MAX_BACKUP_FILE_BYTES = 16 * 1024 * 1024

/**
 * Файловые операции и импорт резервных копий.
 *
 * Чтение и запись идут через SAF (`contentResolver`): приложение не получает
 * доступ к хранилищу целиком, а работает только с файлом, который пользователь
 * явно выбрал в системном диалоге. Импорт выполняется одной транзакцией —
 * повреждённый файл или ошибка посередине не оставит половину данных.
 */
class BackupManager(
    private val context: Context,
    private val database: AppDatabase
) {
    private val dao = database.timerDao()

    /**
     * Снимок тренировок с интервалами.
     *
     * @param selectedTemplateIds id тренировок для выборочного экспорта;
     *   `null` — все тренировки. Неизвестные id просто игнорируются.
     */
    suspend fun buildWorkoutsBackup(
        selectedTemplateIds: Set<Long>? = null
    ): WorkoutsBackup = withContext(Dispatchers.IO) {
        buildWorkoutsSnapshot(
            templates = dao.getAllTemplatesOnce(),
            intervals = dao.getAllIntervalsOnce(),
            selectedTemplateIds = selectedTemplateIds,
            exportedAt = System.currentTimeMillis()
        )
    }

    /** Снимок всей истории с построчными логами интервалов. */
    suspend fun buildHistoryBackup(): HistoryBackup = withContext(Dispatchers.IO) {
        val intervalsBySession =
            dao.getAllSessionIntervalLogsOnce().groupBy { it.sessionLogId }
        HistoryBackup(
            exportedAt = System.currentTimeMillis(),
            sessions = dao.getAllSessionLogsOnce().map { log ->
                log.toBackup(intervalsBySession[log.id].orEmpty())
            }
        )
    }

    /** Читает текст файла, отклоняя слишком большие документы. */
    suspend fun readText(uri: Uri): String = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Не удалось открыть выбранный файл")
        stream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_BACKUP_FILE_BYTES) {
                    throw BackupFormatException("Файл слишком большой для импорта")
                }
                output.write(buffer, 0, read)
            }
            output.toString(Charsets.UTF_8.name())
        }
    }

    /** Записывает текст в файл, выбранный через `CreateDocument`. */
    suspend fun writeText(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(uri, "w")
            ?: throw IOException("Не удалось открыть файл для записи")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    /**
     * Добавляет тренировки из снимка.
     *
     * Существующие записи не меняются; дубликаты по содержимому пропускаются.
     */
    suspend fun importWorkouts(backup: WorkoutsBackup): WorkoutImportReport =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val plan = planWorkoutImport(
                    backup = backup,
                    existingTemplates = dao.getAllTemplatesOnce(),
                    existingIntervals = dao.getAllIntervalsOnce(),
                    firstSortOrder = dao.nextSortOrder()
                )

                var intervalsAdded = 0
                plan.templates.forEach { planned ->
                    val templateId = dao.insertTemplate(planned.template)
                    val intervals = planned.intervals.mapIndexed { index, interval ->
                        interval.toEntity(templateId = templateId, orderIndex = index)
                    }
                    if (intervals.isNotEmpty()) {
                        dao.insertIntervals(intervals)
                        intervalsAdded += intervals.size
                    }
                }

                WorkoutImportReport(
                    templatesAdded = plan.templates.size,
                    templatesSkipped = backup.templates.size - plan.templates.size,
                    intervalsAdded = intervalsAdded
                )
            }
        }

    /**
     * Добавляет историю из снимка.
     *
     * Сессии привязываются к тренировкам по имени; если тренировки нет,
     * `templateId = 0` — строка истории всё равно отображается, потому что
     * имя и значок хранятся в ней снимком.
     */
    suspend fun importHistory(backup: HistoryBackup): HistoryImportReport =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val plan = planHistoryImport(
                    backup = backup,
                    existingLogs = dao.getAllSessionLogsOnce(),
                    templates = dao.getAllTemplatesOnce()
                )

                plan.sessions.forEach { planned ->
                    val logId = dao.insertSessionLog(planned.log)
                    val intervals = planned.intervals.mapIndexed { index, interval ->
                        interval.toEntity(sessionLogId = logId, orderIndex = index)
                    }
                    if (intervals.isNotEmpty()) {
                        dao.insertSessionIntervalLogs(intervals)
                    }
                }

                HistoryImportReport(
                    sessionsAdded = plan.sessions.size,
                    sessionsSkipped = backup.sessions.size - plan.sessions.size,
                    linkedToTemplates = plan.linkedToTemplates
                )
            }
        }
}

/**
 * Собирает снимок тренировок из уже прочитанных строк базы.
 *
 * Чистая функция: выборка и группировка интервалов не зависят от Room,
 * поэтому выборочный экспорт проверяется обычным JVM-тестом.
 *
 * @param selectedTemplateIds id тренировок для выборочного экспорта;
 *   `null` — все тренировки.
 */
internal fun buildWorkoutsSnapshot(
    templates: List<TemplateEntity>,
    intervals: List<IntervalEntity>,
    selectedTemplateIds: Set<Long>?,
    exportedAt: Long
): WorkoutsBackup {
    val selectedTemplates = templates.filter { template ->
        selectedTemplateIds == null || template.id in selectedTemplateIds
    }
    val intervalsByTemplate = intervals.groupBy { it.templateId }
    return WorkoutsBackup(
        exportedAt = exportedAt,
        templates = selectedTemplates.map { template ->
            template.toBackup(intervalsByTemplate[template.id].orEmpty())
        }
    )
}

// --- Преобразование сущностей в снимок ---

private fun TemplateEntity.toBackup(intervals: List<IntervalEntity>): BackupTemplate = BackupTemplate(
    name = name,
    description = description,
    createdAt = createdAt,
    iconEmoji = iconEmoji,
    iconKey = iconKey,
    backgroundType = backgroundType,
    backgroundValue = backgroundValue,
    audioUri = audioUri,
    vibrationPatternId = vibrationPatternId,
    intervals = intervals.map { it.toBackup() }
)

private fun IntervalEntity.toBackup(): BackupInterval = BackupInterval(
    name = name,
    durationSeconds = durationSeconds,
    colorHex = colorHex,
    iconEmoji = iconEmoji,
    backgroundType = backgroundType,
    backgroundValue = backgroundValue,
    audioUri = audioUri,
    vibrationPatternId = vibrationPatternId
)

private fun SessionLogEntity.toBackup(
    intervals: List<SessionIntervalLogEntity>
): BackupSession = BackupSession(
    templateName = templateName,
    startedAt = startedAt,
    completedAt = completedAt,
    totalDurationSeconds = totalDurationSeconds,
    plannedDurationSeconds = plannedDurationSeconds,
    completedIntervals = completedIntervals,
    totalIntervals = totalIntervals,
    lastIntervalIndex = lastIntervalIndex,
    interrupted = interrupted,
    iconKey = iconKey,
    intervals = intervals.map { it.toBackup() }
)

private fun SessionIntervalLogEntity.toBackup(): BackupSessionInterval = BackupSessionInterval(
    name = name,
    iconEmoji = iconEmoji,
    colorHex = colorHex,
    plannedSeconds = plannedSeconds,
    actualSeconds = actualSeconds,
    wasSkipped = wasSkipped
)
