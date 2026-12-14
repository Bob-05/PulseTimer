package com.pulsetimer.ui.tutorial

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pulsetimer.ui.component.PulseProgressBar
import com.pulsetimer.ui.theme.pulseColors

/**
 * Панель подсказки обучения: компактная док-панель, а не карточка поверх
 * контента.
 *
 * Содержимое — четыре строки: значок и счётчик шага с «Пропустить», полоса
 * прогресса, заголовок с текстом подсказки и легенда управления. Высоту панель
 * берёт по контенту, а место на экране ей выделяет [CoachMarkOverlay]: он
 * ставит её в верхнюю или нижнюю прорезь, чтобы не перекрывать подсвеченный
 * элемент.
 *
 * Навигации «Назад / Далее» здесь нет: шаги листаются нажатием на левую или
 * правую половину экрана (см. [CoachMarkOverlay]), а легенда внизу панели
 * объясняет это словами.
 */
@Composable
internal fun CoachMarkPanel(
    step: TutorialStep,
    stepIndex: Int,
    stepCount: Int,
    canGoBack: Boolean,
    interactive: Boolean,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    val shape = MaterialTheme.shapes.large
    val progress by animateFloatAsState(
        targetValue = (stepIndex + 1).toFloat() / stepCount,
        animationSpec = tween(durationMillis = PROGRESS_MILLIS, easing = FastOutSlowInEasing),
        label = "coach_mark_progress"
    )
    // Пока панель прозрачна (шаг ещё готовится), она не ловит нажатия и не
    // читается скринридером: иначе невидимая «Пропустить» перехватывала бы тап,
    // который должен лишь ускорить подготовку, и озвучивала бы старый шаг.
    val inputModifier = if (interactive) {
        Modifier
            // Панель перехватывает нажатия на себе, чтобы тап по её фону не
            // проваливался в тап-зону «далее» под ней.
            .pointerInput(Unit) { detectTapGestures(onTap = {}) }
    } else {
        Modifier.clearAndSetSemantics {}
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.card)
            .border(1.dp, colors.border, shape)
            .then(inputModifier)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                step.icon?.let { icon ->
                    Icon(
                        imageVector = TutorialIcons.vector(icon),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Шаг ${stepIndex + 1} из $stepCount",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(
                        enabled = interactive,
                        role = Role.Button,
                        onClick = onSkip
                    )
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (stepIndex == stepCount - 1) "Закрыть" else "Пропустить",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
            }
        }
        PulseProgressBar(progress = progress, modifier = Modifier.fillMaxWidth())
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                // Только кроссфейд: сдвиг текста вместе с изменением высоты
                // панели читался как рывок. Высота меняется мгновенно —
                // SizeTransform с нулевой длительностью, а не пружина по умолчанию.
                ContentTransform(
                    targetContentEnter = fadeIn(tween(durationMillis = CONTENT_IN_MILLIS)),
                    initialContentExit = fadeOut(tween(durationMillis = CONTENT_OUT_MILLIS)),
                    sizeTransform = SizeTransform(
                        clip = false,
                        sizeAnimationSpec = { _, _ -> tween(0) }
                    )
                )
            },
            label = "coach_mark_step_content"
        ) { current ->
            Column(
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = current.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = current.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }
        Text(
            text = controlHint(
                step = step,
                stepIndex = stepIndex,
                stepCount = stepCount,
                canGoBack = canGoBack
            ),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
    }
}

/**
 * Легенда управления подсказкой: объясняет, что шаги листаются нажатием на
 * половины экрана. Текст зависит от состояния шага, чтобы обещание совпадало с
 * тем, что реально произойдёт по нажатию справа.
 */
private fun controlHint(
    step: TutorialStep,
    stepIndex: Int,
    stepCount: Int,
    canGoBack: Boolean
): String = when {
    step.pressTarget -> "Нажмите справа — нажму за вас"
    stepIndex == stepCount - 1 -> "Нажмите справа — завершить обучение"
    canGoBack -> "Нажмите справа — далее, слева — назад"
    else -> "Нажмите справа — далее"
}

/** Смена текста шага: вход длиннее выхода, как у остальных переходов приложения. */
private const val CONTENT_IN_MILLIS = 150
private const val CONTENT_OUT_MILLIS = 100

/** Полоса прогресса шага: короткая доводка до нового значения. */
private const val PROGRESS_MILLIS = 220
