package com.pulsetimer.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pulsetimer.data.AppSettingsStore
import com.pulsetimer.data.entity.IntervalEntity
import com.pulsetimer.data.entity.TemplateEntity
import com.pulsetimer.service.TimerService
import com.pulsetimer.ui.component.IntervalSettingsSheet
import com.pulsetimer.ui.component.WorkoutSettingsSheet
import com.pulsetimer.ui.theme.intervalColor
import com.pulsetimer.ui.theme.pulseColors
import com.pulsetimer.ui.tutorial.STEP_START_DELAY_MILLIS
import com.pulsetimer.ui.tutorial.TutorialController
import com.pulsetimer.ui.tutorial.TutorialScrollPlan
import com.pulsetimer.ui.tutorial.TutorialScreenTargets
import com.pulsetimer.ui.tutorial.TutorialSteps
import com.pulsetimer.ui.tutorial.TutorialTargetRegistry
import com.pulsetimer.ui.tutorial.TutorialTargets
import com.pulsetimer.ui.tutorial.TutorialTrigger
import com.pulsetimer.ui.tutorial.markTourCompleted
import com.pulsetimer.ui.tutorial.tutorialTarget
import com.pulsetimer.viewmodel.TimerViewModel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch


/** Высота карточки тренировки в эталоне; на низких экранах она ужимается. */
private val WORKOUT_CARD_MAX_HEIGHT = 480.dp
private val WORKOUT_CARD_TOP_PADDING = 32.dp
private val WORKOUT_CARD_RADIUS = 18.dp
private val INTERVAL_LIST_RADIUS = 10.dp
private val INTERVAL_ROW_HEIGHT = 28.dp
private val INTERVAL_ROW_SPACING = 8.dp
private val INTERVAL_LIST_PADDING = 10.dp
private val INTERVAL_EDIT_BUTTON_SIZE = 34.dp

@Composable
fun MainScreen(
    tutorial: TutorialController,
    viewModel: TimerViewModel = viewModel(),
    onStartClick: (Long, String) -> Unit,
    onEditClick: (Long) -> Unit,
    onSettingsClick: () -> Unit
) {
    val settings by AppSettingsStore.settings.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val templatesLoaded by viewModel.templatesLoaded.collectAsStateWithLifecycle()

    // Набор шагов зависит от того, есть ли тренировки: без них показывать
    // редактор и запуск нечего. Список приходит из базы асинхронно, поэтому
    // обучение стартует только после первого снимка (см. templatesLoaded).
    val hasWorkouts = templates.isNotEmpty()
    val steps = remember(hasWorkouts) {
        TutorialSteps.guidedTour(hasWorkouts = hasWorkouts)
    }

    TutorialTrigger(
        controller = tutorial,
        steps = steps,
        enabled = templatesLoaded && (
            settings.tutorialRequested ||
                (!settings.tutorialCompleted && settings.onboardingCompleted)
            ),
        prefix = TutorialTargets.PREFIX_MAIN,
        onCompleted = {
            AppSettingsStore.update { current -> current.markTourCompleted(steps) }
        },
        startDelayMillis = if (settings.tutorialRequested) 0L else STEP_START_DELAY_MILLIS
    )

    MainScreenScaffold(
        viewModel = viewModel,
        tutorialTargets = tutorial.targets,
        onStartClick = onStartClick,
        onEditClick = onEditClick,
        onSettingsClick = onSettingsClick
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun MainScreenScaffold(
    viewModel: TimerViewModel,
    tutorialTargets: TutorialTargetRegistry,
    onStartClick: (Long, String) -> Unit,
    onEditClick: (Long) -> Unit,
    onSettingsClick: () -> Unit
) {
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(pageCount = { templates.size })
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var deletingId by remember { mutableStateOf<Long?>(null) }

    // id карточки, для которой УЖЕ завершён скролл и можно запускать
    // анимацию появления. Пока null — карточки, добавленные «только что»,
    // остаются невидимыми (см. инициализацию Animatable ниже).
    var readyToAnimateId by remember { mutableStateOf<Long?>(null) }

    // Модальные окна: настройки выбранной тренировки, настройки интервала
    // и подтверждение удаления. Все три живут на экране, а не в навигации:
    // так главный экран остаётся виден за затемнением, а обучение подсвечивает
    // элементы в том же окне.
    var workoutSettingsTemplate by remember { mutableStateOf<TemplateEntity?>(null) }
    var editingInterval by remember { mutableStateOf<IntervalEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<TemplateEntity?>(null) }

    val currentTemplate = templates.getOrNull(pagerState.currentPage)

    val hasActiveWorkout =
        (timerState.isRunning || timerState.isPaused) &&
                !timerState.isFinished &&
                timerState.templateId > 0L

    /**
     * Запуск тренировки, которая открыта в пейджере. Обучение «нажимает» ту же
     * кнопку за пользователя, поэтому и код здесь один: проверка интервалов,
     * выбор шаблона, старт сервиса и переход на экран отсчёта.
     */
    val startTemplate: (TemplateEntity) -> Unit = { template ->
        scope.launch {
            if (!viewModel.hasIntervals(template.id)) {
                val result = snackbarHostState.showSnackbar(
                    message = "В тренировке «${template.name}» нет интервалов",
                    actionLabel = "Редактировать",
                    withDismissAction = true,
                    duration = SnackbarDuration.Long
                )
                if (result == SnackbarResult.ActionPerformed) {
                    onEditClick(template.id)
                }
                return@launch
            }
            viewModel.selectTemplate(template.id)
            viewModel.startTimer(template.id, template.name)
            onStartClick(template.id, template.name)
        }
    }

    // Обучение ведёт пользователя через те же элементы, что и он сам: перед
    // показом шага пейджер листается к первой карточке, а «Далее» на шагах-
    // переходах открывает редактор, настройки или запускает тренировку.
    val firstCardPlan = remember(pagerState) {
        TutorialScrollPlan(
            prepare = {
                if (pagerState.pageCount > 0) {
                    pagerState.animateScrollToPage(
                        page = 0,
                        animationSpec = tween(durationMillis = 240)
                    )
                }
            }
        )
    }
    TutorialScreenTargets(
        registry = tutorialTargets,
        plans = mapOf(
            TutorialTargets.CARD to firstCardPlan,
            TutorialTargets.CARD_ACTIONS to firstCardPlan,
            TutorialTargets.CARD_EDIT to firstCardPlan,
            TutorialTargets.CARD_WORKOUT_SETTINGS to firstCardPlan,
            TutorialTargets.START to firstCardPlan
        ),
        actions = mapOf(
            TutorialTargets.SETTINGS_ICON to onSettingsClick,
            TutorialTargets.CARD_EDIT to {
                templates.firstOrNull()?.let { template -> onEditClick(template.id) }
            },
            TutorialTargets.START to {
                currentTemplate?.let(startTemplate)
            }
        )
    )

    LaunchedEffect(templates.size) {
        if (templates.isNotEmpty() && pagerState.currentPage >= templates.size) {
            pagerState.animateScrollToPage(templates.size - 1)
        }
    }

    // Последовательная оркестрация: дождаться появления шаблона
    // в СКОМПОНОВАННОМ списке → дать pager-у measure/layout, чтобы
    // его внутренний currentPage отразил сохранение визуальной позиции
    // по key → плавно пролистать → только затем разрешить карточке
    // проиграть анимацию появления.
    LaunchedEffect(Unit) {
        viewModel.recentlyAddedTemplateId
            .filterNotNull()
            .collect { newId ->
                val index = snapshotFlow { templates.indexOfFirst { it.id == newId } }
                    .filter { it >= 0 }
                    .first()
                delay(50L)
                pagerState.animateScrollToPage(index)
                readyToAnimateId = newId
            }
    }


    Scaffold(
        containerColor = MaterialTheme.pulseColors.screenBackground,
        topBar = {
            MainTopBar(
                onSettingsClick = onSettingsClick,
                tutorialTargets = tutorialTargets
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (hasActiveWorkout) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                ActiveWorkoutCard(
                    state = timerState,
                    onResume = {
                        onStartClick(timerState.templateId, timerState.templateName)
                    },
                    onStop = { viewModel.stopTimer() }
                )
            }
            return@Scaffold
        }

        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // На низких экранах карточка ужимается, чтобы нижний ряд
                // «СТАРТ» и «+» оставался видимым без прокрутки.
                val cardHeight = minOf(
                    WORKOUT_CARD_MAX_HEIGHT,
                    (maxHeight - WORKOUT_CARD_TOP_PADDING).coerceAtLeast(240.dp)
                )
                if (templates.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Нет тренировок.\nНажмите +, чтобы создать.",
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 32.dp),
                        pageSpacing = 16.dp,
                        // Ключ по id сохраняет визуальную позицию существующих
                        // страниц при вставке/удалении элементов списка.
                        key = { page -> templates.getOrNull(page)?.id ?: page }
                    ) { page ->
                        val template = templates.getOrNull(page) ?: return@HorizontalPager
                        val pageIntervals by remember(template.id) {
                            viewModel.intervalsForTemplate(template.id)
                        }.collectAsStateWithLifecycle(emptyList())

                        val isDeleting = deletingId == template.id
                        val deleteScale by animateFloatAsState(
                            targetValue = if (isDeleting) 0.7f else 1f,
                            animationSpec = tween(durationMillis = 300),
                            label = "template_delete_scale_${template.id}"
                        )
                        val deleteAlpha by animateFloatAsState(
                            targetValue = if (isDeleting) 0f else 1f,
                            animationSpec = tween(durationMillis = 300),
                            label = "template_delete_alpha_${template.id}"
                        )

                        // Флаг «только что добавленная» фиксируем на момент первой
                        // композиции карточки: если бы читали значение flow-а на
                        // каждой рекомпозиции, сброс флага после анимации заставил
                        // бы карточку переинициализировать Animatable и «мигнуть».
                        val isNewlyAdded = remember(template.id) {
                            viewModel.recentlyAddedTemplateId.value == template.id
                        }
                        val entryScale = remember(template.id) {
                            Animatable(if (isNewlyAdded) 0.85f else 1f)
                        }
                        val entryAlpha = remember(template.id) {
                            Animatable(if (isNewlyAdded) 0f else 1f)
                        }

                        LaunchedEffect(template.id) {
                            if (!isNewlyAdded) return@LaunchedEffect
                            snapshotFlow { readyToAnimateId }
                                .first { it == template.id }
                            coroutineScope {
                                launch {
                                    entryScale.animateTo(
                                        targetValue = 1f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                                launch {
                                    entryAlpha.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(durationMillis = 320)
                                    )
                                }
                            }
                            viewModel.clearRecentlyAddedTemplate(template.id)
                        }


                        // Цели обучения ставим только на первую карточку: у остальных
                        // страниц координаты перетирали бы подсветку друг друга,
                        // а обучение всё равно листает пейджер к первой.
                        val isTutorialCard = page == 0
                        val cardTarget = if (isTutorialCard) {
                            Modifier.tutorialTarget(tutorialTargets, TutorialTargets.CARD)
                        } else {
                            Modifier
                        }
                        val actionsTarget = if (isTutorialCard) {
                            Modifier.tutorialTarget(
                                tutorialTargets,
                                TutorialTargets.CARD_ACTIONS
                            )
                        } else {
                            Modifier
                        }
                        // Кнопка ☰: обучение «нажимает» её, чтобы открыть редактор.
                        val editTarget = if (isTutorialCard) {
                            Modifier.tutorialTarget(tutorialTargets, TutorialTargets.CARD_EDIT)
                        } else {
                            Modifier
                        }
                        val workoutSettingsTarget = if (isTutorialCard) {
                            Modifier.tutorialTarget(
                                tutorialTargets,
                                TutorialTargets.CARD_WORKOUT_SETTINGS
                            )
                        } else {
                            Modifier
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = WORKOUT_CARD_TOP_PADDING),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            WorkoutCard(
                                template = template,
                                intervals = pageIntervals,
                                height = cardHeight,
                                onIntervalClick = { interval -> editingInterval = interval },
                                onOpenEditor = { onEditClick(template.id) },
                                onWorkoutSettings = { workoutSettingsTemplate = template },
                                onDelete = { pendingDelete = template },
                                modifier = Modifier
                                    .then(cardTarget)
                                    .graphicsLayer {
                                        val combinedScale = deleteScale * entryScale.value
                                        scaleX = combinedScale
                                        scaleY = combinedScale
                                        this.alpha = deleteAlpha * entryAlpha.value
                                    },
                                actionsModifier = actionsTarget,
                                editModifier = editTarget,
                                workoutSettingsModifier = workoutSettingsTarget
                            )
                        }
                    }

                    PagerArrow(
                        direction = -1,
                        enabled = pagerState.currentPage > 0,
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(y = WORKOUT_CARD_TOP_PADDING + cardHeight / 2f - 24.dp)
                    )
                    PagerArrow(
                        direction = 1,
                        enabled = pagerState.currentPage < templates.lastIndex,
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(y = WORKOUT_CARD_TOP_PADDING + cardHeight / 2f - 24.dp)
                    )
                }
            }

            BottomBar(
                startEnabled = currentTemplate != null,
                onStart = { currentTemplate?.let(startTemplate) },
                onAdd = {
                    viewModel.addTemplate("Новая тренировка", "Добавьте описание")
                },
                startModifier = Modifier.tutorialTarget(
                    tutorialTargets,
                    TutorialTargets.START
                ),
                addModifier = Modifier.tutorialTarget(
                    tutorialTargets,
                    TutorialTargets.ADD_TEMPLATE
                )
            )
        }
    }


    workoutSettingsTemplate?.let { template ->
        val index = templates.indexOfFirst { it.id == template.id }
        WorkoutSettingsSheet(
            template = template,
            canMoveUp = index > 0,
            canMoveDown = index >= 0 && index < templates.lastIndex,
            onMoveUp = { viewModel.moveTemplate(template.id, -1) },
            onMoveDown = { viewModel.moveTemplate(template.id, +1) },
            onSave = { updated ->
                viewModel.updateTemplate(updated)
                workoutSettingsTemplate = null
            },
            onDismiss = { workoutSettingsTemplate = null }
        )
    }

    editingInterval?.let { interval ->
        IntervalSettingsSheet(
            interval = interval,
            onSave = { updated ->
                viewModel.updateInterval(updated)
                editingInterval = null
            },
            onDismiss = { editingInterval = null }
        )
    }

    pendingDelete?.let { template ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Удалить тренировку?") },
            text = {
                Text(
                    "Тренировка «${template.name}» и её интервалы будут удалены. " +
                        "Записи в истории тренировок сохранятся."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        if (deletingId != null) return@TextButton
                        deletingId = template.id
                        scope.launch {
                            delay(300)
                            viewModel.deleteTemplate(template)
                            deletingId = null
                        }
                    }
                ) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Отмена") }
            }
        )
    }
}

/** Верхняя панель: логотип слева, шестерёнка справа, без заголовка. */
@Composable
private fun MainTopBar(
    onSettingsClick: () -> Unit,
    tutorialTargets: TutorialTargetRegistry
) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 32.dp, end = 24.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PulseTimerLogo()
        Spacer(Modifier.weight(1f))
        IconButton(
            onClick = onSettingsClick,
            modifier = Modifier.tutorialTarget(
                tutorialTargets,
                TutorialTargets.SETTINGS_ICON
            )
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Настройки",
                tint = colors.gear
            )
        }
    }
}


/**
 * Нижний ряд главного экрана: «СТАРТ» и «+».
 *
 * «+» доступен всегда — и когда тренировок ещё нет, иначе создать первую
 * было бы нечем. «СТАРТ» без выбранной карточки неактивен.
 */
@Composable
private fun BottomBar(
    startEnabled: Boolean,
    onStart: () -> Unit,
    onAdd: () -> Unit,
    startModifier: Modifier = Modifier,
    addModifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp)
            .padding(top = 8.dp, bottom = 24.dp)
            .height(64.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onStart,
            enabled = startEnabled,
            modifier = startModifier.weight(1f).fillMaxHeight(),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                disabledContainerColor = colors.accent.copy(alpha = 0.4f),
                disabledContentColor = colors.onAccent.copy(alpha = 0.5f)
            ),
            contentPadding = PaddingValues(0.dp)
        ) {
            Text(
                text = "СТАРТ",
                style = MaterialTheme.typography.headlineSmall.copy(
                    brush = if (startEnabled) {
                        Brush.linearGradient(
                            listOf(
                                colors.startTextStart,
                                colors.startTextMiddle,
                                colors.startTextEnd
                            )
                        )
                    } else {
                        null
                    },
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic
                )
            )
        }
        FloatingActionButton(
            onClick = onAdd,
            modifier = addModifier.size(64.dp),
            shape = CircleShape,
            containerColor = colors.accent,
            contentColor = colors.intervalPurple
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Добавить тренировку",
                modifier = Modifier.size(24.dp)
            )
        }
    }
}


/**
 * Карточка тренировки по эталону: значок, название, описание, лента
 * интервалов и две кнопки внизу — настройки тренировки и удаление.
 *
 * Высота фиксирована (в пределах экрана): карточки разных тренировок не
 * «прыгают» при перелистывании, а длинная лента интервалов прокручивается
 * внутри своего контейнера.
 */
@Composable
private fun WorkoutCard(
    template: TemplateEntity,
    intervals: List<IntervalEntity>,
    height: Dp,
    onIntervalClick: (IntervalEntity) -> Unit,
    onOpenEditor: () -> Unit,
    onWorkoutSettings: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    actionsModifier: Modifier = Modifier,
    editModifier: Modifier = Modifier,
    workoutSettingsModifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(WORKOUT_CARD_RADIUS))
            .background(colors.workoutCard)
            .padding(top = 32.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        WorkoutIcon(template)
        Spacer(Modifier.height(16.dp))
        Text(
            text = template.name.ifBlank { "Без названия" },
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = template.description.ifBlank { "Без описания" },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(8.dp))
        IntervalList(
            intervals = intervals,
            onIntervalClick = onIntervalClick,
            onOpenEditor = onOpenEditor,
            editModifier = editModifier,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .then(actionsModifier),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onWorkoutSettings,
                modifier = workoutSettingsModifier
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Настройки тренировки",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Удалить тренировку",
                    tint = colors.trash
                )
            }
        }
    }
}

/**
 * Значок тренировки: эмодзи в жёлтом скруглённом квадрате, как в эталоне.
 * Если эмодзи почему-то пуст, показываем иконку изображения.
 */
@Composable
private fun WorkoutIcon(template: TemplateEntity) {
    val colors = MaterialTheme.pulseColors
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(
                width = 3.dp,
                color = colors.intervalYellow,
                shape = RoundedCornerShape(10.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (template.iconEmoji.isBlank()) {
            Icon(
                imageVector = Icons.Outlined.Image,
                contentDescription = null,
                tint = colors.intervalYellow,
                modifier = Modifier.size(28.dp)
            )
        } else {
            Text(
                text = template.iconEmoji,
                style = MaterialTheme.typography.headlineSmall
            )
        }
    }
}


/**
 * Лента интервалов внутри карточки.
 *
 * Контейнер прокручивается: интервалов может быть больше, чем помещается в
 * фиксированную высоту карточки. Кнопка ☰ прижата к правому нижнему углу и
 * перекрывает край последней строки, как в эталоне; она открывает полный
 * редактор интервалов.
 */
@Composable
private fun IntervalList(
    intervals: List<IntervalEntity>,
    onIntervalClick: (IntervalEntity) -> Unit,
    onOpenEditor: () -> Unit,
    editModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(INTERVAL_LIST_RADIUS))
            .background(colors.intervalList)
    ) {
        if (intervals.isEmpty()) {
            Text(
                text = "Нет интервалов",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(24.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(INTERVAL_LIST_PADDING),
                verticalArrangement = Arrangement.spacedBy(INTERVAL_ROW_SPACING)
            ) {
                itemsIndexed(
                    items = intervals,
                    key = { _, interval -> interval.id }
                ) { index, interval ->
                    IntervalRow(
                        interval = interval,
                        isLast = index == intervals.lastIndex,
                        onClick = { onIntervalClick(interval) }
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .size(INTERVAL_EDIT_BUTTON_SIZE)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.accent)
                .clickable(role = Role.Button, onClick = onOpenEditor)
                .then(editModifier)
                .semantics { contentDescription = "Открыть редактор интервалов" },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                contentDescription = null,
                tint = colors.onAccent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Строка интервала: название слева, длительность справа, карандаш у правого
 * края. Вся строка — одна тап-зона: открывает настройки этого интервала.
 *
 * У последней строки карандаша нет — его место занимает кнопка ☰, поэтому
 * текст сдвигается от неё на ширину кнопки.
 */
@Composable
private fun IntervalRow(
    interval: IntervalEntity,
    isLast: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.pulseColors
    val endPadding = if (isLast) 40.dp else 16.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(INTERVAL_ROW_HEIGHT)
            .clip(RoundedCornerShape(percent = 50))
            .background(colors.intervalColor(interval.colorHex))
            .clickable(
                role = Role.Button,
                onClickLabel = "Настроить интервал",
                onClick = onClick
            )
            .padding(start = 16.dp, end = endPadding)
            .semantics(mergeDescendants = true) {
                contentDescription = "Настроить интервал «${interval.name}», " +
                    "${interval.durationSeconds} секунд"
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = interval.name,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onInterval,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatEditorDuration(interval.durationSeconds),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onInterval
        )
        if (!isLast) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = null,
                tint = colors.onInterval,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}


/**
 * Стрелка перелистывания тренировок.
 *
 * Тап-зона 48 dp, а сама иконка 20 dp прижата к внешнему краю — так стрелка
 * остаётся в поле карточки, не наезжая на её содержимое. Неактивная стрелка
 * видна, но приглушена: понятно, что страниц больше нет.
 */
@Composable
private fun PagerArrow(
    direction: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    val isLeft = direction < 0
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Icon(
            imageVector = if (isLeft) {
                Icons.AutoMirrored.Filled.KeyboardArrowLeft
            } else {
                Icons.AutoMirrored.Filled.KeyboardArrowRight
            },
            contentDescription = if (isLeft) {
                "Предыдущая тренировка"
            } else {
                "Следующая тренировка"
            },
            tint = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                colors.pagerArrowDisabled
            },
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .size(20.dp)
        )
    }
}

/**
 * Карточка идущей тренировки. Это отдельное состояние главного экрана, а не
 * элемент эталона: пока тренировка запущена, вместо списка показываем прогресс
 * и кнопки «Вернуться» / «Стоп».
 */
@Composable
private fun ActiveWorkoutCard(
    state: TimerService.ServiceTimerState,
    onResume: () -> Unit,
    onStop: () -> Unit
) {
    val colors = MaterialTheme.pulseColors
    val pulse = rememberInfiniteTransition(label = "active_workout")
    val dotAlpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )
    val dotColor = if (state.isPaused) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        colors.intervalGreen
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onResume),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .graphicsLayer { alpha = if (state.isPaused) 0.5f else dotAlpha }
                        .background(color = dotColor, shape = CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.isPaused) "Пауза" else "Активная тренировка",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = state.templateName.ifEmpty { "Тренировка" },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = state.currentIntervalName.ifEmpty { "…" },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(24.dp))
            Text(
                text = formatTime(state.timeRemainingSeconds),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Интервал ${state.currentIntervalIndex + 1} из ${state.totalIntervals}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    shape = MaterialTheme.shapes.large
                ) {
                    Text("Вернуться", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onStop,
                    modifier = Modifier.height(56.dp),
                    shape = MaterialTheme.shapes.large
                ) {
                    Text("Стоп")
                }
            }
        }
    }
}
