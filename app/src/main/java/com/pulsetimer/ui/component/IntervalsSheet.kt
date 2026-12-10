package com.pulsetimer.ui.component

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.pulsetimer.data.dao.moveInterval
import com.pulsetimer.data.entity.IntervalEntity
import com.pulsetimer.ui.theme.intervalTone
import com.pulsetimer.ui.theme.pulseColors
import com.pulsetimer.ui.tutorial.TutorialTargetRegistry
import com.pulsetimer.ui.tutorial.TutorialTargets
import com.pulsetimer.ui.tutorial.tutorialTarget
import com.pulsetimer.ui.util.buildQuickAddPresets
import com.pulsetimer.ui.util.formatIntervalDuration
import com.pulsetimer.ui.util.intervalSummary
import com.pulsetimer.viewmodel.IntervalSpec
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Высота строки интервала и зазор между строками — из макета `128:959`. */
private val INTERVALS_ROW_HEIGHT = 64.dp
private val INTERVALS_ROW_GAP = 8.dp
private val INTERVALS_LIST_PADDING = 8.dp

/** Тап-зона ручки перетаскивания: точки 12×20, палец должен попадать. */
private val INTERVALS_DRAG_TOUCH_TARGET = 48.dp

/** Тап-зона меню ⋮ — 48 dp из дизайн-системы. */
private val INTERVALS_ACTION_TARGET = 48.dp

/**
 * Чипы блока «Добавить интервал» идут по два в ряд.
 *
 * `FlowRow` — экспериментальный API, и его ABI зависит от версии
 * `foundation-layout`: при рассогласовании версий вызов падал с
 * `NoSuchMethodError`. Ручная раскладка по два чипа даёт тот же вид и не
 * зависит от экспериментального API.
 */
private const val INTERVALS_CHIPS_PER_ROW = 2

/** Предел ожидания копии в списке перед прокруткой к ней (best-effort). */
private const val INTERVALS_COPY_SCROLL_TIMEOUT_MILLIS = 1_000L

/**
 * Предел ожидания подтверждения перестановки от БД.
 *
 * После отпускания строки предпросмотр порядка остаётся на экране, пока Room
 * не отдаст тот же порядок: иначе между drop и записью лента успела бы
 * мигнуть старым порядком. Запись идёт в той же транзакции и обычно доходит за
 * один-два кадра; таймаут — страховка на случай ошибки БД, чтобы лента не
 * залипла в предпросмотре.
 */
private const val INTERVALS_DROP_CONFIRM_TIMEOUT_MILLIS = 500L

/**
 * Пружина переезда строк после перестановки.
 *
 * Без отскока: строки «доезжают» до нового слота и останавливаются, иначе на
 * перетаскивании ручкой соседи пружинили бы под пальцем. Перетаскиваемой
 * строке спецификация не передаётся вовсе — она должна стоять ровно под
 * пальцем, без задержки на анимацию слота.
 */
private val INTERVALS_PLACEMENT_SPEC: FiniteAnimationSpec<IntOffset> =
    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

/**
 * Перестановка соседей во время автопрокрутки.
 *
 * При максимальной скорости лента проходит строку примерно за 80 мс, и с
 * пружиной в несколько сотен миллисекунд каждая следующая перестановка
 * начиналась бы раньше, чем доехала предыдущая: строки наезжали бы друг на
 * друга и «догоняли» ленту рывками. Линейный короткий твин укладывается в тот
 * же интервал, поэтому сосед едет вместе с содержимым, без пружинного хвоста.
 */
private val INTERVALS_AUTOSCROLL_PLACEMENT_SPEC: FiniteAnimationSpec<IntOffset> =
    tween(durationMillis = INTERVALS_AUTOSCROLL_PLACEMENT_MILLIS, easing = LinearEasing)

/**
 * Глубина крайней зоны ленты, в которой перетаскивание включает автопрокрутку.
 *
 * Отсчитывается от центра перетаскиваемой строки, поэтому половина строки
 * (32 dp) остаётся вне зоны: нажатие на ручку последней видимой строки само по
 * себе ничего не прокручивает, лента трогается, только когда строку толкают к
 * краю.
 */
private val INTERVALS_AUTOSCROLL_EDGE = 32.dp

/**
 * Скорость автопрокрутки у самого края зоны.
 *
 * Около экрана в секунду: длинную ленту можно пройти за один жест, но строки не
 * проскакивают мимо цели. Внутри зоны скорость падает линейно до нуля — у самой
 * границы зоны лента стоит, у края едет с этой скоростью.
 */
private const val INTERVALS_AUTOSCROLL_MAX_SPEED_DP_PER_SECOND = 900f

/**
 * Длительность переезда соседа во время автопрокрутки, мс.
 *
 * Совпадает со временем прохода одной строки на максимальной скорости
 * (`72 dp / 900 dp/с`): очередная перестановка наступает, когда предыдущая
 * уже доехала, и лента не «догоняет» себя.
 */
private const val INTERVALS_AUTOSCROLL_PLACEMENT_MILLIS = 80

/**
 * Модалка «Интервалы» по макету `128:945`: сводка, список интервалов с ручкой
 * перетаскивания и меню ⋮, пресеты добавления и футер «Отмена» / «Готово».
 *
 * Изменения пишутся сразу, как и раньше в редакторе: «Готово» только закрывает
 * лист. Удаление обратимо — снэкбар с «Отменить» живёт внутри листа, иначе он
 * оказался бы под затемнением.
 *
 * Перестановка перетаскиванием показывается сразу: пока строка в руке, порядок
 * меняется только в локальном предпросмотре, соседи съезжают с анимацией
 * `animateItem`, а в БД уходит одна запись на отпускании. Предпросмотр остаётся
 * на экране, пока Room не подтвердит порядок, поэтому между drop и записью
 * лента не мигает старой расстановкой.
 *
 * У краёв ленты перетаскивание прокручивает список само: строка остаётся под
 * пальцем, а цель перестановки «продвигается» вместе с содержимым, поэтому
 * интервал можно утащить в конец длинного списка одним жестом.
 *
 * @param scrollToCopy поток id только что созданной копии: лист сам
 *   прокручивается к ней, но прокрутка best-effort и ничего не ломает.
 */
@Composable
fun IntervalsSheet(
    intervals: List<IntervalEntity>,
    onEditInterval: (IntervalEntity) -> Unit,
    onDuplicate: (IntervalEntity) -> Unit,
    onDelete: (IntervalEntity) -> Unit,
    onRestore: (IntervalEntity) -> Unit,
    onMove: (Int, Int) -> Unit,
    onAddPreset: (List<IntervalSpec>) -> Unit,
    onCreateCustom: () -> Unit,
    onDismiss: () -> Unit,
    targets: TutorialTargetRegistry? = null,
    scrollToCopy: Flow<Long>? = null
) {
    val colors = MaterialTheme.pulseColors
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val latestIntervals by rememberUpdatedState(intervals)

    // ----- Перетаскивание -----
    // Состояние живёт на уровне листа: строка ленты пересоздаётся при прокрутке,
    // и `remember` внутри неё потерял бы смещение прямо посреди жеста.
    var draggedId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragStartIndex by remember { mutableIntStateOf(0) }
    var dragStepPx by remember { mutableFloatStateOf(0f) }

    // Автопрокрутка: насколько лента проехала под пальцем за текущий жест и
    // где строка была в начале. Смещение пальца и прокрутка складываются — это
    // и есть полное смещение строки в координатах содержимого ленты, от него
    // считается и цель перестановки, и компенсация в `graphicsLayer`.
    var dragScrollPx by remember { mutableFloatStateOf(0f) }
    var dragStartViewportOffsetPx by remember { mutableFloatStateOf(0f) }
    var dragRowHeightPx by remember { mutableFloatStateOf(0f) }
    // Лента едет сама прямо сейчас: соседи переставляются коротким линейным
    // твином, а не пружиной, иначе анимации перестановок накладываются.
    var autoScrolling by remember { mutableStateOf(false) }

    // Локальный порядок на время перестановки: `null` — показываем данные БД.
    // Пока строка в руке, лента переставляется только здесь: в БД не уходит ни
    // одного UPDATE, а предпросмотр не зависит от скорости записи.
    var preview by remember { mutableStateOf<List<IntervalEntity>?>(null) }
    // Запись отправлена, ждём, пока Room отдаст тот же порядок: до этого
    // момента предпросмотр остаётся на экране, иначе между drop и
    // подтверждением лента успела бы мигнуть старой расстановкой.
    var awaitingConfirm by remember { mutableStateOf(false) }
    val displayed = preview ?: intervals
    val density = LocalDensity.current
    val fallbackRowStepPx = with(density) {
        (INTERVALS_ROW_HEIGHT + INTERVALS_ROW_GAP).toPx()
    }
    val fallbackRowHeightPx = with(density) { INTERVALS_ROW_HEIGHT.toPx() }
    val autoScrollEdgePx = with(density) { INTERVALS_AUTOSCROLL_EDGE.toPx() }
    val autoScrollMaxSpeedPx = with(density) {
        INTERVALS_AUTOSCROLL_MAX_SPEED_DP_PER_SECOND.dp.toPx()
    }

    /**
     * Пересчитывает предпросмотр по полному смещению строки.
     *
     * Вызывается и на движении пальца, и на каждом кадре автопрокрутки: цель
     * зависит от суммы «палец + прокрутка», а не от положения пальца как
     * такового. Список при этом уже переставлен предыдущими шагами, поэтому
     * берётся текущий индекс перетаскиваемой строки, а не стартовый.
     *
     * @param fromAutoScroll вызов пришёл из кадра автопрокрутки. В этом режиме
     *   позицию прокрутки не трогаем: перетаскиваемая строка стоит у края и
     *   первым видимым элементом не является, поэтому LazyColumn её не
     *   «якорит» и прокрутка остаётся честной.
     */
    fun refreshDragTarget(fromAutoScroll: Boolean = false) {
        val list = preview ?: return
        val id = draggedId ?: return
        val currentIndex = list.indexOfFirst { it.id == id }
        if (currentIndex < 0) return
        val visible = listState.layoutInfo.visibleItemsInfo
        val firstVisibleIndex = visible.firstOrNull()?.index ?: 0
        val targetIndex = resolveDropIndex(
            startIndex = dragStartIndex,
            dragDeltaPx = dragOffsetY + dragScrollPx,
            rowStepPx = dragStepPx,
            count = list.size,
            minIndex = firstVisibleIndex,
            maxIndex = visible.lastOrNull()?.index ?: list.lastIndex
        )
        if (targetIndex != currentIndex) {
            // LazyColumn держит первый видимый элемент по ключу: если строка в
            // руке стоит первой, после перестановки он прокрутит ленту на строку,
            // и содержимое прыгнет под пальцем. Фиксируем позицию по индексу,
            // чтобы перестановка была только в предпросмотре.
            if (!fromAutoScroll && needsScrollPinBeforeMove(currentIndex, firstVisibleIndex)) {
                listState.requestScrollToItem(
                    index = currentIndex,
                    scrollOffset = listState.firstVisibleItemScrollOffset
                )
            }
            // Перестановка только в локальном списке: соседи съезжают с
            // анимацией `animateItem`, а в БД уйдёт одна запись на отпускании.
            preview = moveInterval(list, currentIndex, targetIndex)
        }
    }

    // Автопрокрутка: пока строку держат у верхнего или нижнего края ленты,
    // лента едет сама, а строка остаётся под пальцем. Скорость считается по
    // времени кадра, поэтому не зависит от частоты обновления экрана. Эффект
    // живёт ровно столько, сколько длится жест.
    LaunchedEffect(draggedId, listState) {
        if (draggedId == null) return@LaunchedEffect
        var lastFrameNanos = 0L
        while (true) {
            val frameNanos = withFrameNanos { it }
            val frameSeconds = if (lastFrameNanos == 0L) {
                // Первый кадр: длительности ещё нет, прокручивать нечем.
                0f
            } else {
                (frameNanos - lastFrameNanos) / 1_000_000_000f
            }
            lastFrameNanos = frameNanos
            val viewport = listState.layoutInfo
            // Центр строки: по нему решается, вошла ли она в крайнюю зону.
            val rowCenter = dragStartViewportOffsetPx + dragOffsetY + dragRowHeightPx / 2f
            val delta = resolveAutoScrollDeltaPx(
                rowCenterPx = rowCenter,
                viewportStartPx = viewport.viewportStartOffset.toFloat(),
                viewportEndPx = viewport.viewportEndOffset.toFloat(),
                edgeZonePx = autoScrollEdgePx,
                maxSpeedPxPerSecond = autoScrollMaxSpeedPx,
                frameSeconds = frameSeconds
            )
            if (delta != 0f) {
                // В зачёт идёт фактически прокрученное: у краёв списка
                // `dispatchRawDelta` возвращает меньше запрошенного, и цель не
                // должна уезжать дальше содержимого.
                val consumed = listState.dispatchRawDelta(delta)
                dragScrollPx += consumed
                autoScrolling = consumed != 0f
                refreshDragTarget(fromAutoScroll = true)
            } else if (autoScrolling) {
                // Палец ушёл из крайней зоны: соседям снова нужна пружина.
                autoScrolling = false
            }
        }
    }

    // Предпросмотр снимается сам, когда БД подтвердила порядок. Другой набор
    // id — это чужая правка (удаление, дублирование, добавление): она важнее
    // предпросмотра, и лента сразу показывает данные БД.
    LaunchedEffect(intervals, draggedId, awaitingConfirm) {
        val current = preview ?: return@LaunchedEffect
        if (draggedId != null || !awaitingConfirm) return@LaunchedEffect
        val databaseIds = intervals.map { it.id }
        val previewIds = current.map { it.id }
        if (databaseIds == previewIds || databaseIds.toSet() != previewIds.toSet()) {
            preview = null
            awaitingConfirm = false
        }
    }

    // Страховка: если запись не дошла (ошибка БД), лента не должна залипнуть в
    // предпросмотре — по таймауту показываем то, что реально лежит в базе.
    // Ключ — вместе с предпросмотром: каждое новое перемещение перезапускает
    // отсчёт, иначе таймаут первого снял бы предпросмотр второго.
    LaunchedEffect(awaitingConfirm, preview) {
        if (!awaitingConfirm) return@LaunchedEffect
        delay(INTERVALS_DROP_CONFIRM_TIMEOUT_MILLIS)
        if (draggedId == null) {
            preview = null
            awaitingConfirm = false
        }
    }

    // Перестановка из меню ⋮ идёт тем же путём, что и жест: сначала локальный
    // предпросмотр (строки съезжают с анимацией), затем одна запись в БД.
    fun commitMove(from: Int, to: Int) {
        val base = preview ?: intervals
        if (from !in base.indices || to !in base.indices || from == to) return
        preview = moveInterval(base, from, to)
        awaitingConfirm = true
        onMove(from, to)
    }

    LaunchedEffect(listState, scrollToCopy) {
        if (scrollToCopy == null) return@LaunchedEffect
        scrollToCopy.collect { id ->
            val index = withTimeoutOrNull(INTERVALS_COPY_SCROLL_TIMEOUT_MILLIS) {
                snapshotFlow { latestIntervals.indexOfFirst { it.id == id } }
                    .first { it >= 0 }
            }
            if (index != null) {
                runCatching { listState.animateScrollToItem(index) }
            }
        }
    }

    PulseTimerModal(
        title = "Интервалы",
        onDismiss = onDismiss,
        headerActionModifier = targets
            ?.let { registry ->
                Modifier.tutorialTarget(registry, TutorialTargets.INTERVALS_CLOSE)
            }
            ?: Modifier,
        footer = {
            ModalFooter(
                onCancel = onDismiss,
                onSave = onDismiss,
                saveLabel = "Готово"
            )
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 24.dp, end = 24.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SummaryRow(displayed)
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(MaterialTheme.shapes.large)
                        .background(colors.inset)
                        .then(
                            targets?.let { registry ->
                                Modifier.tutorialTarget(registry, TutorialTargets.INTERVALS_LIST)
                            } ?: Modifier
                        )
                        .padding(INTERVALS_LIST_PADDING),
                    verticalArrangement = Arrangement.spacedBy(INTERVALS_ROW_GAP)
                ) {
                    itemsIndexed(items = displayed, key = { _, item -> item.id }) { index, interval ->
                        val isDragged = draggedId == interval.id
                        IntervalSheetRowHost(
                            interval = interval,
                            index = index,
                            count = displayed.size,
                            isDragged = isDragged,
                            // Смещение передаётся лямбдой, а не значением:
                            // читается оно внутри `graphicsLayer`, поэтому
                            // перетаскивание и автопрокрутка обновляют только
                            // слой строки, без рекомпозиции на каждый кадр.
                            // Точка отсчёта — фактический слот строки в ленте:
                            // так компенсируется и прокрутка, и «якорение»,
                            // которым LazyColumn удерживает первый видимый
                            // элемент после перестановки.
                            dragTranslationY = {
                                val currentOffset = listState.layoutInfo
                                    .visibleItemsInfo
                                    .firstOrNull { it.key == interval.id }
                                    ?.offset
                                if (currentOffset == null) {
                                    // Строка вне окна композиции: остаётся
                                    // прежняя формула по шагу ленты.
                                    dragOffsetY + dragScrollPx -
                                        (index - dragStartIndex) * dragStepPx
                                } else {
                                    dragOffsetY +
                                        dragStartViewportOffsetPx - currentOffset
                                }
                            },
                            // Пружина переезда нужна всем строкам, кроме
                            // перетаскиваемой: её слот обязан меняться в том же
                            // кадре, иначе строка отстанет от пальца. Во время
                            // автопрокрутки — короткий линейный твин, чтобы
                            // соседи успевали доехать до следующей перестановки.
                            itemModifier = Modifier.animateItem(
                                placementSpec = when {
                                    isDragged -> null
                                    autoScrolling -> INTERVALS_AUTOSCROLL_PLACEMENT_SPEC
                                    else -> INTERVALS_PLACEMENT_SPEC
                                }
                            ),
                            targets = targets,
                            onClick = { if (draggedId == null) onEditInterval(interval) },
                            onDuplicate = { onDuplicate(interval) },
                            onMoveUp = { if (index > 0) commitMove(index, index - 1) },
                            onMoveDown = {
                                if (index < displayed.size - 1) commitMove(index, index + 1)
                            },
                            onDelete = {
                                onDelete(interval)
                                scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = "Интервал удалён",
                                        actionLabel = "Отменить",
                                        withDismissAction = true,
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        onRestore(interval)
                                    }
                                }
                            },
                            // Ключ — только id строки: список приходит новым
                            // объектом после каждой правки, и ключ по нему
                            // перезапускал детектор жеста прямо посреди
                            // перетаскивания. Актуальный список берём из
                            // `latestIntervals` (rememberUpdatedState).
                            dragModifier = Modifier.pointerInput(interval.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        // База предпросмотра — данные БД: если
                                        // прошлая перестановка ещё не
                                        // подтверждена, новая начинается с
                                        // актуального списка, а не с него же
                                        // плюс прошлый предпросмотр.
                                        preview = latestIntervals
                                        awaitingConfirm = false
                                        draggedId = interval.id
                                        dragOffsetY = 0f
                                        dragScrollPx = 0f
                                        autoScrolling = false
                                        // Геометрия строки на момент старта:
                                        // от неё считается зона автопрокрутки.
                                        // `offset` — положение в координатах
                                        // ленты, поэтому прокрутка его не
                                        // сдвигает, и строка «стоит» под
                                        // пальцем при любом сдвиге списка.
                                        val startInfo = listState.layoutInfo
                                            .visibleItemsInfo
                                            .firstOrNull { it.key == interval.id }
                                        dragStartViewportOffsetPx =
                                            startInfo?.offset?.toFloat() ?: 0f
                                        dragRowHeightPx = startInfo?.size?.toFloat()
                                            ?: fallbackRowHeightPx
                                        // Индекс берём из актуального списка, а
                                        // не из композиции: после
                                        // переупорядочивания скомпонованный
                                        // `index` может быть уже устаревшим.
                                        dragStartIndex = latestIntervals
                                            .indexOfFirst { it.id == interval.id }
                                        dragStepPx = measureRowStepPx(
                                            listState = listState,
                                            fallbackPx = fallbackRowStepPx
                                        )
                                        haptics.performHapticFeedback(
                                            HapticFeedbackType.LongPress
                                        )
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffsetY += amount.y
                                        // Цель пересчитывается по сумме «палец +
                                        // автопрокрутка», поэтому функция общая
                                        // с кадром прокрутки.
                                        refreshDragTarget()
                                    },
                                    onDragEnd = {
                                        val from = dragStartIndex
                                        val to = preview
                                            ?.indexOfFirst { it.id == interval.id } ?: -1
                                        draggedId = null
                                        dragOffsetY = 0f
                                        dragScrollPx = 0f
                                        autoScrolling = false
                                        if (to >= 0 && to != from) {
                                            awaitingConfirm = true
                                            onMove(from, to)
                                        } else {
                                            // Отпустили на месте: писать нечего,
                                            // предпросмотр совпадает с БД.
                                            preview = null
                                        }
                                    },
                                    onDragCancel = {
                                        draggedId = null
                                        dragOffsetY = 0f
                                        dragScrollPx = 0f
                                        autoScrolling = false
                                        preview = null
                                        awaitingConfirm = false
                                    }
                                )
                            }
                        )
                    }
                }
                AddIntervalBlock(
                    intervals = intervals,
                    onAddPreset = onAddPreset,
                    onCreateCustom = onCreateCustom,
                    modifier = targets
                        ?.let { registry ->
                            Modifier.tutorialTarget(registry, TutorialTargets.INTERVALS_ADD)
                        }
                        ?: Modifier
                )
                Spacer(Modifier.height(8.dp))
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            )
        }
    }
}

/**
 * Сводка «5 интервалов · 1 мин 20 с» и общая длительность `MM:SS`:
 * полоса 56 dp на `inset` с радиусом 12, как в макете `128:956`.
 */
@Composable
private fun SummaryRow(intervals: List<IntervalEntity>) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(MaterialTheme.shapes.small)
            .background(colors.inset)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = intervalSummary(intervals),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = formatClock(intervals.sumOf { it.durationSeconds }),
            style = MaterialTheme.typography.titleMedium,
            color = colors.accent
        )
    }
}

/** Минуты и секунды через двоеточие: `01:20`. */
private fun formatClock(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}

/**
 * Строка ленты с эффектами перетаскивания и целями обучения.
 * Вынесена отдельно, чтобы `itemsIndexed` остался читаемым.
 */
@Composable
private fun IntervalSheetRowHost(
    interval: IntervalEntity,
    index: Int,
    count: Int,
    isDragged: Boolean,
    /**
     * Полное смещение перетаскиваемой строки относительно её слота. Читается
     * в `graphicsLayer`, поэтому жест и автопрокрутка не рекомпозируют ленту.
     */
    dragTranslationY: () -> Float,
    /** Модификатор элемента ленты: `animateItem` вешает вызывающий код. */
    itemModifier: Modifier,
    targets: TutorialTargetRegistry?,
    onClick: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    dragModifier: Modifier
) {
    IntervalSheetRow(
        interval = interval,
        position = index,
        canMoveUp = index > 0,
        canMoveDown = index < count - 1,
        modifier = itemModifier
            .zIndex(if (isDragged) 1f else 0f)
            .graphicsLayer {
                // Строка остаётся под пальцем, хотя её слот уже переехал:
                // смещение отсчитывается от фактического положения слота, а не
                // от «палец + прокрутка». Так компенсируются и автопрокрутка,
                // и перестановки, и «якорение» первого видимого элемента.
                // Читается всё в слое, поэтому жест и прокрутка не
                // рекомпозируют ленту на каждый кадр.
                translationY = if (isDragged) dragTranslationY() else 0f
            }
            .then(
                if (index == 0 && targets != null) {
                    Modifier.tutorialTarget(targets, TutorialTargets.INTERVALS_ROW)
                } else {
                    Modifier
                }
            ),
        actionsModifier = if (index == 0 && targets != null) {
            Modifier.tutorialTarget(targets, TutorialTargets.INTERVALS_ACTIONS)
        } else {
            Modifier
        },
        onClick = onClick,
        onDuplicate = onDuplicate,
        onMoveUp = onMoveUp,
        onMoveDown = onMoveDown,
        onDelete = onDelete,
        dragModifier = dragModifier
    )
}

/**
 * Строка интервала: ручка перетаскивания, номер, название с длительностью и
 * меню ⋮. Фон и текст — тинт семейства интервала (`intervalTone`).
 */
@Composable
private fun IntervalSheetRow(
    interval: IntervalEntity,
    /** Позиция в ленте: номер строки считается по ней, а не по `orderIndex`. */
    position: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    modifier: Modifier = Modifier,
    actionsModifier: Modifier = Modifier,
    onClick: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    dragModifier: Modifier = Modifier
) {
    val tone = MaterialTheme.pulseColors.intervalTone(interval.colorHex)
    val duration = formatIntervalDuration(interval.durationSeconds)
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(INTERVALS_ROW_HEIGHT)
            .clip(MaterialTheme.shapes.small)
            .background(tone.container)
            .clickable(
                role = Role.Button,
                onClickLabel = "Настроить интервал",
                onClick = onClick
            )
            .padding(horizontal = 12.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "Интервал «${interval.name}», $duration"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(INTERVALS_DRAG_TOUCH_TARGET)
                .then(dragModifier),
            contentAlignment = Alignment.Center
        ) {
            DragDots(color = tone.content)
        }
        Text(
            text = "${position + 1}",
            style = MaterialTheme.typography.labelMedium,
            color = tone.content
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = interval.name.ifBlank { "Интервал" },
                style = MaterialTheme.typography.titleMedium,
                color = tone.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = duration,
                style = MaterialTheme.typography.bodySmall,
                color = tone.content
            )
        }
        IntervalActionsMenu(
            expanded = menuExpanded,
            onExpandedChange = { menuExpanded = it },
            canMoveUp = canMoveUp,
            canMoveDown = canMoveDown,
            onEdit = onClick,
            onDuplicate = onDuplicate,
            onMoveUp = onMoveUp,
            onMoveDown = onMoveDown,
            onDelete = onDelete,
            tint = tone.content,
            modifier = actionsModifier
        )
    }
}

/**
 * Кнопка ⋮ и меню действий интервала.
 *
 * Порядок и набор пунктов — из макета и обучения: изменить, дублировать,
 * переместить выше/ниже, удалить. Для TalkBack это единственный способ менять
 * порядок: перетаскивание экранному диктору недоступно.
 */
@Composable
private fun IntervalActionsMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Box {
        Box(
            modifier = Modifier
                .size(INTERVALS_ACTION_TARGET)
                .clickable(role = Role.Button) { onExpandedChange(true) }
                .then(modifier),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Действия с интервалом",
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) }
        ) {
            DropdownMenuItem(
                text = { Text("Изменить") },
                onClick = {
                    onExpandedChange(false)
                    onEdit()
                }
            )
            DropdownMenuItem(
                text = { Text("Дублировать") },
                onClick = {
                    onExpandedChange(false)
                    onDuplicate()
                }
            )
            DropdownMenuItem(
                text = { Text("Переместить выше") },
                enabled = canMoveUp,
                onClick = {
                    onExpandedChange(false)
                    onMoveUp()
                }
            )
            DropdownMenuItem(
                text = { Text("Переместить ниже") },
                enabled = canMoveDown,
                onClick = {
                    onExpandedChange(false)
                    onMoveDown()
                }
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Удалить",
                        color = MaterialTheme.pulseColors.berryOnContainer
                    )
                },
                onClick = {
                    onExpandedChange(false)
                    onDelete()
                }
            )
        }
    }
}

/** Ручка перетаскивания из макета: точки 4×4 в две колонки и три ряда. */
@Composable
private fun DragDots(color: Color) {
    Column(
        modifier = Modifier.size(width = 12.dp, height = 20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(2) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                }
            }
        }
    }
}

/**
 * Блок «Добавить интервал»: подпись 14 Light и чипы-пресеты 40 dp.
 *
 * Время стандартных пресетов считает [buildQuickAddPresets] по интервалам
 * текущей тренировки, поэтому «Работа» и «Отдых» предлагают секунды, которые
 * пользователь уже задал сам. Следом идут его собственные интервалы — их можно
 * вернуть в тренировку одним нажатием.
 *
 * «Свой интервал» — единственный чип с акцентной рамкой: он открывает форму.
 * Чипы делят ряд поровну (по два) и обрезают длинные названия многоточием:
 * пользовательское имя может быть любым, а блок не должен разъезжаться.
 */
@Composable
private fun AddIntervalBlock(
    intervals: List<IntervalEntity>,
    onAddPreset: (List<IntervalSpec>) -> Unit,
    onCreateCustom: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    val presets = remember(intervals) { buildQuickAddPresets(intervals) }
    val chips = presets.map { preset ->
        AddIntervalChip(
            label = preset.label,
            onClick = { onAddPreset(preset.specs) }
        )
    } + AddIntervalChip(
        label = "Свой интервал",
        accent = true,
        onClick = onCreateCustom
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Добавить интервал",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            chips.chunked(INTERVALS_CHIPS_PER_ROW).forEach { rowChips ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowChips.forEach { chip ->
                        PresetChip(
                            label = chip.label,
                            accent = chip.accent,
                            onClick = chip.onClick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    // Неполный ряд добиваем пустым местом: иначе последний
                    // чип растянулся бы на всю ширину и выбился из сетки.
                    if (rowChips.size < INTERVALS_CHIPS_PER_ROW) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Чип блока добавления: подпись, акцентная рамка и обработчик тапа. */
private class AddIntervalChip(
    val label: String,
    val onClick: () -> Unit,
    val accent: Boolean = false
)

/** Чип пресета: высота 40, радиус 12, плюс 16 и подпись 14 Bold. */
@Composable
private fun PresetChip(
    label: String,
    onClick: () -> Unit,
    accent: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(MaterialTheme.shapes.small)
            .background(if (accent) colors.inset else colors.card)
            .border(
                width = 1.dp,
                color = if (accent) colors.accent else colors.border,
                shape = MaterialTheme.shapes.small
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null,
            tint = if (accent) colors.accent else colors.textPrimary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (accent) colors.accent else colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

