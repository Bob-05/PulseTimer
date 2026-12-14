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
 * Набор на сетке 24×24: один путь, одна заливка, без градиентов и декора.
 * Большинство глифов — Material (`local_fire_department`, `bolt`,
 * `fitness_center`, `autorenew`, `speed`, `landscape`, Material Symbols
 * `timer` и `target`). Гантель и турник нарисованы вручную в той же манере:
 * компактная горизонтальная гантель, диагональная штанга и висящий на
 * перекладине человек. Пульс — собственная ломаная линия из макета, поэтому
 * рисуется штрихом.
 *
 * Ключ хранится в `TemplateEntity.iconKey`; эмодзи остаётся в базе для
 * совместимости и переводится в ключ через [resolveIconKey].
 */
object WorkoutIcons {
    const val DUMBBELL = "DUMBBELL"
    const val WEIGHT = "WEIGHT"
    const val PULLUP = "PULLUP"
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
        DUMBBELL, WEIGHT, PULLUP, TIMER, TARGET, REPEAT, BOLT, SPEED, FIRE, MOUNTAIN, PULSE
    )

    /** Вектор значка; неизвестный ключ показывает гантель. */
    fun vector(key: String?): ImageVector =
        workoutIconVectors[key] ?: workoutIconVectors.getValue(DUMBBELL)

    /** Семейство по ключу: силовые, интервалы, темп, кардио. */
    fun familyOf(key: String?): WorkoutIconFamily = when (key) {
        DUMBBELL, WEIGHT, PULLUP -> WorkoutIconFamily.BERRY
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
    WorkoutIcons.PULLUP -> "Турник"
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
    WorkoutIcons.PULLUP to filledIcon(WorkoutIcons.PULLUP, PULLUP_PATH),
    WorkoutIcons.TIMER to filledIcon(WorkoutIcons.TIMER, TIMER_PATH),
    WorkoutIcons.TARGET to filledIcon(WorkoutIcons.TARGET, TARGET_PATH),
    WorkoutIcons.REPEAT to filledIcon(WorkoutIcons.REPEAT, REPEAT_PATH),
    WorkoutIcons.BOLT to filledIcon(WorkoutIcons.BOLT, BOLT_PATH),
    WorkoutIcons.SPEED to filledIcon(WorkoutIcons.SPEED, SPEED_PATH),
    WorkoutIcons.FIRE to filledIcon(WorkoutIcons.FIRE, FIRE_PATH),
    WorkoutIcons.MOUNTAIN to filledIcon(WorkoutIcons.MOUNTAIN, MOUNTAIN_PATH),
    WorkoutIcons.PULSE to strokedIcon(WorkoutIcons.PULSE, PULSE_PATH)
)

/**
 * Гантель — собственная горизонтальная гантель на сетке 24×24: короткая рукоять
 * и два утяжелителя с торцевыми блинами. Намеренно уже штанги (16 против 22),
 * чтобы значки не путались: гантель — компактная, штанга — длинная.
 */
private const val DUMBBELL_PATH =
    "M 4.9 8.6 L 5.1 8.6 Q 6 8.6 6 9.5 L 6 14.5 Q 6 15.4 5.1 15.4 L 4.9 15.4 " +
        "Q 4 15.4 4 14.5 L 4 9.5 Q 4 8.6 4.9 8.6 Z " +
        "M 7.5 5.4 L 8.1 5.4 Q 9.6 5.4 9.6 6.9 L 9.6 17.1 Q 9.6 18.6 8.1 18.6 L 7.5 18.6 " +
        "Q 6 18.6 6 17.1 L 6 6.9 Q 6 5.4 7.5 5.4 Z " +
        "M 9.6 10.3 L 14.4 10.3 L 14.4 13.7 L 9.6 13.7 Z " +
        "M 15.9 5.4 L 16.5 5.4 Q 18 5.4 18 6.9 L 18 17.1 Q 18 18.6 16.5 18.6 L 15.9 18.6 " +
        "Q 14.4 18.6 14.4 17.1 L 14.4 6.9 Q 14.4 5.4 15.9 5.4 Z " +
        "M 18.9 8.6 L 19.1 8.6 Q 20 8.6 20 9.5 L 20 14.5 Q 20 15.4 19.1 15.4 L 18.9 15.4 " +
        "Q 18 15.4 18 14.5 L 18 9.5 Q 18 8.6 18.9 8.6 Z"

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

/**
 * Пламя — Material `local_fire_department`: огонь с вырезанным внутренним
 * языком. Прежний `whatshot` был пламенем в круге и читался как «огонь в
 * кольце», поэтому заменён.
 */
private const val FIRE_PATH =
    "M 16 6 L 15.56 6.55 C 14.38 8.02 12 7.19 12 5.3 L 12 2 C 12 2 4 6 4 13 " +
        "C 4 15.92 5.56 18.47 7.89 19.86 C 7.33 19.07 7 18.1 7 17.06 " +
        "C 7 15.74 7.52 14.5 8.47 13.56 L 12 10.1 L 15.53 13.57 " +
        "C 16.48 14.5 17 15.74 17 17.07 C 17 18.09 16.69 19.03 16.15 19.82 " +
        "C 18.04 18.67 19.44 16.76 19.86 14.52 C 20.52 10.97 18.79 7.62 16 6 Z " +
        "M 12 12.9 L 9.87 14.99 C 9.31 15.55 9 16.28 9 17.06 C 9 18.68 10.35 20 12 20 " +
        "C 13.65 20 15 18.68 15 17.06 C 15 16.28 14.69 15.54 14.13 14.99 L 12 12.9 Z"

/**
 * Мишень — Material Symbols `target` (filled): три кольца и точка в центре.
 * Прежний `track_changes` с каплей-стрелкой на 24 dp читался хуже.
 */
private const val TARGET_PATH =
    "M 8.1 21.21 Q 6.28 20.43 4.92 19.07 Q 3.58 17.73 2.79 15.9 Q 2 14.07 2 12 " +
        "Q 2 9.93 2.79 8.1 Q 3.58 6.28 4.92 4.92 Q 6.28 3.58 8.1 2.79 Q 9.93 2 12 2 " +
        "Q 14.07 2 15.9 2.79 Q 17.73 3.58 19.07 4.92 Q 20.43 6.28 21.21 8.1 " +
        "Q 22 9.93 22 12 Q 22 14.07 21.21 15.9 Q 20.43 17.73 19.07 19.07 " +
        "Q 17.73 20.43 15.9 21.21 Q 14.07 22 12 22 Q 9.93 22 8.1 21.21 Z " +
        "M 18.02 18.02 Q 20.5 15.55 20.5 12 Q 20.5 8.45 18.02 5.97 Q 15.55 3.5 12 3.5 " +
        "Q 8.45 3.5 5.97 5.97 Q 3.5 8.45 3.5 12 Q 3.5 15.55 5.97 18.02 Q 8.45 20.5 12 20.5 " +
        "Q 15.55 20.5 18.02 18.02 Z " +
        "M 7.75 16.25 Q 6 14.5 6 12 Q 6 9.5 7.75 7.75 Q 9.5 6 12 6 Q 14.5 6 16.25 7.75 " +
        "Q 18 9.5 18 12 Q 18 14.5 16.25 16.25 Q 14.5 18 12 18 Q 9.5 18 7.75 16.25 Z " +
        "M 15.19 15.19 Q 16.5 13.88 16.5 12 Q 16.5 10.12 15.19 8.81 Q 13.88 7.5 12 7.5 " +
        "Q 10.12 7.5 8.81 8.81 Q 7.5 10.12 7.5 12 Q 7.5 13.88 8.81 15.19 " +
        "Q 10.12 16.5 12 16.5 Q 13.88 16.5 15.19 15.19 Z " +
        "M 10.59 13.41 Q 10 12.82 10 12 Q 10 11.18 10.59 10.59 Q 11.18 10 12 10 " +
        "Q 12.82 10 13.41 10.59 Q 14 11.18 14 12 Q 14 12.82 13.41 13.41 " +
        "Q 12.82 14 12 14 Q 11.18 14 10.59 13.41 Z"

/**
 * Таймер — Material Symbols `timer` (outline): кольцо циферблата, заводная
 * головка, боковая кнопка и стрелка. Прежний `av_timer` с точками по кругу на
 * 24 dp не читался как секундомер.
 */
private const val TIMER_PATH =
    "M 9 2.5 L 9 1 L 15 1 L 15 2.5 L 9 2.5 Z " +
        "M 11.25 13.68 L 12.75 13.68 L 12.75 7.92 L 11.25 7.92 L 11.25 13.68 Z " +
        "M 8.51 21.26 Q 6.88 20.55 5.65 19.32 Q 4.42 18.1 3.71 16.46 Q 3 14.82 3 12.97 " +
        "Q 3 11.12 3.71 9.49 Q 4.42 7.85 5.65 6.62 Q 6.88 5.4 8.51 4.69 " +
        "Q 10.15 3.98 12 3.98 Q 13.68 3.98 15.15 4.54 Q 16.62 5.1 17.77 6.1 " +
        "L 19.05 4.83 L 20.1 5.88 L 18.82 7.15 Q 19.73 8.15 20.36 9.57 " +
        "Q 21 11 21 12.97 Q 21 14.82 20.29 16.46 Q 19.57 18.1 18.35 19.32 " +
        "Q 17.12 20.55 15.49 21.26 Q 13.85 21.98 12 21.98 Q 10.15 21.98 8.51 21.26 Z " +
        "M 17.31 18.29 Q 19.5 16.1 19.5 12.97 Q 19.5 9.85 17.31 7.66 Q 15.12 5.47 12 5.47 " +
        "Q 8.88 5.47 6.69 7.66 Q 4.5 9.85 4.5 12.97 Q 4.5 16.1 6.69 18.29 " +
        "Q 8.88 20.48 12 20.48 Q 15.12 20.48 17.31 18.29 Z"

/**
 * Штанга — Material `fitness_center`: диагональный гриф с двумя блинами на
 * каждом конце — тот же силуэт, что в Figma-плитке «Гантель». Диагональ
 * отличает её от горизонтальной гантели. Ключ `WEIGHT` исторический (раньше
 * здесь была гиря Material `weight`), но значение в базе менять нельзя: на него
 * завязаны старые записи, поэтому подпись «Штанга» совпадает с рисунком.
 */
private const val WEIGHT_PATH =
    "M 13.4 21.9 L 12 20.5 L 15.55 16.95 L 7.05 8.45 L 3.5 12 L 2.1 10.6 L 3.5 9.15 " +
        "L 2.1 7.75 L 4.2 5.65 L 2.8 4.2 L 4.2 2.8 L 5.65 4.2 L 7.75 2.1 L 9.15 3.5 " +
        "L 10.6 2.1 L 12 3.5 L 8.45 7.05 L 16.95 15.55 L 20.5 12 L 21.9 13.4 " +
        "L 20.5 14.85 L 21.9 16.25 L 19.8 18.35 L 21.2 19.8 L 19.8 21.2 " +
        "L 18.35 19.8 L 16.25 21.9 L 14.85 20.5 Z"

/**
 * Турник — собственная пиктограмма для калистеники на сетке 24×24: перекладина
 * во всю ширину, руки вверх к перекладине, голова между руками, туловище и две
 * ноги внизу. Собран из простых фигур (полоски со скруглёнными концами, круг,
 * скруглённые прямоугольники), одну заливку задаёт `Icon(tint = …)`.
 */
private const val PULLUP_PATH =
    "M 2.75 2.5 L 21.25 2.5 Q 22.5 2.5 22.5 3.75 Q 22.5 5 21.25 5 L 2.75 5 " +
        "Q 1.5 5 1.5 3.75 Q 1.5 2.5 2.75 2.5 Z " +
        "M 5.95 3.78 L 8.35 11.33 A 1.1 1.1 0 0 0 10.45 10.67 L 8.05 3.12 " +
        "A 1.1 1.1 0 0 0 5.95 3.78 Z " +
        "M 15.95 3.12 L 13.55 10.67 A 1.1 1.1 0 0 0 15.65 11.33 L 18.05 3.78 " +
        "A 1.1 1.1 0 0 0 15.95 3.12 Z " +
        "M 13.95 8.9 A 1.95 1.95 0 0 1 10.05 8.9 A 1.95 1.95 0 0 1 13.95 8.9 Z " +
        "M 11.3 11.4 L 12.7 11.4 Q 14.3 11.4 14.3 13 L 14.3 15 Q 14.3 16.6 12.7 16.6 L 11.3 16.6 " +
        "Q 9.7 16.6 9.7 15 L 9.7 13 Q 9.7 11.4 11.3 11.4 Z " +
        "M 10.28 16.37 L 9.33 20.37 A 1 1 0 0 0 11.27 20.83 L 12.22 16.83 " +
        "A 1 1 0 0 0 10.28 16.37 Z " +
        "M 11.78 16.83 L 12.73 20.83 A 1 1 0 0 0 14.67 20.37 L 13.72 16.37 " +
        "A 1 1 0 0 0 11.78 16.83 Z"

/**
 * Молния — Material `bolt`: одна вертикальная молния. Прежний `electric_bolt`
 * рисовал две скрещённые стрелки и на 24 dp сливался в пятно.
 */
private const val BOLT_PATH =
    "M 11 21 L 10 21 L 11 14 L 7.5 14 C 6.92 14 6.93 13.68 7.12 13.34 " +
        "C 7.31 13 7.17 13.26 7.19 13.22 C 8.48 10.94 10.42 7.54 13 3 L 14 3 " +
        "L 13 10 L 16.5 10 C 16.99 10 17.06 10.33 16.97 10.51 L 16.9 10.66 " +
        "C 12.96 17.55 11 21 11 21 Z"

/** Гора — `landscape`. */
private const val MOUNTAIN_PATH =
    "M 1 18 L 7 10 L 11.5 16 L 14.025 16 L 10.25 11 L 14 6 L 23 18 Z"

/** Пульс — собственная линия из макета, рисуется штрихом. */
private const val PULSE_PATH =
    "M 2 12 L 7 12 L 9.5 7 L 13 17 L 15.5 12 L 22 12"
