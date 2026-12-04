package com.pulsetimer.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Семейство значка. Цвет семейства задаёт глиф, мягкий тинт того же семейства —
 * подложку плитки.
 */
enum class WorkoutIconFamily { BERRY, PURPLE, MINT, GOLD }

/**
 * Значки тренировок.
 *
 * Набор — Material Symbols filled на сетке 24×24: один путь, одна заливка, без
 * градиентов и декора. Пульс — собственная ломаная линия из макета, поэтому
 * рисуется штрихом.
 *
 * Ключ хранится в `TemplateEntity.iconKey`; эмодзи остаётся в базе для
 * совместимости и переводится в ключ через [resolveIconKey].
 */
object WorkoutIcons {
    const val DUMBBELL = "DUMBBELL"
    const val WEIGHT = "WEIGHT"
    const val TIMER = "TIMER"
    const val TARGET = "TARGET"
    const val REPEAT = "REPEAT"
    const val BOLT = "BOLT"
    const val SPEED = "SPEED"
    const val FIRE = "FIRE"
    const val MOUNTAIN = "MOUNTAIN"
    const val PULSE = "PULSE"

    /** Порядок плиток в сетке «Настроек тренировки». */
    val keys: List<String> = listOf(
        DUMBBELL, WEIGHT, TIMER, TARGET, REPEAT, BOLT, SPEED, FIRE, MOUNTAIN, PULSE
    )

    /** Вектор значка; неизвестный ключ показывает гантель. */
    fun vector(key: String?): ImageVector =
        workoutIconVectors[key] ?: workoutIconVectors.getValue(DUMBBELL)

    /** Семейство по ключу: силовые, интервалы, темп, кардио. */
    fun familyOf(key: String?): WorkoutIconFamily = when (key) {
        DUMBBELL, WEIGHT -> WorkoutIconFamily.BERRY
        TIMER, REPEAT -> WorkoutIconFamily.PURPLE
        BOLT, SPEED, FIRE -> WorkoutIconFamily.GOLD
        else -> WorkoutIconFamily.MINT
    }
}

/**
 * Ключ значка для записи из базы.
 *
 * Новые тренировки хранят [iconKey]; у старых он равен значению по умолчанию,
 * поэтому эмодзи из `iconEmoji` переводится в ближайший ключ набора.
 */
fun resolveIconKey(iconKey: String?, iconEmoji: String?): String {
    if (iconKey in WorkoutIcons.keys) return iconKey!!
    return when (iconEmoji) {
        "🏋️" -> WorkoutIcons.DUMBBELL
        "💪" -> WorkoutIcons.WEIGHT
        "⏱️" -> WorkoutIcons.TIMER
        "🎯" -> WorkoutIcons.TARGET
        "🚴", "🔁" -> WorkoutIcons.REPEAT
        "⚡" -> WorkoutIcons.BOLT
        "🏃" -> WorkoutIcons.SPEED
        "🔥", "🥊" -> WorkoutIcons.FIRE
        "🌿", "🧘" -> WorkoutIcons.MOUNTAIN
        "❤️" -> WorkoutIcons.PULSE
        else -> WorkoutIcons.DUMBBELL
    }
}

/** Подписи значков — они же `contentDescription` плиток и строка «Выбрано». */
fun workoutIconLabel(key: String?): String = when (key) {
    WorkoutIcons.DUMBBELL -> "Гантель"
    WorkoutIcons.WEIGHT -> "Штанга"
    WorkoutIcons.TIMER -> "Таймер"
    WorkoutIcons.TARGET -> "Мишень"
    WorkoutIcons.REPEAT -> "Повтор"
    WorkoutIcons.BOLT -> "Молния"
    WorkoutIcons.SPEED -> "Скорость"
    WorkoutIcons.FIRE -> "Пламя"
    WorkoutIcons.MOUNTAIN -> "Гора"
    WorkoutIcons.PULSE -> "Пульс"
    else -> "Гантель"
}

/** Цвет глифа семейства. */
fun PulseTimerColors.familyColor(family: WorkoutIconFamily): Color = when (family) {
    WorkoutIconFamily.BERRY -> berry
    WorkoutIconFamily.PURPLE -> purple
    WorkoutIconFamily.MINT -> mint
    WorkoutIconFamily.GOLD -> gold
}

/** Мягкий тинт подложки плитки. */
fun PulseTimerColors.familyContainer(family: WorkoutIconFamily): Color = when (family) {
    WorkoutIconFamily.BERRY -> berryContainer
    WorkoutIconFamily.PURPLE -> purpleContainer
    WorkoutIconFamily.MINT -> mintContainer
    WorkoutIconFamily.GOLD -> goldContainer
}

/** Цвет глифа на тинте плитки. */
fun PulseTimerColors.familyOnContainer(family: WorkoutIconFamily): Color = when (family) {
    WorkoutIconFamily.BERRY -> berryOnContainer
    WorkoutIconFamily.PURPLE -> purpleOnContainer
    WorkoutIconFamily.MINT -> mintOnContainer
    WorkoutIconFamily.GOLD -> goldOnContainer
}

private val IconSize = 24.dp

/** Заливка цветом, который затем перекрашивает `Icon(tint = …)`. */
private fun filledIcon(name: String, path: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = IconSize,
        defaultHeight = IconSize,
        viewportWidth = 24f,
        viewportHeight = 24f
    )
        .addPath(
            pathData = addPathNodes(path),
            fill = SolidColor(Color.Black)
        )
        .build()

/** Линия без заливки: используется для собственного пути пульса. */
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
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f
        )
        .build()

private val workoutIconVectors: Map<String, ImageVector> = mapOf(
    WorkoutIcons.DUMBBELL to filledIcon(WorkoutIcons.DUMBBELL, DUMBBELL_PATH),
    WorkoutIcons.WEIGHT to filledIcon(WorkoutIcons.WEIGHT, WEIGHT_PATH),
    WorkoutIcons.TIMER to filledIcon(WorkoutIcons.TIMER, TIMER_PATH),
    WorkoutIcons.TARGET to filledIcon(WorkoutIcons.TARGET, TARGET_PATH),
    WorkoutIcons.REPEAT to filledIcon(WorkoutIcons.REPEAT, REPEAT_PATH),
    WorkoutIcons.BOLT to filledIcon(WorkoutIcons.BOLT, ELECTRIC_BOLT_PATH),
    WorkoutIcons.SPEED to filledIcon(WorkoutIcons.SPEED, SPEED_PATH),
    WorkoutIcons.FIRE to filledIcon(WorkoutIcons.FIRE, FIRE_PATH),
    WorkoutIcons.MOUNTAIN to filledIcon(WorkoutIcons.MOUNTAIN, MOUNTAIN_PATH),
    WorkoutIcons.PULSE to strokedIcon(WorkoutIcons.PULSE, PULSE_PATH)
)

/** Гантель — `fitness_center`. */
private const val DUMBBELL_PATH =
    "M13.4 21.9L12 20.5L15.55 16.95L7.05 8.45L3.5 12L2.1 10.6L3.5 9.15L2.1 7.75" +
        "L4.2 5.65L2.8 4.2L4.2 2.8L5.65 4.2L7.75 2.1L9.15 3.5L10.6 2.1L12 3.5" +
        "L8.45 7.05L16.95 15.55L20.5 12L21.9 13.4L20.5 14.85L21.9 16.25L19.8 18.35" +
        "L21.2 19.8L19.8 21.2L18.35 19.8L16.25 21.9L14.85 20.5Z"

/** Повтор — `autorenew`. */
private const val REPEAT_PATH =
    "M 5.1 16.05 Q 4.55 15.1 4.275 14.1 Q 4 13.1 4 12.05 Q 4 8.7 6.325 6.35 " +
        "Q 8.65 4 12 4 L 12.175 4 L 10.575 2.4 L 11.975 1 L 15.975 5 L 11.975 9 " +
        "L 10.575 7.6 L 12.175 6 L 12 6 Q 9.5 6 7.75 7.763 Q 6 9.526 6 12.05 " +
        "Q 6 12.7 6.15 13.325 Q 6.3 13.95 6.6 14.55 Z M 12.025 23 L 8.025 19 " +
        "L 12.025 15 L 13.425 16.4 L 11.825 18 L 12 18 Q 14.5 18 16.25 16.237 " +
        "Q 18 14.474 18 11.95 Q 18 11.3 17.85 10.675 Q 17.7 10.05 17.4 9.45 " +
        "L 18.9 7.95 Q 19.45 8.9 19.725 9.9 Q 20 10.9 20 11.95 Q 20 15.3 " +
        "17.675 17.65 Q 15.35 20 12 20 L 11.825 20 L 13.425 21.6 Z"

/** Скорость — `speed`. */
private const val SPEED_PATH =
    "M 10.45 15.5 Q 11.075 16.125 12.025 16.088 Q 12.975 16.051 13.4 15.4 L 19 7 " +
        "L 10.6 12.6 Q 9.95 13.05 9.888 13.962 Q 9.826 14.874 10.45 15.5 M 5.1 20 " +
        "Q 4.55 20 4.088 19.762 Q 3.626 19.524 3.35 19.05 Q 2.7 17.875 2.35 16.613 " +
        "Q 2 15.351 2 14 Q 2 11.925 2.788 10.1 Q 3.576 8.275 4.925 6.925 " +
        "Q 6.274 5.575 8.1 4.788 Q 9.926 4.001 12 4 Q 14.05 4 15.85 4.775 " +
        "Q 17.65 5.55 19 6.888 Q 20.35 8.226 21.15 10.013 Q 21.95 11.8 21.975 13.85 " +
        "Q 22 15.225 21.663 16.538 Q 21.326 17.851 20.625 19.05 Q 20.35 19.525 " +
        "19.888 19.763 Q 19.426 20.001 18.874 20 Z"

/** Пламя — `whatshot`. */
private const val FIRE_PATH =
    "M 12 22 Q 9.5 22 7.413 20.9 Q 5.326 19.8 3.95 17.95 L 8.05 13.85 " +
        "L 11.05 16.35 L 16 11.4 L 16 14 L 18 14 L 18 8 L 12 8 L 12 10 L 14.6 10 " +
        "L 10.95 13.65 L 7.95 11.15 L 2.9 16.2 Q 2.475 15.25 2.238 14.187 " +
        "Q 2.001 13.124 2 12 Q 2 9.925 2.788 8.1 Q 3.576 6.275 4.925 4.925 " +
        "Q 6.274 3.575 8.1 2.788 Q 9.926 2.001 12 2 Q 14.074 1.999 15.9 2.788 " +
        "Q 17.726 3.577 19.075 4.925 Q 20.424 6.273 21.213 8.1 Q 22.002 9.927 22 12 " +
        "Q 21.998 14.073 21.212 15.9 Q 20.426 17.727 19.075 19.075 " +
        "Q 17.724 20.423 15.9 21.213 Q 14.076 22.003 12 22"

/** Мишень — `track_changes`. */
private const val TARGET_PATH =
    "M 8.1 21.213 Q 6.275 20.425 4.925 19.075 Q 3.575 17.725 2.788 15.9 " +
        "Q 2.001 14.075 2 12 Q 1.999 9.925 2.788 8.1 Q 3.577 6.275 4.925 4.925 " +
        "Q 6.273 3.575 8.1 2.788 Q 9.927 2.001 12 2 L 13 2 L 13 10.275 " +
        "Q 13.45 10.55 13.725 10.988 Q 14 11.426 14 12 Q 14 12.825 13.413 13.413 " +
        "Q 12.826 14.001 12 14 Q 11.174 13.999 10.588 13.413 " +
        "Q 10.002 12.827 10 12 Q 10 11.425 10.275 10.975 Q 10.55 10.525 11 10.275 " +
        "L 11 8.125 Q 9.7 8.475 8.85 9.538 Q 8 10.601 8 12 Q 8 13.65 9.175 14.825 " +
        "Q 10.35 16 12 16 Q 13.65 16 14.825 14.825 Q 16 13.65 16 12 " +
        "Q 16 11.1 15.637 10.338 Q 15.274 9.576 14.65 9 L 16.075 7.575 " +
        "Q 16.95 8.4 17.475 9.538 Q 18 10.676 18 12 Q 18 14.5 16.25 16.25 " +
        "Q 14.5 18 12 18 Q 9.5 18 7.75 16.25 Q 6 14.5 6 12 Q 6 9.75 7.425 8.088 " +
        "Q 8.85 6.426 11 6.075 L 11 4.05 Q 8.025 4.425 6.012 6.675 " +
        "Q 3.999 8.925 4 12 Q 4 15.35 6.325 17.675 Q 8.65 20 12 20 Q 15.35 20 " +
        "17.675 17.675 Q 20 15.35 20 12 Q 20 10.275 19.325 8.775 " +
        "Q 18.65 7.275 17.475 6.175 L 18.9 4.75 Q 20.325 6.125 21.163 7.988 " +
        "Q 22.001 9.851 22 12 Q 22 14.075 21.212 15.9 Q 20.424 17.725 19.075 19.075 " +
        "Q 17.726 20.425 15.9 21.213 Q 14.074 22.001 12 22 " +
        "Q 9.926 21.999 8.1 21.212"

/** Таймер — `av_timer`. */
private const val TIMER_PATH =
    "M 8.513 20.288 Q 6.875 19.575 5.65 18.35 Q 4.425 17.125 3.713 15.487 " +
        "Q 3.001 13.849 3 12 Q 3 10.9 3.25 9.863 Q 3.5 8.826 3.975 7.913 Q 4.45 7 " +
        "5.113 6.213 Q 5.776 5.426 6.6 4.8 L 13.4 11.6 L 12 13 L 6.6 7.6 " +
        "Q 5.85 8.5 5.425 9.613 Q 5 10.726 5 12 Q 5 14.9 7.05 16.95 Q 9.1 19 12 19 " +
        "Q 14.9 19 16.95 16.95 Q 19 14.9 19 12 Q 19 9.325 17.287 7.388 " +
        "Q 15.574 5.451 13 5.1 L 13 7 L 11 7 L 11 3 L 12 3 Q 13.85 3 15.488 3.713 " +
        "Q 17.126 4.426 18.35 5.65 Q 19.574 6.874 20.288 8.513 Q 21.002 10.152 21 12 " +
        "Q 20.998 13.848 20.288 15.488 Q 19.578 17.128 18.35 18.35 " +
        "Q 17.122 19.572 15.487 20.288 Q 13.852 21.004 12 21 " +
        "Q 10.148 20.996 8.512 20.288 M 6.287 12.713 Q 6 12.425 6 12 Q 6 11.575 " +
        "6.288 11.288 Q 6.576 11.001 7 11 Q 7.424 10.999 7.713 11.288 " +
        "Q 8.002 11.577 8 12 Q 7.998 12.423 7.712 12.713 Q 7.426 13.003 7 13 " +
        "Q 6.574 12.997 6.288 12.712 M 11.288 17.712 Q 11 17.426 11 17 " +
        "Q 11 16.574 11.288 16.288 Q 11.576 16.002 12 16 Q 12.424 15.998 " +
        "12.713 16.288 Q 13.002 16.578 13 17 Q 12.998 17.422 12.712 17.713 " +
        "Q 12.426 18.004 12 18 Q 11.574 17.996 11.288 17.712 M 16.288 12.712 " +
        "Q 16 12.425 16 12 Q 16 11.575 16.288 11.288 Q 16.576 11.001 17 11 " +
        "Q 17.424 10.999 17.713 11.288 Q 18.002 11.577 18 12 Q 17.998 12.423 " +
        "17.712 12.713 Q 17.426 13.003 17 13 Q 16.574 12.997 16.288 12.712"

/** Штанга — `weight`. */
private const val WEIGHT_PATH =
    "M 12 7 Q 12.425 7 12.713 6.712 Q 13.001 6.424 13 6 Q 12.999 5.576 12.712 5.288 " +
        "Q 12.425 5 12 5 Q 11.575 5 11.288 5.288 Q 11.001 5.576 11 6 Q 10.999 6.424 " +
        "11.288 6.713 Q 11.577 7.002 12 7 M 14.825 7 L 16.575 7 Q 17.325 7 17.875 7.5 " +
        "Q 18.425 8 18.55 8.725 L 19.975 18.725 Q 20.1 19.625 19.513 20.313 " +
        "Q 18.926 21.001 18 21 L 6 21 Q 5.075 21 4.487 20.313 Q 3.899 19.626 " +
        "4.025 18.725 L 5.45 8.725 Q 5.575 8 6.125 7.5 Q 6.675 7 7.425 7 L 9.175 7 " +
        "Q 9.1 6.75 9.05 6.513 Q 9 6.276 9 6 Q 9 4.75 9.875 3.875 Q 10.75 3 12 3 " +
        "Q 13.25 3 14.125 3.875 Q 15 4.75 15 6 Q 15 6.275 14.95 6.513 " +
        "Q 14.9 6.751 14.825 7"

/** Молния — `electric_bolt`. */
private const val ELECTRIC_BOLT_PATH =
    "M 7 22 L 11 14.5 L 3 13.5 L 15 2 L 17 2 L 13 9.5 L 21 10.5 L 9 22 Z"

/** Гора — `landscape`. */
private const val MOUNTAIN_PATH =
    "M 1 18 L 7 10 L 11.5 16 L 14.025 16 L 10.25 11 L 14 6 L 23 18 Z"

/** Пульс — собственная линия из макета, рисуется штрихом. */
private const val PULSE_PATH =
    "M 2 12 L 7 12 L 9.5 7 L 13 17 L 15.5 12 L 22 12"
