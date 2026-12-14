package com.pulsetimer.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pulsetimer.data.backup.BackupFormatException
import com.pulsetimer.data.backup.BackupJsonCodec
import com.pulsetimer.data.backup.BackupManager
import com.pulsetimer.data.backup.DecodedBackup
import com.pulsetimer.data.backup.historyImportMessage
import com.pulsetimer.data.backup.pluralRu
import com.pulsetimer.data.backup.selectTemplates
import com.pulsetimer.data.backup.workoutImportMessage
import com.pulsetimer.data.database.AppDatabase
import com.pulsetimer.data.dao.TimerDao
import com.pulsetimer.data.dao.moveInterval
import com.pulsetimer.data.entity.IntervalEntity
import com.pulsetimer.data.entity.SessionIntervalLogEntity
import com.pulsetimer.data.entity.SessionLogEntity
import com.pulsetimer.data.entity.TemplateEntity
import com.pulsetimer.service.TimerService
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TimerViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val dao: TimerDao = database.timerDao()
    private val backupManager = BackupManager(application, database)

    val templates: StateFlow<List<TemplateEntity>> = dao.getAllTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _templatesLoaded = MutableStateFlow(false)

    /**
     * Очередь записи порядка интервалов.
     *
     * Перестановка читает список из БД и пишет его целиком. Два быстрых
     * перемещения подряд без сериализации прочитали бы один и тот же
     * «до»-список, и второе перезаписало бы порядок первого. Мьютекс делает
     * пары «прочитал → записал» неделимыми; сами записи и так короткие.
     */
    private val intervalOrderMutex = Mutex()

    /**
     * Первый снимок списка тренировок уже пришёл из базы.
     *
     * Нужен главному экрану: набор шагов обучения зависит от того, есть ли
     * тренировки, а до первого чтения `templates` пустой список — это ещё не
     * «тренировок нет», а «пока не знаем». Без этого признака тур, запущенный
     * сразу (например, по кнопке в настройках), показывал бы укороченный набор
     * без карточек и редактора.
     */
    val templatesLoaded: StateFlow<Boolean> = _templatesLoaded.asStateFlow()

    init {
        viewModelScope.launch {
            dao.getAllTemplates().first()
            _templatesLoaded.value = true
        }
    }

    val sessionLogs: StateFlow<List<SessionLogEntity>> = dao.getAllSessionLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val selectedTemplateId = MutableStateFlow<Long?>(null)

    val selectedTemplate: StateFlow<TemplateEntity?> = selectedTemplateId
        .combine(templates) { id, list -> list.find { it.id == id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val selectedTemplateIntervals: StateFlow<List<IntervalEntity>> = selectedTemplateId
        .flatMapLatest { id ->
            if (id != null) dao.getIntervalsByTemplateId(id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Состояние сервиса отдаётся напрямую.
     *
     * `TimerService.state` — уже `StateFlow` со значением, поэтому обёртка
     * `stateIn(...)` была лишней: она добавляла корутину и подписку на каждый
     * экземпляр ViewModel, а после `WhileSubscribed(5000)` новый подписчик
     * сначала получал значение по умолчанию — экран отсчёта успевал мигнуть
     * пустым состоянием при возврате.
     */
    val timerState: StateFlow<TimerService.ServiceTimerState> = TimerService.state

    /**
     * ID тренировки, которую пользователь только что добавил.
     * MainScreen использует это значение, чтобы дождаться появления шаблона
     * в списке и запустить последовательность «скролл → анимация появления».
     */
    private val _recentlyAddedTemplateId = MutableStateFlow<Long?>(null)
    val recentlyAddedTemplateId: StateFlow<Long?> = _recentlyAddedTemplateId.asStateFlow()

    /**
     * Одноразовые запросы «прокрути ленту к копии интервала».
     *
     * Здесь передаётся команда, а не состояние, поэтому канал, а не `StateFlow`:
     * значение доставляется ровно одному активному коллектору и не проигрывается
     * заново при возврате в редактор, иначе лента прыгала бы к давно созданной
     * копии после каждого захода на экран.
     */
    private val duplicatedIntervalIds = Channel<Long>(Channel.BUFFERED)
    val duplicatedIntervalCommands: Flow<Long> = duplicatedIntervalIds.receiveAsFlow()

    fun selectTemplate(id: Long) { selectedTemplateId.value = id }

    fun clearSelectedTemplate() { selectedTemplateId.value = null }

    /**
     * Интервалы конкретной тренировки для главного экрана.
     *
     * Отдельный Flow, а не [selectedTemplateIntervals]: редактор держит своё
     * «выбранное» состояние, и главный экран не должен его перебивать.
     * `null` — тренировки ещё нет (пустой список), Flow всё равно нужен:
     * `collectAsStateWithLifecycle` не умеет работать с nullable-источником.
     */
    fun intervalsForTemplate(templateId: Long?): Flow<List<IntervalEntity>> =
        if (templateId == null) {
            flowOf(emptyList())
        } else {
            dao.getIntervalsByTemplateId(templateId)
        }

    /**
     * Проверяет, есть ли у шаблона интервалы, до запуска сервиса.
     * Возвращает `false` и при пустом списке, и при ошибке БД — в обоих случаях
     * запускать таймер не имеет смысла, пользователю покажем Snackbar.
     */
    suspend fun hasIntervals(templateId: Long): Boolean {
        return try {
            dao.getIntervalsByTemplateId(templateId).first().isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }

    fun addTemplate(name: String, description: String) {
        viewModelScope.launch {
            val id = dao.insertTemplateWithNextSortOrder(
                TemplateEntity(name = name, description = description)
            )
            _recentlyAddedTemplateId.value = id
        }
    }

    /**
     * Сброс флага после проигрывания анимации появления карточки.
     * Принимает id, чтобы карточка, чья анимация завершилась с задержкой,
     * не сбрасывала флаг уже другой (только что добавленной) тренировки.
     */
    fun clearRecentlyAddedTemplate(id: Long) {
        if (_recentlyAddedTemplateId.value == id) {
            _recentlyAddedTemplateId.value = null
        }
    }

    fun deleteTemplate(template: TemplateEntity) {
        viewModelScope.launch { dao.deleteTemplate(template) }
    }

    /**
     * Перемещение тренировки по списку на одну позицию: `-1` — выше, `+1` — ниже.
     *
     * Список из БД уже отсортирован «сверху вниз» (`sortOrder DESC`), поэтому
     * индексы в нём и есть визуальный порядок. После обмена нумерация
     * нормализуется в диапазон `0..n-1` — иначе значения росли бы при каждом
     * перемещении и рано или поздно переполнили бы Int.
     */
    fun moveTemplate(templateId: Long, direction: Int) {
        if (direction != -1 && direction != 1) return
        viewModelScope.launch {
            val orderedTemplates = dao.getAllTemplates().first().toMutableList()
            val currentIndex = orderedTemplates.indexOfFirst { it.id == templateId }
            val targetIndex = currentIndex + direction
            if (currentIndex == -1 || targetIndex !in orderedTemplates.indices) return@launch

            val movedTemplate = orderedTemplates.removeAt(currentIndex)
            orderedTemplates.add(targetIndex, movedTemplate)
            val lastOrder = orderedTemplates.lastIndex
            dao.reorderTemplates(
                orderedTemplates.mapIndexed { index, template ->
                    template.copy(sortOrder = lastOrder - index)
                }
            )
        }
    }

    fun updateTemplate(template: TemplateEntity) {
        viewModelScope.launch { dao.updateTemplate(template) }
    }

    fun updateTemplateDetails(templateId: Long, name: String, description: String) {
        viewModelScope.launch {
            val template = dao.getTemplateById(templateId).first() ?: return@launch
            dao.updateTemplate(
                template.copy(
                    name = name.trim().ifEmpty { template.name },
                    description = description.trim()
                )
            )
        }
    }

    /**
     * Добавление одного интервала: тонкая обёртка над [addIntervals], чтобы у
     * одиночного и пакетного добавления был один и тот же путь записи.
     */
    fun addInterval(templateId: Long, name: String, durationSeconds: Int, colorHex: String) {
        addIntervals(templateId, listOf(IntervalSpec(name, durationSeconds, colorHex)))
    }

    /**
     * Пакетное добавление интервалов в конец тренировки.
     *
     * Нужно пресетам редактора: «Работа + отдых» — это два интервала, которые
     * должны появиться вместе. Порядок (`orderIndex`) считает база внутри
     * транзакции ([TimerDao.appendIntervals]), поэтому здесь не читается
     * текущий список и нет гонки между двумя быстрыми нажатиями.
     */
    fun addIntervals(templateId: Long, specs: List<IntervalSpec>) {
        if (specs.isEmpty()) return
        viewModelScope.launch {
            dao.appendIntervals(
                templateId = templateId,
                intervals = specs.map { spec ->
                    IntervalEntity(
                        templateId = templateId,
                        name = spec.name,
                        durationSeconds = spec.durationSeconds,
                        colorHex = spec.colorHex,
                        // Номер перезапишет DAO: значение здесь не используется.
                        orderIndex = 0,
                        // Пользовательский чип возвращает интервал с его значком:
                        // остальные настройки (фон, мелодия) — медиа конкретной
                        // строки, их копирование не переносится сюда.
                        iconEmoji = spec.iconEmoji
                    )
                }
            )
        }
    }

    /**
     * Перестановка интервала: с позиции [fromIndex] на позицию [toIndex].
     *
     * Позиции считает лента редактора — она же ведёт перетаскивание ручкой,
     * поэтому ViewModel не угадывает «выше / ниже», а пишет готовый порядок.
     * Арифметика вынесена в чистую [moveInterval]: её проверяют обычным
     * JVM-тестом, без Room и эмулятора. Ту же функцию вызывает предпросмотр в
     * листе, поэтому порядок на экране и порядок в БД совпадают.
     *
     * Запись идёт только при реальном изменении порядка: отпускание карточки
     * на месте иначе давало бы лишний UPDATE всей ленты, а лента — лишнюю
     * перерисовку посреди только что закончившегося жеста.
     *
     * Перестановки сериализуются мьютексом: два быстрых перемещения (например,
     * «выше» дважды подряд) иначе прочитали бы один и тот же «до»-список и
     * второе записало бы порядок поверх первого.
     */
    fun moveIntervalTo(templateId: Long, fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        viewModelScope.launch {
            intervalOrderMutex.withLock {
                val ordered = dao.getIntervalsByTemplateId(templateId).first()
                val reordered = moveInterval(ordered, fromIndex, toIndex)
                if (reordered == ordered) return@withLock
                dao.reorderIntervals(reordered)
            }
        }
    }

    /**
     * Дублирование интервала внутри той же тренировки.
     *
     * Копия встаёт строго под оригиналом и называется так же, как источник:
     * имя не меняется, поэтому при повторном дублировании названия не
     * разрастаются и лента не заполняется однотипными приписками. Копируются
     * все настройки: длительность, цвет, фон и мелодия.
     *
     * Вставка копии и сдвиг порядковых номеров выполняются одной транзакцией
     * ([TimerDao.insertIntervalCopy]): лента не успевает показать промежуточное
     * состояние, а копия не может «перескочить» через следующий интервал.
     *
     * Id копии отправляется одноразовым сигналом [duplicatedIntervalCommands]:
     * редактор по нему best-effort прокручивает ленту. Видимость карточки от
     * сигнала не зависит — появление рисует `Modifier.animateItem`, поэтому
     * потерянная команда не оставит копию скрытой.
     */
    fun duplicateInterval(templateId: Long, intervalId: Long) {
        viewModelScope.launch {
            val source = dao.getIntervalsByTemplateId(templateId).first()
                .firstOrNull { it.id == intervalId } ?: return@launch

            // Имя не меняется: копия выглядит так же, как источник, и не
            // плодит суффиксы при повторном дублировании.
            val copyId = dao.insertIntervalCopy(source)
            if (copyId > 0L) {
                duplicatedIntervalIds.send(copyId)
            }
        }
    }

    fun deleteInterval(interval: IntervalEntity) {
        viewModelScope.launch { dao.deleteInterval(interval) }
    }

    fun restoreInterval(interval: IntervalEntity) {
        viewModelScope.launch { dao.restoreInterval(interval) }
    }

    fun updateInterval(interval: IntervalEntity) {
        viewModelScope.launch { dao.insertInterval(interval) }
    }

    fun deleteSessionLog(log: SessionLogEntity) {
        viewModelScope.launch { dao.deleteSessionLogById(log.id) }
    }

    /**
     * Построчный лог интервалов конкретной сессии — для экрана деталей.
     *
     * Flow отдаётся как есть, без `stateIn`: подписка живёт ровно столько,
     * сколько открыт экран деталей, и кешировать между открытиями нечего.
     */
    fun sessionIntervalLogs(sessionLogId: Long): Flow<List<SessionIntervalLogEntity>> =
        dao.getSessionIntervalLogsBySessionId(sessionLogId)

    fun clearSessionHistory() {
        viewModelScope.launch { dao.clearAllSessionLogs() }
    }

    // --- Резервное копирование тренировок и истории ---

    private val _backupState = MutableStateFlow<BackupUiState>(BackupUiState.Idle)
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()

    /**
     * Экспорт тренировок в файл, выбранный через `CreateDocument`.
     *
     * @param selectedTemplateIds какие тренировки сохранить;
     *   `null` — все.
     */
    fun exportWorkouts(uri: Uri, selectedTemplateIds: Set<Long>? = null) {
        viewModelScope.launch {
            if (selectedTemplateIds != null && selectedTemplateIds.isEmpty()) {
                _backupState.value = BackupUiState.Message("Не выбрано ни одной тренировки")
                return@launch
            }
            _backupState.value = BackupUiState.Running("Экспорт тренировок…")
            try {
                val backup = backupManager.buildWorkoutsBackup(selectedTemplateIds)
                if (backup.templates.isEmpty()) {
                    val message = if (selectedTemplateIds == null) {
                        "Нечего экспортировать: тренировок нет"
                    } else {
                        "Нечего экспортировать: выбранные тренировки не найдены"
                    }
                    _backupState.value = BackupUiState.Message(message)
                    return@launch
                }
                backupManager.writeText(uri, BackupJsonCodec.encodeWorkouts(backup))
                val count = backup.templates.size
                _backupState.value = BackupUiState.Message(
                    "Экспортировано: $count " +
                        pluralRu(count, "тренировка", "тренировки", "тренировок")
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _backupState.value = BackupUiState.Message(
                    backupErrorMessage(error, "экспортировать тренировки")
                )
            }
        }
    }

    /** Экспорт истории в файл, выбранный через `CreateDocument`. */
    fun exportHistory(uri: Uri) {
        viewModelScope.launch {
            _backupState.value = BackupUiState.Running("Экспорт истории…")
            try {
                val backup = backupManager.buildHistoryBackup()
                if (backup.sessions.isEmpty()) {
                    _backupState.value = BackupUiState.Message("Нечего экспортировать: история пуста")
                    return@launch
                }
                backupManager.writeText(uri, BackupJsonCodec.encodeHistory(backup))
                val count = backup.sessions.size
                _backupState.value = BackupUiState.Message(
                    "Экспортировано: $count " +
                        pluralRu(count, "запись", "записи", "записей") + " истории"
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _backupState.value = BackupUiState.Message(
                    backupErrorMessage(error, "экспортировать историю")
                )
            }
        }
    }

    /** Читает файл тренировок и показывает предпросмотр импорта. */
    fun prepareWorkoutsImport(uri: Uri) {
        viewModelScope.launch {
            _backupState.value = BackupUiState.Running("Чтение файла…")
            try {
                when (val decoded = BackupJsonCodec.decode(backupManager.readText(uri))) {
                    is DecodedBackup.Workouts -> {
                        _backupState.value = if (decoded.backup.templates.isEmpty()) {
                            BackupUiState.Message("В файле нет тренировок")
                        } else {
                            BackupUiState.WorkoutsPreview(decoded.backup)
                        }
                    }

                    is DecodedBackup.History -> {
                        _backupState.value = BackupUiState.Message(
                            "Это файл истории. Выберите «Импорт истории»"
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _backupState.value = BackupUiState.Message(
                    backupErrorMessage(error, "прочитать файл")
                )
            }
        }
    }

    /** Читает файл истории и показывает предпросмотр импорта. */
    fun prepareHistoryImport(uri: Uri) {
        viewModelScope.launch {
            _backupState.value = BackupUiState.Running("Чтение файла…")
            try {
                when (val decoded = BackupJsonCodec.decode(backupManager.readText(uri))) {
                    is DecodedBackup.History -> {
                        _backupState.value = if (decoded.backup.sessions.isEmpty()) {
                            BackupUiState.Message("В файле нет записей истории")
                        } else {
                            BackupUiState.HistoryPreview(decoded.backup)
                        }
                    }

                    is DecodedBackup.Workouts -> {
                        _backupState.value = BackupUiState.Message(
                            "Это файл тренировок. Выберите «Импорт тренировок»"
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _backupState.value = BackupUiState.Message(
                    backupErrorMessage(error, "прочитать файл")
                )
            }
        }
    }

    /**
     * Подтверждённый импорт тренировок из прочитанного файла.
     *
     * @param selectedIndices индексы отмеченных тренировок в списке файла;
     *   `null` — импортировать все.
     */
    fun confirmWorkoutsImport(selectedIndices: Set<Int>? = null) {
        val preview = _backupState.value as? BackupUiState.WorkoutsPreview ?: return
        val backup = if (selectedIndices == null) {
            preview.backup
        } else {
            preview.backup.selectTemplates(selectedIndices)
        }
        if (backup.templates.isEmpty()) {
            _backupState.value = BackupUiState.Message("Не выбрано ни одной тренировки")
            return
        }
        viewModelScope.launch {
            _backupState.value = BackupUiState.Running("Импорт тренировок…")
            try {
                val report = backupManager.importWorkouts(backup)
                _backupState.value = BackupUiState.Message(workoutImportMessage(report))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _backupState.value = BackupUiState.Message(
                    backupErrorMessage(error, "импортировать тренировки")
                )
            }
        }
    }

    /** Подтверждённый импорт истории из прочитанного файла. */
    fun confirmHistoryImport() {
        val preview = _backupState.value as? BackupUiState.HistoryPreview ?: return
        viewModelScope.launch {
            _backupState.value = BackupUiState.Running("Импорт истории…")
            try {
                val report = backupManager.importHistory(preview.backup)
                _backupState.value = BackupUiState.Message(historyImportMessage(report))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _backupState.value = BackupUiState.Message(
                    backupErrorMessage(error, "импортировать историю")
                )
            }
        }
    }

    /** Сброс состояния после показа сообщения или закрытия предпросмотра. */
    fun dismissBackupState() {
        _backupState.value = BackupUiState.Idle
    }

    private fun backupErrorMessage(error: Throwable, action: String): String = when (error) {
        is BackupFormatException -> error.message ?: "Файл повреждён"
        is SecurityException -> "Нет доступа к выбранному файлу"
        is IOException -> "Не удалось $action: файл недоступен"
        else -> "Не удалось $action"
    }

    fun startTimer(templateId: Long, templateName: String) {
        val context = getApplication<Application>()
        val intent = Intent(context, TimerService::class.java).apply {
            action = TimerService.ACTION_START
            putExtra(TimerService.EXTRA_TEMPLATE_ID, templateId)
            putExtra(TimerService.EXTRA_TEMPLATE_NAME, templateName)
        }
        context.startForegroundService(intent)
    }

    fun pauseTimer() {
        sendTimerAction(TimerService.ACTION_PAUSE)
    }

    fun resumeTimer() {
        sendTimerAction(TimerService.ACTION_RESUME)
    }

    fun skipInterval() {
        sendTimerAction(TimerService.ACTION_SKIP)
    }

    fun previousInterval() {
        sendTimerAction(TimerService.ACTION_PREVIOUS)
    }

    fun stopTimer() {
        sendTimerAction(TimerService.ACTION_STOP)
    }

    private fun sendTimerAction(action: String) {
        val context = getApplication<Application>()
        context.startForegroundService(
            Intent(context, TimerService::class.java).setAction(action)
        )
    }
}

/**
 * Описание одного интервала для добавления — без `id` и `orderIndex`.
 *
 * Пресеты создают интервал «на лету», и им незачем знать про первичный ключ:
 * номер в ленте всё равно назначает база. Отдельный тип не даёт случайно
 * передать в пакетную вставку чужой `id` или уже занятый `orderIndex`.
 *
 * @property name название интервала, как его увидит пользователь.
 * @property durationSeconds длительность в секундах.
 * @property colorHex цвет в формате `#RRGGBB` — как в остальных сущностях.
 * @property iconEmoji значок интервала: пользовательский чип возвращает его
 *   вместе с названием, временем и цветом.
 */
data class IntervalSpec(
    val name: String,
    val durationSeconds: Int,
    val colorHex: String,
    val iconEmoji: String = "⏱️"
)