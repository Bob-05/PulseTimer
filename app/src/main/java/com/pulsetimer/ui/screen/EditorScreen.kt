package com.pulsetimer.ui.screen

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsetimer.data.AppSettingsStore
import com.pulsetimer.data.EDITOR_INTERVAL_LAYOUT_COMPACT
import com.pulsetimer.data.EDITOR_INTERVAL_LAYOUT_DETAILED
import com.pulsetimer.data.entity.IntervalEntity
import com.pulsetimer.data.entity.TemplateEntity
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
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
 * Минимальная высота свёрнутой строки интервала.
 *
 * 64 dp — плотная строка списка: название, длительность и метки наличия фона
 * помещаются в одну строку, а тап-зона заметно больше 48 dp. Раньше карточка
 * занимала около 300 dp, и десять интервалов растягивались на три экрана.
 */
private val INTERVAL_ROW_MIN_HEIGHT = 64.dp

/**
 * Ширина акцентной полоски интервала.
 *
 * Цвет интервала показываем полоской, а не градиентом на полкарточки: полоска
 * читается и в OLED-теме, где тени и «свечение» не видны, и не спорит с текстом.
 */
private val INTERVAL_ACCENT_STRIPE_WIDTH = 4.dp

/**
 * Место под ручку перетаскивания справа в строке.
 *
 * Ручка — единственная точка, с которой начинается drag, поэтому её ширина
 * задана отдельной константой: строка не должна сжиматься, когда рядом
 * появились метки фона и мелодии.
 */
private val INTERVAL_DRAG_HAND_SLOT_WIDTH = 48.dp

/**
 * Тап-зона ручки перетаскивания.
 *
 * 48 dp — минимум из дизайн-системы: иконка занимает 24 dp, но палец должен
 * попадать в ручку с первого раза. Промах по такой зоне не открывает карточку:
 * ручка перехватывает касание раньше строки.
 */
private val INTERVAL_DRAG_HAND_TOUCH_TARGET = 48.dp

/**
 * Длительность поворота шеврона раскрытия.
 *
 * 180 мс — motion дизайн-системы для смены состояния: дольше выглядело бы
 * «задумчиво», короче — как рывок.
 */
private const val INTERVAL_CHEVRON_ROTATION_MILLIS = 180

/**
 * Минимальная высота строки интервала в кратком режиме.
 *
 * 48 dp — нижняя граница шкалы и та же высота, что у тап-зон `⋮` и ручки:
 * краткий вид не должен делать строку тоньше пальца. В подробном режиме
 * строка выше — [INTERVAL_ROW_MIN_HEIGHT], потому что время стоит второй
 * строкой под названием.
 */
private val INTERVAL_COMPACT_ROW_MIN_HEIGHT = 48.dp

/**
 * Длительность перехода между режимами списка.
 *
 * 180 мс — motion дизайн-системы для смены состояния: строки успевают
 * прочитаться как «те же карточки в другой раскладке». Пружин здесь нет
 * специально: сдвиг соседей уже ведёт `animateItem`, вторая пружина на том
 * же кадре читалась бы как «линза».
 */
private const val INTERVAL_LAYOUT_SWITCH_MILLIS = 180

/**
 * Минимальная высота строки-пресета в диалоге добавления интервала.
 *
 * 56 dp — нижняя граница шкалы: тап-зона получается заметно больше 48 dp,
 * поэтому строка читается как элемент списка, а не как строчка текста.
 */
private val INTERVAL_PRESET_ROW_MIN_HEIGHT = 56.dp

internal fun formatEditorDuration(totalSeconds: Int): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%02d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

internal fun parseEditorDuration(raw: String): Int? =
    raw.filter(Char::isDigit).toIntOrNull()?.takeIf { it in 1..3600 }

@Composable
fun PulseTimerLogo(modifier: Modifier = Modifier) {
    val lineColor = MaterialTheme.colorScheme.secondary
    val stroke = 3.dp
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(48.dp, 24.dp)) {
            val strokePx = stroke.toPx()
            drawLine(
                color = lineColor,
                start = Offset(0f, size.height * 0.65f),
                end = Offset(size.width * 0.24f, size.height * 0.65f),
                strokeWidth = strokePx
            )
            drawLine(
                color = lineColor,
                start = Offset(size.width * 0.24f, size.height * 0.65f),
                end = Offset(size.width * 0.42f, size.height * 0.18f),
                strokeWidth = strokePx
            )
            drawLine(
                color = lineColor,
                start = Offset(size.width * 0.42f, size.height * 0.18f),
                end = Offset(size.width * 0.58f, size.height * 0.88f),
                strokeWidth = strokePx
            )
            drawLine(
                color = lineColor,
                start = Offset(size.width * 0.58f, size.height * 0.88f),
                end = Offset(size.width, size.height * 0.88f),
                strokeWidth = strokePx
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Timer",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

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
        caption = "Работа 20 с → отдых 10 с · всего 30 с",
        intervals = listOf(
            IntervalSpec(name = "Работа", durationSeconds = 20, colorHex = "#FF3B30"),
            IntervalSpec(name = "Отдых", durationSeconds = 10, colorHex = "#007AFF")
        )
    )
)

/**
 * Позиция в ленте интервалов, на которую встанет перетаскиваемая карточка.
 *
 * Считается по видимым элементам (`layoutInfo`), а не по смещению в пикселях:
 * высота свёрнутой строки и раскрытой карточки разная, и жёсткая арифметика
 * «сколько строк пройдено» промахивалась бы на раскрытых настройках. Берём ту
 * карточку, чей центр ближе всего к центру перетаскиваемой, — порог переключения
 * получается естественным (половина высоты соседа), и лента не дёргается от
 * каждого пикселя.
 *
 * Заголовок «Интервалы» и карточка тренировки в расчёт не идут: их индексы в
 * `LazyColumn` меньше [EDITOR_FIRST_INTERVAL_ITEM_INDEX], а завершающий
 * `Spacer` — больше последнего интервала.
 *
 * @return индекс интервала в ленте интервалов либо `null`, если целей нет.
 */
private fun resolveDragTargetIntervalIndex(
    visibleItems: List<LazyListItemInfo>,
    draggedIntervalId: Long,
    draggedCenterY: Float,
    intervalsCount: Int
): Int? {
    val lastItemIndex = EDITOR_FIRST_INTERVAL_ITEM_INDEX + intervalsCount - 1
    return visibleItems
        .asSequence()
        // Свою же карточку пропускаем: иначе при небольшом смещении ближайшей
        // всегда была бы она, и цель никогда бы не сменилась.
        .filter { it.key != draggedIntervalId }
        .filter { it.index in EDITOR_FIRST_INTERVAL_ITEM_INDEX..lastItemIndex }
        .minByOrNull { info -> abs(info.offset + info.size / 2f - draggedCenterY) }
        ?.let { info -> info.index - EDITOR_FIRST_INTERVAL_ITEM_INDEX }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun EditorScreen(
    tutorial: TutorialController,
    viewModel: TimerViewModel = viewModel(),
    templateId: Long,
    onBack: () -> Unit,
    onSettings: () -> Unit
) {
    val selectedTemplate by viewModel.selectedTemplate.collectAsStateWithLifecycle()
    val intervals by viewModel.selectedTemplateIntervals.collectAsStateWithLifecycle()
    val settings by AppSettingsStore.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val totalDurationSeconds by remember(intervals) {
        derivedStateOf { intervals.sumOf { it.durationSeconds } }
    }

    // Режим списка живёт в настройках, а не в состоянии экрана: выбор должен
    // пережить перезапуск, поэтому единственный источник правды —
    // `AppSettingsStore`. Сравниваем с константой подробного вида, а не с
    // «не COMPACT»: неизвестное значение уже нормализовано в хранилище.
    val detailedLayout = settings.editorIntervalLayout == EDITOR_INTERVAL_LAYOUT_DETAILED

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
    var showGeneralSettings by rememberSaveable(templateId) { mutableStateOf(false) }
    var mainSettingsExpanded by rememberSaveable(templateId) { mutableStateOf(false) }
    var intervalsExpanded by rememberSaveable(templateId) { mutableStateOf(true) }
    val intervalsListState = rememberLazyListState()

    // Раскрытые карточки — множество id на уровне экрана: раскрыть можно
    // несколько подряд (например, сравнить фон двух интервалов), а состояние
    // принадлежит экрану, а не элементу ленты. `listSaver` нужен потому, что
    // Set не умеет сохраняться в Bundle сам по себе; без него поворот экрана
    // закрывал бы все раскрытые карточки.
    var expandedIntervalIds by rememberSaveable(
        stateSaver = listSaver(
            save = { ids -> ids.toList() },
            restore = { saved -> saved.toSet() }
        )
    ) { mutableStateOf(emptySet<Long>()) }

    // ----- Перетаскивание интервалов -----
    // Состояние живёт на экране, а не в карточке: элемент `LazyColumn`
    // пересоздаётся при прокрутке, и `remember` внутри него потерял бы
    // смещение прямо посреди жеста.
    // `dragOffsetY` — накопленное смещение пальца в пикселях,
    // `dragTargetIndex` — позиция, на которую карточка встанет при отпускании.
    var draggedIntervalId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableStateOf(0f) }
    var dragTargetIndex by remember { mutableStateOf<Int?>(null) }
    // Геометрия карточки на момент старта: пока идёт жест, лента не двигается,
    // поэтому смещение и высоту достаточно запомнить один раз.
    var dragStartOffsetY by remember { mutableStateOf(0) }
    var dragStartHeight by remember { mutableStateOf(0) }
    // Список интервалов читаем через `rememberUpdatedState`: колбэки drag живут
    // в `pointerInput` карточки, который не перезапускается при перестановке
    // ленты, и прямой захват `intervals` оставил бы в замыкании устаревший
    // список — перестановка считалась бы по несуществующим индексам.
    val latestIntervals = rememberUpdatedState(intervals)
    val hapticFeedback = LocalHapticFeedback.current

    /**
     * Раскрытие карточки. Пока идёт перетаскивание, тап игнорируется: жест
     * начинается с долгого нажатия на ручку, но отпустить палец можно на самой
     * строке — раскрывать настройки в этот момент неуместно.
     */
    fun toggleIntervalExpanded(intervalId: Long) {
        if (draggedIntervalId != null) return
        expandedIntervalIds = if (intervalId in expandedIntervalIds) {
            expandedIntervalIds - intervalId
        } else {
            expandedIntervalIds + intervalId
        }
    }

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
                title = { PulseTimerLogo() },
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
                },
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Настройки приложения"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.tutorialTarget(
                    tutorial.targets,
                    TutorialTargets.EDITOR_ADD_INTERVAL
                ),
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Добавить интервал",
                    modifier = Modifier.size(24.dp)
                )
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
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        template.name.ifBlank { "Без названия" },
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        template.description.ifBlank { "Без описания" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { showGeneralSettings = true }) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Настроить тренировку"
                                    )
                                }
                            }
                            AnimatedVisibility(
                                visible = mainSettingsExpanded,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(bottom = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                            Text("Значок", style = MaterialTheme.typography.titleMedium)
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
                            Text("Оформление", style = MaterialTheme.typography.titleMedium)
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
                            Text("Сигнал", style = MaterialTheme.typography.titleMedium)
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
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = if (intervalsExpanded) {
                                    "Свернуть интервалы"
                                } else {
                                    "Развернуть интервалы"
                                },
                                onClick = { intervalsExpanded = !intervalsExpanded }
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Интервалы", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${intervals.size} инт. · ${formatEditorDuration(totalDurationSeconds)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ExpandMore,
                            contentDescription = if (intervalsExpanded) {
                                "Свернуть интервалы"
                            } else {
                                "Развернуть интервалы"
                            },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (intervalsExpanded) {
                if (intervals.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Добавьте первый интервал",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Начните с готового пресета или создайте свою фазу.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { showAddDialog = true }) {
                            Text("Добавить интервал")
                        }
                    }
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

                    val isDragged = draggedIntervalId == interval.id
                    val intervalStartSeconds = intervals
                        .take(index)
                        .sumOf { it.durationSeconds }

                    IntervalItem(
                        interval = interval,
                        position = index,
                        startSeconds = intervalStartSeconds,
                        intervalsCount = intervals.size,
                        dragging = isDragged,
                        expanded = expandedIntervalIds.contains(interval.id),
                        detailed = detailedLayout,
                        onToggleExpanded = { toggleIntervalExpanded(interval.id) },
                        actionsModifier = actionsTutorialTarget,
                        onEdit = { editingInterval = interval },
                        onDuplicate = {
                            viewModel.duplicateInterval(templateId, interval.id)
                        },
                        onDelete = {
                            viewModel.deleteInterval(interval)
                            scope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = "Интервал «${interval.name}» удалён",
                                    actionLabel = "Отменить",
                                    withDismissAction = true,
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    viewModel.restoreInterval(interval)
                                }
                            }
                        },
                        // Меню `⋮` — доступный путь для экранного диктора: ручку
                        // TalkBack перетащить не может, поэтому пункты «выше /
                        // ниже» остаются, хотя стрелок в строке больше нет.
                        onMoveTo = { targetIndex ->
                            viewModel.moveIntervalTo(templateId, index, targetIndex)
                        },
                        onDragStart = {
                            draggedIntervalId = interval.id
                            dragOffsetY = 0f
                            dragTargetIndex = index
                            // Смещение и высоту запоминаем до начала движения:
                            // внутри жеста layoutInfo уже сдвигается вместе
                            // с карточкой, и отсчёт «поплыл» бы.
                            val draggedInfo = intervalsListState.layoutInfo.visibleItemsInfo
                                .firstOrNull { it.key == interval.id }
                            dragStartOffsetY = draggedInfo?.offset ?: 0
                            dragStartHeight = draggedInfo?.size ?: 0
                            // Долгое нажатие — единственный вход в перетаскивание,
                            // и отклик подтверждает, что карточка «взялась».
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDrag = { deltaY ->
                            dragOffsetY += deltaY
                            dragTargetIndex = resolveDragTargetIntervalIndex(
                                visibleItems = intervalsListState.layoutInfo.visibleItemsInfo,
                                draggedIntervalId = interval.id,
                                draggedCenterY = dragStartOffsetY + dragStartHeight / 2f + dragOffsetY,
                                intervalsCount = intervals.size
                            ) ?: dragTargetIndex
                        },
                        onDragEnd = {
                            val movingId = draggedIntervalId
                            val target = dragTargetIndex
                            if (movingId != null && target != null) {
                                // Источник ищем в актуальном списке: за время
                                // жеста лента могла переставиться.
                                val from = latestIntervals.value.indexOfFirst { it.id == movingId }
                                if (from >= 0) {
                                    viewModel.moveIntervalTo(templateId, from, target)
                                }
                            }
                            draggedIntervalId = null
                            dragOffsetY = 0f
                            dragTargetIndex = null
                        },
                        onDragCancel = {
                            // Отмену (жест перехватил скролл или экран ушёл)
                            // не пишем в базу: карточка возвращается на место.
                            draggedIntervalId = null
                            dragOffsetY = 0f
                            dragTargetIndex = null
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
                            // Перетаскиваемая карточка едет поверх соседей: без
                            // `zIndex` её накрыла бы следующая строка, а без
                            // `translationY` смещение пальца было бы не видно.
                            // Смещение читается в draw-фазе, поэтому жест не
                            // вызывает рекомпозицию всей ленты на каждый кадр.
                            .zIndex(if (isDragged) 1f else 0f)
                            .graphicsLayer { translationY = if (isDragged) dragOffsetY else 0f }
                    )
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showGeneralSettings) {
        selectedTemplate?.let { template ->
            GeneralWorkoutSettingsSheet(
                template = template,
                name = name,
                description = description,
                onNameChange = { name = it },
                onDescriptionChange = { description = it },
                onUpdate = viewModel::updateTemplate,
                onPickImage = { imagePicker.launch(arrayOf("image/*")) },
                onPickVideo = { videoPicker.launch(arrayOf("video/*")) },
                onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
                onDismiss = { showGeneralSettings = false }
            )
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

/**
 * Строка интервала: всегда одна строка — в подробном режиме высотой
 * [INTERVAL_ROW_MIN_HEIGHT], в кратком — [INTERVAL_COMPACT_ROW_MIN_HEIGHT].
 *
 * В тренировке постоянно нужны только название и длительность, а выбор фона,
 * видео и мелодии — редкий сценарий. Поэтому настройки и действия спрятаны
 * в раскрывающуюся часть: десять интервалов занимают два экрана вместо трёх.
 * Единственный акцент — полоска [INTERVAL_ACCENT_STRIPE_WIDTH] слева: градиент
 * на 96 dp и радиальный кружок занимали четверть карточки ради декора
 * и уводили внимание от цифр времени.
 *
 * Порядок меняется двумя путями. Ручка [Icons.Default.DragHandle] справа —
 * перетаскивание: жест начинается с долгого нажатия, поэтому прокрутка ленты
 * не превращается в случайный drag. Меню `⋮` дублирует перестановку пунктами
 * «Переместить выше / ниже»: экранный диктор ручку не тащит.
 *
 * Раскладка приходит из настроек ([detailed]). «Подробно» — строка с
 * метаданными (эмодзи, цвет, метки фона и мелодии) и раскрывающимися
 * настройками; «кратко» — одна строка «название · время» с ручкой и `⋮`,
 * где собраны все действия, потому что раскрытия в кратком режиме нет.
 *
 * [actionsModifier] несёт цель обучения `EDITOR_INTERVAL_ACTIONS` и висит на
 * кнопке `⋮`: тур подсвечивает меню действий, а не всю строку.
 */
@Composable
fun IntervalItem(
    interval: IntervalEntity,
    position: Int,
    startSeconds: Int,
    intervalsCount: Int,
    dragging: Boolean,
    expanded: Boolean,
    detailed: Boolean,
    onToggleExpanded: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onMoveTo: (targetIndex: Int) -> Unit,
    onDragStart: () -> Unit,
    onDrag: (deltaY: Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onUpdate: (IntervalEntity) -> Unit,
    onPickImage: () -> Unit,
    onPickVideo: () -> Unit,
    onPickAudio: () -> Unit,
    actionsModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    val accent = parseColor(interval.colorHex)
    val shape = MaterialTheme.shapes.medium
    var menuExpanded by remember { mutableStateOf(false) }
    // Колбэки drag читаем через `rememberUpdatedState`: `pointerInput` не
    // перезапускается при перестановке ленты (иначе жест оборвался бы), а
    // захваченный в замыкании `position` устарел бы после первого перемещения.
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    // Шеврон поворачиваем, а не подменяем иконку: поворот читается как «та же
    // кнопка в другом состоянии», подмена — как новая кнопка в другом месте.
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = INTERVAL_CHEVRON_ROTATION_MILLIS),
        label = "interval_chevron_rotation"
    )
    // Раскрытые настройки существуют только в подробном режиме: краткий вид —
    // всегда одна строка, иначе «кратко» повторяло бы свёрнутое «подробно».
    val detailsVisible = detailed && expanded
    // Высоту строки ведём анимацией, а не мгновенной сменой `heightIn`:
    // переход между режимами — смена состояния, и ей положены 180 мс.
    val rowMinHeight by animateDpAsState(
        targetValue = if (detailed) INTERVAL_ROW_MIN_HEIGHT else INTERVAL_COMPACT_ROW_MIN_HEIGHT,
        animationSpec = tween(durationMillis = INTERVAL_LAYOUT_SWITCH_MILLIS),
        label = "interval_row_min_height"
    )

    // ⚠️ Без Card и без shadow: Material 3 Card рисует резкую spot-shadow,
    // которая на Android 12+ оставляет прямоугольный «хвост» под скруглённой формой.
    // Column + clip + background + border — визуально то же, но без артефактов.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 1.dp,
                // Пока карточку тянут, границу красим акцентом: в OLED тень и
                // «подъём» не видны, и без неё непонятно, какую строку двигают.
                // Это состояние взаимодействия, поэтому primary уместен, а
                // новых цветов не требуется.
                color = if (dragging) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                },
                shape = shape
            )
    ) {
        // В подробном режиме вся строка — тап-зона раскрытия: попасть в неё
        // проще, чем в шеврон
        // 24 dp, а шеврон остаётся отдельной кнопкой для тех, кто ищет видимый
        // переключатель (и для TalkBack — со своим описанием действия).
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = rowMinHeight)
                // IntrinsicSize.Min нужен полоске: без него `fillMaxHeight`
                // внутри LazyColumn растянул бы её на высоту всего вьюпорта.
                .height(IntrinsicSize.Min)
                .then(
                    // В кратком режиме раскрывать нечего, поэтому строка не
                    // кликабельна: тап, который ничего не делает, читается как
                    // поломка.
                    if (detailed) {
                        Modifier.clickable(
                            role = Role.Button,
                            onClickLabel = if (expanded) {
                                "Свернуть настройки"
                            } else {
                                "Развернуть настройки"
                            },
                            onClick = onToggleExpanded
                        )
                    } else {
                        Modifier
                    }
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Полоска цвета и эмодзи — метаданные подробного режима: в кратком
            // строка остаётся «только данные», иначе сэкономленная высота
            // съедалась бы обратно декором.
            if (detailed) {
                Box(
                    modifier = Modifier
                        .width(INTERVAL_ACCENT_STRIPE_WIDTH)
                        .fillMaxHeight()
                        .background(accent)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            if (detailed) {
                Text(
                    interval.iconEmoji,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            if (detailed) {
                IntervalDetailedTitle(
                    interval = interval,
                    position = position,
                    startSeconds = startSeconds,
                    modifier = Modifier.weight(1f)
                )
            } else {
                IntervalCompactTitle(
                    interval = interval,
                    modifier = Modifier.weight(1f)
                )
            }
            if (detailed) {
                IntervalPresenceMarks(
                    interval = interval,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.then(actionsModifier)
            ) {
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = "Действия с интервалом"
                )
            }
            // Меню — Popup, в разметке строки он не участвует, поэтому
            // его ширина не влияет на размеры карточки.
            IntervalActionsMenu(
                expanded = menuExpanded,
                onDismiss = { menuExpanded = false },
                interval = interval,
                canMoveUp = position > 0,
                canMoveDown = position < intervalsCount - 1,
                onEdit = onEdit,
                onDuplicate = onDuplicate,
                onMoveUp = { onMoveTo(position - 1) },
                onMoveDown = { onMoveTo(position + 1) },
                onDelete = onDelete,
                // Медиа-действия есть и в меню: в кратком режиме раскрытия нет,
                // а фон и мелодию менять нужно и там.
                onPickImage = onPickImage,
                onPickVideo = onPickVideo,
                onPickAudio = onPickAudio,
                // Сброс фона и удаление мелодии — те же правки сущности, что в
                // раскрытых настройках: отдельных колбэков у экрана для них нет.
                onResetBackground = {
                    onUpdate(interval.copy(backgroundType = "COLOR", backgroundValue = ""))
                },
                onRemoveAudio = { onUpdate(interval.copy(audioUri = null)) }
            )
            if (detailed) {
                IconButton(onClick = onToggleExpanded) {
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (expanded) {
                            "Свернуть настройки"
                        } else {
                            "Развернуть настройки"
                        },
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                    )
                }
            }
            // Ручка перетаскивания — единственная точка, с которой начинается
            // drag. Жест стартует после долгого нажатия: обычное касание и
            // прокрутка ленты остаются за строкой и списком, а событие движения
            // ручка забирает себе, иначе список тянулся бы вместе с карточкой.
            Box(
                modifier = Modifier
                    .width(INTERVAL_DRAG_HAND_SLOT_WIDTH)
                    .height(INTERVAL_DRAG_HAND_TOUCH_TARGET)
                    .pointerInput(interval.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { currentOnDragStart() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                currentOnDrag(dragAmount.y)
                            },
                            onDragEnd = { currentOnDragEnd() },
                            onDragCancel = { currentOnDragCancel() }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DragHandle,
                    contentDescription = "Перетащить интервал",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        AnimatedVisibility(
            visible = detailsVisible,
            // Раскрытие — расширение по вертикали от верхнего края плюс
            // короткий fade: строка читается как деталь, выехавшая из неё,
            // а соседние карточки сдвигает `animateItem` списка.
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                expandFrom = Alignment.Top
            ) + fadeIn(animationSpec = tween(durationMillis = INTERVAL_FADE_IN_MILLIS)),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                shrinkTowards = Alignment.Top
            ) + fadeOut(animationSpec = tween(durationMillis = INTERVAL_FADE_OUT_MILLIS))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                // Действия доступны и здесь: раскрывший настройки пользователь
                // не должен возвращаться к меню `⋮` ради копии.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDuplicate,
                        modifier = Modifier.weight(1f)
                    ) { Text("Дублировать") }
                    OutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) { Text("Удалить") }
                }
            }
        }
    }
}

/**
 * Название и время в подробном режиме: время второй строкой.
 *
 * В подробном режиме на экране и так больше информации, поэтому строки
 * разнесены: название получает всю ширину, а цифры стоят отдельно.
 */
@Composable
private fun IntervalDetailedTitle(
    interval: IntervalEntity,
    position: Int,
    startSeconds: Int,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = "${position + 1}. " + formatEditorDuration(startSeconds),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        IntervalNameText(interval.name)
        IntervalDurationText(seconds = interval.durationSeconds)
    }
}

/**
 * Название и время одной строкой — краткий режим.
 *
 * Время прижато к правому краю: строки разной длины читаются как таблица,
 * и глаз не ищет цифры после каждого названия.
 */
@Composable
private fun IntervalCompactTitle(interval: IntervalEntity, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        IntervalNameText(name = interval.name, modifier = Modifier.weight(1f))
        IntervalDurationText(
            seconds = interval.durationSeconds,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

/** Название интервала: одна строка, длинное имя обрезается многоточием. */
@Composable
private fun IntervalNameText(name: String, modifier: Modifier = Modifier) {
    Text(
        text = name,
        modifier = modifier,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * Длительность интервала.
 *
 * Единицы — через неразрывный пробел: «20 с» не должно разрываться на две
 * строки на узких экранах и при крупном масштабе шрифта.
 */
@Composable
private fun IntervalDurationText(seconds: Int, modifier: Modifier = Modifier) {
    Text(
        text = seconds.toString() + "\u00A0с",
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * Метки того, что у интервала уже задано: фон-картинка, видеофон, мелодия.
 *
 * Без них про фон и мелодию не узнать, пока не раскроешь настройки. Иконки
 * маленькие (16 dp) и по форме декоративные, но несут смысл, поэтому у каждой
 * есть `contentDescription` — TalkBack читает их как текст, а не пропускает.
 * Если ничего не задано, composable не рисует ничего и не занимает ширину:
 * пустой отступ справа от названия выглядел бы как сбитая разметка.
 */
@Composable
private fun IntervalPresenceMarks(
    interval: IntervalEntity,
    modifier: Modifier = Modifier
) {
    val hasImageBackground = interval.backgroundType == "CUSTOM_IMAGE"
    val hasVideoBackground = interval.backgroundType == "VIDEO"
    val hasAudio = interval.audioUri != null
    if (!hasImageBackground && !hasVideoBackground && !hasAudio) return

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasImageBackground) {
            IntervalPresenceMark(Icons.Default.Image, "Фон: изображение")
        }
        if (hasVideoBackground) {
            IntervalPresenceMark(Icons.Default.Movie, "Фон: видео")
        }
        if (hasAudio) {
            IntervalPresenceMark(Icons.Default.MusicNote, "Есть мелодия")
        }
    }
}

/** Одна иконка-метка: цвет берём из схемы, чтобы метка не спорила с акцентом. */
@Composable
private fun IntervalPresenceMark(imageVector: ImageVector, contentDescription: String) {
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp)
    )
}

/**
 * Меню `⋮` свёрнутой строки: действия, ради которых не нужно раскрывать настройки.
 *
 * Перестановка осталась здесь, хотя в строке есть ручка перетаскивания: drag
 * недоступен экранному диктору, поэтому TalkBack меняет порядок этими пунктами.
 * Медиа-пункты (изображение, видеофон, мелодия) появились ради краткого
 * режима: раскрытия там нет, а фон и мелодию менять нужно и в нём. Подписи
 * зависят от того, что уже задано: «Заменить изображение» вместо «Выбрать
 * изображение» — иначе непонятно, затрётся ли текущий фон.
 *
 * Каждый пункт сам закрывает меню — иначе оно осталось бы висеть поверх
 * открывшегося диалога правки.
 */
@Composable
private fun IntervalActionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    interval: IntervalEntity,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    onPickImage: () -> Unit,
    onPickVideo: () -> Unit,
    onPickAudio: () -> Unit,
    onResetBackground: () -> Unit,
    onRemoveAudio: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Изменить") },
            onClick = {
                onDismiss()
                onEdit()
            }
        )
        DropdownMenuItem(
            text = { Text("Дублировать") },
            onClick = {
                onDismiss()
                onDuplicate()
            }
        )
        DropdownMenuItem(
            text = { Text("Переместить выше") },
            onClick = {
                onDismiss()
                onMoveUp()
            },
            enabled = canMoveUp
        )
        DropdownMenuItem(
            text = { Text("Переместить ниже") },
            onClick = {
                onDismiss()
                onMoveDown()
            },
            enabled = canMoveDown
        )
        DropdownMenuItem(
            text = {
                Text(
                    if (interval.backgroundType == "CUSTOM_IMAGE") {
                        "Заменить изображение"
                    } else {
                        "Выбрать изображение"
                    }
                )
            },
            onClick = {
                onDismiss()
                onPickImage()
            }
        )
        DropdownMenuItem(
            text = {
                Text(
                    if (interval.backgroundType == "VIDEO") {
                        "Заменить видеофон"
                    } else {
                        "Выбрать видеофон"
                    }
                )
            },
            onClick = {
                onDismiss()
                onPickVideo()
            }
        )
        DropdownMenuItem(
            text = {
                Text(
                    if (interval.audioUri == null) {
                        "Добавить мелодию"
                    } else {
                        "Заменить мелодию"
                    }
                )
            },
            onClick = {
                onDismiss()
                onPickAudio()
            }
        )
        // Сброс и удаление — только когда есть что сбрасывать: пункт, который
        // ничего не делает, в меню не нужен.
        if (interval.backgroundType != "COLOR") {
            DropdownMenuItem(
                text = { Text("Сбросить фон") },
                onClick = {
                    onDismiss()
                    onResetBackground()
                }
            )
        }
        if (interval.audioUri != null) {
            DropdownMenuItem(
                text = { Text("Удалить мелодию") },
                onClick = {
                    onDismiss()
                    onRemoveAudio()
                }
            )
        }
        DropdownMenuItem(
            text = { Text("Удалить", color = MaterialTheme.colorScheme.error) },
            onClick = {
                onDismiss()
                onDelete()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GeneralWorkoutSettingsSheet(
    template: TemplateEntity,
    name: String,
    description: String,
    onNameChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onUpdate: (TemplateEntity) -> Unit,
    onPickImage: () -> Unit,
    onPickVideo: () -> Unit,
    onPickAudio: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Основные настройки", style = MaterialTheme.typography.titleLarge)
            Text("Значок", style = MaterialTheme.typography.titleMedium)
            WorkoutEmojiPicker(
                selected = template.iconEmoji,
                onSelect = { emoji -> onUpdate(template.copy(iconEmoji = emoji)) },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                label = { Text("Название тренировки") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description,
                onValueChange = onDescriptionChange,
                label = { Text("Описание") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Оформление", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = onPickImage, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (template.backgroundType == "CUSTOM_IMAGE") {
                        "Заменить изображение"
                    } else {
                        "Выбрать изображение"
                    }
                )
            }
            OutlinedButton(onClick = onPickVideo, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (template.backgroundType == "VIDEO") {
                        "Заменить видеофон"
                    } else {
                        "Выбрать видеофон"
                    }
                )
            }
            OutlinedButton(onClick = onPickAudio, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (template.audioUri == null) "Добавить мелодию" else "Заменить мелодию"
                )
            }
            Text("Сигнал", style = MaterialTheme.typography.titleMedium)
            listOf(
                0 to "Выключена",
                1 to "Стандартная",
                2 to "Интенсивная",
                3 to "Нарастающая"
            ).forEach { (patternId, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onUpdate(template.copy(vibrationPatternId = patternId)) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = template.vibrationPatternId == patternId,
                        onClick = { onUpdate(template.copy(vibrationPatternId = patternId)) }
                    )
                    Text(label)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Готово") }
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
@OptIn(ExperimentalMaterial3Api::class)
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

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Новый интервал", style = MaterialTheme.typography.titleLarge)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Отмена") }
            }
        }
    }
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

@OptIn(ExperimentalMaterial3Api::class)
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
    var nameError by remember { mutableStateOf(false) }
    var durationError by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val colors = listOf(
        "#FF3B30" to "Красный",
        "#007AFF" to "Синий",
        "#FFCC00" to "Желтый",
        "#34C759" to "Зеленый",
        "#AF52DE" to "Фиолетовый"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (interval == null) "Новый интервал" else "Изменить интервал",
                style = MaterialTheme.typography.titleLarge
            )
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameError = it.trim().isEmpty()
                },
                label = { Text("Название") },
                isError = nameError,
                supportingText = if (nameError) {
                    { Text("Укажите название интервала") }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Длительность", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        val next = (duration.toIntOrNull() ?: 10).coerceIn(1, 3600) - 1
                        duration = next.coerceIn(1, 3600).toString()
                        durationError = false
                    },
                    modifier = Modifier.size(48.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Уменьшить на секунду")
                }
                OutlinedTextField(
                    value = duration,
                    onValueChange = { raw ->
                        duration = raw.filter(Char::isDigit).take(4)
                        val seconds = duration.toIntOrNull()
                        durationError = seconds == null || seconds !in 1..3600
                    },
                    label = { Text("Секунды") },
                    isError = durationError,
                    supportingText = if (durationError) {
                        { Text("Укажите от 1 до 3600 секунд") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        val next = (duration.toIntOrNull() ?: 10).coerceIn(1, 3599) + 1
                        duration = next.coerceIn(1, 3600).toString()
                        durationError = false
                    },
                    modifier = Modifier.size(48.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Увеличить на секунду")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(10, 20, 30, 45, 60).forEach { preset ->
                    OutlinedButton(
                        onClick = {
                            duration = preset.toString()
                            durationError = false
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp)
                    ) {
                        Text(preset.toString())
                    }
                }
            }
            Text(
                text = "Цвет фона: ${
                    colors.firstOrNull { it.first == selectedColor }?.second ?: "—"
                }",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                colors.forEach { (hex, label) ->
                    val isSelected = selectedColor == hex
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { selectedColor = hex }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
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
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Выбран",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) { Text("Отмена") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val seconds = duration.toIntOrNull()
                        nameError = name.trim().isEmpty()
                        durationError = seconds == null || seconds !in 1..3600
                        if (!nameError && !durationError && seconds != null) {
                            onSave(name.trim(), seconds, selectedColor)
                        }
                    }
                ) {
                    Text(if (interval == null) "Добавить" else "Сохранить")
                }
            }
        }
    }
}