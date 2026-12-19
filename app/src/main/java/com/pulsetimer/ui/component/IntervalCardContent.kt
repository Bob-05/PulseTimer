package com.pulsetimer.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulsetimer.data.INTERVAL_CARD_ALIGN_START
import com.pulsetimer.data.INTERVAL_CARD_LAYOUT_CARD
import com.pulsetimer.data.INTERVAL_CARD_PALETTE_LEGACY_FLAT
import com.pulsetimer.data.INTERVAL_CARD_PALETTE_LEGACY_GRADIENT
import com.pulsetimer.data.INTERVAL_CARD_PALETTE_NEUTRAL
import com.pulsetimer.data.INTERVAL_CARD_PALETTE_SOLID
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

/** Цвета текста и прогресса для одной поверхности: тела или карточки. */
@Immutable
data class IntervalCardColors(
    val phaseName: Color,
    val content: Color,
    val secondaryContent: Color,
    val progressTrack: Color,
    val progressFill: Color
)

/** Полный набор цветов выбранной палитры для экрана и предпросмотра. */
@Immutable
data class IntervalCardPalette(
    val body: IntervalCardColors,
    val card: IntervalCardColors,
    val topBarTitle: Color,
    val topBarIcon: Color,
    val controlContainer: Color,
    val controlContent: Color,
    val pauseContainer: Color,
    val pauseContent: Color,
    val hintContent: Color,
    val cardSurface: Color,
    val cardBorder: Color
)

/**
 * Подбирает цвета под палитру стиля.
 *
 * Для `SOLID` контраст считается по яркости цвета фазы: на светлой фазе
 * (мята, золото) текст тёмный, на тёмной (ягода, фиолет) — белый.
 *
 * `LEGACY_GRADIENT` — старый вид с градиентом от цвета фазы к фону: таймер,
 * название интервала, название тренировки и крестик выхода получают постоянный
 * цвет (светлый в тёмной теме, тёмный в светлой) и не мигают при чередовании
 * фаз. `LEGACY_FLAT` кладёт тело прямо на сплошной цвет фазы, поэтому там
 * контраст по-прежнему зависит от яркости фазы.
 */
@Composable
fun intervalCardPalette(style: IntervalCardStyle, phaseColorHex: String): IntervalCardPalette {
    val colors = MaterialTheme.pulseColors
    val tone = colors.intervalTone(phaseColorHex)
    val phaseColor = colors.intervalColor(phaseColorHex)
    val onColor = if (phaseColor.luminance() > 0.5f) {
        colors.onPhaseLight
    } else {
        colors.onPhaseDark
    }
    val onBackground = if (colors.screenBackground.luminance() > 0.5f) {
        colors.onPhaseLight
    } else {
        colors.onPhaseDark
    }
    val standardBody = IntervalCardColors(
        phaseName = tone.content,
        content = colors.textPrimary,
        secondaryContent = colors.textSecondary,
        progressTrack = MaterialTheme.colorScheme.surfaceVariant,
        progressFill = tone.content
    )
    val onPhaseBody = IntervalCardColors(
        phaseName = onColor,
        content = onColor,
        secondaryContent = onColor.copy(alpha = 0.72f),
        progressTrack = onColor.copy(alpha = 0.24f),
        progressFill = onColor
    )
    val legacyGradientBody = onPhaseBody.copy(
        phaseName = onBackground,
        content = onBackground,
        secondaryContent = onBackground.copy(alpha = 0.72f),
        progressTrack = onBackground.copy(alpha = 0.24f),
        progressFill = onBackground
    )
    return when (style.palette) {
        INTERVAL_CARD_PALETTE_SOLID -> IntervalCardPalette(
            body = onPhaseBody,
            card = IntervalCardColors(
                phaseName = phaseColor,
                content = phaseColor,
                secondaryContent = phaseColor.copy(alpha = 0.72f),
                progressTrack = phaseColor.copy(alpha = 0.24f),
                progressFill = phaseColor
            ),
            topBarTitle = onColor,
            topBarIcon = onColor,
            controlContainer = onColor,
            controlContent = phaseColor,
            pauseContainer = onColor,
            pauseContent = phaseColor,
            hintContent = onColor.copy(alpha = 0.72f),
            cardSurface = onColor,
            cardBorder = onColor
        )
        INTERVAL_CARD_PALETTE_LEGACY_GRADIENT -> IntervalCardPalette(
            body = legacyGradientBody,
            card = standardBody,
            topBarTitle = onBackground,
            topBarIcon = onBackground,
            controlContainer = colors.inset,
            controlContent = colors.textPrimary,
            pauseContainer = MaterialTheme.colorScheme.primary,
            pauseContent = MaterialTheme.colorScheme.onPrimary,
            hintContent = colors.textSecondary,
            cardSurface = colors.card,
            cardBorder = colors.border
        )
        INTERVAL_CARD_PALETTE_LEGACY_FLAT -> IntervalCardPalette(
            body = onPhaseBody,
            card = standardBody,
            topBarTitle = onColor,
            topBarIcon = onColor,
            controlContainer = colors.inset,
            controlContent = colors.textPrimary,
            pauseContainer = MaterialTheme.colorScheme.primary,
            pauseContent = MaterialTheme.colorScheme.onPrimary,
            hintContent = colors.textSecondary,
            cardSurface = colors.card,
            cardBorder = colors.border
        )
        else -> IntervalCardPalette(
            body = standardBody,
            card = standardBody,
            topBarTitle = colors.textPrimary,
            topBarIcon = colors.textSecondary,
            controlContainer = colors.inset,
            controlContent = colors.textPrimary,
            pauseContainer = MaterialTheme.colorScheme.primary,
            pauseContent = MaterialTheme.colorScheme.onPrimary,
            hintContent = colors.textSecondary,
            cardSurface = colors.card,
            cardBorder = colors.border
        )
    }
}

/**
 * Фон карточки по выбранной палитре.
 *
 * `LEGACY_GRADIENT` — осознанное исключение из запрета на градиенты: это
 * воспроизведение старого вида экрана тренировки. `LEGACY_FLAT` даёт тот же
 * двухцветный силуэт без градиента.
 *
 * Цвет фазы на фоне меняется через `animateColorAsState`, когда анимации
 * включены: иначе фон перекрашивался мгновенно, а карточка ещё ехала в
 * переходе — стык читался как рывок. При системном reduced motion и
 * выключенных анимациях цвет меняется сразу.
 */
@Composable
fun IntervalCardPaletteBackground(
    style: IntervalCardStyle,
    phaseColorHex: String,
    animatedBackgrounds: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    val targetPhaseColor = colors.intervalColor(phaseColorHex)
    val phaseColor = if (animatedBackgrounds) {
        val animated by animateColorAsState(
            targetValue = targetPhaseColor,
            animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
            label = "phase_background_color"
        )
        animated
    } else {
        targetPhaseColor
    }
    when (style.palette) {
        INTERVAL_CARD_PALETTE_SOLID -> Box(
            modifier = modifier.fillMaxSize().background(phaseColor)
        )
        INTERVAL_CARD_PALETTE_LEGACY_GRADIENT -> Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to phaseColor,
                        0.18f to phaseColor,
                        0.52f to colors.screenBackground,
                        1f to colors.screenBackground
                    )
                )
        )
        INTERVAL_CARD_PALETTE_LEGACY_FLAT -> Column(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.55f)
                    .background(phaseColor)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.45f)
                    .background(colors.screenBackground)
            )
        }
        INTERVAL_CARD_PALETTE_NEUTRAL -> Box(
            modifier = modifier.fillMaxSize().background(colors.screenBackground)
        )
        else -> {
            if (animatedBackgrounds) {
                val tint by animateColorAsState(
                    targetValue = phaseColor.copy(alpha = style.tintAlpha()),
                    animationSpec = tween(420),
                    label = "phase_tint"
                )
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .background(colors.screenBackground)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(tint)
                    )
                }
            } else {
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .background(colors.screenBackground)
                )
            }
        }
    }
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
    palette: IntervalCardPalette,
    mode: IntervalCardRenderMode,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val colors = MaterialTheme.pulseColors
    val tone = colors.intervalTone(phaseColorHex)
    val bodyColors = if (style.layout == INTERVAL_CARD_LAYOUT_CARD) palette.card else palette.body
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
                color = bodyColors.phaseName,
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
                color = bodyColors.secondaryContent,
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
            color = bodyColors.content,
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
                color = bodyColors.progressFill,
                trackColor = bodyColors.progressTrack
            )
        }
        if (style.showNextInterval) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = nextIntervalName ?: "Последний интервал",
                    color = bodyColors.content,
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
                        tint = bodyColors.secondaryContent,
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
                .background(palette.cardSurface)
                .border(1.dp, palette.cardBorder, MaterialTheme.shapes.large)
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
