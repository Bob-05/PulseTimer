package com.pulsetimer.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulsetimer.data.INTERVAL_CARD_ALIGN_START
import com.pulsetimer.data.INTERVAL_CARD_LAYOUT_CARD
import com.pulsetimer.data.INTERVAL_CARD_TIMER_COMPACT
import com.pulsetimer.data.INTERVAL_CARD_TIMER_MEDIUM
import com.pulsetimer.data.INTERVAL_CARD_TINT_NONE
import com.pulsetimer.data.INTERVAL_CARD_TINT_STRONG
import com.pulsetimer.data.IntervalCardStyle
import com.pulsetimer.ui.theme.intervalColor
import com.pulsetimer.ui.theme.intervalTone
import com.pulsetimer.ui.theme.pulseColors
import com.pulsetimer.ui.util.formatIntervalDuration

/** Лёгкая модель интервала для списка на экране и в предпросмотре. */
data class IntervalPreview(
    val name: String,
    val durationSeconds: Int,
    val colorHex: String
)

/** Где рисуется карточка: на весь экран или в мини-предпросмотре. */
enum class IntervalCardRenderMode { FULL, PREVIEW }

/** Сила тинта фона цветом фазы из выбранного стиля. */
fun IntervalCardStyle.tintAlpha(): Float = when (phaseTint) {
    INTERVAL_CARD_TINT_NONE -> 0f
    INTERVAL_CARD_TINT_STRONG -> 0.22f
    else -> 0.12f
}

/**
 * Тело карточки интервала: название фазы, счётчик, таймер, прогресс,
 * следующий интервал и список интервалов — по флагам выбранного стиля.
 *
 * Один рендерер используется и на экране тренировки, и в живом предпросмотре
 * модального окна: стиль не может выглядеть по-разному в настройках и в бою.
 */
@Composable
fun IntervalCardBody(
    style: IntervalCardStyle,
    phaseName: String,
    phaseColorHex: String,
    index: Int,
    totalIntervals: Int,
    timeText: String,
    nextIntervalName: String?,
    intervals: List<IntervalPreview>,
    mode: IntervalCardRenderMode,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val colors = MaterialTheme.pulseColors
    val tone = colors.intervalTone(phaseColorHex)
    val preview = mode == IntervalCardRenderMode.PREVIEW
    val horizontal = if (style.alignment == INTERVAL_CARD_ALIGN_START) {
        Alignment.Start
    } else {
        Alignment.CenterHorizontally
    }
    val textAlign = if (style.alignment == INTERVAL_CARD_ALIGN_START) {
        TextAlign.Start
    } else {
        TextAlign.Center
    }
    val spacing = when {
        preview -> 4.dp
        compact -> 8.dp
        else -> 12.dp
    }

    val content: @Composable ColumnScope.() -> Unit = {
        if (style.showPhaseName) {
            Text(
                text = phaseName,
                color = tone.content,
                style = when {
                    preview -> MaterialTheme.typography.titleMedium
                    compact -> MaterialTheme.typography.headlineMedium
                    else -> MaterialTheme.typography.headlineLarge
                },
                textAlign = textAlign,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (style.showCounter) {
            Text(
                text = "Интервал ${index + 1} из $totalIntervals",
                color = colors.textSecondary,
                style = if (preview) {
                    MaterialTheme.typography.labelSmall
                } else {
                    MaterialTheme.typography.bodyMedium
                },
                textAlign = textAlign,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text(
            text = timeText,
            color = colors.textPrimary,
            style = timerStyle(style.timerSize, preview, compact),
            textAlign = textAlign,
            modifier = Modifier.fillMaxWidth(),
            maxLines = 1
        )
        if (style.showProgress) {
            PulseProgressBar(
                progress = if (totalIntervals > 0) {
                    (index + 1f) / totalIntervals
                } else {
                    0f
                },
                color = tone.content
            )
        }
        if (style.showNextInterval) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = nextIntervalName ?: "Последний интервал",
                    color = colors.textPrimary,
                    style = if (preview) {
                        MaterialTheme.typography.labelSmall
                    } else {
                        MaterialTheme.typography.titleSmall
                    }
                )
                if (nextIntervalName != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(if (preview) 12.dp else 16.dp)
                    )
                }
            }
        }
        if (style.showIntervalList && intervals.isNotEmpty()) {
            IntervalList(
                intervals = intervals,
                currentIndex = index,
                preview = preview,
                compact = compact
            )
        }
    }

    if (style.layout == INTERVAL_CARD_LAYOUT_CARD) {
        Column(
            modifier = modifier
                .clip(MaterialTheme.shapes.large)
                .background(colors.card)
                .border(1.dp, colors.border, MaterialTheme.shapes.large)
                .padding(if (preview) 12.dp else 16.dp),
            horizontalAlignment = horizontal,
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content
        )
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = horizontal,
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content
        )
    }
}

/** Роль типографики для таймера: полноэкранный, компактный и предпросмотр. */
@Composable
private fun timerStyle(size: String, preview: Boolean, compact: Boolean): TextStyle {
    val typography = MaterialTheme.typography
    return when {
        preview -> when (size) {
            INTERVAL_CARD_TIMER_COMPACT -> typography.headlineMedium
            INTERVAL_CARD_TIMER_MEDIUM -> typography.headlineLarge
            else -> typography.displaySmall
        }
        compact -> when (size) {
            INTERVAL_CARD_TIMER_COMPACT -> typography.headlineLarge
            INTERVAL_CARD_TIMER_MEDIUM -> typography.displaySmall
            else -> typography.displayMedium
        }
        else -> when (size) {
            INTERVAL_CARD_TIMER_COMPACT -> typography.displaySmall
            INTERVAL_CARD_TIMER_MEDIUM -> typography.displayMedium
            else -> typography.displayLarge
        }
    }
}

/**
 * Список интервалов внутри карточки: текущий подсвечен тинтом фазы, прошлые и
 * будущие — вторичным текстом. Лента сама подкручивается к текущему интервалу,
 * чтобы на длинной тренировке он не уезжал за пределы видимой области.
 */
@Composable
private fun IntervalList(
    intervals: List<IntervalPreview>,
    currentIndex: Int,
    preview: Boolean,
    compact: Boolean
) {
    val colors = MaterialTheme.pulseColors
    val listState = rememberLazyListState()
    LaunchedEffect(currentIndex, intervals.size) {
        if (intervals.isNotEmpty()) {
            listState.animateScrollToItem(currentIndex.coerceIn(0, intervals.lastIndex))
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .height(
                when {
                    preview -> 96.dp
                    compact -> 140.dp
                    else -> 180.dp
                }
            )
            .clip(MaterialTheme.shapes.medium)
            .background(colors.inset),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        itemsIndexed(intervals, key = { index, _ -> index }) { index, interval ->
            val isCurrent = index == currentIndex
            val tone = colors.intervalTone(interval.colorHex)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isCurrent) tone.container else Color.Transparent)
                    .padding(
                        horizontal = 12.dp,
                        vertical = if (preview) 4.dp else 8.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (preview) 6.dp else 8.dp)
                        .clip(CircleShape)
                        .background(colors.intervalColor(interval.colorHex))
                )
                Text(
                    text = interval.name,
                    style = if (preview) {
                        MaterialTheme.typography.labelSmall
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = if (isCurrent) tone.content else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatIntervalDuration(interval.durationSeconds),
                    style = if (preview) {
                        MaterialTheme.typography.labelSmall
                    } else {
                        MaterialTheme.typography.bodySmall
                    },
                    color = if (isCurrent) tone.content else colors.textSecondary
                )
            }
        }
    }
}
