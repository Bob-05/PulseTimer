package com.pulsetimer.ui.tutorial

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.pulsetimer.ui.theme.AppIcons
import com.pulsetimer.ui.theme.WorkoutIcons

/**
 * Значок шага обучения.
 *
 * Семантика, а не картинка: эмодзи из подсказок убраны, потому что у каждого
 * символа свой рендер и он выпадает из системы значков приложения. Конкретный
 * вектор подбирает [TutorialIcons.vector].
 */
enum class TutorialIcon {
    /** Вступление и рассказ о самой тренировке — линия пульса. */
    PULSE,

    /** Добавление тренировки или интервала. */
    ADD,

    /** Карточка тренировки. */
    CARD,

    /** Меню действий. */
    MENU,

    /** Список интервалов. */
    INTERVALS,

    /** Возврат на предыдущий экран. */
    BACK,

    /** Настройки приложения. */
    SETTINGS,

    /** Уведомления. */
    NOTIFICATIONS,

    /** Оформление: тема, фон, анимации. */
    APPEARANCE,

    /** Звук и голосовые подсказки. */
    SOUND,

    /** Параметры тренировки. */
    WORKOUT,

    /** История тренировок. */
    HISTORY,

    /** Повтор обучения. */
    TUTORIAL,

    /** Запуск тренировки. */
    START,

    /** Идущий отсчёт. */
    TIMER,

    /** Перелистывание интервалов. */
    SWIPE,

    /** Кнопки управления тренировкой. */
    CONTROLS,

    /** Пауза. */
    PAUSE,

    /** Завершение тренировки. */
    FINISH,

    /** Шаг пройден, обучение завершено. */
    DONE
}

/**
 * Векторы значков обучения.
 *
 * Где в `material-icons-core`, [WorkoutIcons] или [AppIcons] уже есть подходящий
 * глиф — берётся он, новые пути не рисуются. Остальное — собственные штриховые
 * значки на сетке 24×24: один штрих 2 dp со скруглёнными концами, без заливки,
 * без декора. Стиль совпадает с линией пульса из [WorkoutIcons], а цвет, как и
 * у системных иконок, задаёт `Icon(tint = …)`.
 */
object TutorialIcons {

    /** Вектор значка шага. Набор закрыт перечислением, поэтому ключ всегда есть. */
    fun vector(icon: TutorialIcon): ImageVector = vectors.getValue(icon)
}

/** Размер значка по умолчанию — как у `Icons.*`. */
private val IconSize = 24.dp

/** Штрих без заливки: круглые концы и стыки, ширина линии 2 dp на сетке 24×24. */
private fun strokedIcon(name: String, path: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = IconSize,
        defaultHeight = IconSize,
        viewportWidth = 24f,
        viewportHeight = 24f
    )
        .addPath(
            pathData = addPathNodes(path),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
        .build()

private val vectors: Map<TutorialIcon, ImageVector> = mapOf(
    TutorialIcon.PULSE to WorkoutIcons.vector(WorkoutIcons.PULSE),
    TutorialIcon.ADD to Icons.Default.Add,
    TutorialIcon.CARD to strokedIcon("TutorialCard", CARD_PATH),
    TutorialIcon.MENU to Icons.Default.MoreVert,
    TutorialIcon.INTERVALS to strokedIcon("TutorialIntervals", INTERVALS_PATH),
    TutorialIcon.BACK to Icons.AutoMirrored.Filled.ArrowBack,
    TutorialIcon.SETTINGS to Icons.Default.Settings,
    TutorialIcon.NOTIFICATIONS to strokedIcon("TutorialNotifications", NOTIFICATIONS_PATH),
    TutorialIcon.APPEARANCE to strokedIcon("TutorialAppearance", APPEARANCE_PATH),
    TutorialIcon.SOUND to strokedIcon("TutorialSound", SOUND_PATH),
    TutorialIcon.WORKOUT to WorkoutIcons.vector(WorkoutIcons.DUMBBELL),
    TutorialIcon.HISTORY to strokedIcon("TutorialHistory", HISTORY_PATH),
    TutorialIcon.TUTORIAL to WorkoutIcons.vector(WorkoutIcons.TARGET),
    TutorialIcon.START to Icons.Default.PlayArrow,
    TutorialIcon.TIMER to WorkoutIcons.vector(WorkoutIcons.TIMER),
    TutorialIcon.SWIPE to strokedIcon("TutorialSwipe", SWIPE_PATH),
    TutorialIcon.CONTROLS to strokedIcon("TutorialControls", CONTROLS_PATH),
    TutorialIcon.PAUSE to AppIcons.Pause,
    TutorialIcon.FINISH to Icons.Default.Close,
    TutorialIcon.DONE to Icons.Default.Check
)

/** Карточка: скруглённая рамка и две строки содержимого. */
private const val CARD_PATH =
    "M7 5 L17 5 C18.66 5 20 6.34 20 8 L20 16 C20 17.66 18.66 19 17 19 L7 19 " +
        "C5.34 19 4 17.66 4 16 L4 8 C4 6.34 5.34 5 7 5 Z " +
        "M8 10 L16 10 M8 14 L13 14"

/** Список интервалов: три строки с маркерами. */
private const val INTERVALS_PATH =
    "M5 7 L5.01 7 M9 7 L20 7 M5 12 L5.01 12 M9 12 L20 12 M5 17 L5.01 17 M9 17 L20 17"

/** Колокольчик уведомлений. */
private const val NOTIFICATIONS_PATH =
    "M12 4 C8.7 4 6 6.7 6 10 L6 13.5 L4.5 16 L19.5 16 L18 13.5 L18 10 " +
        "C18 6.7 15.3 4 12 4 Z M9.5 19 C10.15 20.4 13.85 20.4 14.5 19"

/** Палитра оформления: круг и четыре мазка. */
private const val APPEARANCE_PATH =
    "M12 4 C16.42 4 20 7.58 20 12 C20 16.42 16.42 20 12 20 " +
        "C7.58 20 4 16.42 4 12 C4 7.58 7.58 4 12 4 Z " +
        "M8 9.5 L8.01 9.5 M14.5 8 L14.51 8 M16 13 L16.01 13 M9 15.5 L9.01 15.5"

/** Громкоговоритель со звуковой волной. */
private const val SOUND_PATH =
    "M4 9.5 L7.5 9.5 L11.5 6 L11.5 18 L7.5 14.5 L4 14.5 Z " +
        "M15 9.5 Q16.8 12 15 14.5 M17.5 7.5 Q20.8 12 17.5 16.5"

/** История: циферблат со стрелками. */
private const val HISTORY_PATH =
    "M12 4 C16.42 4 20 7.58 20 12 C20 16.42 16.42 20 12 20 " +
        "C7.58 20 4 16.42 4 12 C4 7.58 7.58 4 12 4 Z " +
        "M12 8 L12 12.5 L15 14.5"

/** Перелистывание интервалов: две стрелки влево и вправо. */
private const val SWIPE_PATH =
    "M4 12 L20 12 M7 9 L4 12 L7 15 M17 9 L20 12 L17 15"

/** Управление: три полосы с ползунками. */
private const val CONTROLS_PATH =
    "M4 7 L8 7 M12 7 L20 7 M10 5 L10 9 " +
        "M4 12 L13 12 M17 12 L20 12 M15 10 L15 14 " +
        "M4 17 L6 17 M10 17 L20 17 M8 15 L8 19"
