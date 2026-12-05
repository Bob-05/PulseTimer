package com.pulsetimer.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.pulsetimer.data.entity.IntervalEntity
import com.pulsetimer.data.entity.SessionIntervalLogEntity
import com.pulsetimer.data.entity.SessionLogEntity
import com.pulsetimer.data.entity.TemplateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TimerDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: TemplateEntity): Long

    @Update
    suspend fun updateTemplate(template: TemplateEntity)

    @Delete
    suspend fun deleteTemplate(template: TemplateEntity)

    /**
     * Возвращает тренировки в пользовательском порядке: больше `sortOrder` —
     * выше карточка. `id ASC` — детерминированный tie-break для записей,
     * которые ещё не успели получить порядок (например, вставленных тестами).
     */
    @Query("SELECT * FROM templates ORDER BY sortOrder DESC, id ASC")
    fun getAllTemplates(): Flow<List<TemplateEntity>>

    /**
     * Разовый снимок тренировок для экспорта.
     *
     * Внутри транзакции (`@Transaction`/`withTransaction`) Flow-запрос выполнять
     * нельзя, поэтому у экспорта есть отдельный suspend-вариант.
     */
    @Query("SELECT * FROM templates ORDER BY sortOrder DESC, id ASC")
    suspend fun getAllTemplatesOnce(): List<TemplateEntity>

    /** Следующее значение порядка для новой тренировки: `max + 1`. */
    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM templates")
    suspend fun nextSortOrder(): Int

    /**
     * Вставка с автоматическим назначением порядка. Логика живёт в DAO, а не в
     * вызывающем коде, чтобы новый шаблон не мог случайно получить
     * `sortOrder = 0` (значение по умолчанию) и «улететь» в конец списка.
     */
    @Transaction
    suspend fun insertTemplateWithNextSortOrder(template: TemplateEntity): Long {
        return insertTemplate(template.copy(sortOrder = nextSortOrder()))
    }

    @Update
    suspend fun updateTemplates(templates: List<TemplateEntity>)

    /**
     * Переупорядочивание карточек: список приходит уже с новыми `sortOrder`,
     * запись выполняется в одной транзакции — чтобы при перемещении не
     * проскочило промежуточное состояние с дублирующимися значениями.
     */
    @Transaction
    suspend fun reorderTemplates(templates: List<TemplateEntity>) {
        updateTemplates(templates)
    }

    @Query("SELECT * FROM templates WHERE id = :id")
    fun getTemplateById(id: Long): Flow<TemplateEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInterval(interval: IntervalEntity): Long

    @Update
    suspend fun updateIntervals(intervals: List<IntervalEntity>)

    @Transaction
    suspend fun reorderIntervals(intervals: List<IntervalEntity>) {
        updateIntervals(intervals)
    }

    /**
     * Одноразовое чтение интервалов. В отличие от [getIntervalsByTemplateId]
     * его можно вызывать внутри транзакции: Flow-запрос Room выполнять в
     * транзакции не разрешает.
     */
    @Query("SELECT * FROM intervals WHERE templateId = :templateId ORDER BY orderIndex ASC, id ASC")
    suspend fun getIntervalsByTemplateIdOnce(templateId: Long): List<IntervalEntity>

    /**
     * Дублирование интервала: копия [interval] встаёт строго под оригиналом.
     *
     * Вставка копии и сдвиг порядковых номеров идут одной транзакцией — иначе
     * лента успела бы показать промежуточное состояние, а при равных
     * `orderIndex` сортировка развела бы строки по `id` и копия оказалась бы
     * под следующим интервалом, а не под оригиналом. Поэтому номера ниже
     * оригинала сдвигаются на единицу, освобождая позицию `sourceIndex + 1`
     * (см. [shiftOrderIndexesForCopy]).
     *
     * @return id копии или `-1`, если оригинал уже удалён.
     */
    @Transaction
    suspend fun insertIntervalCopy(interval: IntervalEntity): Long {
        val ordered = getIntervalsByTemplateIdOnce(interval.templateId)
        val sourceIndex = ordered.indexOfFirst { it.id == interval.id }
        if (sourceIndex == -1) return -1L

        val copyId = insertInterval(interval.copy(id = 0L, orderIndex = sourceIndex + 1))
        updateIntervals(shiftOrderIndexesForCopy(ordered, sourceIndex))
        return copyId
    }

    /**
     * Следующий свободный номер порядка для интервалов тренировки.
     *
     * Номер считает база, а не вызывающий код — как в [nextSortOrder] у
     * тренировок. Иначе два добавления подряд успели бы прочитать одинаковый
     * «хвост» списка и получить дубли `orderIndex`.
     */
    @Query("SELECT COALESCE(MAX(orderIndex), -1) + 1 FROM intervals WHERE templateId = :templateId")
    suspend fun nextIntervalOrderIndex(templateId: Long): Int

    /**
     * Пакетное добавление интервалов в конец ленты — одной транзакцией.
     *
     * Пресет «Работа + отдых» создаёт два интервала сразу, и парная вставка
     * должна быть неделимой: иначе после обрыва пользователь увидел бы
     * половину пресета. Номера назначаются подряд от текущего максимума,
     * поэтому пара всегда лежит в конце списка и не пересекается с уже
     * существующими строками.
     *
     * @return id вставленных интервалов в порядке добавления.
     */
    @Transaction
    suspend fun appendIntervals(templateId: Long, intervals: List<IntervalEntity>): List<Long> {
        if (intervals.isEmpty()) return emptyList()
        val prepared = prepareAppendedIntervals(
            intervals = intervals,
            templateId = templateId,
            firstOrderIndex = nextIntervalOrderIndex(templateId)
        )
        return prepared.map { insertInterval(it) }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIntervals(intervals: List<IntervalEntity>)

    @Delete
    suspend fun deleteInterval(interval: IntervalEntity)

    /**
     * Восстанавливает удалённый интервал на прежнюю позицию.
     *
     * Интервалу назначается новый id, поэтому старая ссылка не может
     * перезаписать другую строку; порядок соседей сдвигается транзакционно.
     */
    @Transaction
    suspend fun restoreInterval(interval: IntervalEntity) {
        val ordered = getIntervalsByTemplateIdOnce(interval.templateId)
        val prepared = prepareRestoredIntervals(ordered, interval)
        val restoredEntity = prepared.firstOrNull { it.id == 0L } ?: return
        insertInterval(restoredEntity)
        updateIntervals(prepared.filter { it.id != 0L })
    }

    @Query("SELECT * FROM intervals WHERE templateId = :templateId ORDER BY orderIndex ASC, id ASC")
    fun getIntervalsByTemplateId(templateId: Long): Flow<List<IntervalEntity>>

    /**
     * Все интервалы всех тренировок — для экспорта.
     *
     * Сортировка по `templateId` и `orderIndex` сохраняет порядок прохождения,
     * а группировку по тренировке делает вызывающий код.
     */
    @Query("SELECT * FROM intervals ORDER BY templateId ASC, orderIndex ASC, id ASC")
    suspend fun getAllIntervalsOnce(): List<IntervalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionLog(log: SessionLogEntity): Long

    @Update
    suspend fun updateSessionLog(log: SessionLogEntity)

    /**
     * Закрытие сессии без перезаписи всей строки: запись создаётся на старте
     * тренировки, а в конце меняются только итоговые поля. Точечный UPDATE
     * заодно исключает гонку с параллельной записью прогресса.
     */
    @Query(
        """
        UPDATE session_logs SET
            completedAt = :completedAt,
            totalDurationSeconds = :totalDurationSeconds,
            completedIntervals = :completedIntervals,
            lastIntervalIndex = :lastIntervalIndex,
            interrupted = :interrupted
        WHERE id = :logId
        """
    )
    suspend fun finalizeSessionLog(
        logId: Long,
        completedAt: Long?,
        totalDurationSeconds: Int,
        completedIntervals: Int,
        lastIntervalIndex: Int,
        interrupted: Boolean
    )

    /** Промежуточный прогресс сессии — чтобы он не терялся при обрыве. */
    @Query(
        "UPDATE session_logs SET completedIntervals = :completedIntervals, " +
            "lastIntervalIndex = :lastIntervalIndex WHERE id = :logId"
    )
    suspend fun updateSessionProgress(
        logId: Long,
        completedIntervals: Int,
        lastIntervalIndex: Int
    )

    @Query("SELECT * FROM session_logs ORDER BY startedAt DESC")
    fun getAllSessionLogs(): Flow<List<SessionLogEntity>>

    /** Разовый снимок истории для экспорта. */
    @Query("SELECT * FROM session_logs ORDER BY startedAt DESC")
    suspend fun getAllSessionLogsOnce(): List<SessionLogEntity>

    @Query("DELETE FROM session_logs WHERE id = :logId")
    suspend fun deleteSessionLogById(logId: Long)

    @Query("DELETE FROM session_logs")
    suspend fun clearAllSessionLogs()

    // --- Детальная история: интервалы внутри сессии ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionIntervalLogs(logs: List<SessionIntervalLogEntity>)

    /**
     * Результат интервала ищется по (sessionLogId, orderIndex), а не по id
     * строки: сервису не нужно запоминать идентификаторы сразу после
     * пакетной вставки, а значит нечему рассинхронизироваться.
     */
    @Query(
        "UPDATE session_interval_logs SET actualSeconds = :actualSeconds, " +
            "wasSkipped = :wasSkipped " +
            "WHERE sessionLogId = :sessionLogId AND orderIndex = :orderIndex"
    )
    suspend fun updateSessionIntervalLog(
        sessionLogId: Long,
        orderIndex: Int,
        actualSeconds: Int,
        wasSkipped: Boolean
    )

    @Query("SELECT * FROM session_interval_logs WHERE sessionLogId = :sessionLogId ORDER BY orderIndex ASC, id ASC")
    fun getSessionIntervalLogsBySessionId(sessionLogId: Long): Flow<List<SessionIntervalLogEntity>>

    @Query("SELECT * FROM session_interval_logs ORDER BY sessionLogId DESC, orderIndex ASC")
    fun getAllSessionIntervalLogs(): Flow<List<SessionIntervalLogEntity>>

    /** Все построчные логи всех сессий — разовый снимок для экспорта. */
    @Query("SELECT * FROM session_interval_logs ORDER BY sessionLogId ASC, orderIndex ASC, id ASC")
    suspend fun getAllSessionIntervalLogsOnce(): List<SessionIntervalLogEntity>
}

/**
 * Готовит новые интервалы к вставке в конец ленты тренировки.
 *
 * Функция чистая и стоит вне транзакции: арифметику порядка можно проверить
 * обычным JVM-тестом, без Room и эмулятора. `id` обнуляется — иначе
 * `@Insert(REPLACE)` перезаписал бы существующую строку с тем же id, а не
 * добавил новую; `templateId` проставляется из аргумента, чтобы вызывающий код
 * не мог случайно создать интервал в чужой тренировке.
 *
 * @param intervals интервалы в нужном пользователю порядке («Работа», «Отдых»).
 * @param firstOrderIndex номер, с которого начинается добавление, —
 *   `COALESCE(MAX(orderIndex), -1) + 1` (см. [TimerDao.nextIntervalOrderIndex]).
 */
internal fun prepareAppendedIntervals(
    intervals: List<IntervalEntity>,
    templateId: Long,
    firstOrderIndex: Int
): List<IntervalEntity> = intervals.mapIndexed { offset, interval ->
    interval.copy(id = 0L, templateId = templateId, orderIndex = firstOrderIndex + offset)
}