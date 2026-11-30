package com.pulsetimer.ui.screen

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsetimer.data.AppSettingsStore
import com.pulsetimer.data.entity.IntervalEntity
import com.pulsetimer.ui.tutorial.EDITOR_START_DELAY_MILLIS
import com.pulsetimer.ui.tutorial.TutorialController
import com.pulsetimer.ui.tutorial.TutorialScreenTargets
import com.pulsetimer.ui.tutorial.TutorialSteps
import com.pulsetimer.ui.tutorial.TutorialTargets
import com.pulsetimer.ui.tutorial.TutorialTrigger
import com.pulsetimer.ui.tutorial.lazyListScrollPlan
import com.pulsetimer.ui.tutorial.tutorialTarget
import com.pulsetimer.viewmodel.IntervalSpec
import com.pulsetimer.viewmodel.TimerViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Позиция карточки параметров тренировки в ленте редактора: она стоит первой.
 */
private const val EDITOR_TEMPLATE_ITEM_INDEX = 0

/**
 * Позиция первого интервала в ленте редактора.
 *
 * Перед карточками интервалов идёт заголовок «Интервалы», поэтому первый
 * интервал — третий элемент ленты. Оба шага про интервал (сама карточка и её
 * кнопки) ведут к одному и тому же элементу.
 */
private const val EDITOR_FIRST_INTERVAL_ITEM_INDEX = 2

/**
 * Длительности появления и ухода карточки интервала в ленте.
 *
 * 180 / 150 мс — motion дизайн-системы: вход длиннее выхода. Значения задают
 * только анимацию списка и не влияют на видимость: после проявления карточки
 * альфой никто не управляет, поэтому она не может «застрять» полупрозрачной.
 */
private const val INTERVAL_FADE_IN_MILLIS = 180
private const val INTERVAL_FADE_OUT_MILLIS = 150

/**
 * Предел ожидания копии в списке перед прокруткой к ней.
 *
 * Команда «прокрути к копии» приходит раньше, чем лента перекомпонуется, но
 * копию могли успеть удалить. Без ограничения сбор индекса висел бы до
 * следующего дублирования; прокрутка здесь best-effort, так что таймаут
 * ничего не ломает.
 */
private const val INTERVAL_COPY_SCROLL_TIMEOUT_MILLIS = 1_000L

/**
 * Минимальная высота строки-пресета в диалоге добавления интервала.
 *
 * 56 dp — нижняя граница шкалы: тап-зона получается заметно больше 48 dp,
 * поэтому строка читается как элемент списка, а не как строчка текста.
 */
private val INTERVAL_PRESET_ROW_MIN_HEIGHT = 56.dp

/**
 * Пресет добавления интервала: подпись в диалоге и один-два готовых интервала.
 *
 * Цвета хранятся hex-строками, как в остальных сущностях: это данные интервала,
 * а не оформление экрана, поэтому сырые цвета в разметке здесь не нужны —
 * точку пресета красит существующий [parseColor]. Пресет «Работа + отдых» —
 * это два интервала, которые добавляются одной транзакцией.
 */
private data class IntervalPreset(
    val title: String,
    val caption: String,
    val intervals: List<IntervalSpec>
) {
    /** Цвет точки-индикатора: берётся у первого интервала пресета. */
    val accentHex: String get() = intervals.first().colorHex
}

private val INTERVAL_PRESETS = listOf(
    IntervalPreset(
        title = "Работа 20 с",
        caption = "Одна фаза работы",
        intervals = listOf(IntervalSpec(name = "Работа", durationSeconds = 20, colorHex = "#FF3B30"))
    ),
    IntervalPreset(
        title = "Отдых 10 с",
        caption = "Одна фаза отдыха",
        intervals = listOf(IntervalSpec(name = "Отдых", durationSeconds = 10, colorHex = "#007AFF"))
    ),
    IntervalPreset(
        title = "Работа + отдых 20 / 10",
        caption = "Два интервала подряд: работа, затем отдых",
        intervals = listOf(
            IntervalSpec(name = "Работа", durationSeconds = 20, colorHex = "#FF3B30"),
            IntervalSpec(name = "Отдых", durationSeconds = 10, colorHex = "#007AFF")
        )
    )
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun EditorScreen(
    tutorial: TutorialController,
    viewModel: TimerViewModel = viewModel(),
    templateId: Long,
    onBack: () -> Unit
) {
    val selectedTemplate by viewModel.selectedTemplate.collectAsStateWithLifecycle()
    val intervals by viewModel.selectedTemplateIntervals.collectAsStateWithLifecycle()
    val settings by AppSettingsStore.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Обучение по редактору — один раз, при первом открытии тренировки.
    TutorialTrigger(
        controller = tutorial,
        steps = TutorialSteps.EDITOR_SCREEN,
        enabled = !settings.editorTutorialCompleted && settings.tutorialCompleted,
        prefix = TutorialTargets.PREFIX_EDITOR,
        onCompleted = {
            AppSettingsStore.update { it.copy(editorTutorialCompleted = true) }
        },
        // Ждём, пока подгрузятся шаблон и интервалы: без них часть шагов
        // осталась бы без подсветки.
        startDelayMillis = EDITOR_START_DELAY_MILLIS
    )

    var name by remember(templateId) { mutableStateOf("") }
    var description by remember(templateId) { mutableStateOf("") }
    var initialized by remember(templateId) { mutableStateOf(false) }
    val latestName = rememberUpdatedState(name)
    val latestDescription = rememberUpdatedState(description)
    val latestInitialized = rememberUpdatedState(initialized)

    LaunchedEffect(templateId) {
        viewModel.selectTemplate(templateId)
    }

    LaunchedEffect(selectedTemplate?.id) {
        val template = selectedTemplate
        if (!initialized && template != null) {
            name = template.name
            description = template.description
            initialized = true
        }
    }

    LaunchedEffect(templateId, selectedTemplate?.id, initialized, name, description) {
        if (!initialized || selectedTemplate?.id != templateId) return@LaunchedEffect
        delay(500)
        viewModel.updateTemplateDetails(templateId, name, description)
    }

    DisposableEffect(templateId) {
        onDispose {
            if (latestInitialized.value) {
                viewModel.updateTemplateDetails(
                    templateId,
                    latestName.value,
                    latestDescription.value
                )
            }
        }
    }

    // ----- Пикеры уровня шаблона (фон / видео / музыка) -----
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                selectedTemplate?.let {
                    viewModel.updateTemplate(
                        it.copy(backgroundType = "CUSTOM_IMAGE", backgroundValue = uri.toString())
                    )
                }
            } catch (error: SecurityException) {
                Toast.makeText(context, "Не удалось сохранить доступ к изображению", Toast.LENGTH_LONG).show()
            }
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                selectedTemplate?.let {
                    viewModel.updateTemplate(
                        it.copy(backgroundType = "VIDEO", backgroundValue = uri.toString())
                    )
                }
            } catch (error: SecurityException) {
                Toast.makeText(context, "Не удалось сохранить доступ к видео", Toast.LENGTH_LONG).show()
            }
        }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                selectedTemplate?.let { viewModel.updateTemplate(it.copy(audioUri = uri.toString())) }
            } catch (error: SecurityException) {
                Toast.makeText(context, "Не удалось сохранить доступ к аудиофайлу", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ----- Пикеры уровня интервала: ОДИН launcher на тип -----
    // Раньше каждый IntervalItem держал по 3 собственных launcher'а. В LazyColumn
    // это давало регистрацию/дерегистрацию в ActivityResultRegistry на каждый
    // скролл-кадр. Теперь launcher'ы живут на уровне экрана, а целевой interval
    // передаётся через pending-id.
    var pendingImageIntervalId by remember { mutableStateOf<Long?>(null) }
    var pendingVideoIntervalId by remember { mutableStateOf<Long?>(null) }
    var pendingAudioIntervalId by remember { mutableStateOf<Long?>(null) }

    val intervalImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val intervalId = pendingImageIntervalId
        pendingImageIntervalId = null
        if (uri == null || intervalId == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            intervals.firstOrNull { it.id == intervalId }?.let { interval ->
                viewModel.updateInterval(
                    interval.copy(backgroundType = "CUSTOM_IMAGE", backgroundValue = uri.toString())
                )
            }
        } catch (error: SecurityException) {
            Toast.makeText(context, "Не удалось сохранить доступ к изображению", Toast.LENGTH_LONG).show()
        }
    }
    val intervalVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val intervalId = pendingVideoIntervalId
        pendingVideoIntervalId = null
        if (uri == null || intervalId == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            intervals.firstOrNull { it.id == intervalId }?.let { interval ->
                viewModel.updateInterval(
                    interval.copy(backgroundType = "VIDEO", backgroundValue = uri.toString())
                )
            }
        } catch (error: SecurityException) {
            Toast.makeText(context, "Не удалось сохранить доступ к видео", Toast.LENGTH_LONG).show()
        }
    }
    val intervalAudioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val intervalId = pendingAudioIntervalId
        pendingAudioIntervalId = null
        if (uri == null || intervalId == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            intervals.firstOrNull { it.id == intervalId }?.let { interval ->
                viewModel.updateInterval(interval.copy(audioUri = uri.toString()))
            }
        } catch (error: SecurityException) {
            Toast.makeText(context, "Не удалось сохранить доступ к аудиофайлу", Toast.LENGTH_LONG).show()
        }
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var editingInterval by remember { mutableStateOf<IntervalEntity?>(null) }
    val intervalsListState = rememberLazyListState()

    /**
     * Прокрутка к свежей копии — best-effort и никак не связана с видимостью.
     *
     * Раньше сигнал о копии был гейтом отображения: отменённая прокрутка,
     * пропуск скролла во время обучения или два быстрых дублирования подряд
     * оставляли карточку в базе с `alpha = 0`. Теперь появление и сдвиг рисует
     * `animateItem`, а команда лишь доводит ленту до копии: её отмена или ошибка
     * ничего не ломает.
     *
     * Пока идёт обучение, ленту ведёт тур: два `animateScrollToItem` подрались бы
     * за состояние списка.
     */
    LaunchedEffect(intervalsListState, tutorial) {
        viewModel.duplicatedIntervalCommands.collect { copyId ->
            if (tutorial.isRunning) return@collect
            // Индекс ждём в скомпонованном списке: значение из базы приходит
            // раньше, чем Compose перекомпонуется, и прокрутка ушла бы в no-op
            // по устаревшим координатам.
            val index = withTimeoutOrNull(INTERVAL_COPY_SCROLL_TIMEOUT_MILLIS) {
                snapshotFlow { intervals.indexOfFirst { it.id == copyId } }
                    .first { it >= 0 }
            } ?: return@collect
            // Отмену прокрутки (ленту перехватил тур или следующая команда) и её
            // ошибки намеренно не пробрасываем: отображение от этого не зависит,
            // а собственную отмену эффекта пробросит следующий `collect`.
            runCatching { intervalsListState.animateScrollToItem(index) }
        }
    }

    // Обучение само прокручивает ленту редактора: карточка интервала может
    // оказаться ниже экрана, и тогда подсветка шага «повисла» бы в пустоте.
    // Позиции берутся из именованных констант: числа в плане приходилось бы
    // сверять с разметкой на глаз, и новая карточка в начале ленты молча
    // сдвинула бы подсказки.
    // Карты помним: планы закрываются над стабильным состоянием ленты, а
    // действие — над колбэками экрана, поэтому пересобирать их на каждой
    // рекомпозиции незачем.
    val editorTutorialPlans = remember(intervalsListState) {
        mapOf(
            TutorialTargets.EDITOR_TEMPLATE to lazyListScrollPlan(
                state = intervalsListState,
                index = EDITOR_TEMPLATE_ITEM_INDEX
            ),
            TutorialTargets.EDITOR_INTERVAL to lazyListScrollPlan(
                state = intervalsListState,
                index = EDITOR_FIRST_INTERVAL_ITEM_INDEX
            ),
            TutorialTargets.EDITOR_INTERVAL_ACTIONS to lazyListScrollPlan(
                state = intervalsListState,
                index = EDITOR_FIRST_INTERVAL_ITEM_INDEX
            )
        )
    }
    TutorialScreenTargets(
        registry = tutorial.targets,
        plans = editorTutorialPlans,
        // Стрелка «назад»: обучение возвращает пользователя к списку тренировок.
        actions = remember(viewModel, onBack) {
            mapOf(
                TutorialTargets.EDITOR_BACK to {
                    viewModel.clearSelectedTemplate()
                    onBack()
                }
            )
        }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Редактор") },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            viewModel.clearSelectedTemplate()
                            onBack()
                        },
                        modifier = Modifier.tutorialTarget(
                            tutorial.targets,
                            TutorialTargets.EDITOR_BACK
                        )
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 12.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Изменения сохраняются автоматически",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FloatingActionButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.tutorialTarget(
                            tutorial.targets,
                            TutorialTargets.EDITOR_ADD_INTERVAL
                        ),
                        containerColor = MaterialTheme.colorScheme.primary
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Добавить интервал")
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            state = intervalsListState,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                selectedTemplate?.let { template ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tutorialTarget(
                                tutorial.targets,
                                TutorialTargets.EDITOR_TEMPLATE
                            ),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Параметры тренировки", style = MaterialTheme.typography.titleLarge)
                            Text("Значок тренировки", style = MaterialTheme.typography.titleMedium)
                            WorkoutEmojiPicker(
                                selected = template.iconEmoji,
                                onSelect = { emoji ->
                                    viewModel.updateTemplate(template.copy(iconEmoji = emoji))
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Название тренировки") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = { Text("Описание") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 4
                            )
                            Text("Фон", style = MaterialTheme.typography.titleMedium)
                            Button(
                                onClick = { imagePicker.launch(arrayOf("image/*")) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (template.backgroundType == "CUSTOM_IMAGE")
                                        "Выбрать другое изображение"
                                    else "Выбрать изображение"
                                )
                            }
                            Button(
                                onClick = { videoPicker.launch(arrayOf("video/*")) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (template.backgroundType == "VIDEO")
                                        "Выбрать другое видео"
                                    else "Выбрать видеофон"
                                )
                            }
                            if (template.backgroundType != "COLOR") {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.updateTemplate(
                                            template.copy(backgroundType = "COLOR", backgroundValue = "")
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Сбросить фон") }
                            }
                            Text("Музыка тренировки", style = MaterialTheme.typography.titleMedium)
                            Button(
                                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (template.audioUri == null)
                                        "Добавить мелодию"
                                    else "Заменить мелодию"
                                )
                            }
                            if (template.audioUri != null) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.updateTemplate(template.copy(audioUri = null))
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null)
                                    Text("Удалить мелодию")
                                }
                            }
                            Text("Вибрация шаблона", style = MaterialTheme.typography.titleMedium)
                            listOf(
                                0 to "Выключена",
                                1 to "Стандартная",
                                2 to "Интенсивная",
                                3 to "Нарастающая"
                            ).forEach { (patternId, label) ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(
                                        selected = template.vibrationPatternId == patternId,
                                        onClick = {
                                            viewModel.updateTemplate(template.copy(vibrationPatternId = patternId))
                                        }
                                    )
                                    Text(label)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text("Интервалы", style = MaterialTheme.typography.titleLarge)
            }

            if (intervals.isEmpty()) {
                item {
                    Text(
                        "Интервалов пока нет. Добавьте фазы тренировки кнопкой +.",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                itemsIndexed(intervals, key = { _, interval -> interval.id }) { index, interval ->
                    // Цели обучения ставим только на первую карточку: у остальных
                    // координаты перетирали бы подсветку друг друга.
                    val cardTutorialTarget = if (index == 0) {
                        Modifier.tutorialTarget(
                            tutorial.targets,
                            TutorialTargets.EDITOR_INTERVAL
                        )
                    } else {
                        Modifier
                    }
                    val actionsTutorialTarget = if (index == 0) {
                        Modifier.tutorialTarget(
                            tutorial.targets,
                            TutorialTargets.EDITOR_INTERVAL_ACTIONS
                        )
                    } else {
                        Modifier
                    }

                    IntervalItem(
                        interval = interval,
                        canMoveUp = index > 0,
                        canMoveDown = index < intervals.lastIndex,
                        actionsModifier = actionsTutorialTarget,
                        onEdit = { editingInterval = interval },
                        onDuplicate = {
                            viewModel.duplicateInterval(templateId, interval.id)
                        },
                        onDelete = { viewModel.deleteInterval(interval) },
                        onMoveUp = {
                            viewModel.moveInterval(templateId, interval.id, -1)
                        },
                        onMoveDown = {
                            viewModel.moveInterval(templateId, interval.id, 1)
                        },
                        onUpdate = viewModel::updateInterval,
                        onPickImage = {
                            pendingImageIntervalId = interval.id
                            intervalImagePicker.launch(arrayOf("image/*"))
                        },
                        onPickVideo = {
                            pendingVideoIntervalId = interval.id
                            intervalVideoPicker.launch(arrayOf("video/*"))
                        },
                        onPickAudio = {
                            pendingAudioIntervalId = interval.id
                            intervalAudioPicker.launch(arrayOf("audio/*"))
                        },
                        modifier = Modifier
                            // Появление и сдвиг карточки — целиком на animateItem:
                            // никакого внешнего сигнала и собственной alpha, поэтому
                            // карточка не может остаться невидимой.
                            .animateItem(
                                fadeInSpec = tween(durationMillis = INTERVAL_FADE_IN_MILLIS),
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                fadeOutSpec = tween(durationMillis = INTERVAL_FADE_OUT_MILLIS)
                            )
                            .then(cardTutorialTarget)
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showAddDialog) {
        AddIntervalDialog(
            onDismiss = { showAddDialog = false },
            // Пресет приносит готовый список: «работа + отдых» — это пара,
            // которая должна появиться одной транзакцией.
            onAdd = { specs ->
                viewModel.addIntervals(templateId, specs)
                showAddDialog = false
            }
        )
    }
    editingInterval?.let { interval ->
        EditIntervalDialog(
            interval = interval,
            onDismiss = { editingInterval = null },
            onSave = { name, duration, color ->
                viewModel.updateInterval(
                    interval.copy(
                        name = name,
                        durationSeconds = duration,
                        colorHex = color
                    )
                )
                editingInterval = null
            }
        )
    }
}

@Composable
fun IntervalItem(
    interval: IntervalEntity,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onUpdate: (IntervalEntity) -> Unit,
    onPickImage: () -> Unit,
    onPickVideo: () -> Unit,
    onPickAudio: () -> Unit,
    actionsModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    val accent = parseColor(interval.colorHex)
    val surface = MaterialTheme.colorScheme.surface
    val shape = RoundedCornerShape(22.dp)

    // ⚠️ Без Card и без shadow: Material 3 Card рисует резкую spot-shadow,
    // которая на Android 12+ оставляет прямоугольный «хвост» под скруглённой формой.
    // Используем Box + clip + background + border — визуально то же, но без артефактов.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(surface)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                shape = shape
            )
    ) {
        // ✅ Градиент только в верхней части карточки (за заголовком),
        // фиксированной высоты. Под кнопками — плоский surface.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.30f),
                            accent.copy(alpha = 0.10f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Акцентная полоска слева
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(6.dp)
                .height(72.dp)
                .background(accent, RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp))
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Строка с названием и действиями интервала — цель обучения:
            // отдельный modifier, чтобы подсветка охватывала только её.
            Row(
                modifier = Modifier.then(actionsModifier),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(accent, accent.copy(alpha = 0.55f))
                            ),
                            CircleShape
                        )
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        interval.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${interval.durationSeconds} сек",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Изменить интервал")
                }
                IconButton(onClick = onDuplicate) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "Дублировать интервал"
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Удалить интервал",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Порядок",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                    Icon(
                        Icons.Default.KeyboardArrowUp,
                        contentDescription = "Переместить интервал выше"
                    )
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                    Icon(
                        Icons.Default.KeyboardArrowDown,
                        contentDescription = "Переместить интервал ниже"
                    )
                }
            }
            OutlinedButton(
                onClick = onPickImage,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (interval.backgroundType == "CUSTOM_IMAGE")
                        "Заменить изображение"
                    else "Выбрать изображение"
                )
            }
            if (interval.backgroundType == "CUSTOM_IMAGE") {
                TextButton(
                    onClick = { onUpdate(interval.copy(backgroundType = "COLOR", backgroundValue = "")) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Сбросить изображение") }
            }
            OutlinedButton(
                onClick = onPickVideo,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (interval.backgroundType == "VIDEO")
                        "Заменить видеофон"
                    else "Выбрать видеофон"
                )
            }
            if (interval.backgroundType == "VIDEO") {
                TextButton(
                    onClick = { onUpdate(interval.copy(backgroundType = "COLOR", backgroundValue = "")) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Сбросить видеофон") }
            }
            OutlinedButton(
                onClick = onPickAudio,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (interval.audioUri == null) "Добавить мелодию" else "Заменить мелодию"
                )
            }
            if (interval.audioUri != null) {
                TextButton(
                    onClick = { onUpdate(interval.copy(audioUri = null)) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Удалить мелодию") }
            }
        }
    }
}

/**
 * Диалог добавления интервала: сначала пресеты, затем — при необходимости —
 * прежняя форма.
 *
 * Пресеты закрывают самый частый сценарий («работа / отдых») в один тап и без
 * ввода с клавиатуры. Пара «работа + отдых» уходит в [TimerViewModel.addIntervals]
 * одним списком: база вставит её одной транзакцией, поэтому половины пресета
 * в ленте не бывает.
 *
 * Primary-кнопки у диалога нет: выбор варианта сразу закрывает его (экран-хозяин
 * получает [onAdd] и снимает флаг показа). Осталась только «Отмена», иначе
 * пришлось бы добавить кнопку, которая ничего не делает.
 */
@Composable
fun AddIntervalDialog(
    onDismiss: () -> Unit,
    onAdd: (List<IntervalSpec>) -> Unit
) {
    // Форма «своего» интервала — второй шаг того же диалога: отдельный экран
    // с полями поверх выбора пресета, чтобы не смешивать два состояния.
    var showCustomForm by remember { mutableStateOf(false) }

    if (showCustomForm) {
        IntervalEditorDialog(
            interval = null,
            // «Отмена» в форме возвращает к списку пресетов: так пользователь
            // может передумать и выбрать готовый вариант, не открывая диалог заново.
            onDismiss = { showCustomForm = false },
            onSave = { name, duration, color ->
                onAdd(listOf(IntervalSpec(name, duration, color)))
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый интервал") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                INTERVAL_PRESETS.forEach { preset ->
                    IntervalPresetRow(
                        title = preset.title,
                        caption = preset.caption,
                        accent = parseColor(preset.accentHex),
                        onClick = { onAdd(preset.intervals) }
                    )
                }
                // «Свой интервал» — отдельная строка-действие: отличается от
                // пресетов не только цветом, но и текстом, поэтому смысл
                // читается и без цветового зрения.
                TextButton(
                    onClick = { showCustomForm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = INTERVAL_PRESET_ROW_MIN_HEIGHT)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        // Иконка декоративная: подпись «Свой интервал…» рядом уже
                        // называет действие. Своё описание заставило бы TalkBack
                        // прочитать название дважды.
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Свой интервал…")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

/**
 * Строка-пресет в диалоге добавления интервала.
 *
 * Вся строка — одна тап-зона высотой не меньше [INTERVAL_PRESET_ROW_MIN_HEIGHT]:
 * пользователь попадает по ней из любого места, а не только по названию.
 * Отделяется от соседей границей `outlineVariant`, а не тенью: в OLED-теме
 * elevation не видна. Цвет точки — единственный акцент, смысл фазы при этом
 * продублирован названием интервала.
 */
@Composable
private fun IntervalPresetRow(
    title: String,
    caption: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = INTERVAL_PRESET_ROW_MIN_HEIGHT)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.medium
            )
            .clickable(
                role = Role.Button,
                onClickLabel = "Добавить интервал",
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(accent, CircleShape)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                caption,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EditIntervalDialog(
    interval: IntervalEntity,
    onDismiss: () -> Unit,
    onSave: (String, Int, String) -> Unit
) {
    IntervalEditorDialog(
        interval = interval,
        onDismiss = onDismiss,
        onSave = onSave
    )
}

@Composable
private fun IntervalEditorDialog(
    interval: IntervalEntity?,
    onDismiss: () -> Unit,
    onSave: (String, Int, String) -> Unit
) {
    var name by remember(interval?.id) { mutableStateOf(interval?.name.orEmpty()) }
    var duration by remember(interval?.id) {
        mutableStateOf(interval?.durationSeconds?.toString().orEmpty())
    }
    var selectedColor by remember(interval?.id) {
        mutableStateOf(interval?.colorHex ?: "#FF3B30")
    }

    val colors = listOf(
        "#FF3B30" to "Красный",
        "#007AFF" to "Синий",
        "#FFCC00" to "Желтый",
        "#34C759" to "Зеленый",
        "#AF52DE" to "Фиолетовый"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (interval == null) "Новый интервал" else "Изменить интервал") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = duration,
                    onValueChange = { duration = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Длительность (сек)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Цвет фона: ${
                        colors.firstOrNull { it.first == selectedColor }?.second ?: "—"
                    }",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    colors.forEach { (hex, label) ->
                        val isSelected = selectedColor == hex
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(parseColor(hex))
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                width = 3.dp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                shape = CircleShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { selectedColor = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Выбран",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dur = duration.toIntOrNull()
                        ?: interval?.durationSeconds
                        ?: 10
                    if (name.isNotBlank()) {
                        onSave(name.trim(), dur, selectedColor)
                    }
                }
            ) {
                Text(if (interval == null) "Добавить" else "Сохранить")
            }
        },
        dismissButton = {
            Button(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}