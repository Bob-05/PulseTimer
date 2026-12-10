package com.pulsetimer.ui.tutorial

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Ключи элементов интерфейса, к которым привязываются шаги обучения.
 *
 * Это строки, а не enum: цель может отсутствовать на экране (например, список
 * тренировок пуст и карточки просто нет) — и это нормальная ситуация, шаг
 * тогда показывается по центру без подсветки.
 */
object TutorialTargets {
    /** Префиксы ключей экранов: по ним экран вычищает свои цели при выходе. */
    const val PREFIX_MAIN = "main."
    const val PREFIX_SETTINGS = "settings."
    const val PREFIX_INTERVALS = "intervals."
    const val PREFIX_EXECUTION = "execution."

    // --- Главный экран ---
    /** Кнопка «+» в шапке: добавляет тренировку в начало списка. */
    const val ADD_TEMPLATE = "main.addTemplate"
    const val CARD = "main.card"
    const val CARD_ACTIONS = "main.cardActions"

    /**
     * «Изменить» в сводке карточки: обучение «нажимает» его, чтобы открыть
     * интервалы.
     */
    const val CARD_EDIT = "main.cardEdit"

    /**
     * Кнопка ⋮ в шапке карточки: открывает меню «Настройки тренировки /
     * Изменить интервалы / Удалить тренировку». Пункты `DropdownMenu` живут в
     * отдельном окне, поэтому цель — сама кнопка, а не пункт меню.
     */
    const val CARD_WORKOUT_SETTINGS = "main.cardWorkoutSettings"
    const val START = "main.start"

    /** Кнопка настроек в шапке: через неё обучение ведёт пользователя в настройки. */
    const val SETTINGS_ICON = "main.settingsIcon"

    // --- Настройки ---
    const val SETTINGS_NOTIFICATIONS = "settings.notifications"
    const val SETTINGS_APP_GROUP = "settings.appGroup"
    const val SETTINGS_WORKOUT_GROUP = "settings.workoutGroup"
    const val SETTINGS_HISTORY = "settings.history"
    const val SETTINGS_TUTORIAL = "settings.tutorial"

    /** Стрелка «назад»: обучение возвращает пользователя на главный экран. */
    const val SETTINGS_BACK = "settings.back"

    // --- Модалка «Интервалы» ---
    /** Лента интервалов: план прокрутки к первой строке. */
    const val INTERVALS_LIST = "intervals.list"

    /** Первая строка интервала: отсюда начинается перетаскивание. */
    const val INTERVALS_ROW = "intervals.row"

    /** Кнопка ⋮ первой строки: меню действий. */
    const val INTERVALS_ACTIONS = "intervals.actions"

    /** Блок добавления: умные пресеты, собственные интервалы и «Свой интервал». */
    const val INTERVALS_ADD = "intervals.add"

    /** Крестик листа: обучение закрывает лист и возвращается на главный. */
    const val INTERVALS_CLOSE = "intervals.close"

    // --- Экран идущей тренировки ---
    const val EXECUTION_TIMER = "execution.timer"
    const val EXECUTION_CONTROLS = "execution.controls"

    /** Подпись «свайп влево/вправо»: по ней обучение рассказывает о перелистывании. */
    const val EXECUTION_SWIPE = "execution.swipe"

    /** Кнопка паузы: обучение «нажимает» её, чтобы показать остановку отсчёта. */
    const val EXECUTION_PAUSE = "execution.pause"

    /** Та же кнопка во втором состоянии («Продолжить»): отсчёт возвращает обучение. */
    const val EXECUTION_RESUME = "execution.resume"

    /** «✕» в углу экрана: завершение тренировки с сохранением в историю. */
    const val EXECUTION_CLOSE = "execution.close"
}

/**
 * Как привести экран в состояние, в котором цель видно.
 *
 * Цель может прятаться за прокруткой (интервалы в редакторе), в свёрнутой
 * группе настроек или на другой странице пейджера. Обучение выполняет план до
 * показа подсказки: сначала [prepare] (раскрыть группу, пролистать пейджер),
 * затем [scrollToItem] (элемент ленты — к верхнему краю) и [scrollBy]
 * (довести цель до середины экрана).
 */
class TutorialScrollPlan(
    /** Асинхронная подготовка: её дожидаются до появления цели в разметке. */
    val prepare: (suspend () -> Unit)? = null,
    /** Приближение элемента ленты к экрану. */
    val scrollToItem: (suspend () -> Unit)? = null,
    /** Докрутка контейнера на смещение в пикселях — центрирование цели. */
    val scrollBy: (suspend (Float) -> Unit)? = null
)

/**
 * План для цели внутри ленты: элемент [index] подтягивается к экрану, а затем
 * обучение центрирует цель по её фактическим координатам.
 */
fun lazyListScrollPlan(
    state: LazyListState,
    index: Int,
    prepare: (suspend () -> Unit)? = null
): TutorialScrollPlan = TutorialScrollPlan(
    prepare = prepare,
    scrollToItem = { state.animateScrollToItem(index) },
    scrollBy = { offset -> state.animateScrollBy(offset, ScrollAnimationSpec) }
)

/** Сколько идёт доводка цели к середине экрана — та же, что и прокрутка списка. */
private const val SCROLL_ANIMATION_MILLIS = 240

/**
 * Спецификация прокрутки, которой обучение доводит цель до нужного места.
 *
 * Пружина по умолчанию «дотягивает» список за разное время в зависимости от
 * расстояния, а обучение ждёт окончания анимации: фиксированный быстрый tween
 * делает паузу между подсказками предсказуемой и короткой.
 */
private val ScrollAnimationSpec: AnimationSpec<Float> =
    tween(durationMillis = SCROLL_ANIMATION_MILLIS, easing = FastOutSlowInEasing)

/**
 * Координаты целей обучения (в координатах окна) плюс то, как обучение само
 * доводит пользователя до этих целей.
 *
 * Хранилище координат — `mutableStateMapOf`, поэтому обучение само
 * перерисовывается, если цель сдвинулась (прокрутка, анимация, поворот экрана).
 * Планы и действия — обычные карты: их читает только корутина обучения, а не
 * композиция, поэтому лишних рекомпозиций они не вызывают.
 */
class TutorialTargetRegistry {
    private val boundsByKey = mutableStateMapOf<String, Rect>()
    private val plansByKey = mutableMapOf<String, TutorialScrollPlan>()
    private val actionsByKey = mutableMapOf<String, () -> Unit>()

    fun update(key: String, bounds: Rect) {
        // Сравнение перед записью: при свайпе пейджера и прокрутке списка
        // `onGloballyPositioned` вызывается каждый кадр. Безусловная запись в
        // `mutableStateMapOf` создавала бы новую версию снапшота на кадр, даже
        // когда обучение не идёт и координаты никто не читает.
        if (boundsByKey[key] != bounds) {
            boundsByKey[key] = bounds
        }
    }

    /**
     * Забывает все цели экрана при его уходе из композиции: иначе в реестре
     * копятся координаты уже не существующих элементов, и следующий показ
     * обучения может подсветить «пустое место».
     */
    fun removeByPrefix(prefix: String) {
        boundsByKey.keys.filter { key -> key.startsWith(prefix) }.forEach { key ->
            boundsByKey.remove(key)
        }
        plansByKey.keys.filter { key -> key.startsWith(prefix) }.forEach { key ->
            plansByKey.remove(key)
        }
        actionsByKey.keys.filter { key -> key.startsWith(prefix) }.forEach { key ->
            actionsByKey.remove(key)
        }
    }

    fun bounds(key: String): Rect? = boundsByKey[key]

    /** План прокрутки/раскрытия для цели; `null` — цель уже видна как есть. */
    fun plan(key: String): TutorialScrollPlan? = plansByKey[key]

    /** Что «нажать», чтобы обучение перешло на другой экран; `null` — некуда. */
    fun action(key: String): (() -> Unit)? = actionsByKey[key]

    fun putPlan(key: String, plan: TutorialScrollPlan) {
        plansByKey[key] = plan
    }

    fun putAction(key: String, action: () -> Unit) {
        actionsByKey[key] = action
    }
}

/**
 * Помечает Composable как цель обучения.
 *
 * `boundsInWindow`, а не `boundsInRoot`: оверлей обучения лежит поверх всего
 * экрана, и общая система координат у него с целью — оконная.
 */
fun Modifier.tutorialTarget(registry: TutorialTargetRegistry, key: String): Modifier =
    onGloballyPositioned { coordinates ->
        registry.update(key, coordinates.boundsInWindow())
    }
