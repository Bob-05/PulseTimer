package com.pulsetimer.ui.tutorial

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

/**
 * Состояние интерактивного обучения.
 *
 * Обучение живёт вне экранов: слой подсветки рисуется в `MainActivity` поверх
 * графа навигации, а сами экраны только регистрируют цели, планы их показа и
 * действия, которыми обучение ведёт пользователя дальше ([TutorialTrigger],
 * [TutorialScreenTargets]).
 *
 * Перед каждым шагом обучение само приводит экран в нужное состояние: переходит
 * на другой экран (нажимая за пользователя нужную кнопку), раскрывает группы
 * настроек, прокручивает список к цели и центрирует её в зоне, свободной от
 * панели подсказки, — и только после этого показывает подсказку.
 *
 * Панель подсказки живёт в `CoachMarkOverlay`: компактная док-панель сверху или
 * снизу экрана, чтобы не перекрывать подсвеченный элемент. Шаги листаются
 * нажатием на правую половину экрана (далее), левая половина возвращает на шаг
 * назад в пределах одного экрана. Внутри одного экрана панель между шагами не
 * гаснет — меняется только её текст, поэтому перелистывание не мигает. Пока
 * идёт подготовка после перехода на другой экран, затемнение уже видно и
 * нажатия перехватываются, а нажатие справа сокращает ожидание.
 *
 * Реестр целей общий: координаты у всех экранов в одной оконной системе, а
 * ключи разведены префиксами (`main.`, `settings.`, `editor.`, `execution.`).
 *
 * @param scope область жизни обучения: корутины подготовки живут, пока жив
 *   экран, создавший контроллер (в приложении — пока жива активность).
 */
class TutorialController(private val scope: CoroutineScope) {

    /** Координаты подсвечиваемых элементов; заполняется экранами через [tutorialTarget]. */
    val targets: TutorialTargetRegistry = TutorialTargetRegistry()

    /** Шаги текущего обучения; пустой список — обучения на экране нет. */
    var steps: List<TutorialStep> by mutableStateOf(emptyList())
        private set

    /** Номер текущего шага: сквозной тур ведёт сразу через несколько экранов. */
    var stepIndex: Int by mutableIntStateOf(0)
        private set

    /** Затемнение по умолчанию; шаг может переопределить его ([TutorialStep.scrimAlpha]). */
    private var baseScrimAlpha: Float = DEFAULT_TUTORIAL_SCRIM_ALPHA

    /**
     * Прозрачность затемнения текущего шага: на экране тренировки она ниже, чтобы
     * видеть таймер под подсказкой.
     */
    val scrimAlpha: Float
        get() = currentStep?.scrimAlpha ?: baseScrimAlpha

    /**
     * `true` — панель подсказки показана и шаг принимает нажатия.
     *
     * Между шагами одного экрана панель не гаснет: меняется только её текст,
     * поэтому перелистывание не мигает. `false` — старт обучения, переход на
     * другой экран или шаг, цель которого ещё не готова: панель прячется,
     * нажатия перехватываются, а нажатие справа сокращает ожидание.
     */
    var isRevealed: Boolean by mutableStateOf(false)
        private set

    /**
     * Ключ цели, которую подсвечивает [CoachMarkOverlay]; `null` — подсветки
     * нет (шаг без цели или цель так и не появилась). Живёт отдельно от
     * [stepIndex]: панель уже рассказывает новый шаг, пока подсветка ещё
     * переезжает к его цели.
     */
    var spotlightKey: String? by mutableStateOf(null)
        private set

    /**
     * Размер слоя обучения в пикселях окна: по нему обучение центрирует цель.
     * Публикует [CoachMarkOverlay]; читает только корутина обучения.
     */
    internal var viewport: IntSize = IntSize.Zero

    /**
     * Часть окна, свободная от панели подсказки (в пикселях окна).
     *
     * Публикует [CoachMarkOverlay]: панель встаёт в верхнюю или нижнюю прорезь,
     * поэтому цель центрируется в оставшемся месте, а не в середине окна.
     */
    internal var spotlightArea: TutorialSpotlightArea? = null

    val isRunning: Boolean get() = steps.isNotEmpty()

    val currentStep: TutorialStep? get() = steps.getOrNull(stepIndex)

    /**
     * «Назад» доступен только внутри одного экрана: тур не возвращается на
     * предыдущий экран, поэтому шаг назад через границу экранов не предлагаем.
     */
    val canGoBack: Boolean
        get() = stepIndex > 0 &&
            steps.getOrNull(stepIndex)?.screenPrefix ==
            steps.getOrNull(stepIndex - 1)?.screenPrefix

    private var onFinish: () -> Unit = {}
    private var prepareJob: Job? = null

    /** Шаг-переход только что «нажал» цель, следующий шаг ждёт появления экрана. */
    private var awaitingScreen = false

    /**
     * Пользователь тапнул, пока шаг готовился: обучение перестаёт ждать разметку и
     * показывает подсказку сразу. Иначе между шагами копится «мёртвая» пауза, пока
     * доигрывают прокрутка и раскрытие блоков.
     */
    private var hurryUp = false

    /**
     * Начинает обучение.
     *
     * Повторный вызов во время идущего обучения игнорируется: два набора шагов
     * одновременно показать нельзя, а перебивать уже начатый тур — плохая идея
     * (пользователь как раз читает подсказку).
     */
    fun start(
        steps: List<TutorialStep>,
        onFinish: () -> Unit,
        scrimAlpha: Float = DEFAULT_TUTORIAL_SCRIM_ALPHA
    ) {
        if (isRunning) return
        Log.d(TAG, "Tour started: ${steps.size} steps")
        this.onFinish = onFinish
        baseScrimAlpha = scrimAlpha
        this.steps = steps
        stepIndex = 0
        isRevealed = false
        spotlightKey = null
        awaitingScreen = false
        prepare()
    }

    /**
     * Кнопка «Далее» и тап по фону. На шаге-переходе обучение сначала «нажимает»
     * цель за пользователя и только потом двигается к следующему шагу.
     */
    fun next() {
        if (!isRunning) return
        val step = currentStep ?: return
        // Шаг ещё готовится: тап не пропускаем, а ускоряем его — так слой отвечает
        // на нажатие, вместо того чтобы выглядеть зависшим.
        if (!isRevealed) {
            if (!awaitingScreen) hurryUp = true
            return
        }
        if (step.pressTarget && step.targetKey != null) {
            pressTarget(step)
            return
        }
        goTo(stepIndex + 1)
    }

    /** Шаг назад: доступен, пока предыдущий шаг относится к тому же экрану. */
    fun back() {
        if (!isRunning) return
        if (!isRevealed) {
            if (!awaitingScreen) hurryUp = true
            return
        }
        if (!canGoBack) return
        goTo(stepIndex - 1)
    }

    /**
     * Системный «Назад»: шаг назад, если он есть на этом же экране, иначе
     * закрывает обучение. Возврат на предыдущий экран тур не выполняет, поэтому
     * там «Назад» завершает тур.
     */
    fun handleBack() {
        if (!isRunning) return
        if (canGoBack && isRevealed) back() else finish()
    }

    /**
     * Закрывает обучение. Вызывается, когда шаги закончились, пользователь
     * нажал «Пропустить» или системный «Назад». Что делать после — решает
     * колбэк экрана: обычно он выставляет флаг «обучение пройдено».
     */
    fun finish() {
        if (!isRunning) return
        Log.d(TAG, "Tour finished at step ${stepIndex + 1} of ${steps.size}")
        prepareJob?.cancel()
        prepareJob = null
        hurryUp = false
        val callback = onFinish
        onFinish = {}
        steps = emptyList()
        isRevealed = false
        spotlightKey = null
        callback()
    }

    private fun goTo(index: Int) {
        if (!isRunning) return
        if (index > steps.lastIndex) {
            finish()
            return
        }
        val previous = currentStep
        stepIndex = index.coerceAtLeast(0)
        val next = currentStep
        if (next == null) {
            isRevealed = false
            spotlightKey = null
            return
        }
        // В пределах одного экрана панель не гасим: текст меняется кроссфейдом,
        // а подсветка переезжает к новой цели. Гаснет панель только при уходе
        // на другой экран — там до готовности нового шага показывать нечего.
        if (previous?.screenPrefix != next.screenPrefix) {
            isRevealed = false
            spotlightKey = null
        } else {
            // Цель уже на экране и не требует прокрутки — подсветка переезжает
            // сразу, не дожидаясь корутины подготовки.
            val key = next.targetKey
            if (key != null && targets.bounds(key) != null && targets.plan(key) == null) {
                spotlightKey = key
            }
        }
        prepare()
    }

    /**
     * «Нажимает» цель за пользователя: так обучение само ведёт его на другой
     * экран. Индекс шага двигается до нажатия — следующий шаг сразу начинает
     * ждать цель уже на новом экране.
     *
     * Действия может не оказаться: экран не зарегистрировал его или уже ушёл из
     * композиции. Тогда вести пользователя некуда, и тур закрывается — иначе
     * обучение молча «нажало» бы пустоту, ушло на шаги следующего экрана и
     * оставило тёмный слой висеть поверх чужого экрана.
     */
    private fun pressTarget(step: TutorialStep) {
        val key = step.targetKey ?: return
        val action = targets.action(key) ?: run {
            finish()
            return
        }
        awaitingScreen = true
        // Экран сейчас сменится: панель прячем до готовности следующего шага.
        isRevealed = false
        spotlightKey = null
        goTo(stepIndex + 1)
        action()
    }

    /**
     * Готовит экран к текущему шагу и показывает подсказку.
     *
     * Порядок такой: дождаться цели (экран мог только что смениться) → выполнить
     * план показа (раскрыть группу настроек, пролистать пейджер) → прокрутить
     * список к элементу → центрировать цель по середине экрана → дождаться, пока
     * разметка устоится, — и только затем плавно показать модальное окно.
     *
     * Если цели на экране так и не появилось (пустой список тренировок, у шаблона
     * нет ни одного интервала), подсказка показывается по центру, без подсветки:
     * молча пропущенный шаг выглядел для пользователя как мелькнувшая подсказка,
     * из-за которой тур «терял» часть рассказа.
     */
    private fun prepare() {
        val afterScreenChange = awaitingScreen
        awaitingScreen = false
        // Следующий шаг начинаем ждать терпеливо: «ускорение» относилось к прошлому.
        hurryUp = false
        prepareJob?.cancel()
        prepareJob = scope.launch {
            val step = steps.getOrNull(stepIndex) ?: return@launch
            prepareStep(
                step = step,
                timeoutMillis = if (afterScreenChange) {
                    SCREEN_CHANGE_TIMEOUT_MILLIS
                } else {
                    TARGET_TIMEOUT_MILLIS
                }
            )
        }
    }

    /**
     * Приводит экран к шагу и показывает подсказку. Цель может не появиться
     * вовсе — тогда подсветки не будет, но подсказку пользователь всё равно
     * увидит: шаг не пропускаем.
     */
    private suspend fun prepareStep(step: TutorialStep, timeoutMillis: Long) {
        // «Ускорение» относится к одному шагу: следующий ждём заново.
        hurryUp = false
        val key = step.targetKey
        if (key == null) {
            spotlightKey = null
            isRevealed = true
            return
        }
        if (prepareTarget(key, timeoutMillis)) {
            spotlightKey = key
        } else {
            spotlightKey = null
            Log.d(
                TAG,
                "Step ${stepIndex + 1}: target $key is not on screen, " +
                    "showing the hint without spotlight"
            )
        }
        isRevealed = true
    }

    /**
     * Приводит экран к цели шага.
     *
     * Быстрый путь: цель уже в разметке и не требует подготовки — выходим
     * сразу, без ожиданий. Это основной сценарий перелистывания внутри одного
     * экрана, поэтому пауза между подсказками не копится.
     *
     * Ожидания нужны только там, где разметка действительно едет: раскрытие
     * группы (анимация высоты) и прокрутка списка. Прокрутка суспендится до
     * конца анимации сама, поэтому опрашивать координаты во время неё не надо —
     * достаточно короткого устоя после, чтобы подсветка не дрожала на последнем
     * кадре. Если прокрутка ничего не сдвинула, ждать нечего.
     *
     * @return false, если цель так и не появилась: подсвечивать нечего.
     */
    private suspend fun prepareTarget(key: String, timeoutMillis: Long): Boolean {
        if (targets.bounds(key) != null && targets.plan(key) == null) return true
        // Экран мог только что смениться: цель появится в реестре не мгновенно.
        if (!awaitRegistered(key, timeoutMillis)) return targets.bounds(key) != null
        val plan = targets.plan(key)
        if (plan != null) {
            val prepare = plan.prepare
            if (prepare != null) {
                prepare()
                awaitStableBounds(key, SETTLE_AFTER_PREPARE_TIMEOUT_MILLIS)
            }
            val beforeScroll = targets.bounds(key)
            plan.scrollToItem?.invoke()
            centerTarget(key, plan)
            if (targets.bounds(key) != beforeScroll) {
                awaitStableBounds(key, SETTLE_AFTER_SCROLL_TIMEOUT_MILLIS)
            }
        }
        return targets.bounds(key) != null
    }

    /** Ждёт, пока экран зарегистрирует цель или план её показа. */
    private suspend fun awaitRegistered(key: String, timeoutMillis: Long): Boolean =
        withTimeoutOrNull(timeoutMillis) {
            while (!hurryUp && targets.bounds(key) == null && targets.plan(key) == null) {
                delay(LAYOUT_POLL_MILLIS)
            }
            targets.bounds(key) != null || targets.plan(key) != null
        } ?: false

    /**
     * Ждёт устойчивых координат цели: прокрутка, раскрытие блока и переход между
     * экранами двигают цель несколько кадров подряд.
     *
     * @return false, если цели всё нет или время вышло. Ожидание ограничено
     *   явным таймаутом, поэтому вызов не зависит от системного времени и не
     *   ломается в тестах на виртуальных часах.
     */
    private suspend fun awaitStableBounds(key: String, timeoutMillis: Long): Boolean =
        withTimeoutOrNull(timeoutMillis) {
            var previous: Rect? = targets.bounds(key)
            var stableFrames = 0
            while (stableFrames < STABLE_FRAMES && !hurryUp) {
                delay(LAYOUT_POLL_MILLIS)
                val current = targets.bounds(key)
                when {
                    current == null -> {
                        // Цель пропала из разметки — держать пользователя незачем.
                        stableFrames = 0
                        previous = null
                    }

                    previous?.let { last -> isInPlace(current, last) } == true ->
                        stableFrames++

                    else -> {
                        stableFrames = 0
                        previous = current
                    }
                }
            }
            true
        } ?: false

    /**
     * Цель стоит на месте: сравниваем положение с точностью до пикселя, а не
     * прямоугольник целиком.
     *
     * Иначе цель, у которой меняется только размер — например, таймер тренировки:
     * цифры шириной в один символ раз в секунду, — считалась бы движущейся, и
     * обучение перед каждой подсказкой выжидало бы полный таймаут раскладки.
     */
    private fun isInPlace(current: Rect, previous: Rect): Boolean =
        abs(current.left - previous.left) <= STABILITY_TOLERANCE_PX &&
            abs(current.top - previous.top) <= STABILITY_TOLERANCE_PX

    /**
     * Доводит цель до середины экрана: подсказка встаёт рядом с подсветкой, а не
     * у края окна. Прокрутка идёт по фактическим координатам цели, поэтому
     * работает и для ленты, и для пейджера.
     */
    private suspend fun centerTarget(key: String, plan: TutorialScrollPlan?) {
        val scrollBy = plan?.scrollBy ?: return
        val bounds = targets.bounds(key) ?: return
        if (viewport.height <= 0) return
        // Середина свободной от панели зоны, а не середина окна: иначе цель
        // встаёт под панель подсказки.
        val area = spotlightArea
        val top = area?.top?.toFloat() ?: 0f
        val bottom = area?.bottom?.toFloat() ?: viewport.height.toFloat()
        val center = (top + bottom) / 2f
        val offset = bounds.center.y - center
        if (abs(offset) < CENTER_TOLERANCE_PX) return
        scrollBy(offset)
    }
}

/**
 * Часть окна, свободная от панели подсказки (в пикселях окна).
 *
 * @param top верхняя граница свободной зоны: статус-бар или панель подсказки,
 *   если она пристыкована сверху.
 * @param bottom нижняя граница свободной зоны: панель подсказки или системная
 *   навигация.
 */
data class TutorialSpotlightArea(val top: Int, val bottom: Int)

/** Пауза между проверками разметки: примерно кадр при 60 Гц. */
private const val LAYOUT_POLL_MILLIS = 16L

/** Сколько подряд устойчивых кадров считаем «разметка устоялась». */
private const val STABLE_FRAMES = 2

/**
 * Насколько цель может сдвинуться и всё ещё считаться стоящей на месте (в
 * пикселях). Допуск нужен для целей, которые «дышат» размером: таймер тренировки
 * меняет ширину цифр, и по строгому сравнению прямоугольников обучение каждый раз
 * ждало бы полный таймаут раскладки.
 */
private const val STABILITY_TOLERANCE_PX = 1f

/**
 * Сколько ждём цель на текущем экране, прежде чем показать подсказку без
 * подсветки. Значения подобраны так, чтобы пауза между подсказками не читалась
 * как зависание: пользователь всё это время видит затемнение, но нажатия не
 * проходят.
 */
private const val TARGET_TIMEOUT_MILLIS = 600L

/** Сколько ждём цель после перехода на другой экран — экран должен разложиться. */
private const val SCREEN_CHANGE_TIMEOUT_MILLIS = 1500L

/**
 * Сколько ждём, пока разметка устоится после раскрытия группы или смены
 * страницы пейджера. Анимация раскрытия короткая (200–300 мс), дальше — запас.
 */
private const val SETTLE_AFTER_PREPARE_TIMEOUT_MILLIS = 400L

/**
 * Сколько ждём устоя координат после прокрутки. Сама прокрутка уже отработала
 * (её suspend-вызов дожидается конца анимации), нужен запас на последний кадр.
 */
private const val SETTLE_AFTER_SCROLL_TIMEOUT_MILLIS = 300L

/** Меньше этого смещения цель уже считается стоящей по центру (в пикселях). */
private const val CENTER_TOLERANCE_PX = 24f

/**
 * Пауза по умолчанию перед показом обучения: даём разметке устояться, иначе
 * подсветка «дрожит» вместе с анимацией входа экрана.
 *
 * Экраны с более долгим появлением контента (лента настроек, редактор с
 * подгрузкой из базы) задают свою задержку, но её значение имеет смысл называть
 * здесь, рядом с назначением, а не числом в вызове.
 */
const val STEP_START_DELAY_MILLIS = 600L

/**
 * Задержка для экранов, где перед показом должна разложиться лента и
 * отработать анимации появления групп — настройки.
 */
const val SETTINGS_START_DELAY_MILLIS = 700L

/**
 * Задержка редактора: он ждёт не только разметку, но и подгрузку шаблона с
 * интервалами из базы, иначе часть шагов осталась бы без подсветки.
 */
const val EDITOR_START_DELAY_MILLIS = 900L

/**
 * Задержка экрана отсчёта: показываем обучение после вступительной анимации
 * интервала, но не тянем — тренировка уже идёт.
 */
const val EXECUTION_START_DELAY_MILLIS = 400L

/**
 * Метка для Logcat: по ней видно, какие шаги тур реально показал, а на каком
 * потоке он «потерял» цель. До этого обучение не логировало ничего, и подвисший
 * или проскочивший шаг нельзя было отличить от ошибки навигации.
 */
private const val TAG = "TutorialController"

/**
 * Запускает обучение экрана при первом на него заходе и подчищает за собой
 * координаты целей. Сам ничего не рисует: слой обучения живёт в `MainActivity`.
 *
 * @param steps шаги экрана.
 * @param enabled экран открыт впервые (условие по флагу из [com.pulsetimer.data.AppSettings]).
 * @param prefix префикс ключей целей экрана — по нему они удаляются при выходе,
 *   иначе в реестре остаются координаты несуществующих элементов.
 * @param startDelayMillis пауза перед показом: даём разметке устояться, иначе
 *   подсветка «дрожит» вместе с анимацией входа экрана. Значения для конкретных
 *   экранов — [STEP_START_DELAY_MILLIS], [SETTINGS_START_DELAY_MILLIS] и т. д.
 * @param onCompleted колбэк завершения — здесь экран помечает обучение пройденным.
 */
@Composable
fun TutorialTrigger(
    controller: TutorialController,
    steps: List<TutorialStep>,
    enabled: Boolean,
    prefix: String,
    onCompleted: () -> Unit,
    startDelayMillis: Long = STEP_START_DELAY_MILLIS,
    scrimAlpha: Float = DEFAULT_TUTORIAL_SCRIM_ALPHA
) {
    // Колбэк живёт дольше одного кадра: к моменту закрытия обучения он должен
    // быть актуальным, даже если экран успел перекомпоноваться.
    val latestOnCompleted by rememberUpdatedState(onCompleted)

    LaunchedEffect(enabled, steps) {
        if (!enabled) return@LaunchedEffect
        delay(startDelayMillis)
        controller.start(
            steps = steps,
            scrimAlpha = scrimAlpha,
            onFinish = { latestOnCompleted() }
        )
    }

    DisposableEffect(controller, prefix) {
        onDispose { controller.targets.removeByPrefix(prefix) }
    }
}

/**
 * Публикует то, чем обучение ведёт пользователя по экрану: планы показа целей
 * ([plans]) и действия ([actions]), которые обучение «нажимает» за пользователя.
 *
 * Без этого плана шаг с целью, спрятанной в свёрнутой группе настроек или за
 * пределами экрана, показывался бы без подсветки, а шаг-переход не смог бы
 * открыть другой экран.
 *
 * Регистрация идёт после каждой композиции ([SideEffect]): лямбды экрана
 * закрываются над его состоянием, и в реестре всегда должны лежать свежие.
 *
 * Координаты и эти планы чистит [TutorialTrigger] по префиксу экрана: он есть у
 * любого экрана с обучением, поэтому убирать цели здесь второй раз не нужно.
 */
@Composable
fun TutorialScreenTargets(
    registry: TutorialTargetRegistry,
    plans: Map<String, TutorialScrollPlan> = emptyMap(),
    actions: Map<String, () -> Unit> = emptyMap()
) {
    SideEffect {
        plans.forEach { (key, plan) -> registry.putPlan(key, plan) }
        actions.forEach { (key, action) -> registry.putAction(key, action) }
    }
}

