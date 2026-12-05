package com.pulsetimer.ui.component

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
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.pulsetimer.data.entity.IntervalEntity
import com.pulsetimer.ui.theme.INTERVAL_COLOR_BERRY
import com.pulsetimer.ui.theme.INTERVAL_COLOR_MINT
import com.pulsetimer.ui.theme.intervalTone
import com.pulsetimer.ui.theme.pulseColors
import com.pulsetimer.ui.tutorial.TutorialTargetRegistry
import com.pulsetimer.ui.tutorial.TutorialTargets
import com.pulsetimer.ui.tutorial.tutorialTarget
import com.pulsetimer.ui.util.formatIntervalDuration
import com.pulsetimer.ui.util.intervalSummary
import com.pulsetimer.viewmodel.IntervalSpec
import kotlin.math.abs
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
 * Пресет добавления интервала. Цвета — данные интервала из палитры эталона,
 * поэтому в разметке нет ни одного сырого цвета.
 */
private data class IntervalsPreset(
    val label: String,
    val specs: List<IntervalSpec>
)

private val INTERVALS_PRESETS = listOf(
    IntervalsPreset(
        label = "Работа · 20 с",
        specs = listOf(IntervalSpec("Работа", 20, INTERVAL_COLOR_BERRY))
    ),
    IntervalsPreset(
        label = "Отдых · 10 с",
        specs = listOf(IntervalSpec("Отдых", 10, INTERVAL_COLOR_MINT))
    ),
    IntervalsPreset(
        label = "Работа + отдых",
        specs = listOf(
            IntervalSpec("Работа", 20, INTERVAL_COLOR_BERRY),
            IntervalSpec("Отдых", 10, INTERVAL_COLOR_MINT)
        )
    )
)

/**
 * Модалка «Интервалы» по макету `128:945`: сводка, список интервалов с ручкой
 * перетаскивания и меню ⋮, пресеты добавления и футер «Отмена» / «Готово».
 *
 * Изменения пишутся сразу, как и раньше в редакторе: «Готово» только закрывает
 * лист. Удаление обратимо — снэкбар с «Отменить» живёт внутри листа, иначе он
 * оказался бы под затемнением.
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
    var dragTargetIndex by remember { mutableStateOf<Int?>(null) }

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
                SummaryRow(intervals)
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
                    itemsIndexed(items = intervals, key = { _, item -> item.id }) { index, interval ->
                        IntervalSheetRowHost(
                            interval = interval,
                            index = index,
                            count = intervals.size,
                            isDragged = draggedId == interval.id,
                            // Смещение передаётся лямбдой, а не значением:
                            // читается оно внутри `graphicsLayer`, поэтому
                            // перетаскивание обновляет только слой строки, без
                            // рекомпозиции на каждый кадр жеста.
                            dragOffsetY = { dragOffsetY },
                            targets = targets,
                            onClick = { if (draggedId == null) onEditInterval(interval) },
                            onDuplicate = { onDuplicate(interval) },
                            onMoveUp = { if (index > 0) onMove(index, index - 1) },
                            onMoveDown = {
                                if (index < intervals.size - 1) onMove(index, index + 1)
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
                                        draggedId = interval.id
                                        dragOffsetY = 0f
                                        // Индекс берём из актуального списка, а
                                        // не из композиции: после
                                        // переупорядочивания скомпонованный
                                        // `index` может быть уже устаревшим.
                                        dragTargetIndex = latestIntervals
                                            .indexOfFirst { it.id == interval.id }
                                        haptics.performHapticFeedback(
                                            HapticFeedbackType.LongPress
                                        )
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffsetY += amount.y
                                        dragTargetIndex = resolveDragTargetIndex(
                                            listState = listState,
                                            draggedId = interval.id,
                                            draggedIndex = latestIntervals
                                                .indexOfFirst { it.id == interval.id },
                                            offsetY = dragOffsetY,
                                            count = latestIntervals.size
                                        )
                                    },
                                    onDragEnd = {
                                        val from = latestIntervals.indexOfFirst { it.id == draggedId }
                                        val to = dragTargetIndex
                                        if (from >= 0 && to != null && to != from) {
                                            onMove(from, to)
                                        }
                                        draggedId = null
                                        dragOffsetY = 0f
                                        dragTargetIndex = null
                                    },
                                    onDragCancel = {
                                        draggedId = null
                                        dragOffsetY = 0f
                                        dragTargetIndex = null
                                    }
                                )
                            }
                        )
                    }
                }
                AddIntervalBlock(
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
    /** Смещение строки под пальцем; читается в `graphicsLayer`, не в композиции. */
    dragOffsetY: () -> Float,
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
        canMoveUp = index > 0,
        canMoveDown = index < count - 1,
        modifier = Modifier
            .zIndex(if (isDragged) 1f else 0f)
            .graphicsLayer { translationY = if (isDragged) dragOffsetY() else 0f }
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
 * Позиция, на которую встанет перетаскиваемая строка.
 *
 * Считается по видимым элементам ленты: берём ту строку, чей центр ближе всего
 * к центру перетаскиваемой. Так порог переключения получается естественным
 * (половина высоты соседа) и не зависит от точной высоты строки.
 */
private fun resolveDragTargetIndex(
    listState: LazyListState,
    draggedId: Long,
    draggedIndex: Int,
    offsetY: Float,
    count: Int
): Int {
    val visible = listState.layoutInfo.visibleItemsInfo
    val dragged = visible.firstOrNull { item -> item.key == draggedId } ?: return draggedIndex
    // `offset` элемента — смещение от верхнего края ленты; `offsetY` — палец.
    val draggedCenter = dragged.offset + offsetY + dragged.size / 2f
    var best = draggedIndex
    var bestDistance = Float.MAX_VALUE
    visible.forEach { item ->
        if (item.key == draggedId || item.index !in 0 until count) return@forEach
        val center = item.offset + item.size / 2f
        val distance = abs(center - draggedCenter)
        if (distance < bestDistance) {
            bestDistance = distance
            best = item.index
        }
    }
    return best.coerceIn(0, (count - 1).coerceAtLeast(0))
}

/**
 * Строка интервала: ручка перетаскивания, номер, название с длительностью и
 * меню ⋮. Фон и текст — тинт семейства интервала (`intervalTone`).
 */
@Composable
private fun IntervalSheetRow(
    interval: IntervalEntity,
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
            text = "${interval.orderIndex + 1}",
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
 * «Свой интервал» — единственный чип с акцентной рамкой: он открывает форму.
 */
@Composable
private fun AddIntervalBlock(
    onAddPreset: (List<IntervalSpec>) -> Unit,
    onCreateCustom: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    val chips = INTERVALS_PRESETS.map { preset ->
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
                            onClick = chip.onClick
                        )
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
    accent: Boolean = false
) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = Modifier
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
            color = if (accent) colors.accent else colors.textPrimary
        )
    }
}
