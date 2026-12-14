package com.pulsetimer.ui.screen

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.util.LruCache
import android.util.Log
import android.widget.Toast
import android.widget.VideoView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsetimer.data.AppSettingsStore
import com.pulsetimer.ui.component.PulseKpiTile
import com.pulsetimer.ui.component.PulseOutlinedButton
import com.pulsetimer.ui.component.PulsePrimaryButton
import com.pulsetimer.ui.component.PulseProgressBar
import com.pulsetimer.ui.theme.AppIcons
import com.pulsetimer.ui.theme.intervalColor
import com.pulsetimer.ui.theme.intervalTone
import com.pulsetimer.ui.theme.pulseColors
import com.pulsetimer.ui.tutorial.EXECUTION_START_DELAY_MILLIS
import com.pulsetimer.ui.tutorial.LIGHT_TUTORIAL_SCRIM_ALPHA
import com.pulsetimer.ui.tutorial.TutorialController
import com.pulsetimer.ui.tutorial.TutorialScreenTargets
import com.pulsetimer.ui.tutorial.TutorialSteps
import com.pulsetimer.ui.tutorial.TutorialTargetRegistry
import com.pulsetimer.ui.tutorial.TutorialTargets
import com.pulsetimer.ui.tutorial.TutorialTrigger
import com.pulsetimer.ui.tutorial.tutorialTarget
import com.pulsetimer.ui.util.ExecutionMode
import com.pulsetimer.ui.util.formatShortTimestamp
import com.pulsetimer.ui.util.resolveExecutionMode
import com.pulsetimer.util.openSupportPage
import com.pulsetimer.viewmodel.TimerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun ExecutionScreen(
    tutorial: TutorialController,
    viewModel: TimerViewModel = viewModel(),
    templateId: Long,
    templateName: String,
    onFinish: () -> Unit,
    onOpenHistory: () -> Unit = onFinish
) {
    val context = LocalContext.current
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val settings by AppSettingsStore.settings.collectAsStateWithLifecycle()
    val sessionLogs by viewModel.sessionLogs.collectAsStateWithLifecycle()
    // Следующий интервал нужен подсказке «Далее» в центре экрана: сервис
    // отдаёт только текущий, а список читается из базы по шаблону.
    val intervals by viewModel.intervalsForTemplate(templateId)
        .collectAsStateWithLifecycle(emptyList())

    val isFinished = timerState.isFinished && timerState.templateId == templateId
    val isReady = timerState.templateId == templateId &&
            (timerState.totalIntervals > 0 || isFinished)
    var initialEntryCompleted by remember(templateId) { mutableStateOf(false) }

    LaunchedEffect(templateId, isReady, isFinished) {
        if (isFinished) {
            initialEntryCompleted = false
        } else if (isReady && !initialEntryCompleted) {
            delay(650)
            initialEntryCompleted = true
        }
    }

    // Обучение по идущей тренировке — один раз, уже после вступительной
    // анимации интервала. Затемнение здесь светлее ([LIGHT_TUTORIAL_SCRIM_ALPHA]):
    // таймер должен оставаться различимым под подсказкой.
    TutorialTrigger(
        controller = tutorial,
        steps = TutorialSteps.EXECUTION_SCREEN,
        enabled = !settings.executionTutorialCompleted &&
            settings.tutorialCompleted &&
            initialEntryCompleted &&
            !isFinished,
        prefix = TutorialTargets.PREFIX_EXECUTION,
        onCompleted = {
            AppSettingsStore.update { it.copy(executionTutorialCompleted = true) }
        },
        startDelayMillis = EXECUTION_START_DELAY_MILLIS,
        scrimAlpha = LIGHT_TUTORIAL_SCRIM_ALPHA
    )

    // Тур «нажимает» паузу за пользователя, чтобы показать остановку отсчёта.
    // Отсчёт на паузе стоит, поэтому вернуть его обучение обязано само: иначе
    // пользователь, закрывший подсказки на шаге паузы, оставил бы тренировку
    // стоять. Свою паузу пользователя обучение не трогает.
    var pausedByTutorial by remember { mutableStateOf(false) }

    /**
     * Завершение тренировки — тот же путь, что у кнопки «✕»: остановить сервис и
     * уйти с экрана отсчёта. Вынесено в лямбду, потому что на финальном шаге
     * тура это действие «нажимает» обучение: тренировку запустил сам тур, и
     * оставить её идущей нельзя, иначе пользователь остался бы в отсчёте,
     * которого не включал.
     *
     * Идемпотентность здесь обязательна: последний шаг тура и подстраховка ниже
     * могут сработать в одном кадре, а двойной `onFinish` увёл бы экран дважды.
     */
    var closingWorkout by remember(templateId) { mutableStateOf(false) }
    // Лямбда запоминается: карта действий обучения ссылается на неё, а сам
    // экран рекомпозируется раз в секунду на каждом тике отсчёта.
    // `closingWorkout` — делегированное состояние, поэтому лямбда всегда читает
    // актуальное значение, а не снимок на момент `remember`.
    val closeWorkout: () -> Unit = remember(viewModel, onFinish) {
        {
            if (!closingWorkout) {
                closingWorkout = true
                viewModel.stopTimer()
                onFinish()
            }
        }
    }

    /**
     * Тренировку открыл сквозной тур: на момент первого показа экрана обучение
     * уже шло, значит, это оно «нажало» «СТАРТ» (см. шаг «Запустим тренировку»).
     *
     * Запоминаем на старте экрана, потому что дальше это уже не восстановить:
     * подсказки по экрану отсчёта при первом заходе стартуют позже, а тур мог к
     * тому времени закончиться. Свою тренировку пользователь запускает без
     * обучения — такой отсчёт тур не трогает.
     */
    var tourWorkoutToClose by remember(templateId) { mutableStateOf(tutorial.isRunning) }

    TutorialScreenTargets(
        registry = tutorial.targets,
        // Карта запоминается: `TutorialScreenTargets` регистрирует её через
        // `SideEffect`, то есть после каждой рекомпозиции. Экран отсчёта
        // рекомпозируется на каждом тике, и без `remember` три действия
        // переписывались бы в реестр раз в секунду.
        actions = remember(viewModel, closeWorkout) {
            mapOf(
                TutorialTargets.EXECUTION_PAUSE to {
                    pausedByTutorial = !timerState.isPaused
                    if (!timerState.isPaused) viewModel.pauseTimer()
                },
                TutorialTargets.EXECUTION_RESUME to {
                    if (pausedByTutorial) {
                        pausedByTutorial = false
                        viewModel.resumeTimer()
                    }
                },
                TutorialTargets.EXECUTION_CLOSE to closeWorkout
            )
        }
    )
    LaunchedEffect(tutorial.isRunning, pausedByTutorial) {
        if (pausedByTutorial && !tutorial.isRunning) {
            pausedByTutorial = false
            viewModel.resumeTimer()
        }
    }

    // Тур запустил тренировку — он же её и закрывает, чем бы обучение ни
    // закончилось: последним шагом, «Пропустить» или системным «Назад». Иначе
    // демонстрационный отсчёт остался бы идти сам по себе, а пользователь — на
    // экране, которого не включал.
    LaunchedEffect(tourWorkoutToClose, tutorial.isRunning, isFinished) {
        if (!tourWorkoutToClose) return@LaunchedEffect
        when {
            // Тренировка доиграла сама: закрывать нечего, но обязательство снимаем
            // — иначе «Повторить» на экране результатов запустило бы отсчёт,
            // который обучение тут же остановило бы.
            isFinished -> tourWorkoutToClose = false
            // Обучение закончилось, а отсчёт всё ещё идёт — завершаем его.
            !tutorial.isRunning -> {
                tourWorkoutToClose = false
                closeWorkout()
            }
        }
    }

    // Тренировка закончилась, а подсказки остались — закрываем их, иначе они
    // висели бы поверх экрана «Поздравляем».
    LaunchedEffect(isFinished) {
        if (isFinished) tutorial.finish()
    }

    var timedOut by remember(templateId) { mutableStateOf(false) }
    LaunchedEffect(templateId, timerState.templateId, timerState.totalIntervals, timerState.isFinished) {
        timedOut = false
        delay(6_000)
        if (!isReady) timedOut = true
    }

    if (isFinished) {
        CompletionScreen(
            templateName = timerState.templateName.ifEmpty { templateName },
            log = sessionLogs.firstOrNull { log -> log.templateId == templateId },
            totalIntervals = timerState.totalIntervals,
            onRepeat = { viewModel.startTimer(templateId, templateName) },
            onHistory = onOpenHistory,
            onHome = onFinish,
            // Ссылка на поддержку показывается, пока пользователь ни разу не
            // открывал страницу CloudTips с экрана завершения: дальше она
            // остаётся только в настройках и не повторяется после тренировки.
            showSupport = !settings.supportLinkOpened,
            onSupport = {
                if (context.openSupportPage()) {
                    AppSettingsStore.update { it.copy(supportLinkOpened = true) }
                } else {
                    Toast.makeText(
                        context,
                        "Не удалось открыть ссылку. Проверьте, что на устройстве есть браузер.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
        return
    }

    if (!isReady) {
        if (timedOut) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.pulseColors.screenBackground)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Не удалось загрузить тренировку",
                        color = MaterialTheme.pulseColors.textPrimary,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Возможно, в тренировке нет интервалов или произошла ошибка.",
                        color = MaterialTheme.pulseColors.textSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    PulseOutlinedButton(
                        text = "Вернуться на главный",
                        onClick = onFinish,
                        height = 56.dp
                    )
                }
            }
            return
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.pulseColors.screenBackground),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp
            )
        }
        return
    }

    // Статус-бар рисует тема (edge-to-edge): здесь его не перекрашиваем.
    // Цвет фазы раньше уходил в `window.statusBarColor`, но на Android 15+
    // это deprecated-API, а контраст иконок переключает `PulseTimerTheme`.
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 56.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(swipeThresholdPx) {
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        totalDrag += dragAmount
                    },
                    onDragEnd = {
                        when {
                            totalDrag < -swipeThresholdPx -> viewModel.skipInterval()
                            totalDrag > swipeThresholdPx -> viewModel.previousInterval()
                        }
                    }
                )
            }
    ) {
        // Фон фазы рисует сам экран фазы: ровный `screenBackground` плюс
        // тинт семейства, если включены анимированные фоны.
        AnimatedContent(
            targetState = PhaseKey(
                index = timerState.currentIntervalIndex,
                name = timerState.currentIntervalName,
                colorHex = timerState.currentIntervalColor,
                backgroundType = timerState.backgroundType,
                backgroundValue = timerState.backgroundValue
            ),
            transitionSpec = {
                val forward = targetState.index >= initialState.index
                val direction = if (forward) 1 else -1
                phaseTransition(settings.intervalAnimation, direction)
            },
            modifier = Modifier.fillMaxSize(),
            label = "phase_transition"
        ) { phase ->
            PhaseFullScreen(
                phase = phase,
                templateName = timerState.templateName.ifEmpty { templateName },
                timeRemaining = timerState.timeRemainingSeconds,
                totalIntervals = timerState.totalIntervals,
                isPaused = timerState.isPaused,
                nextIntervalName = intervals.getOrNull(timerState.currentIntervalIndex + 1)?.name,
                animatedBackgrounds = settings.animatedBackgrounds,
                animateInitialEntry = !initialEntryCompleted && phase.index == 0,
                tutorialTargets = tutorial.targets,
                onClose = closeWorkout,
                onPauseToggle = {
                    if (timerState.isPaused) viewModel.resumeTimer() else viewModel.pauseTimer()
                },
                onSkip = { viewModel.skipInterval() },
                onPrevious = { viewModel.previousInterval() }
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun CompletionScreen(
    templateName: String,
    log: com.pulsetimer.data.entity.SessionLogEntity?,
    totalIntervals: Int,
    onRepeat: () -> Unit,
    onHistory: () -> Unit,
    onHome: () -> Unit,
    showSupport: Boolean,
    onSupport: () -> Unit
) {
    val colors = MaterialTheme.pulseColors
    val accent = colors.mint
    val transition = rememberInfiniteTransition(label = "completion_pulse")
    val ringScale by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "completion_ring_scale"
    )
    val ringAlpha by transition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "completion_ring_alpha"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        // На низком экране и при крупном шрифте итоги выше окна: прокручиваем
        // экран, иначе кнопки «Повторить» и «История» обрезаются.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(colors.mintContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = colors.mint,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = templateName.ifBlank { "Тренировка" },
                color = colors.textPrimary,
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = log?.let { entry -> formatShortTimestamp(entry.startedAt) }
                    ?: "Тренировка окончена",
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = formatTime(log?.totalDurationSeconds ?: 0),
                color = colors.textPrimary,
                style = MaterialTheme.typography.displayMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PulseKpiTile(
                    value = "${log?.completedIntervals ?: 0} из " +
                        "${log?.totalIntervals ?: totalIntervals}",
                    label = "Интервалов",
                    container = colors.inset,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                PulseKpiTile(
                    value = formatTime(log?.plannedDurationSeconds ?: 0),
                    label = "План",
                    container = colors.inset,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
            Spacer(Modifier.height(24.dp))
            PulsePrimaryButton(
                text = "Повторить тренировку",
                onClick = onRepeat,
                modifier = Modifier.fillMaxWidth(),
                height = 56.dp
            )
            Spacer(Modifier.height(12.dp))
            PulseOutlinedButton(
                text = "История",
                onClick = onHistory,
                modifier = Modifier.fillMaxWidth(),
                height = 56.dp
            )
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onHome) {
                Text(
                    text = "Вернуться на главный экран",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            if (showSupport) {
                TextButton(onClick = onSupport) {
                    Text(
                        text = "Поддержать разработчика",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

private data class PhaseKey(
    val index: Int,
    val name: String,
    val colorHex: String,
    val backgroundType: String,
    val backgroundValue: String
)

private fun phaseTransition(animation: String, direction: Int): ContentTransform {
    val slideSpec = tween<IntOffset>(
        durationMillis = 380,
        easing = FastOutSlowInEasing
    )
    val fadeSpec = tween<Float>(
        durationMillis = 300,
        easing = FastOutSlowInEasing
    )
    return when (animation) {
        "FADE" -> fadeIn(fadeSpec) togetherWith fadeOut(fadeSpec)
        "ZOOM" -> (
                fadeIn(fadeSpec) + scaleIn(tween(420), initialScale = 0.86f)
                ) togetherWith (
                fadeOut(fadeSpec) + scaleOut(tween(420), targetScale = 1.14f)
                )
        "GLIDE" -> (
                slideInVertically(slideSpec, initialOffsetY = { h -> h * direction }) + fadeIn(fadeSpec)
                ) togetherWith (
                slideOutVertically(slideSpec, targetOffsetY = { h -> -h * direction }) + fadeOut(fadeSpec)
                )
        "DEPTH" -> (
                slideInHorizontally(slideSpec, initialOffsetX = { w -> w * direction / 3 }) +
                        fadeIn(fadeSpec) +
                        scaleIn(tween(420, easing = FastOutSlowInEasing), initialScale = 0.78f)
                ) togetherWith (
                slideOutHorizontally(slideSpec, targetOffsetX = { w -> -w * direction / 3 }) +
                        fadeOut(fadeSpec) +
                        scaleOut(tween(420, easing = FastOutSlowInEasing), targetScale = 1.12f)
                )
        "SPRING_UP" -> {
            val spec: FiniteAnimationSpec<IntOffset> = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
            slideInVertically(spec, initialOffsetY = { h -> h * direction }) togetherWith
                    slideOutVertically(spec, targetOffsetY = { h -> -h * direction })
        }
        "BOUNCE" -> {
            val spec: FiniteAnimationSpec<IntOffset> = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
            slideInHorizontally(spec, initialOffsetX = { w -> w * direction }) togetherWith
                    slideOutHorizontally(spec, targetOffsetX = { w -> -w * direction })
        }
        else -> (
                slideInHorizontally(slideSpec, initialOffsetX = { w -> w * direction }) +
                        scaleIn(tween(380, easing = FastOutSlowInEasing), initialScale = 0.94f)
                ) togetherWith (
                slideOutHorizontally(slideSpec, targetOffsetX = { w -> -w * direction }) +
                        scaleOut(tween(380, easing = FastOutSlowInEasing), targetScale = 0.94f)
                )
    }
}

@Composable
private fun PhaseFullScreen(
    phase: PhaseKey,
    templateName: String,
    timeRemaining: Int,
    totalIntervals: Int,
    isPaused: Boolean,
    nextIntervalName: String?,
    animatedBackgrounds: Boolean,
    animateInitialEntry: Boolean,
    tutorialTargets: TutorialTargetRegistry,
    onClose: () -> Unit,
    onPauseToggle: () -> Unit,
    onSkip: () -> Unit,
    onPrevious: () -> Unit
) {
    // Цвет фазы — семейство интервала из палитры, а не разбор строки:
    // тинты и акценты фаз уже нормализованы в `Theme.kt`.
    val phaseColor = MaterialTheme.pulseColors.intervalColor(phase.colorHex)

    val entryProgress = remember(phase.index) {
        Animatable(if (animateInitialEntry) 0f else 1f)
    }
    LaunchedEffect(entryProgress, animateInitialEntry) {
        if (animateInitialEntry) {
            entryProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 520,
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    val density = LocalDensity.current
    val canGoPrevious = phase.index > 0

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        when {
            animatedBackgrounds && phase.backgroundType == "VIDEO" && phase.backgroundValue.isNotBlank() ->
                VideoPhaseBackground(
                    uri = phase.backgroundValue,
                    isPaused = isPaused,
                    fallbackColor = phaseColor
                )
            phase.backgroundType == "CUSTOM_IMAGE" && phase.backgroundValue.isNotBlank() ->
                PhaseImageBackground(uri = phase.backgroundValue, fallbackColor = phaseColor)
            animatedBackgrounds -> AnimatedPhaseBackground(color = phaseColor)
            else -> StaticPhaseBackground(color = phaseColor)
        }

        // Низкое окно, узкий экран или крупный системный шрифт: таймер 96 sp и
        // кнопки 72 dp перестают помещаться. Переключаемся на соседние роли
        // типографики и жмём отступы — новых размеров не вводим.
        val compact = resolveExecutionMode(
            widthDp = maxWidth.value,
            heightDp = maxHeight.value,
            fontScale = LocalDensity.current.fontScale
        ) == ExecutionMode.COMPACT

        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = entryProgress.value
                    alpha = progress
                    scaleX = 0.96f + 0.04f * progress
                    scaleY = 0.96f + 0.04f * progress
                    translationY = with(density) { (1f - progress) * 24.dp.toPx() }
                }
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(
                    horizontal = if (compact) 16.dp else 24.dp,
                    vertical = if (compact) 8.dp else 16.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.pulseColors.inset)
                        .clickable(role = Role.Button, onClick = onClose)
                        .tutorialTarget(
                            tutorialTargets,
                            TutorialTargets.EXECUTION_CLOSE
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Закрыть",
                        tint = MaterialTheme.pulseColors.textSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = templateName,
                    color = MaterialTheme.pulseColors.textPrimary,
                    style = MaterialTheme.typography.titleSmall
                )
                Box(modifier = Modifier.size(48.dp))
            }

            Column(
                modifier = Modifier.tutorialTarget(
                    tutorialTargets,
                    TutorialTargets.EXECUTION_TIMER
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
            ) {
                val tone = MaterialTheme.pulseColors.intervalTone(phase.colorHex)
                Text(
                    text = phase.name,
                    color = tone.content,
                    style = if (compact) {
                        MaterialTheme.typography.headlineMedium
                    } else {
                        MaterialTheme.typography.headlineLarge
                    },
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Интервал ${phase.index + 1} из $totalIntervals",
                    color = MaterialTheme.pulseColors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = formatTime(timeRemaining),
                    color = MaterialTheme.pulseColors.textPrimary,
                    style = if (compact) {
                        MaterialTheme.typography.displayMedium
                    } else {
                        MaterialTheme.typography.displayLarge
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 1
                )
                PulseProgressBar(
                    progress = if (totalIntervals > 0) {
                        (phase.index + 1f) / totalIntervals
                    } else {
                        0f
                    },
                    color = tone.content
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = nextIntervalName ?: "Последний интервал",
                        color = MaterialTheme.pulseColors.textPrimary,
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (nextIntervalName != null) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.pulseColors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .tutorialTarget(
                        tutorialTargets,
                        TutorialTargets.EXECUTION_CONTROLS
                    ),
                // Макет «Тренировка идёт v2»: группа кнопок по центру с зазором
                // 16 dp, а не растянута по всей ширине — на широком окне кнопки
                // не разъезжаются к краям.
                horizontalArrangement = Arrangement.spacedBy(
                    16.dp,
                    Alignment.CenterHorizontally
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IntervalNavButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Предыдущий интервал",
                    enabled = canGoPrevious,
                    size = if (compact) 48.dp else 56.dp,
                    onClick = onPrevious
                )

                Box(
                    modifier = Modifier
                        .size(if (compact) 64.dp else 72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        // Одна кнопка — две цели обучения: на паузе обучение «нажимает»
                        // её, чтобы показать остановку отсчёта, а следующим шагом —
                        // чтобы вернуть отсчёт.
                        .tutorialTarget(tutorialTargets, TutorialTargets.EXECUTION_PAUSE)
                        .tutorialTarget(tutorialTargets, TutorialTargets.EXECUTION_RESUME)
                        .clickable(
                            role = Role.Button,
                            onClick = onPauseToggle
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Default.PlayArrow else AppIcons.Pause,
                        contentDescription = if (isPaused) "Продолжить" else "Пауза",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(if (compact) 28.dp else 32.dp)
                    )
                }

                IntervalNavButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Пропустить интервал",
                    size = if (compact) 48.dp else 56.dp,
                    onClick = onSkip
                )
            }

            Text(
                text = "Свайп влево или вправо — перелистывание",
                color = MaterialTheme.pulseColors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.tutorialTarget(
                    tutorialTargets,
                    TutorialTargets.EXECUTION_SWIPE
                )
            )
        }
    }
}

/**
 * Боковая кнопка управления интервалом: круг 56 dp (48 dp в компактном
 * режиме) на подложке `inset` с шевроном 24 dp.
 *
 * «Назад» и «Пропустить» рисуются одним семейством шевронов
 * (`KeyboardArrowLeft` / `KeyboardArrowRight`), поэтому читаются как
 * симметричная пара перелистывания, как в макете «Тренировка идёт v2».
 * Недоступная кнопка (на первом интервале) остаётся на месте и не меняет
 * размер, но глиф переходит на вторичный текст — состояние видно и без
 * нажатия.
 */
@Composable
private fun IntervalNavButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.pulseColors
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.inset)
            .clickable(
                role = Role.Button,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) colors.textPrimary else colors.textSecondary,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun PhaseImageBackground(uri: String, fallbackColor: Color) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) {
            decodeSampledBitmap(context, uri)
        }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
        )
    } else {
        StaticPhaseBackground(fallbackColor)
    }
}

private fun decodeSampledBitmap(
    context: android.content.Context,
    uri: String,
    reqSize: Int = 1080
): Bitmap? {
    val cacheKey = "$uri@$reqSize"
    phaseBitmapCache.get(cacheKey)?.let { return it }

    return try {
        val parsedUri = uri.toUri()
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(parsedUri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        val sample = calculateBitmapSampleSize(opts.outWidth, opts.outHeight, reqSize)
        val opts2 = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = context.contentResolver.openInputStream(parsedUri)?.use {
            BitmapFactory.decodeStream(it, null, opts2)
        }
        bitmap?.let { decoded -> phaseBitmapCache.put(cacheKey, decoded) ?: decoded }
    } catch (e: Exception) {
        Log.e("ExecutionScreen", "Unable to decode background", e)
        null
    }
}

private val phaseBitmapCache = object : LruCache<String, Bitmap>(
    (Runtime.getRuntime().maxMemory() / 1024L / 8L)
        .coerceAtMost(Int.MAX_VALUE.toLong())
        .toInt()
) {
    override fun sizeOf(key: String, bitmap: Bitmap): Int =
        (bitmap.allocationByteCount / 1024).coerceAtLeast(1)
}

internal fun calculateBitmapSampleSize(width: Int, height: Int, requestedSize: Int): Int {
    if (width <= 0 || height <= 0 || requestedSize <= 0) return 1

    var sample = 1
    while (maxOf(width, height) / sample > requestedSize) {
        sample *= 2
    }
    return sample
}

@Composable
private fun VideoPhaseBackground(uri: String, isPaused: Boolean, fallbackColor: Color) {
    val context = LocalContext.current
    val videoView = remember(context) { VideoView(context) }
    var prepared by remember(videoView, uri) { mutableStateOf(false) }
    var failed by remember(videoView, uri) { mutableStateOf(false) }

    DisposableEffect(videoView) {
        onDispose { videoView.stopPlayback() }
    }
    LaunchedEffect(videoView, uri) {
        prepared = false
        failed = false
        videoView.setOnPreparedListener { player: MediaPlayer ->
            player.isLooping = true
            player.setVolume(0f, 0f)
            prepared = true
        }
        videoView.setOnErrorListener { _, what, extra ->
            Log.e("ExecutionScreen", "Video error ($what, $extra)")
            failed = true
            true
        }
        videoView.setVideoURI(uri.toUri())
    }
    LaunchedEffect(prepared, isPaused) {
        if (prepared) {
            if (isPaused) videoView.pause() else videoView.start()
        }
    }

    if (failed) {
        StaticPhaseBackground(fallbackColor)
    } else {
        AndroidView(factory = { videoView }, modifier = Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
        )
    }
}

@Composable
private fun StaticPhaseBackground(color: Color) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.pulseColors.screenBackground))
}

/**
 * Анимированный фон — не градиент, а медленная пульсация тинта фазы поверх
 * `screenBackground`: на OLED тени и свечение не видны, а градиент запрещён
 * дизайн-системой. Включение галочки «Анимированные фоны» добавляет мягкий
 * оттенок фазы, выключение — ровный фон.
 */
@Composable
private fun AnimatedPhaseBackground(color: Color) {
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.pulseColors.screenBackground)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(color.copy(alpha = 0.12f))
        )
    }
}

/**
 * `MM:SS` для таймеров.
 *
 * Без `String.format`: функция вызывается на каждом тике отсчёта для текста
 * 96 sp, а форматирование через форматтер и локаль заметно дороже ручной
 * сборки и создаёт лишние объекты в самом горячем кадре экрана тренировки.
 */
fun formatTime(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val minutes = safe / 60
    val rest = safe % 60
    return buildString(5) {
        if (minutes < 10) append('0')
        append(minutes)
        append(':')
        if (rest < 10) append('0')
        append(rest)
    }
}