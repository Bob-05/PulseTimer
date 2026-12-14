package com.pulsetimer.data.backup

/**
 * Версия формата резервной копии.
 *
 * Растёт только при несовместимых изменениях структуры. Новые необязательные
 * поля можно добавлять без смены версии: [BackupJsonCodec] подставляет
 * значения по умолчанию.
 */
const val BACKUP_SCHEMA_VERSION = 1

/** Подпись приложения в файле: защищает от импорта чужого JSON. */
const val BACKUP_APP_NAME = "PulseTimer"

/** Тип документа: тренировки и история экспортируются отдельными файлами. */
enum class BackupKind(val wireValue: String) {
    WORKOUTS("workouts"),
    HISTORY("history")
}

/**
 * Резервная копия тренировок.
 *
 * `id` и `sortOrder` не сериализуются: при импорте записи получают новые
 * идентификаторы и новый порядок, поэтому файл остаётся переносимым между
 * устройствами.
 *
 * @property exportedAt момент экспорта, мс.
 * @property templates тренировки в порядке отображения (сверху вниз).
 */
data class WorkoutsBackup(
    val exportedAt: Long,
    val templates: List<BackupTemplate>
)

/**
 * Оставляет в снимке только тренировки, отмеченные пользователем.
 *
 * Индексы — позиции в [WorkoutsBackup.templates], именно их показывает экран
 * выбора при импорте. Неизвестные индексы игнорируются, порядок сохраняется.
 */
fun WorkoutsBackup.selectTemplates(indices: Set<Int>): WorkoutsBackup =
    copy(templates = templates.filterIndexed { index, _ -> index in indices })

/**
 * Снимок тренировки.
 *
 * @property intervals интервалы в порядке прохождения: индекс в списке и есть
 *   `orderIndex`, отдельное поле не нужно.
 */
data class BackupTemplate(
    val name: String,
    val description: String,
    val createdAt: Long,
    val iconEmoji: String,
    val iconKey: String,
    val backgroundType: String,
    val backgroundValue: String,
    val audioUri: String?,
    val vibrationPatternId: Int,
    val intervals: List<BackupInterval>
)

/** Снимок интервала тренировки. */
data class BackupInterval(
    val name: String,
    val durationSeconds: Int,
    val colorHex: String,
    val iconEmoji: String,
    val backgroundType: String,
    val backgroundValue: String,
    val audioUri: String?,
    val vibrationPatternId: Int
)

/**
 * Резервная копия истории тренировок.
 *
 * @property sessions записи истории в порядке отображения (сначала новые).
 */
data class HistoryBackup(
    val exportedAt: Long,
    val sessions: List<BackupSession>
)

/**
 * Снимок записи истории.
 *
 * `templateId` намеренно не сериализуется: на другом устройстве он ничего не
 * значит. При импорте связь восстанавливается по имени тренировки.
 */
data class BackupSession(
    val templateName: String,
    val startedAt: Long,
    val completedAt: Long?,
    val totalDurationSeconds: Int,
    val plannedDurationSeconds: Int,
    val completedIntervals: Int,
    val totalIntervals: Int,
    val lastIntervalIndex: Int,
    val interrupted: Boolean,
    val iconKey: String,
    val intervals: List<BackupSessionInterval>
)

/** Снимок интервала внутри записи истории. */
data class BackupSessionInterval(
    val name: String,
    val iconEmoji: String,
    val colorHex: String,
    val plannedSeconds: Int,
    val actualSeconds: Int,
    val wasSkipped: Boolean
)

/** Результат чтения файла: тип документа уже проверен по `kind`. */
sealed interface DecodedBackup {
    data class Workouts(val backup: WorkoutsBackup) : DecodedBackup
    data class History(val backup: HistoryBackup) : DecodedBackup
}

/**
 * Ошибка чтения резервной копии: файл повреждён, создан другой версией
 * приложения или не является файлом PulseTimer.
 *
 * Сообщение показывается пользователю как есть, поэтому оно должно быть
 * понятным без технических деталей.
 */
class BackupFormatException(message: String, cause: Throwable? = null) :
    Exception(message, cause)
