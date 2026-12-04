package com.pulsetimer.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.pulsetimer.ui.component.LogoHeight
import com.pulsetimer.ui.component.LogoSlot
import com.pulsetimer.ui.component.LogoWidth
import com.pulsetimer.ui.component.PulseTimerLogo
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
// Посадке отдано 280 мс: она проходит самое большое расстояние, и на коротком
// отрезке даже один потерянный кадр читается как рывок.
private const val WAVE_MILLIS = 360
private const val WORDMARK_START_MILLIS = 200L
private const val WORDMARK_MILLIS = 220
private const val LANDING_START_MILLIS = 400L
private const val LANDING_MILLIS = 280
private const val VEIL_MILLIS = 220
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
    // Цель читаем в момент посадки, а не ключом LaunchedEffect: если инсеты или
    // геометрия пересчитаются на старте, таймлайн не должен перезапускаться.
    val latestTarget by rememberUpdatedState(target)

    // Волна и градиент готовятся один раз. Пересоздание Path и Skia-шейдера на
    // каждом кадре — самая дорогая часть этой анимации.
    val wavePath = remember { buildPulseWavePath() }
    val visibleWave = remember { Path() }
    val waveMeasure = remember { PathMeasure() }
    val waveBrush = remember(colors) {
        Brush.linearGradient(
            colors = listOf(colors.logoGradientStart, colors.logoGradientEnd),
            // Как в drawable: градиент идёт по горизонту волны, от 2.5 до 83.5.
            start = Offset(2.5f, 22.6849f),
            end = Offset(83.5f, 22.6849f)
        )
    }

    LaunchedEffect(Unit) {
        // Первый кадр отдан композиции экрана под пеленой. Если начать таймлайн
        // в нём же, первые кадры волны теряются на общей работе старта.
        withFrameNanos { }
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
                if (latestTarget != null) {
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
        // Рисуем полупрозрачный прямоугольник, а не слой с alpha: полноэкранный
        // offscreen-буфер на каждом кадре — лишняя работа для композитора.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(color = colors.screenBackground.copy(alpha = veil.value))
                }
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
                        path = wavePath,
                        visible = visibleWave,
                        measure = waveMeasure,
                        brush = waveBrush,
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
 * Кривая волны из `res/drawable/pulsetimer_logo.xml` в единицах viewBox (161×47).
 *
 * Строится один раз: пересоздавать Path на каждом кадре незачем.
 */
private fun buildPulseWavePath(): Path = Path().apply {
    moveTo(2.5f, 22.6849f)
    lineTo(25.418f, 22.6849f)
    cubicTo(25.6565f, 22.6849f, 25.8871f, 22.7701f, 26.0682f, 22.9252f)
    lineTo(28.2865f, 24.8238f)
    cubicTo(28.8024f, 25.2653f, 29.5989f, 25.0753f, 29.8599f, 24.4485f)
    lineTo(38.744f, 3.11619f)
    cubicTo(39.1198f, 2.21388f, 40.4337f, 2.3311f, 40.6438f, 3.28569f)
    lineTo(49.309f, 42.6537f)
    cubicTo(49.5272f, 43.6451f, 50.9128f, 43.7183f, 51.2342f, 42.7554f)
    lineTo(57.7063f, 23.3683f)
    cubicTo(57.8425f, 22.9602f, 58.2245f, 22.6849f, 58.6548f, 22.6849f)
    lineTo(83.5f, 22.6849f)
}

/**
 * Рисует прорисованную часть волны.
 *
 * Путь, буфер под сегмент и градиент приходят готовыми, а холст масштабируется
 * один раз — на кадр не создаётся ни `Path`, ни Skia-шейдер. Кисть живёт в
 * координатах viewBox, поэтому её не нужно пересобирать под размер холста.
 */
private fun DrawScope.drawPulseWave(
    path: Path,
    visible: Path,
    measure: PathMeasure,
    brush: Brush,
    progress: Float
) {
    measure.setPath(path, false)
    visible.reset()
    measure.getSegment(
        startDistance = 0f,
        stopDistance = measure.length * progress,
        destination = visible,
        startWithMoveTo = true
    )

    scale(
        scaleX = size.width / LOGO_VIEWPORT_WIDTH,
        scaleY = size.width / LOGO_VIEWPORT_WIDTH,
        pivot = Offset.Zero
    ) {
        drawPath(
            path = visible,
            brush = brush,
            style = Stroke(width = 5f, cap = StrokeCap.Round)
        )
    }
}
