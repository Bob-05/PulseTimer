package com.pulsetimer.ui.component

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.derivedStateOf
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
import com.pulsetimer.ui.util.isSheetContentCompact
import com.pulsetimer.viewmodel.IntervalSpec
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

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
 * На сколько строк слот перетаскиваемой строки может отстать от пальца.
 *
 * Пока жест идёт, порядок данных не меняется, и слот строки остаётся на месте,
 * пока лента едет под пальцем. Отставание в несколько строк оставляет запас:
 * строка не уходит за край ленты, и `LazyColumn` не убирает её из композиции
 * (вместе с ней оборвался бы и жест). Когда отставание доходит до порога,
 * перестановка уходит в список — визуально это незаметно, потому что соседи уже
 * стоят на своих местах.
 *
 * Это верхняя граница: в `maybeCommitDragReorder` она дополнительно
 * ограничивается половиной видимого окна. На невысоком экране видимых строк
 * меньше, и четыре строки отставания уже выходят за край.
 */
private const val INTERVALS_DRAG_COMMIT_GAP = 4

/**
 * Модалка «Интервалы» по макету `128:945`: сводка, список интервалов с ручкой
 * перетаскивания и меню ⋮, пресеты добавления и футер «Отмена» / «Готово».
 *
 * Изменения пишутся сразу, как и раньше в редакторе: «Готово» только закрывает
 * лист. Удаление обратимо — снэкбар с «Отменить» живёт внутри листа, иначе он
 * оказался бы под затемнением.
 *
 * Перестановка перетаскиванием: пока строку держат, соседи съезжают визуально
 * (в `graphicsLayer`), а данные переставляются редко — только когда слоту строки
 * иначе не удержаться в ленте (`maybeCommitDragReorder`), и один раз на
 * отпускании, уже с записью в БД. Любая перестановка в данных пересобирает
 * контент всех видимых строк и перемеряет ленту: замер до правки — 8–9
 * рекомпозиций на каждую пройденную строку и кадр дороже обычного на 25%, а при
 * автопрокрутке это 8–12 раз в секунду.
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
    // Индекс перетаскиваемой строки в данных. В отличие от `dragStartIndex` он
    // меняется, когда перестановка всё-таки уходит в список (см.
    // `maybeCommitDragReorder`), и по нему считаются визуальные сдвиги соседей.
    var dragFromIndex by remember { mutableIntStateOf(0) }
    // Слот, в который встанет строка, если отпустить сейчас. Пока жест идёт,
    // порядок данных не меняется: соседи сдвигаются на этот слот только
    // визуально (в `graphicsLayer`), а номер слота считает `previewSlotIndex`.
    var dragTargetIndex by remember { mutableIntStateOf(0) }

    // Порядок, отправленный в БД и ждущий подтверждения: `null` — показываем
    // данные БД. Строка в руке порядок не меняет — предпросмотр появляется
    // один раз, на отпускании.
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
     * Фиксирует позицию ленты перед перестановкой.
     *
     * `LazyColumn` удерживает первый видимый элемент по ключу, а перестановка
     * меняет индексы строк между старой и новой позицией — без фиксации лента
     * прыгнула бы на строку (а при автопрокрутке ещё и уехала бы от пальца).
     * Индекс якоря берётся **новый**: запрос применяется уже к переставленному
     * списку, и строка с прежним индексом оказалась бы другой.
     */
    fun pinScrollBeforeReorder(fromIndex: Int, toIndex: Int, firstVisibleIndex: Int) {
        if (!needsScrollPinBeforeReorder(fromIndex, toIndex, firstVisibleIndex)) return
        val anchorIndex = previewSlotIndex(
            index = firstVisibleIndex,
            fromIndex = fromIndex,
            toIndex = toIndex,
            active = true
        )
        // Держим не строку-якорь, а саму позицию прокрутки. Перестановка
        // сдвигает индексы строк между старой и новой позицией на единицу,
        // поэтому якорь «съехал» бы вместе с ними и увёл видимую часть на
        // строку: отпущенная строка оказалась бы за краем ленты. Смещение
        // компенсирует этот сдвиг — содержимое под пальцем остаётся на месте.
        val step = if (dragStepPx > 0f) dragStepPx else fallbackRowStepPx
        val pinned = pinScrollAfterReorder(
            firstVisibleIndex = firstVisibleIndex,
            firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
            anchorIndex = anchorIndex,
            rowStepPx = step,
            itemCount = latestIntervals.size
        )
        listState.requestScrollToItem(
            index = pinned.index,
            scrollOffset = pinned.scrollOffset
        )
    }

    /**
     * Перестановка в список — только когда строке иначе не удержаться в ленте.
     *
     * Соседи съезжают визуально, поэтому порядок данных на каждый шаг пальца не
     * нужен. Но и совсем не переставлять нельзя: автопрокрутка уводит слот
     * строки за край экрана, `LazyColumn` убирает её из композиции, и жест
     * обрывается. Поэтому перестановка уходит в список один раз на несколько
     * пройденных строк — когда слот подходит к тому краю, к которому едет лента.
     *
     * Стоимость перестановки в `LazyColumn` высокая: меняется провайдер
     * элементов, и все видимые строки перекомпоновываются заново, а лента
     * перемеряется (замер: кадр с перестановкой дороже обычного на 25%). Раньше
     * это происходило на каждой пройденной строке — до 12 раз в секунду.
     */
    fun maybeCommitDragReorder() {
        if (draggedId == null) return
        val target = dragTargetIndex
        if (target == dragFromIndex) return
        // Слот строки отстаёт от пальца не больше чем на несколько строк, иначе
        // LazyColumn уберёт её из композиции и жест оборвётся. Порог ограничен
        // половиной видимого окна: на невысоком экране видимых строк меньше, и
        // четыре строки отставания уже выходят за край.
        val visibleCount = listState.layoutInfo.visibleItemsInfo.size
        val commitGap = (visibleCount / 2).coerceIn(1, INTERVALS_DRAG_COMMIT_GAP)
        if (abs(target - dragFromIndex) < commitGap) return
        // Список читается из состояния, а не из замыкания: эффект автопрокрутки
        // живёт весь жест, и захваченный `displayed` остался бы списком на
        // момент старта — перестановка уехала бы не на ту строку.
        val base = preview ?: latestIntervals
        if (dragFromIndex !in base.indices || target !in base.indices) return
        pinScrollBeforeReorder(
            fromIndex = dragFromIndex,
            toIndex = target,
            firstVisibleIndex = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.index ?: 0
        )
        preview = moveInterval(base, dragFromIndex, target)
        dragFromIndex = target
    }

    /**
     * Пересчитывает слот, в который встанет перетаскиваемая строка.
     *
     * Вызывается и на движении пальца, и на каждом кадре автопрокрутки: цель
     * зависит от суммы «палец + прокрутка», а не от положения пальца как
     * такового. Порядок данных не меняется, поэтому стартовый индекс строки
     * остаётся её текущим индексом, а `listState.layoutInfo` нужен только чтобы
     * не утащить цель за пределы видимой части ленты.
     *
     * Стоимость — O(1): сама по себе цель ничего не переставляет и не
     * рекомпозирует. Порядок данных меняется только когда иначе не удержать
     * строку в ленте — см. `maybeCommitDragReorder`.
     */
    fun updateDragTarget() {
        if (draggedId == null) return
        val visible = listState.layoutInfo.visibleItemsInfo
        val firstVisibleIndex = visible.firstOrNull()?.index ?: 0
        val count = latestIntervals.size
        dragTargetIndex = resolveDropIndex(
            startIndex = dragStartIndex,
            dragDeltaPx = dragOffsetY + dragScrollPx,
            rowStepPx = dragStepPx,
            count = count,
            minIndex = firstVisibleIndex,
            maxIndex = visible.lastOrNull()?.index ?: (count - 1)
        )
        maybeCommitDragReorder()
    }

    // Перестановка на отпускании уже показана визуальным сдвигом соседей,
    // поэтому в том же кадре `animateItem` её «догонять» не должен: иначе
    // строка сначала прыгнет в старый слот и только потом поедет в новый.
    // Флаг живёт два кадра — до и после раскладки нового порядка.
    var dropSettling by remember { mutableStateOf(false) }
    LaunchedEffect(dropSettling) {
        if (!dropSettling) return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        dropSettling = false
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
            // Первый кадр: длительности ещё нет, прокручивать нечем.
            val frameSeconds = if (lastFrameNanos == 0L) {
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
                frameSeconds = frameSeconds,
                // Не больше шага строки за кадр: на длинном кадре лента иначе
                // уехала бы на несколько строк, а строка под пальцем — за
                // композицию, и жест оборвался бы.
                maxFrameStepPx = if (dragStepPx > 0f) dragStepPx else fallbackRowStepPx
            )
            if (delta != 0f) {
                // В зачёт идёт фактически прокрученное: у краёв списка
                // `dispatchRawDelta` возвращает меньше запрошенного, и цель не
                // должна уезжать дальше содержимого.
                dragScrollPx += listState.dispatchRawDelta(delta)
                updateDragTarget()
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
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // На низком листе блок добавления идёт одним прокручиваемым рядом:
            // сетка 2×N из восьми чипов съедала всю ленту интервалов.
            val compact = isSheetContentCompact(
                heightDp = maxHeight.value,
                fontScale = LocalDensity.current.fontScale
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 24.dp, end = 24.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Сводка не зависит от порядка строк, поэтому берёт данные БД:
                // во время перестановки она не пересобирается.
                SummaryRow(intervals)
                val listShape = MaterialTheme.shapes.large
                LazyColumn(
                    state = listState,
                    modifier = remember(targets, colors, listShape) {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(listShape)
                            .background(colors.inset)
                            .then(
                                targets?.let { registry ->
                                    Modifier.tutorialTarget(registry, TutorialTargets.INTERVALS_LIST)
                                } ?: Modifier
                            )
                            .padding(INTERVALS_LIST_PADDING)
                    },
                    verticalArrangement = Arrangement.spacedBy(INTERVALS_ROW_GAP)
                ) {
                    itemsIndexed(items = displayed, key = { _, item -> item.id }) { index, interval ->
                        val isDragged = draggedId == interval.id
                        // Слой нужен только на время жеста: перетаскиваемой строке
                        // — чтобы стоять под пальцем, соседям — чтобы визуально
                        // сдвинуться на слот. В покое лишние слои ни к чему: они
                        // только удорожают обычную прокрутку.
                        val dragActive = draggedId != null
                        // Слот строки на экране. Читается только в слое и в подписи
                        // номера, поэтому смена цели не рекомпозирует ленту.
                        val visualSlot: () -> Int = {
                            previewSlotIndex(
                                index = index,
                                fromIndex = dragFromIndex,
                                toIndex = dragTargetIndex,
                                active = draggedId != null
                            )
                        }
                        IntervalSheetRowHost(
                            interval = interval,
                            index = index,
                            count = displayed.size,
                            isDragged = isDragged,
                            dragActive = dragActive,
                            visualSlot = visualSlot,
                            // Смещение передаётся лямбдой, а не значением:
                            // читается оно внутри `graphicsLayer`, поэтому жест и
                            // автопрокрутка обновляют только слои, без
                            // рекомпозиции и без re-measure ленты.
                            dragTranslationY = {
                                if (isDragged) {
                                    // Точка отсчёта — фактический слот строки в
                                    // ленте: так компенсируется прокрутка, и строка
                                    // остаётся ровно под пальцем.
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
                                } else {
                                    // Сосед показывает освобождённый или занятый
                                    // слот сдвигом на шаг. Перестановки данных нет,
                                    // поэтому лента не пересобирается.
                                    (visualSlot() - index) * dragStepPx
                                }
                            },
                            // Пружина переезда нужна только вне жеста: во время
                            // перестановок пальцем слоты меняются в том же кадре,
                            // что и визуальные сдвиги, и анимация заставила бы
                            // строку сначала прыгнуть в старый слот. В покое —
                            // обычная пружина, ей доезжают строки после
                            // перестановки из меню ⋮.
                            itemModifier = Modifier.animateItem(
                                placementSpec = if (dragActive || dropSettling) {
                                    null
                                } else {
                                    INTERVALS_PLACEMENT_SPEC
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
                                        // Стартовая база — данные БД: если прошлая
                                        // перестановка ещё не подтверждена, новая
                                        // считается от актуального списка.
                                        preview = null
                                        awaitingConfirm = false
                                        draggedId = interval.id
                                        dragOffsetY = 0f
                                        dragScrollPx = 0f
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
                                        // не из композиции.
                                        dragStartIndex = latestIntervals
                                            .indexOfFirst { it.id == interval.id }
                                        dragFromIndex = dragStartIndex
                                        dragTargetIndex = dragStartIndex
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
                                        updateDragTarget()
                                    },
                                    onDragEnd = {
                                        val base = latestIntervals
                                        val found = base.indexOfFirst { it.id == interval.id }
                                        val from = if (found >= 0) found else dragStartIndex
                                        val to = dragTargetIndex
                                        draggedId = null
                                        dragOffsetY = 0f
                                        dragScrollPx = 0f
                                        if (to != from && to in base.indices) {
                                            // Перестановка меняет индексы строк между
                                            // старой и новой позицией: фиксируем ленту,
                                            // иначе якорь LazyColumn прокрутит её.
                                            pinScrollBeforeReorder(
                                                fromIndex = from,
                                                toIndex = to,
                                                firstVisibleIndex = listState.firstVisibleItemIndex
                                            )
                                            // Перестановка уходит в список и в БД
                                            // одним шагом. Визуально строки уже
                                            // стоят по местам, поэтому в этом кадре
                                            // `animateItem` выключен.
                                            dropSettling = true
                                            preview = moveInterval(base, from, to)
                                            awaitingConfirm = true
                                            onMove(from, to)
                                        } else {
                                            // Отпустили на месте: писать нечего,
                                            // предпросмотр совпадает с БД.
                                            preview = null
                                        }
                                        dragTargetIndex = from
                                    },
                                    onDragCancel = {
                                        draggedId = null
                                        dragOffsetY = 0f
                                        dragScrollPx = 0f
                                        dragFromIndex = dragStartIndex
                                        dragTargetIndex = dragStartIndex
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
                    compact = compact,
                    modifier = remember(targets) {
                        targets
                            ?.let { registry ->
                                Modifier.tutorialTarget(registry, TutorialTargets.INTERVALS_ADD)
                            }
                            ?: Modifier
                    }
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
    // Текст сводки зависит только от состава тренировки: во время перестановки
    // строк он не меняется, и форматировать его заново незачем.
    val summary = remember(intervals) { intervalSummary(intervals) }
    val clock = remember(intervals) { formatClock(intervals.sumOf { it.durationSeconds }) }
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
            text = summary,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = clock,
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
    /** Жест идёт: соседям и перетаскиваемой строке нужен свой слой. */
    dragActive: Boolean,
    /**
     * Слот, в котором строка видна на экране: во время жеста соседи сдвигаются
     * на слот, а порядок данных не меняется. Читается только подписью номера.
     */
    visualSlot: () -> Int,
    /**
     * Смещение строки относительно её слота. Читается в `graphicsLayer`,
     * поэтому жест и автопрокрутка не рекомпозируют ленту.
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
        index = index,
        visualSlot = visualSlot,
        canMoveUp = index > 0,
        canMoveDown = index < count - 1,
        modifier = itemModifier
            .then(if (isDragged) Modifier.zIndex(1f) else Modifier)
            .then(
                // Слой нужен только на время жеста. В покое `graphicsLayer`
                // создавал бы RenderNode каждой видимой строке на каждый кадр
                // прокрутки — лишняя работа ради нулевого смещения.
                if (dragActive) {
                    Modifier.graphicsLayer {
                        // Читается в слое, поэтому жест и прокрутка не
                        // рекомпозируют ленту на каждый кадр.
                        translationY = dragTranslationY()
                    }
                } else {
                    Modifier
                }
            )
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
    /** Позиция в данных: по ней считается слот, если жест не идёт. */
    index: Int,
    /** Слот строки на экране: во время жеста соседи сдвигаются на слот. */
    visualSlot: () -> Int,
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
        IntervalPositionLabel(index = index, visualSlot = visualSlot, color = tone.content)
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
 * Номер слота строки — отдельно от самой строки.
 *
 * Во время жеста порядок данных не меняется, и номер слота считает
 * `previewSlotIndex`. Отдельная функция нужна, чтобы смена цели перетаскивания
 * перекомпоновывала только подпись, а не строку с её модификаторами: у строки
 * это пересоздало бы `animateItem` и заставило ленту перемерить раскладку.
 *
 * `derivedStateOf` сравнивает результат, поэтому перекомпоновываются только те
 * подписи, чей номер действительно изменился.
 */
@Composable
private fun IntervalPositionLabel(
    index: Int,
    visualSlot: () -> Int,
    color: Color
) {
    val slot by remember(index) { derivedStateOf(visualSlot) }
    Text(
        text = "${slot + 1}",
        style = MaterialTheme.typography.labelMedium,
        color = color
    )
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
 * Обычно чипы делят ряд поровну (по два) и обрезают длинные названия
 * многоточием. На низком листе ([compact]) они идут одним рядом с
 * горизонтальной прокруткой: сетка 2×N оставляла ленте меньше одной строки.
 */
@Composable
private fun AddIntervalBlock(
    intervals: List<IntervalEntity>,
    onAddPreset: (List<IntervalSpec>) -> Unit,
    onCreateCustom: () -> Unit,
    compact: Boolean,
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
        if (compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                chips.forEach { chip ->
                    PresetChip(
                        label = chip.label,
                        accent = chip.accent,
                        onClick = chip.onClick
                    )
                }
            }
        } else {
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

