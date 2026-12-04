package com.pulsetimer.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.pulsetimer.ui.component.LogoHeight
import com.pulsetimer.ui.component.LogoSlot
import com.pulsetimer.ui.component.LogoWidth
import com.pulsetimer.ui.component.PulseTimerLogo
import com.pulsetimer.ui.theme.PulseTimerColors
import com.pulsetimer.ui.theme.pulseColors
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Марка на входе крупнее шапочной: 220 против 158 по макету. Высота повторяет
 * пропорции ассета `pulsetimer_logo` (viewBox 161×47).
 */
private val LaunchMarkWidth = 220.dp
private val LaunchMarkHeight = LaunchMarkWidth * 47f / 161f

/** ViewBox логотипа — в этих единицах задана кривая волны. */
private const val LOGO_VIEWPORT_WIDTH = 161f

// Тайминги, мс: волна → слово → посадка в шапку → пелена уходит.
// Итого 900 — верхняя граница нормы «онбординг и запуск 700–900 мс».
private const val WAVE_MILLIS = 400
private const val WORDMARK_START_MILLIS = 240L
private const val WORDMARK_MILLIS = 240
private const val LANDING_START_MILLIS = 420L
private const val LANDING_MILLIS = 240
private const val VEIL_MILLIS = 240
private const val LAUNCH_TOTAL_MILLIS =
    LANDING_START_MILLIS + LANDING_MILLIS + VEIL_MILLIS

/**
 * Анимация запуска: волна рисуется, проявляется слово, марка садится на место
 * логотипа в шапке, и только после посадки пелена открывает готовый экран.
 *
 * @param target куда сесть марке; `null` — на экране назначения логотипа в
 * шапке нет (онбординг), тогда марка просто гаснет.
 */
@Composable
fun LaunchAnimationScreen(
    target: LogoSlot?,
    onFinished: () -> Unit
) {
    val colors = MaterialTheme.pulseColors
    val waveProgress = remember { Animatable(0f) }
    /** 0 — волну рисуем сами, 1 — показываем ассет (волна и слово). */
    val markAlpha = remember { Animatable(0f) }
    val landing = remember { Animatable(0f) }
    /** Непрозрачная пелена цвета фона: уходит, открывая экран под ней. */
    val veil = remember { Animatable(1f) }
    /** Гасит марку, когда садиться некуда. */
    val markOut = remember { Animatable(1f) }
    val currentOnFinished by rememberUpdatedState(onFinished)

    LaunchedEffect(target) {
        coroutineScope {
            launch {
                waveProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(WAVE_MILLIS, easing = FastOutSlowInEasing)
                )
            }
            launch {
                // Слово приходит вместе с ассетом. Геометрия волны в ассете и в
                // Canvas одна и та же, поэтому подмена не читается как скачок.
                delay(WORDMARK_START_MILLIS)
                markAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(WORDMARK_MILLIS, easing = FastOutSlowInEasing)
                )
            }
            launch {
                delay(LANDING_START_MILLIS)
                // Сначала посадка, и только потом открывается экран: иначе в
                // кадре оказываются два логотипа — летящий и уже стоящий в шапке.
                if (target != null) {
                    landing.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(LANDING_MILLIS, easing = FastOutSlowInEasing)
                    )
                } else {
                    // Садиться некуда (онбординг): марка просто гаснет.
                    markOut.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(LANDING_MILLIS, easing = FastOutSlowInEasing)
                    )
                }
                veil.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(VEIL_MILLIS, easing = FastOutSlowInEasing)
                )
            }
            delay(LAUNCH_TOTAL_MILLIS)
            currentOnFinished()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // Пока идёт запуск, тапы не должны уходить в ещё закрытый экран.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { change -> change.consume() }
                    }
                }
            }
    ) {
        val density = LocalDensity.current
        val screenWidth = constraints.maxWidth.toFloat()
        val screenHeight = constraints.maxHeight.toFloat()
        val markWidthPx = with(density) { LaunchMarkWidth.toPx() }
        val endScale = if (target == null) {
            1f
        } else {
            with(density) { LogoWidth.toPx() } / markWidthPx
        }
        val endCenterX = if (target == null) {
            screenWidth / 2f
        } else {
            with(density) { target.left.toPx() + LogoWidth.toPx() / 2f }
        }
        val endCenterY = if (target == null) {
            screenHeight / 2f
        } else {
            with(density) { target.top.toPx() + LogoHeight.toPx() / 2f }
        }

        // Пелена того же цвета, что фон экрана: под ней уже нарисован контент,
        // поэтому переход — это не «погасло и зажглось», а мягкое открытие.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.screenBackground)
                .graphicsLayer { alpha = veil.value }
        )

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(LaunchMarkWidth, LaunchMarkHeight)
                .graphicsLayer {
                    val progress = landing.value
                    val scale = 1f + (endScale - 1f) * progress
                    scaleX = scale
                    scaleY = scale
                    // Масштаб идёт вокруг центра, поэтому центру марки достаточно
                    // доехать до центра места в шапке.
                    translationX = (endCenterX - screenWidth / 2f) * progress
                    translationY = (endCenterY - screenHeight / 2f) * progress
                    alpha = markOut.value
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (waveProgress.value > 0f) {
                    // Волна остаётся непрозрачной: ассет рисуется поверх неё
                    // один в один, поэтому его проявление не даёт провала
                    // яркости, как при кроссфейде двух полупрозрачных линий.
                    drawPulseWave(
                        colors = colors,
                        progress = waveProgress.value
                    )
                }
            }
            PulseTimerLogo(
                modifier = Modifier.graphicsLayer { alpha = markAlpha.value },
                width = LaunchMarkWidth,
                height = LaunchMarkHeight
            )
        }
    }
}

/**
 * Волна марки по координатам `res/drawable/pulsetimer_logo.xml`.
 *
 * Рисуем ту же кривую, тот же штрих и тот же градиент, что в ассете: в момент,
 * когда волну сменяет настоящий логотип (вместе со словом), подмена не видна —
 * проявляется только слово.
 */
private fun DrawScope.drawPulseWave(
    colors: PulseTimerColors,
    progress: Float
) {
    val scale = size.width / LOGO_VIEWPORT_WIDTH

    fun x(value: Float) = value * scale
    fun y(value: Float) = value * scale

    val path = Path().apply {
        moveTo(x(2.5f), y(22.6849f))
        lineTo(x(25.418f), y(22.6849f))
        cubicTo(x(25.6565f), y(22.6849f), x(25.8871f), y(22.7701f), x(26.0682f), y(22.9252f))
        lineTo(x(28.2865f), y(24.8238f))
        cubicTo(x(28.8024f), y(25.2653f), x(29.5989f), y(25.0753f), x(29.8599f), y(24.4485f))
        lineTo(x(38.744f), y(3.11619f))
        cubicTo(x(39.1198f), y(2.21388f), x(40.4337f), y(2.3311f), x(40.6438f), y(3.28569f))
        lineTo(x(49.309f), y(42.6537f))
        cubicTo(x(49.5272f), y(43.6451f), x(50.9128f), y(43.7183f), x(51.2342f), y(42.7554f))
        lineTo(x(57.7063f), y(23.3683f))
        cubicTo(x(57.8425f), y(22.9602f), x(58.2245f), y(22.6849f), x(58.6548f), y(22.6849f))
        lineTo(x(83.5f), y(22.6849f))
    }

    val pathMeasure = PathMeasure().apply { setPath(path, false) }
    val visiblePath = Path()
    pathMeasure.getSegment(
        startDistance = 0f,
        stopDistance = pathMeasure.length * progress,
        destination = visiblePath,
        startWithMoveTo = true
    )

    drawPath(
        path = visiblePath,
        brush = Brush.linearGradient(
            colors = listOf(colors.logoGradientStart, colors.logoGradientEnd),
            // Как в drawable: градиент идёт по горизонту волны, от 2.5 до 83.5.
            start = Offset(x(2.5f), y(22.6849f)),
            end = Offset(x(83.5f), y(22.6849f))
        ),
        style = Stroke(width = 5f * scale, cap = StrokeCap.Round)
    )
}
