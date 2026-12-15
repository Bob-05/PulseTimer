package com.pulsetimer.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pulsetimer.data.AppSettings
import com.pulsetimer.data.AppSettingsStore
import com.pulsetimer.data.entity.IntervalEntity
import com.pulsetimer.data.entity.TemplateEntity
import com.pulsetimer.service.TimerService
import com.pulsetimer.ui.component.HeaderLogoHeight
import com.pulsetimer.ui.component.HeaderLogoWidth
import com.pulsetimer.ui.component.IntervalSettingsSheet
import com.pulsetimer.ui.component.IntervalsSheet
import com.pulsetimer.ui.component.PulseDialog
import com.pulsetimer.ui.component.PulseIconTile
import com.pulsetimer.ui.component.PulsePrimaryButton
import com.pulsetimer.ui.component.PulseProgressBar
import com.pulsetimer.ui.component.PulseTimerLogo
import com.pulsetimer.ui.component.WorkoutSettingsSheet
import com.pulsetimer.ui.theme.INTERVAL_COLOR_PURPLE
import com.pulsetimer.ui.theme.WorkoutIcons
import com.pulsetimer.ui.theme.familyColor
import com.pulsetimer.ui.theme.intervalColor
import com.pulsetimer.ui.theme.intervalTone
import com.pulsetimer.ui.theme.pulseColors
import com.pulsetimer.ui.theme.resolveIconKey
import com.pulsetimer.ui.util.MainCardMode
import com.pulsetimer.ui.util.formatIntervalDuration
import com.pulsetimer.ui.util.headerActionsGapDp
import com.pulsetimer.ui.util.intervalSummary
import com.pulsetimer.ui.util.pagerDotsCompact
import com.pulsetimer.ui.util.resolveMainCardMode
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
import kotlinx.coroutines.withTimeoutOrNull

/** Высота шапки без системных инсетов: логотип и две кнопки по 48. */
private val HEADER_HEIGHT = 80.dp

/** Кнопка шапки: «+» и шестерёнка. */
private val HEADER_ACTION_SIZE = 48.dp

/** Строка интервала на карточке. */
private val INTERVAL_ROW_HEIGHT = 64.dp

/** Зазор между строками интервалов — из макета он 4, а не 8. */
private val INTERVAL_ROW_SPACING = 4.dp

/** Видимая часть ленты: пять строк по 64 и четыре зазора по 4. */
private val INTERVALS_MAX_HEIGHT = 336.dp

/** Точка пейджера под карточкой. */
private val PAGER_DOT_SIZE = 8.dp

/** «Стоп» на карточке активной тренировки. */
private val STOP_BUTTON_WIDTH = 120.dp

/**
 * Сколько карточка ждёт сигнал «прокрутили к ней» перед анимацией появления.
 *
 * Сигнал приходит после прокрутки пейджера к только что добавленной карточке.
 * Он может потеряться: при быстром добавлении подряд `StateFlow` перетирает
 * id, а неудачный скролл обрывает коллектор. Без ограничения карточка
 * осталась бы прозрачной до перезапуска приложения, поэтому по таймауту
 * показываем её без ожидания прокрутки.
 */
private const val ENTRY_ANIMATION_SIGNAL_TIMEOUT_MILLIS = 2_000L

/**
 * Как лента интервалов участвует в раскладке карточки.
 *
 *  - [FIXED] — обычный макет: лента не выше 336 dp и прокручивается внутри;
 *  - [WEIGHT] — карточка растянута на высоту страницы: лента забирает остаток
 *    места и прокручивается внутри, «СТАРТ» остаётся на экране;
 *  - [EXPANDED] — страница прокручивается целиком: лента рисуется обычными
 *    строками без вложенного скролла.
 */
private enum class IntervalListPlacement { FIXED, WEIGHT, EXPANDED }

@Composable
fun MainScreen(
    tutorial: TutorialController,
    viewModel: TimerViewModel = viewModel(),
    onStartClick: (Long, String) -> Unit,
    onSettingsClick: () -> Unit,
    /**
     * Запуск приложения ещё на экране. Пока он идёт, обучение не стартует:
     * его задержка приходится ровно на посадку марки.
     */
    launchInProgress: Boolean = false,
    /**
     * Экран отрисовал первый кадр с данными. По этому сигналу стартует
     * таймлайн запуска, чтобы волна не делила кадры с композицией карточки.
     */
    onContentReady: () -> Unit = {}
) {
    val settings by AppSettingsStore.settings.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val templatesLoaded by viewModel.templatesLoaded.collectAsStateWithLifecycle()

    // Набор шагов зависит от того, есть ли тренировки: без них показывать
    // интервалы и запуск нечего. Список приходит из базы асинхронно, поэтому
    // обучение стартует только после первого снимка (см. templatesLoaded).
    val hasWorkouts = templates.isNotEmpty()
    val steps = remember(hasWorkouts) {
        TutorialSteps.guidedTour(hasWorkouts = hasWorkouts)
    }

    TutorialTrigger(
        controller = tutorial,
        steps = steps,
        // Запуск приложения перекрывает экран: подсветка обучения в этот момент
        // монтировала бы полноэкранный слой ровно на посадке марки.
        enabled = templatesLoaded && !launchInProgress && (
            settings.tutorialRequested ||
                (!settings.tutorialCompleted && settings.onboardingCompleted)
            ),
        prefix = TutorialTargets.PREFIX_MAIN,
        onCompleted = {
            AppSettingsStore.update { current -> current.markTourCompleted(steps) }
        },
        startDelayMillis = if (settings.tutorialRequested) 0L else STEP_START_DELAY_MILLIS
    )

    MainScreenContent(
        tutorial = tutorial,
        viewModel = viewModel,
        tutorialTargets = tutorial.targets,
        templatesLoaded = templatesLoaded,
        settings = settings,
        templates = templates,
        onContentReady = onContentReady,
        onStartClick = onStartClick,
        onSettingsClick = onSettingsClick
    )
}

/**
 * Главный экран по утверждённому макету: шапка 80 с логотипом, «+» и
 * шестерёнкой, карточка тренировки с лентой интервалов и «СТАРТ», точки
 * пейджера под карточкой. Активная тренировка и пустой список — состояния
 * того же экрана, а не отдельные маршруты.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun MainScreenContent(
    tutorial: TutorialController,
    viewModel: TimerViewModel,
    tutorialTargets: TutorialTargetRegistry,
    templatesLoaded: Boolean,
    settings: AppSettings,
    templates: List<TemplateEntity>,
    onContentReady: () -> Unit,
    onStartClick: (Long, String) -> Unit,
    onSettingsClick: () -> Unit
) {
    val colors = MaterialTheme.pulseColors
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(pageCount = { templates.size })
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // id карточки, которая сейчас удаляется: пока анимация не доиграла,
    // повторное нажатие «Удалить» ничего не делает.
    var deletingId by remember { mutableStateOf<Long?>(null) }

    // id карточки, для которой УЖЕ завершён скролл и можно запускать
    // анимацию появления. Пока null — карточки, добавленные «только что»,
    // остаются невидимыми (см. инициализацию Animatable ниже).
    var readyToAnimateId by remember { mutableStateOf<Long?>(null) }

    // Модальные окна живут на экране, а не в навигации: главный экран остаётся
    // виден за затемнением, а обучение подсвечивает элементы того же окна.
    var workoutSettingsTemplate by remember { mutableStateOf<TemplateEntity?>(null) }
    var intervalsTemplate by remember { mutableStateOf<TemplateEntity?>(null) }
    var editingInterval by remember { mutableStateOf<IntervalEntity?>(null) }
    // «Свой интервал» добавляет строку с дефолтами и сразу открывает её
    // настройки: отдельной формы добавления нет, поля живут в одном листе.
    var pendingCustomInterval by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TemplateEntity?>(null) }
    var pendingStop by remember { mutableStateOf(false) }

    val hasActiveWorkout =
        (timerState.isRunning || timerState.isPaused) &&
            !timerState.isFinished &&
            timerState.templateId > 0L

    // Сигнал анимации запуска: экран под пеленой уже нарисован. Для пустого
    // списка и идущей тренировки данных из второго запроса нет — сообщаем сразу
    // после кадра. Непустой список ждёт интервалы первой карточки (см. пейджер):
    // без этого второй запрос Room приходился ровно на посадку марки.
    LaunchedEffect(templatesLoaded, templates.isEmpty(), hasActiveWorkout) {
        if (!templatesLoaded) return@LaunchedEffect
        if (templates.isEmpty() || hasActiveWorkout) {
            withFrameNanos { }
            onContentReady()
        }
    }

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
                    intervalsTemplate = template
                }
                return@launch
            }
            viewModel.startTimer(template.id, template.name)
            onStartClick(template.id, template.name)
        }
    }

    // Обучение ведёт пользователя через те же элементы, что и он сам: перед
    // показом шага пейджер листается к первой карточке, а «Далее» на шагах-
    // переходах открывает интервалы, настройки или запускает тренировку.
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
    // Карты целей обучения неизменны по смыслу: их читает только корутина
    // обучения, а лямбды внутри работают с `remember`-состояниями экрана
    // (`templates`, `intervalsTemplate`) и читают их уже в момент вызова.
    // Без remember карты пересоздавались на каждой рекомпозиции, а
    // `TutorialScreenTargets` перерегистрировал их через `SideEffect`.
    val tutorialPlans = remember(firstCardPlan) {
        mapOf(
            TutorialTargets.CARD to firstCardPlan,
            TutorialTargets.CARD_ACTIONS to firstCardPlan,
            TutorialTargets.CARD_EDIT to firstCardPlan,
            TutorialTargets.CARD_WORKOUT_SETTINGS to firstCardPlan,
            TutorialTargets.START to firstCardPlan
        )
    }
    TutorialScreenTargets(
        registry = tutorialTargets,
        plans = tutorialPlans,
        actions = remember(viewModel) {
            mapOf(
                TutorialTargets.SETTINGS_ICON to onSettingsClick,
                TutorialTargets.CARD_EDIT to {
                    templates.firstOrNull()?.let { template -> intervalsTemplate = template }
                },
                // Страница пейджера читается в момент действия, а не в
                // композиции: иначе смена `currentPage` во время свайпа
                // рекомпозировала бы весь экран.
                TutorialTargets.START to {
                    templates.getOrNull(pagerState.currentPage)?.let(startTemplate)
                }
            )
        }
    )

    LaunchedEffect(templates.size) {
        if (templates.isNotEmpty() && pagerState.currentPage >= templates.size) {
            pagerState.animateScrollToPage(templates.size - 1)
        }
    }

    // `templates` — параметр композиции, а эффект с ключом Unit не
    // перезапускается: замыкание держало бы первый снимок списка (при старте
    // он пустой), индекс новой карточки не нашёлся бы никогда, и карточка
    // оставалась бы прозрачной до перезапуска приложения. rememberUpdatedState
    // отдаёт эффекту актуальный список, не перезапуская подписку.
    val currentTemplates by rememberUpdatedState(templates)

    // Последовательная оркестрация: дождаться появления шаблона
    // в СКОМПОНОВАННОМ списке → дать pager-у measure/layout, чтобы
    // его внутренний currentPage отразил сохранение визуальной позиции
    // по key → плавно пролистать → только затем разрешить карточке
    // проиграть анимацию появления.
    LaunchedEffect(Unit) {
        viewModel.recentlyAddedTemplateId
            .filterNotNull()
            .collect { newId ->
                val index = snapshotFlow { currentTemplates.indexOfFirst { it.id == newId } }
                    .filter { it >= 0 }
                    .first()
                delay(50L)
                pagerState.animateScrollToPage(index)
                readyToAnimateId = newId
            }
    }

    Scaffold(
        containerColor = colors.screenBackground,
        topBar = {
            MainHeader(
                onAdd = {
                    viewModel.addTemplate("Новая тренировка", "Добавьте описание")
                },
                onSettingsClick = onSettingsClick,
                tutorialTargets = tutorialTargets
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        val density = LocalDensity.current
        // Высота области контента: по ней точки пейджера решают, отдать ли
        // карточке 24 dp своих отступов. Меряем блок «пейджер + точки» целиком,
        // поэтому решение не зависит от собственной высоты точек и не дрожит.
        var contentHeightDp by remember { mutableStateOf(0f) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .onSizeChanged { size ->
                    contentHeightDp = with(density) { size.height.toDp().value }
                }
        ) {
            when {
                // Идущая тренировка: вместо списка карточка прогресса.
                hasActiveWorkout -> {
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 24.dp, top = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // При крупном шрифте и низком экране карточка прогресса
                        // растёт: отдаём ей скролл, а не обрезаем «Стоп».
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .heightIn(min = maxHeight),
                            contentAlignment = Alignment.Center
                        ) {
                            ActiveWorkoutCard(
                                state = timerState,
                                onResume = {
                                    onStartClick(timerState.templateId, timerState.templateName)
                                },
                                onStop = { pendingStop = true }
                            )
                        }
                    }
                }

                // Пустой список: карточка с одним действием и подсказка внизу.
                templates.isEmpty() -> {
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 24.dp, top = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .heightIn(min = maxHeight),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyWorkoutCard(
                                onCreate = {
                                    viewModel.addTemplate("Новая тренировка", "Добавьте описание")
                                }
                            )
                        }
                    }
                    SwipeHint(
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 32.dp)
                    )
                }

                else -> {
                    // На низком экране точки отдают карточке 24 dp своих отступов.
                    val compactDots = pagerDotsCompact(
                        blockHeightDp = contentHeightDp,
                        fontScale = LocalDensity.current.fontScale
                    )
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        pageSpacing = 16.dp,
                        // Ключ по id сохраняет визуальную позицию существующих
                        // страниц при вставке/удалении элементов списка.
                        key = { page -> templates.getOrNull(page)?.id ?: page }
                    ) { page ->
                        val template = templates.getOrNull(page) ?: return@HorizontalPager
                        // `null` — первый снимок интервалов ещё не пришёл. От
                        // пустого списка его нужно отличать: анимации запуска
                        // важно знать, что карточка уже нарисована полностью.
                        val pageIntervals by remember(template.id) {
                            viewModel.intervalsForTemplate(template.id)
                        }.collectAsStateWithLifecycle(initialValue = null)

                        if (page == 0) {
                            LaunchedEffect(pageIntervals, templatesLoaded) {
                                if (pageIntervals != null && templatesLoaded) {
                                    withFrameNanos { }
                                    onContentReady()
                                }
                            }
                        }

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
                            // Сигнал «прокрутили к карточке» может не прийти:
                            // при быстром добавлении подряд StateFlow перетирает
                            // id, а неудачный скролл обрывает коллектор. Карточка
                            // не должна оставаться прозрачной до перезапуска —
                            // по таймауту показываем её без ожидания прокрутки.
                            withTimeoutOrNull(ENTRY_ANIMATION_SIGNAL_TIMEOUT_MILLIS) {
                                snapshotFlow { readyToAnimateId }
                                    .first { it == template.id }
                            }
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
                        // Меню ⋮ — единственная точка действий карточки: обучение
                        // подсвечивает саму кнопку, потому что пункты DropdownMenu
                        // живут в отдельном окне и слою обучения недоступны.
                        val actionsTarget = if (isTutorialCard) {
                            Modifier
                                .tutorialTarget(tutorialTargets, TutorialTargets.CARD_ACTIONS)
                                .tutorialTarget(
                                    tutorialTargets,
                                    TutorialTargets.CARD_WORKOUT_SETTINGS
                                )
                        } else {
                            Modifier
                        }
                        val editTarget = if (isTutorialCard) {
                            Modifier.tutorialTarget(tutorialTargets, TutorialTargets.CARD_EDIT)
                        } else {
                            Modifier
                        }
                        val startTarget = if (isTutorialCard) {
                            Modifier.tutorialTarget(tutorialTargets, TutorialTargets.START)
                        } else {
                            Modifier
                        }

                        val pageScrollState = rememberScrollState()
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // Раскладка страницы: карточка по контенту, растянутая
                            // или прокручиваемая целиком — по высоте и масштабу шрифта.
                            val cardMode = resolveMainCardMode(
                                pageHeightDp = maxHeight.value,
                                fontScale = LocalDensity.current.fontScale
                            )
                            // Анимация удаления/появления живёт в слое, поэтому
                            // читается в graphicsLayer, а не в композиции.
                            val cardEntryModifier = Modifier.graphicsLayer {
                                val combinedScale = deleteScale * entryScale.value
                                scaleX = combinedScale
                                scaleY = combinedScale
                                this.alpha = deleteAlpha * entryAlpha.value
                            }
                            if (cardMode == MainCardMode.SCROLL) {
                                // Высоты совсем мало (ландшафт, сплит-скрин):
                                // прокручивается вся страница, лента — обычными
                                // строками, без вложенного скролла.
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(pageScrollState)
                                        .heightIn(min = maxHeight),
                                    contentAlignment = Alignment.Center
                                ) {
                                    WorkoutCard(
                                        template = template,
                                        intervals = pageIntervals ?: emptyList(),
                                        onIntervalClick = { interval -> editingInterval = interval },
                                        onOpenIntervals = { intervalsTemplate = template },
                                        onWorkoutSettings = { workoutSettingsTemplate = template },
                                        onDelete = { pendingDelete = template },
                                        onStart = { startTemplate(template) },
                                        listPlacement = IntervalListPlacement.EXPANDED,
                                        modifier = cardEntryModifier,
                                        cardModifier = cardTarget,
                                        actionsModifier = actionsTarget,
                                        editModifier = editTarget,
                                        startModifier = startTarget
                                    )
                                }
                            } else {
                                WorkoutCard(
                                    template = template,
                                    intervals = pageIntervals ?: emptyList(),
                                    onIntervalClick = { interval -> editingInterval = interval },
                                    onOpenIntervals = { intervalsTemplate = template },
                                    onWorkoutSettings = { workoutSettingsTemplate = template },
                                    onDelete = { pendingDelete = template },
                                    onStart = { startTemplate(template) },
                                    listPlacement = if (cardMode == MainCardMode.STRETCH) {
                                        IntervalListPlacement.WEIGHT
                                    } else {
                                        IntervalListPlacement.FIXED
                                    },
                                    modifier = Modifier
                                        .then(
                                            if (cardMode == MainCardMode.STRETCH) {
                                                Modifier.fillMaxHeight()
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .then(cardEntryModifier),
                                    cardModifier = cardTarget,
                                    actionsModifier = actionsTarget,
                                    editModifier = editTarget,
                                    startModifier = startTarget
                                )
                            }
                        }
                    }

                    PagerDots(
                        count = templates.size,
                        pagerState = pagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 24.dp,
                                end = 24.dp,
                                top = if (compactDots) 16.dp else 24.dp,
                                bottom = if (compactDots) 24.dp else 40.dp
                            )
                    )
                }
            }
        }
    }

    WorkoutSettingsTemplateHost(
        template = workoutSettingsTemplate,
        autoSave = settings.autoSaveEnabled,
        onSave = viewModel::updateTemplate,
        onDismiss = { workoutSettingsTemplate = null }
    )

    // Модалка «Интервалы»: живёт поверх главного экрана, поэтому настройки
    // интервала открываются вторым уровнем в том же окне.
    val sheetTemplate = intervalsTemplate
    if (sheetTemplate != null) {
        val sheetIntervals by remember(sheetTemplate.id) {
            viewModel.intervalsForTemplate(sheetTemplate.id)
        }.collectAsStateWithLifecycle(emptyList())

        // Подсказки по листу — один раз, после общего тура: тот же приём,
        // что у отдельных экранов.
        TutorialTrigger(
            controller = tutorial,
            steps = TutorialSteps.INTERVALS_SCREEN,
            enabled = !settings.editorTutorialCompleted && settings.tutorialCompleted,
            prefix = TutorialTargets.PREFIX_INTERVALS,
            onCompleted = {
                AppSettingsStore.update { it.copy(editorTutorialCompleted = true) }
            }
        )
        TutorialScreenTargets(
            registry = tutorialTargets,
            actions = remember {
                mapOf(TutorialTargets.INTERVALS_CLOSE to { intervalsTemplate = null })
            }
        )

        // «Свой интервал»: строку создаём сразу, а форму показываем, когда она
        // появится в ленте — иначе её id ещё неизвестен.
        LaunchedEffect(sheetIntervals.size, pendingCustomInterval) {
            if (!pendingCustomInterval) return@LaunchedEffect
            val created = sheetIntervals.maxByOrNull { it.orderIndex }
            if (created != null) {
                editingInterval = created
                pendingCustomInterval = false
            }
        }

        IntervalsSheet(
            intervals = sheetIntervals,
            onEditInterval = { editingInterval = it },
            onDuplicate = { viewModel.duplicateInterval(sheetTemplate.id, it.id) },
            onDelete = { viewModel.deleteInterval(it) },
            onRestore = { viewModel.restoreInterval(it) },
            onMove = { from, to -> viewModel.moveIntervalTo(sheetTemplate.id, from, to) },
            onAddPreset = { specs -> viewModel.addIntervals(sheetTemplate.id, specs) },
            onCreateCustom = {
                viewModel.addInterval(
                    sheetTemplate.id,
                    "Интервал",
                    20,
                    INTERVAL_COLOR_PURPLE
                )
                pendingCustomInterval = true
            },
            onDismiss = { intervalsTemplate = null },
            targets = tutorialTargets,
            scrollToCopy = viewModel.duplicatedIntervalCommands
        )
    }

    editingInterval?.let { interval ->
        IntervalSettingsSheet(
            interval = interval,
            autoSave = settings.autoSaveEnabled,
            onSave = viewModel::updateInterval,
            onDismiss = { editingInterval = null }
        )
    }

    pendingDelete?.let { template ->
        PulseDialog(
            title = "Удалить тренировку?",
            message = "Тренировка «${template.name}» и её интервалы будут удалены. " +
                "Записи в истории тренировок сохранятся.",
            confirmLabel = "Удалить",
            onConfirm = {
                pendingDelete = null
                // Повторный тап, пока идёт анимация удаления, ничего не ломает.
                if (deletingId == null) {
                    deletingId = template.id
                    scope.launch {
                        delay(300)
                        viewModel.deleteTemplate(template)
                        deletingId = null
                    }
                }
            },
            onDismissRequest = { pendingDelete = null },
            destructive = true,
            confirmContainer = colors.berry,
            confirmContent = colors.onBerry
        )
    }

    if (pendingStop && hasActiveWorkout) {
        val reached = (timerState.currentIntervalIndex + 1)
            .coerceAtMost(timerState.totalIntervals)
        PulseDialog(
            title = "Завершить тренировку?",
            message = "Отсчёт остановится. Прогресс сохранится в истории: " +
                "$reached из ${timerState.totalIntervals} интервалов.",
            confirmLabel = "Завершить",
            onConfirm = {
                pendingStop = false
                // Останавливаем отсчёт только после подтверждения.
                viewModel.stopTimer()
            },
            onDismissRequest = { pendingStop = false },
            destructive = true,
            confirmContainer = colors.berry,
            confirmContent = colors.onBerry
        )
    }
}

/**
 * Настройки выбранной тренировки: лист живёт до тех пор, пока выбран шаблон.
 */
@Composable
private fun WorkoutSettingsTemplateHost(
    template: TemplateEntity?,
    autoSave: Boolean,
    onSave: (TemplateEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val current = template ?: return
    WorkoutSettingsSheet(
        template = current,
        autoSave = autoSave,
        onSave = onSave,
        onDismiss = onDismiss
    )
}

/**
 * Шапка: логотип ~111×32 слева, «+» и шестерёнка 48×48 справа.
 * Высота 80 плюс системные инсеты, отступ содержимого 32 сверху и 24 по бокам.
 *
 * Логотип и отступы неизменны: по ним анимация запуска сажает марку в шапку
 * пиксель в пиксель. На узком экране (сплит-скрин) жмутся только кнопки.
 */
@Composable
private fun MainHeader(
    onAdd: () -> Unit,
    onSettingsClick: () -> Unit,
    tutorialTargets: TutorialTargetRegistry
) {
    val colors = MaterialTheme.pulseColors
    Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val actionsGap = headerActionsGapDp(maxWidth.value).dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HEADER_HEIGHT)
                    .padding(start = 24.dp, end = 24.dp, top = 32.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PulseTimerLogo(
                    width = HeaderLogoWidth,
                    height = HeaderLogoHeight
                )
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(actionsGap)) {
                    HeaderAction(
                        icon = Icons.Default.Add,
                        description = "Добавить тренировку",
                        container = colors.accent,
                        content = colors.onAccent,
                        onClick = onAdd,
                        modifier = Modifier.tutorialTarget(
                            tutorialTargets,
                            TutorialTargets.ADD_TEMPLATE
                        )
                    )
                    HeaderAction(
                        icon = Icons.Default.Settings,
                        description = "Настройки",
                        container = colors.inset,
                        content = colors.textSecondary,
                        onClick = onSettingsClick,
                        modifier = Modifier.tutorialTarget(
                            tutorialTargets,
                            TutorialTargets.SETTINGS_ICON
                        )
                    )
                }
            }
        }
    }
}

/** Кнопка шапки: квадрат 48 с радиусом 12 и глифом 24. */
@Composable
private fun HeaderAction(
    icon: ImageVector,
    description: String,
    container: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(HEADER_ACTION_SIZE)
            .clip(MaterialTheme.shapes.medium)
            .background(container)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = content,
            modifier = Modifier.size(24.dp)
        )
    }
}

/** Пустой список: карточка с заголовком 24, пояснением и одной primary 56. */
@Composable
private fun EmptyWorkoutCard(onCreate: () -> Unit) {
    val colors = MaterialTheme.pulseColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(colors.card)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Пока нет тренировок",
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary
        )
        Text(
            text = "Создайте первую тренировку: название, интервалы, фон и сигналы. " +
                "Займёт около минуты.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        PulsePrimaryButton(
            text = "Создать тренировку",
            onClick = onCreate,
            modifier = Modifier.fillMaxWidth(),
            height = 56.dp
        )
    }
}

/** Подсказка под карточкой: свайп перелистывает тренировки. */
@Composable
private fun SwipeHint(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Свайп влево или вправо — перелистывание тренировок",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.pulseColors.textSecondary,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Карточка тренировки: значок, название и описание, меню ⋮, лента интервалов,
 * сводка и «СТАРТ».
 *
 * Высота зависит от раскладки страницы: по контенту (макет), растянутая до
 * высоты страницы или с прокруткой всей страницы. В растянутом режиме лента
 * забирает остаток места, поэтому «СТАРТ» остаётся на экране при любой высоте
 * и любом системном масштабе шрифта.
 */
@Composable
private fun WorkoutCard(
    template: TemplateEntity,
    intervals: List<IntervalEntity>,
    onIntervalClick: (IntervalEntity) -> Unit,
    onOpenIntervals: () -> Unit,
    onWorkoutSettings: () -> Unit,
    onDelete: () -> Unit,
    onStart: () -> Unit,
    listPlacement: IntervalListPlacement,
    modifier: Modifier = Modifier,
    cardModifier: Modifier = Modifier,
    actionsModifier: Modifier = Modifier,
    editModifier: Modifier = Modifier,
    startModifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    val iconKey = resolveIconKey(template.iconKey, template.iconEmoji)
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(colors.card)
            .then(cardModifier)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PulseIconTile(
                icon = WorkoutIcons.vector(iconKey),
                container = colors.inset,
                content = colors.familyColor(WorkoutIcons.familyOf(iconKey))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = template.name.ifBlank { "Без названия" },
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = template.description.ifBlank { "Без описания" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                Box(
                    modifier = Modifier
                        .size(HEADER_ACTION_SIZE)
                        .clip(MaterialTheme.shapes.small)
                        .clickable(role = Role.Button) { menuExpanded = true }
                        .then(actionsModifier),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Действия с тренировкой",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Настройки тренировки") },
                        onClick = {
                            menuExpanded = false
                            onWorkoutSettings()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Изменить интервалы") },
                        onClick = {
                            menuExpanded = false
                            onOpenIntervals()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Удалить тренировку",
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }

        IntervalList(
            intervals = intervals,
            onIntervalClick = onIntervalClick,
            placement = listPlacement
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = intervalSummary(intervals),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Изменить",
                style = MaterialTheme.typography.titleSmall,
                color = colors.accent,
                modifier = editModifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Открыть интервалы",
                        onClick = onOpenIntervals
                    )
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            )
        }

        PulsePrimaryButton(
            text = "СТАРТ",
            onClick = onStart,
            modifier = startModifier.fillMaxWidth(),
            height = 56.dp
        )
    }
}

/**
 * Лента интервалов внутри карточки: строки 64 с зазором 4.
 *
 * Раскладка задаётся [placement]: в обычном режиме высота ограничена пятью
 * строками и лента прокручивается внутри карточки; в растянутом — забирает
 * остаток высоты карточки; в режиме общей прокрутки страницы рисуется обычными
 * строками (вложенный `LazyColumn` в `verticalScroll` недопустим).
 */
@Composable
private fun ColumnScope.IntervalList(
    intervals: List<IntervalEntity>,
    onIntervalClick: (IntervalEntity) -> Unit,
    placement: IntervalListPlacement,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    if (intervals.isEmpty()) {
        Text(
            text = "Нет интервалов",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = modifier.fillMaxWidth().padding(vertical = 24.dp)
        )
        return
    }
    val spacing = Arrangement.spacedBy(INTERVAL_ROW_SPACING)
    if (placement == IntervalListPlacement.EXPANDED) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = spacing
        ) {
            intervals.forEach { interval ->
                IntervalRow(
                    interval = interval,
                    onClick = { onIntervalClick(interval) }
                )
            }
        }
        return
    }
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (placement == IntervalListPlacement.WEIGHT) {
                    Modifier.weight(1f)
                } else {
                    Modifier.heightIn(max = INTERVALS_MAX_HEIGHT)
                }
            ),
        verticalArrangement = spacing
    ) {
        itemsIndexed(
            items = intervals,
            key = { _, interval -> interval.id }
        ) { _, interval ->
            IntervalRow(
                interval = interval,
                onClick = { onIntervalClick(interval) }
            )
        }
    }
}

/**
 * Строка интервала: название и время на тинте семейства, шеврон в цвете типа.
 * Вся строка — одна тап-зона: открывает настройки этого интервала.
 */
@Composable
private fun IntervalRow(
    interval: IntervalEntity,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.pulseColors
    val tone = colors.intervalTone(interval.colorHex)
    val duration = formatIntervalDuration(interval.durationSeconds)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(INTERVAL_ROW_HEIGHT)
            .clip(MaterialTheme.shapes.small)
            .background(tone.container)
            .clickable(
                role = Role.Button,
                onClickLabel = "Настроить интервал",
                onClick = onClick
            )
            .padding(horizontal = 12.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "Настроить интервал «${interval.name}», $duration"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = interval.name.ifBlank { "Интервал" },
            style = MaterialTheme.typography.titleMedium,
            color = tone.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = duration,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = tone.content,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Точки пейджера под карточкой: активная — акцент, остальные — цвет границы.
 *
 * Состояние пейджера принимается целиком, а `currentPage` читается внутри этой
 * функции: при чтении в вызывающем экране смена страницы во время свайпа
 * рекомпозировала бы весь главный экран, включая карточки и ленту интервалов.
 */
@Composable
private fun PagerDots(
    count: Int,
    pagerState: PagerState,
    modifier: Modifier = Modifier
) {
    if (count <= 1) return
    val colors = MaterialTheme.pulseColors
    val currentPage = pagerState.currentPage
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) { index ->
            Box(
                modifier = Modifier
                    .size(PAGER_DOT_SIZE)
                    .clip(CircleShape)
                    .background(if (index == currentPage) colors.accent else colors.border)
            )
        }
    }
}

/**
 * Карточка идущей тренировки — состояние главного экрана, а не отдельный
 * маршрут: статус с точкой, название, фаза, таймер 64, прогресс 8 и кнопки
 * «Вернуться» / «Стоп». Подтверждение остановки спрашивает экран.
 */
@Composable
private fun ActiveWorkoutCard(
    state: TimerService.ServiceTimerState,
    onResume: () -> Unit,
    onStop: () -> Unit
) {
    val colors = MaterialTheme.pulseColors
    val isPaused = state.isPaused
    val progress = if (state.totalIntervals > 0) {
        (state.currentIntervalIndex + 1f) / state.totalIntervals
    } else {
        0f
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(colors.card)
            .clickable(role = Role.Button, onClick = onResume)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isPaused) colors.textSecondary else colors.mint)
            )
            Text(
                text = if (isPaused) "Пауза" else "Активная тренировка",
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary
            )
        }
        Text(
            text = state.templateName.ifBlank { "Тренировка" },
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = phaseLabel(state),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        Text(
            text = formatTime(state.timeRemainingSeconds),
            style = MaterialTheme.typography.displayMedium,
            color = if (isPaused) colors.textSecondary else colors.textPrimary
        )
        PulseProgressBar(
            progress = progress,
            color = colors.intervalColor(state.currentIntervalColor)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PulsePrimaryButton(
                text = "Вернуться",
                onClick = onResume,
                modifier = Modifier.weight(1f),
                height = 56.dp
            )
            Box(
                modifier = Modifier
                    .width(STOP_BUTTON_WIDTH)
                    .height(56.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(colors.inset)
                    .clickable(role = Role.Button, onClick = onStop),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Стоп",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.berryOnContainer
                )
            }
        }
        Text(
            text = if (isPaused) {
                "Отсчёт приостановлен — вернитесь, чтобы продолжить"
            } else {
                "Отсчёт продолжается в фоне и в шторке уведомлений"
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
    }
}

/** «Работа · интервал 3 из 8» — фаза и позиция в очереди. */
private fun phaseLabel(state: TimerService.ServiceTimerState): String {
    val name = state.currentIntervalName.ifBlank { "…" }
    val index = (state.currentIntervalIndex + 1).coerceAtMost(state.totalIntervals)
    return "$name · интервал $index из ${state.totalIntervals}"
}









