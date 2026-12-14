package com.pulsetimer.ui.tutorial

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pulsetimer.ui.theme.pulseColors
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Прозрачность затемнения обучения по умолчанию. */
const val DEFAULT_TUTORIAL_SCRIM_ALPHA = 0.72f

/**
 * Затемнение для экранов, где важно видеть происходящее за подсказкой —
 * например, идущая тренировка с бегущим таймером.
 */
const val LIGHT_TUTORIAL_SCRIM_ALPHA = 0.55f

/** Проявление затемнения на старте обучения. */
private const val SCRIM_IN_MILLIS = 180

/** Панель подсказки: вход длиннее выхода, как у остальных переходов. */
private const val PANEL_IN_MILLIS = 180
private const val PANEL_OUT_MILLIS = 150

/** Переезд подсветки к цели нового шага. */
private const val HOLE_MOVE_MILLIS = 180

/**
 * Насколько цель должна отстоять от прежней, чтобы подсветка «переезжала»
 * плавно, а не следовала за ней вплотную (в пикселях).
 *
 * Плавный переезд нужен при смене цели. Когда цель просто едет вместе с
 * прокруткой или меняет ширину (цифры таймера), анимация только отставала бы
 * от неё, поэтому такие сдвиги подсветка повторяет мгновенно.
 */
private const val HOLE_MOVE_THRESHOLD_PX = 48f

/**
 * Полноэкранный слой обучения: затемняет интерфейс, оставляет «дырку» вокруг
 * цели и показывает компактную док-панель с подсказкой.
 *
 * Слой живёт в `MainActivity` поверх графа навигации, поэтому подсветка
 * работает одинаково на всех экранах. Координаты цели приходят в оконной
 * системе (см. [TutorialTargetRegistry]) и пересчитываются в локальные
 * координаты слоя.
 *
 * Шаги листаются нажатием на половины экрана: правая — далее (на шаге-переходе
 * обучение само нажимает цель), левая — назад в пределах одного экрана. По
 * краям стоят статичные шевроны-подсказки. Панель подсказки встаёт в верхнюю
 * или нижнюю прорезь — ту, что не перекрывает подсвеченный элемент, — а
 * контроллер центрирует цель в оставшейся свободной зоне.
 *
 * Показом управляет [TutorialController]: он приводит экран в нужное состояние
 * (переход, раскрытие блоков, прокрутка), выставляет [TutorialController.isRevealed]
 * и [TutorialController.spotlightKey]. Спиннера подготовки и пульсации нет:
 * слой не перерисовывается без причины, а состояние меняется только по факту.
 */
@Composable
fun CoachMarkOverlay(
    controller: TutorialController,
    modifier: Modifier = Modifier
) {
    val steps = controller.steps
    if (steps.isEmpty()) return
    val targets = controller.targets
    val stepIndex = controller.stepIndex.coerceIn(0, steps.lastIndex)
    val step = steps[stepIndex]

    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    var overlaySize by remember { mutableStateOf(IntSize.Zero) }
    var panelSize by remember { mutableStateOf(IntSize.Zero) }

    val density = LocalDensity.current
    val insetTopPx = WindowInsets.safeDrawing.getTop(density)
    val insetBottomPx = WindowInsets.safeDrawing.getBottom(density)
    val holeInsetPx = with(density) { 8.dp.toPx() }
    val cornerPx = with(density) { 16.dp.toPx() }
    val strokePx = with(density) { 2.dp.toPx() }
    val marginPx = with(density) { 12.dp.toPx() }

    // Затемнение проявляется один раз. Пульсации подсветки нет: она не сообщает
    // состояние, а бесконечная анимация держит Canvas в постоянной перерисовке.
    val scrimReveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        scrimReveal.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = SCRIM_IN_MILLIS, easing = FastOutSlowInEasing)
        )
    }

    // Панель подсказки живёт постоянно и меняет только прозрачность: её размер
    // известен заранее, а перелистывание внутри экрана не мигает.
    val panelAlpha = remember { Animatable(0f) }
    LaunchedEffect(controller.isRevealed) {
        panelAlpha.animateTo(
            targetValue = if (controller.isRevealed) 1f else 0f,
            animationSpec = tween(
                durationMillis = if (controller.isRevealed) {
                    PANEL_IN_MILLIS
                } else {
                    PANEL_OUT_MILLIS
                },
                easing = FastOutSlowInEasing
            )
        )
    }

    // Цель подсветки в локальных координатах слоя. Цель может отсутствовать
    // (пустой список тренировок, шаг без цели) — тогда подсветки нет.
    val holeRect = controller.spotlightKey
        ?.let { key -> targets.bounds(key) }
        ?.let { bounds ->
            spotlightRect(
                bounds.translate(-overlayOrigin.x, -overlayOrigin.y),
                overlaySize,
                holeInsetPx
            )
        }

    // Подсветка живёт отдельно от панели: при смене шага она переезжает к новой
    // цели, а пока цель готовится — остаётся на прежнем месте, чтобы не мигать.
    val holeAnim = remember { Animatable(Rect.Zero, RectToAnimationVector) }
    var holeVisible by remember { mutableStateOf(false) }
    LaunchedEffect(holeRect) {
        val target = holeRect
        when {
            target == null -> holeVisible = false
            !holeVisible -> {
                holeAnim.snapTo(target)
                holeVisible = true
            }

            isFarApart(holeAnim.value, target) ->
                holeAnim.animateTo(
                    targetValue = target,
                    animationSpec = tween(
                        durationMillis = HOLE_MOVE_MILLIS,
                        easing = FastOutSlowInEasing
                    )
                )

            else -> holeAnim.snapTo(target)
        }
    }
    val holeToDraw = if (holeVisible) holeAnim.value else null

    // Полоса, которую занимает панель подсказки: высота карточки плюс поля.
    val panelBlockPx = if (panelSize.height > 0) panelSize.height + 2 * marginPx else 0f
    val bottomBandTop = overlaySize.height - insetBottomPx - panelBlockPx
    val topBandBottom = insetTopPx + panelBlockPx
    val hole = holeToDraw
    val overlapsBottom = hole != null && hole.bottom > bottomBandTop
    val overlapsTop = hole != null && hole.top < topBandBottom
    // Если цель в нижней половине экрана — панель встаёт сверху, и наоборот:
    // так она не закрывает то, о чём рассказывает. Пересечения с прорезями
    // уточняют выбор, когда цель большая и близко к краю.
    val dockAtTop = when {
        panelBlockPx == 0f -> false
        overlapsBottom && !overlapsTop -> true
        overlapsTop && !overlapsBottom -> false
        else -> (hole?.center?.y ?: (overlaySize.height / 2f)) > overlaySize.height / 2f
    }
    val freeTop = if (dockAtTop) topBandBottom else insetTopPx.toFloat()
    val freeBottom = if (dockAtTop) {
        (overlaySize.height - insetBottomPx).toFloat()
    } else {
        bottomBandTop
    }

    SideEffect {
        if (overlaySize.height > 0) {
            controller.spotlightArea = TutorialSpotlightArea(
                top = freeTop.roundToInt(),
                bottom = freeBottom.roundToInt()
            )
        }
    }

    val accent = MaterialTheme.colorScheme.primary
    val scrimColor = MaterialTheme.colorScheme.scrim
    val scrimAlpha = controller.scrimAlpha
    val scrimPath = remember { Path() }
    val holeCorner = remember(cornerPx) { CornerRadius(cornerPx, cornerPx) }

    Box(
        modifier = modifier
            .fillMaxSize()
            // Для скринридера слой — отдельная область с заголовком текущего шага:
            // без этого он читал бы интерфейс под затемнением, до которого
            // пользователь сейчас всё равно не может добраться.
            .semantics { paneTitle = "Обучение: ${step.title}" }
            .onSizeChanged { size ->
                // Размер окна нужен обучению, чтобы центрировать цель прокруткой.
                controller.viewport = size
                overlaySize = size
            }
            .onGloballyPositioned { coordinates ->
                overlayOrigin = coordinates.positionInWindow()
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            scrimPath.rewind()
            scrimPath.fillType = PathFillType.EvenOdd
            scrimPath.addRect(Rect(0f, 0f, size.width, size.height))
            holeToDraw?.let { holeRect ->
                scrimPath.addRoundRect(RoundRect(holeRect, holeCorner))
            }
            drawPath(scrimPath, scrimColor.copy(alpha = scrimAlpha * scrimReveal.value))
            // Кольцо вокруг цели статичное: одно и то же значение каждый кадр,
            // поэтому Canvas не перерисовывается, пока подсветка не двигается.
            holeToDraw?.let { holeRect ->
                drawRoundRect(
                    color = accent.copy(alpha = 0.9f * scrimReveal.value),
                    topLeft = holeRect.topLeft,
                    size = holeRect.size,
                    cornerRadius = holeCorner,
                    style = Stroke(width = strokePx)
                )
            }
        }

        // Тап-зоны лежат под панелью: правая половина — далее (или «нажму за
        // вас» на шаге-переходе), левая — назад в пределах одного экрана.
        // Кнопками они не видны, но для скринридера это обычные кнопки с
        // подписью, иначе листать шаги с TalkBack было бы нечем.
        Row(modifier = Modifier.fillMaxSize()) {
            TapZone(
                label = "Назад",
                enabled = controller.canGoBack && controller.isRevealed,
                onClick = { controller.back() },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            TapZone(
                label = if (stepIndex == steps.lastIndex) "Завершить обучение" else "Далее",
                enabled = true,
                onClick = { controller.next() },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        // Шевроны-подсказки у краёв: показывают, что половины экрана нажимаемые.
        // Это не кнопки, а ориентир — тап принимает вся половина целиком.
        if (overlaySize.height > 0) {
            val centerBiasY = (((freeTop + freeBottom) / 2f) / overlaySize.height * 2f - 1f)
                .coerceIn(-1f, 1f)
            if (controller.canGoBack) {
                EdgeChevron(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    modifier = Modifier
                        .align(BiasAlignment(horizontalBias = -1f, verticalBias = centerBiasY))
                        .padding(start = 12.dp)
                        .graphicsLayer { alpha = panelAlpha.value }
                )
            }
            EdgeChevron(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                modifier = Modifier
                    .align(BiasAlignment(horizontalBias = 1f, verticalBias = centerBiasY))
                    .padding(end = 12.dp)
                    .graphicsLayer { alpha = panelAlpha.value }
            )
        }

        // Панель подсказки встаёт в свободную прорезь: сверху или снизу.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = if (dockAtTop) Alignment.TopCenter else Alignment.BottomCenter
        ) {
            CoachMarkPanel(
                step = step,
                stepIndex = stepIndex,
                stepCount = steps.size,
                canGoBack = controller.canGoBack,
                interactive = controller.isRevealed,
                onSkip = { controller.finish() },
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = panelAlpha.value }
                    .onSizeChanged { size -> panelSize = size }
            )
        }
    }
}

/**
 * Нажимаемая половина экрана: нажимается вся площадь, но для скринридера это
 * кнопка с подписью. Ripple отключён — он заливал бы пол-экрана на каждый шаг.
 */
@Composable
private fun TapZone(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!enabled) {
        Box(modifier = modifier)
        return
    }
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .semantics { contentDescription = label }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    )
}

/**
 * Шеврон у края экрана. Подложка и рамка из темы, а не «белая иконка поверх
 * затемнения»: на светлой теме тёмный глиф на чёрном затемнении не читался бы.
 */
@Composable
private fun EdgeChevron(
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(colors.card)
            .border(1.dp, colors.border, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textPrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Цель достаточно далеко от прежнего положения подсветки, чтобы «переезд» к
 * ней читался как перевод фокуса, а не как дрожание.
 */
private fun isFarApart(current: Rect, target: Rect): Boolean =
    (current.center - target.center).getDistance() > HOLE_MOVE_THRESHOLD_PX ||
        abs(current.width - target.width) > HOLE_MOVE_THRESHOLD_PX ||
        abs(current.height - target.height) > HOLE_MOVE_THRESHOLD_PX

/**
 * Rect → AnimationVector4D: без своего конвертера интерполировать положение и
 * размер «дырки» между шагами нечем — Compose умеет анимировать только векторы.
 */
private val RectToAnimationVector: TwoWayConverter<Rect, AnimationVector4D> =
    TwoWayConverter(
        convertToVector = { rect ->
            AnimationVector4D(rect.left, rect.top, rect.right, rect.bottom)
        },
        convertFromVector = { vector ->
            Rect(vector.v1, vector.v2, vector.v3, vector.v4)
        }
    )

/**
 * Максимальная высота «дырки» относительно экрана: больше половины — и от
 * затемнения ничего не остаётся.
 */
private const val SPOTLIGHT_MAX_HEIGHT_RATIO = 0.5f

/** Максимальная ширина «дырки» относительно экрана. */
private const val SPOTLIGHT_MAX_WIDTH_RATIO = 0.92f

/**
 * «Дырка» вокруг цели: цель плюс отступ по краям, но не выше
 * [SPOTLIGHT_MAX_HEIGHT_RATIO] экрана и не шире [SPOTLIGHT_MAX_WIDTH_RATIO].
 *
 * Большие карточки (параметры тренировки в редакторе, раскрытая группа
 * настроек) выше экрана: без ограничения затемнение исчезло бы совсем.
 * Сжимаем подсветку симметрично относительно центра цели — она остаётся там
 * же, куда обучение привело цель прокруткой, — и не выпускаем её за экран.
 */
private fun spotlightRect(target: Rect, viewport: IntSize, inset: Float): Rect {
    val inflated = Rect(
        left = target.left - inset,
        top = target.top - inset,
        right = target.right + inset,
        bottom = target.bottom + inset
    )
    if (viewport.width <= 0 || viewport.height <= 0) return inflated
    val width = min(inflated.width, viewport.width * SPOTLIGHT_MAX_WIDTH_RATIO)
    val height = min(inflated.height, viewport.height * SPOTLIGHT_MAX_HEIGHT_RATIO)
    val center = inflated.center
    return Rect(
        left = (center.x - width / 2f)
            .coerceIn(0f, (viewport.width - width).coerceAtLeast(0f)),
        top = (center.y - height / 2f)
            .coerceIn(0f, (viewport.height - height).coerceAtLeast(0f)),
        right = (center.x + width / 2f)
            .coerceIn(width, viewport.width.toFloat()),
        bottom = (center.y + height / 2f)
            .coerceIn(height, viewport.height.toFloat())
    )
}
