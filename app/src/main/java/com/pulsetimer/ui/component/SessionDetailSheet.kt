package com.pulsetimer.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsetimer.data.entity.SessionIntervalLogEntity
import com.pulsetimer.data.entity.SessionLogEntity
import com.pulsetimer.ui.theme.WorkoutIcons
import com.pulsetimer.ui.theme.familyColor
import com.pulsetimer.ui.theme.familyContainer
import com.pulsetimer.ui.theme.intervalTone
import com.pulsetimer.ui.theme.pulseColors
import com.pulsetimer.ui.theme.resolveIconKey
import com.pulsetimer.ui.theme.workoutIconLabel
import com.pulsetimer.ui.util.formatCompactDuration
import com.pulsetimer.ui.util.formatShortTimestamp
import com.pulsetimer.ui.util.sessionStatusText
import com.pulsetimer.viewmodel.TimerViewModel

/** Секции листа: карточка 18 с отступом 16 и зазором 12. */
private val DETAIL_SECTION_PADDING = 16.dp

/**
 * Детали тренировки по макетам `128:2169` / `128:2267`: разбор сессии в листе.
 *
 * Лист живёт в том же окне, что и остальные модалки (`PulseTimerModal`):
 * визуальный язык один — ручка 56×5, заголовок 28, закрытие 44, футер 52.
 */
@Composable
fun SessionDetailSheet(
    log: SessionLogEntity,
    viewModel: TimerViewModel,
    onRepeat: () -> Unit,
    onDismiss: () -> Unit,
    /**
     * Можно ли повторить тренировку: шаблон с `log.templateId` должен
     * существовать. У импортированной истории шаблона может не быть — тогда
     * кнопка скрыта, иначе таймер стартовал бы без интервалов.
     */
    canRepeat: Boolean = true
) {
    val colors = MaterialTheme.pulseColors
    val intervalLogsFlow = remember(log.id) { viewModel.sessionIntervalLogs(log.id) }
    val intervalLogs by intervalLogsFlow.collectAsStateWithLifecycle(
        initialValue = emptyList<SessionIntervalLogEntity>()
    )
    val skipped = intervalLogs.count { it.wasSkipped }

    PulseTimerModal(
        title = "Детали тренировки",
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
                horizontalArrangement = if (canRepeat) {
                    Arrangement.SpaceBetween
                } else {
                    Arrangement.End
                },
                verticalAlignment = Alignment.CenterVertically
            ) {
                PulseTextButton(text = "Закрыть", onClick = onDismiss)
                if (canRepeat) {
                    PulsePrimaryButton(
                        text = "Повторить тренировку",
                        onClick = onRepeat,
                        height = 52.dp
                    )
                }
            }
        }
    ) {
        DetailContent(log = log, intervalLogs = intervalLogs, skipped = skipped)
    }
}

/** Содержимое листа: шапка записи, KPI, разбор интервалов и примечание. */
@Composable
private fun DetailContent(
    log: SessionLogEntity,
    intervalLogs: List<SessionIntervalLogEntity>,
    skipped: Int
) {
    val colors = MaterialTheme.pulseColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SessionSummaryCard(log)
        KpiRow(
            firstValue = formatCompactDuration(log.totalDurationSeconds),
            firstLabel = "Факт",
            secondValue = formatCompactDuration(log.plannedDurationSeconds),
            secondLabel = "План"
        )
        KpiRow(
            firstValue = "${log.completedIntervals} из ${log.totalIntervals}",
            firstLabel = "Пройдено",
            secondValue = "$skipped",
            secondLabel = "Пропущено"
        )
        PulseSection(
            title = "Интервалы",
            contentPadding = PaddingValues(DETAIL_SECTION_PADDING)
        ) {
            if (intervalLogs.isEmpty()) {
                Text(
                    text = "Детали интервалов не сохранились",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            } else {
                intervalLogs.forEach { intervalLog -> IntervalLogRow(intervalLog) }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .background(colors.inset)
                .padding(16.dp)
        ) {
            Text(
                text = "Строки «пропущен» отмечают интервалы, которые вы " +
                    "перелистнули быстрее плана.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }
}

/**
 * Пара KPI-плиток в ряд. Четыре плитки в одну строку не помещались:
 * значение и подпись переносились и ломали высоты. Пары растягиваются
 * до общей высоты через `IntrinsicSize`, поэтому подписи в две строки
 * выглядят ровно.
 */
@Composable
private fun KpiRow(
    firstValue: String,
    firstLabel: String,
    secondValue: String,
    secondLabel: String
) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PulseKpiTile(
            value = firstValue,
            label = firstLabel,
            container = colors.inset,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
        PulseKpiTile(
            value = secondValue,
            label = secondLabel,
            container = colors.inset,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}

/** Шапка записи: значок семейства, название и дата начала. */
@Composable
private fun SessionSummaryCard(log: SessionLogEntity) {
    val colors = MaterialTheme.pulseColors
    val iconKey = resolveIconKey(log.iconKey, null)
    val family = WorkoutIcons.familyOf(iconKey)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(colors.card)
            .padding(16.dp),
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
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatShortTimestamp(log.startedAt),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            Text(
                text = sessionStatusText(log),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }
}

/** Строка разбора: номер, название, факт/план и бейдж «пропущен». */
@Composable
private fun IntervalLogRow(intervalLog: SessionIntervalLogEntity) {
    val colors = MaterialTheme.pulseColors
    val tone = colors.intervalTone(intervalLog.colorHex)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(MaterialTheme.shapes.small)
            .background(tone.container)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "${intervalLog.orderIndex + 1}",
            style = MaterialTheme.typography.labelMedium,
            color = tone.content
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = intervalLog.name.ifBlank { "Интервал" },
                style = MaterialTheme.typography.titleMedium,
                color = tone.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${intervalLog.actualSeconds} из ${intervalLog.plannedSeconds} с",
                style = MaterialTheme.typography.bodySmall,
                color = tone.content
            )
        }
        if (intervalLog.wasSkipped) {
            Box(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .background(colors.berryContainer)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "пропущен",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.berryOnContainer
                )
            }
        }
    }
}
