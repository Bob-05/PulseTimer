package com.pulsetimer.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pulsetimer.data.backup.pluralRu
import com.pulsetimer.data.entity.SessionLogEntity
import com.pulsetimer.ui.component.PulseChip
import com.pulsetimer.ui.component.PulseDialog
import com.pulsetimer.ui.component.PulseIconTile
import com.pulsetimer.ui.component.PulseKpiTile
import com.pulsetimer.ui.component.PulsePrimaryButton
import com.pulsetimer.ui.component.SessionDetailSheet
import com.pulsetimer.ui.theme.WorkoutIcons
import com.pulsetimer.ui.theme.familyColor
import com.pulsetimer.ui.theme.familyContainer
import com.pulsetimer.ui.theme.pulseColors
import com.pulsetimer.ui.theme.resolveIconKey
import com.pulsetimer.ui.theme.workoutIconLabel
import com.pulsetimer.ui.util.formatCompactDuration
import com.pulsetimer.ui.util.formatIntervalDuration
import com.pulsetimer.ui.util.formatShortTimestamp
import com.pulsetimer.ui.util.isKpiRowNarrow
import com.pulsetimer.ui.util.sessionStatusShort
import com.pulsetimer.viewmodel.TimerViewModel

/** Высота шапки без системных инсетов: назад 44 и заголовок 28. */
private val HISTORY_HEADER_HEIGHT = 80.dp

/** Строка истории — 72 dp, как в макете `128:1971`. */
private val HISTORY_ROW_HEIGHT = 72.dp

/** Фильтр истории: все записи, завершённые или прерванные. */
private enum class HistoryFilter(val label: String) {
    ALL("Все"),
    COMPLETED("Завершённые"),
    INTERRUPTED("Прерванные")
}

/**
 * История тренировок по макетам `128:1945` и `128:3779`.
 *
 * Экран, а не секция настроек: сюда ведут строка в настройках и кнопка на
 * экране завершения. Записи открываются листом деталей, удаляются кнопкой
 * «Очистить» в шапке (с подтверждением) и свайпом по строке.
 */
@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    onRepeatWorkout: (SessionLogEntity) -> Unit,
    viewModel: TimerViewModel = viewModel()
) {
    val colors = MaterialTheme.pulseColors
    val logs by viewModel.sessionLogs.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()

    var filter by remember { mutableStateOf(HistoryFilter.ALL) }
    var pendingClear by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<SessionLogEntity?>(null) }
    var openLogId by remember { mutableStateOf<Long?>(null) }

    val visibleLogs = remember(logs, filter) {
        when (filter) {
            HistoryFilter.ALL -> logs
            HistoryFilter.COMPLETED -> logs.filter { it.completedAt != null }
            HistoryFilter.INTERRUPTED -> logs.filter { it.completedAt == null }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        HistoryHeader(
            subtitle = if (logs.isEmpty()) {
                null
            } else {
                "${logs.size} ${pluralRu(logs.size, "запись", "записи", "записей")}"
            },
            onBack = onBack,
            onClear = if (logs.isEmpty()) null else ({ pendingClear = true })
        )

        if (logs.isEmpty()) {
            EmptyHistory(
                onBack = onBack,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp)
            )
            return@Column
        }

        HistoryStats(logs)
        HistoryFilters(selected = filter, onSelect = { filter = it })
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(start = 24.dp, end = 24.dp, top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items = visibleLogs, key = { log -> log.id }) { log ->
                HistoryRow(
                    log = log,
                    onClick = { openLogId = log.id },
                    onDelete = { pendingDelete = log }
                )
            }
            // Подсказка живёт в ленте: при крупном шрифте она больше не
            // вытесняет список за пределы экрана.
            item {
                Text(
                    text = "Тап по записи — подробности, ⋮ — удалить",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 8.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }

    if (pendingClear) {
        PulseDialog(
            title = "Очистить историю?",
            message = "Все записи о тренировках будут удалены. Отменить это действие нельзя.",
            confirmLabel = "Очистить",
            onConfirm = {
                pendingClear = false
                viewModel.clearSessionHistory()
            },
            onDismissRequest = { pendingClear = false },
            destructive = true,
            confirmContainer = colors.berry,
            confirmContent = colors.onBerry
        )
    }

    pendingDelete?.let { log ->
        PulseDialog(
            title = "Удалить тренировку?",
            message = "Запись «${log.templateName}» исчезнет из истории. Остальные записи останутся.",
            confirmLabel = "Удалить",
            onConfirm = {
                pendingDelete = null
                viewModel.deleteSessionLog(log)
            },
            onDismissRequest = { pendingDelete = null },
            destructive = true,
            confirmContainer = colors.berry,
            confirmContent = colors.onBerry
        )
    }

    openLogId?.let { logId ->
        val log = logs.firstOrNull { it.id == logId }
        if (log != null) {
            SessionDetailSheet(
                log = log,
                viewModel = viewModel,
                canRepeat = templates.any { it.id == log.templateId },
                onRepeat = {
                    openLogId = null
                    onRepeatWorkout(log)
                },
                onDismiss = { openLogId = null }
            )
        }
    }
}

/** Шапка: назад 44, заголовок 28 с подписью и «Очистить» в цвете berry. */
@Composable
private fun HistoryHeader(
    subtitle: String?,
    onBack: () -> Unit,
    onClear: (() -> Unit)?
) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(HISTORY_HEADER_HEIGHT)
            .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(MaterialTheme.shapes.small)
                .background(colors.inset)
                .clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Назад",
                tint = colors.textSecondary,
                modifier = Modifier.size(24.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "История",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
        if (onClear != null) {
            Text(
                text = "Очистить",
                style = MaterialTheme.typography.titleSmall,
                color = colors.berryOnContainer,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button, onClick = onClear)
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            )
        }
    }
}

/** Три плитки итогов: тренировок, общее время, средняя длительность. */
@Composable
private fun HistoryStats(logs: List<SessionLogEntity>) {
    val totalSeconds = logs.sumOf { it.totalDurationSeconds }
    val average = if (logs.isEmpty()) 0 else totalSeconds / logs.size
    val container = MaterialTheme.pulseColors.card
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 8.dp)
    ) {
        // Три плитки в ряд помещаются не всегда: на очень узком окне «Средняя»
        // уходит во вторую строку, иначе значения усекаются многоточием.
        if (isKpiRowNarrow(maxWidth.value)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PulseKpiTile(
                        value = "${logs.size}",
                        label = "Тренировок",
                        container = container,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    PulseKpiTile(
                        value = formatCompactDuration(totalSeconds),
                        label = "Общее время",
                        container = container,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                PulseKpiTile(
                    value = formatCompactDuration(average),
                    label = "Средняя",
                    container = container,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PulseKpiTile(
                    value = "${logs.size}",
                    label = "Тренировок",
                    container = container,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                PulseKpiTile(
                    value = formatCompactDuration(totalSeconds),
                    label = "Общее время",
                    container = container,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                PulseKpiTile(
                    value = formatCompactDuration(average),
                    label = "Средняя",
                    container = container,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

/**
 * Чипы фильтра: 40 dp, активный — заливка акцента.
 *
 * Ряд прокручивается по горизонтали: на узком экране и при увеличенном
 * системном шрифте три подписи не помещаются и раньше обрезались краем.
 */
@Composable
private fun HistoryFilters(
    selected: HistoryFilter,
    onSelect: (HistoryFilter) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 16.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HistoryFilter.entries.forEach { filter ->
            PulseChip(
                text = filter.label,
                selected = filter == selected,
                onClick = { onSelect(filter) }
            )
        }
    }
}

/**
 * Строка истории: значок семейства 56, название 16 Bold, дата/время и
 * длительность со статусом 12 Light, меню справа. Тап открывает детали.
 *
 * Высота — минимум 72 dp и может расти: при крупном системном шрифте две
 * строки подписи не должны обрезаться. Подпись разбита на две строки, чтобы
 * статус «завершена/прервана/остановлена» не выталкивался за край многоточием.
 *
 * Удаление свайпом не дублируем отдельным жестом: строка удаляется из меню
 * деталей и кнопкой «Очистить». Подсказка внизу экрана описывает тап.
 */
@Composable
private fun HistoryRow(
    log: SessionLogEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.pulseColors
    val iconKey = resolveIconKey(log.iconKey, null)
    val family = WorkoutIcons.familyOf(iconKey)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = HISTORY_ROW_HEIGHT)
            .clip(MaterialTheme.shapes.small)
            .background(colors.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PulseIconTile(
            icon = WorkoutIcons.vector(iconKey),
            container = colors.familyContainer(family),
            content = colors.familyColor(family),
            contentDescription = workoutIconLabel(iconKey)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = log.templateName.ifBlank { "Без названия" },
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatShortTimestamp(log.startedAt),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatIntervalDuration(log.totalDurationSeconds) + " · " +
                    sessionStatusShort(log),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        HistoryRecordMenu(onDelete = onDelete)
    }
}

/** Меню записи: единственное действие — удалить её из истории. */
@Composable
private fun HistoryRecordMenu(onDelete: () -> Unit) {
    val colors = MaterialTheme.pulseColors
    var expanded by remember { mutableStateOf(false) }
    Box {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(MaterialTheme.shapes.small)
                .clickable(role = Role.Button) { expanded = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Действия с записью",
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("Удалить тренировку", color = colors.berryOnContainer) },
                onClick = {
                    expanded = false
                    onDelete()
                }
            )
        }
    }
}

/** Пустая история: карточка 18 с заголовком 20 и одной primary 56. */
@Composable
private fun EmptyHistory(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(colors.card)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Записей пока нет",
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary
        )
        Text(
            text = "Завершённые и прерванные тренировки появятся здесь автоматически.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        PulsePrimaryButton(
            text = "К тренировкам",
            onClick = onBack,
            modifier = Modifier.fillMaxWidth(),
            height = 56.dp
        )
    }
}
