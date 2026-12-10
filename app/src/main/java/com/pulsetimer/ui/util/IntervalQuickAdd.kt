package com.pulsetimer.ui.util

import com.pulsetimer.data.entity.IntervalEntity
import com.pulsetimer.ui.theme.INTERVAL_COLOR_BERRY
import com.pulsetimer.ui.theme.INTERVAL_COLOR_MINT
import com.pulsetimer.ui.theme.normalizeIntervalColorHex
import com.pulsetimer.viewmodel.IntervalSpec

/** Названия стандартных пресетов — те же, что попадут в новые интервалы. */
internal const val QUICK_ADD_WORK_NAME = "Работа"
internal const val QUICK_ADD_REST_NAME = "Отдых"

/** Длительности по умолчанию, пока в тренировке нет подходящих интервалов. */
internal const val QUICK_ADD_DEFAULT_WORK_SECONDS = 20
internal const val QUICK_ADD_DEFAULT_REST_SECONDS = 10

/**
 * Предел пользовательских чипов.
 *
 * Колонка листа целиком не скроллится: лента занимает остаток высоты, а блок
 * добавления растёт вместе с числом чипов. Четыре пользовательских чипа — это
 * ещё два ряда по 40 dp, и лента не схлопывается даже на низком экране.
 */
internal const val QUICK_ADD_CUSTOM_LIMIT = 4

/** Допустимый диапазон длительности — как в форме настроек интервала. */
private val QUICK_ADD_SECONDS = 1..3600

/** Разделитель подписи чипа: «Работа · 45 с». */
private const val QUICK_ADD_LABEL_SEPARATOR = " · "

/** Пресет быстрого добавления: подпись чипа и готовые интервалы. */
internal data class QuickAddPreset(
    val label: String,
    val specs: List<IntervalSpec>
)

/**
 * Шаблоны блока «Добавить интервал» для текущей тренировки.
 *
 * Время не захардкожено: «Работа» и «Отдых» берут длительность, которую
 * пользователь уже задал в этой тренировке, поэтому частый сценарий «ещё один
 * такой же интервал» не требует правки секунд после добавления. Типичное
 * значение — самое частое; при равенстве частот побеждает то, что ниже в ленте
 * (последнее добавленное/изменённое). Пока подходящих интервалов нет,
 * работают прежние дефолты 20/10.
 *
 * Пользовательские интервалы показываются отдельными чипами: их можно
 * добавить в тренировку одним нажатием, не открывая форму и не вспоминая
 * длительность. Точные дубли стандартных пресетов отбрасываются, одинаковые
 * тройки «название + длительность + цвет» схлопываются, а свежие (больший
 * `orderIndex`) идут первыми.
 *
 * @param intervals интервалы текущей тренировки в порядке ленты.
 */
internal fun buildQuickAddPresets(intervals: List<IntervalEntity>): List<QuickAddPreset> {
    val workSeconds = typicalDuration(intervals, INTERVAL_COLOR_BERRY)
        ?: QUICK_ADD_DEFAULT_WORK_SECONDS
    val restSeconds = typicalDuration(intervals, INTERVAL_COLOR_MINT)
        ?: QUICK_ADD_DEFAULT_REST_SECONDS

    val workSpec = IntervalSpec(QUICK_ADD_WORK_NAME, workSeconds, INTERVAL_COLOR_BERRY)
    val restSpec = IntervalSpec(QUICK_ADD_REST_NAME, restSeconds, INTERVAL_COLOR_MINT)

    val standard = listOf(
        QuickAddPreset(
            label = QUICK_ADD_WORK_NAME + QUICK_ADD_LABEL_SEPARATOR +
                formatIntervalDuration(workSeconds),
            specs = listOf(workSpec)
        ),
        QuickAddPreset(
            label = QUICK_ADD_REST_NAME + QUICK_ADD_LABEL_SEPARATOR +
                formatIntervalDuration(restSeconds),
            specs = listOf(restSpec)
        ),
        QuickAddPreset(
            label = "$QUICK_ADD_WORK_NAME + ${QUICK_ADD_REST_NAME.lowercase()}",
            specs = listOf(workSpec, restSpec)
        )
    )

    val standardKeys = standard
        .flatMap { preset -> preset.specs }
        .map { spec -> specKey(spec.name, spec.durationSeconds, spec.colorHex) }
        .toSet()

    val custom = intervals
        .sortedWith(
            compareByDescending<IntervalEntity> { it.orderIndex }
                .thenByDescending { it.id }
        )
        .asSequence()
        .filter { interval -> interval.durationSeconds in QUICK_ADD_SECONDS }
        .filter { interval -> interval.name.isNotBlank() }
        .filterNot { interval ->
            specKey(interval.name, interval.durationSeconds, interval.colorHex) in standardKeys
        }
        .distinctBy { interval ->
            specKey(interval.name, interval.durationSeconds, interval.colorHex)
        }
        .take(QUICK_ADD_CUSTOM_LIMIT)
        .map { interval ->
            val name = interval.name.trim()
            QuickAddPreset(
                label = name + QUICK_ADD_LABEL_SEPARATOR +
                    formatIntervalDuration(interval.durationSeconds),
                specs = listOf(
                    IntervalSpec(
                        name = name,
                        durationSeconds = interval.durationSeconds,
                        colorHex = normalizeIntervalColorHex(interval.colorHex),
                        iconEmoji = interval.iconEmoji
                    )
                )
            )
        }
        .toList()

    return standard + custom
}

/** Частота и «свежесть» длительности внутри одного семейства интервалов. */
private data class DurationStat(
    val durationSeconds: Int,
    val count: Int,
    val latestOrder: Int
)

/**
 * Типичная длительность интервалов семейства [colorHex].
 *
 * Легаси-цвета приводятся к палитре эталона: записи, созданные до миграции
 * палитры, должны попадать в те же «Работу» и «Отдых», а не выпадать из
 * подбора.
 */
private fun typicalDuration(intervals: List<IntervalEntity>, colorHex: String): Int? {
    val candidates = intervals.filter { interval ->
        interval.durationSeconds in QUICK_ADD_SECONDS &&
            normalizeIntervalColorHex(interval.colorHex) == colorHex
    }
    if (candidates.isEmpty()) return null

    return candidates
        .groupBy { it.durationSeconds }
        .map { (duration, sameDuration) ->
            DurationStat(
                durationSeconds = duration,
                count = sameDuration.size,
                latestOrder = sameDuration.maxOf { it.orderIndex }
            )
        }
        .maxWithOrNull(compareBy<DurationStat> { it.count }.thenBy { it.latestOrder })
        ?.durationSeconds
}

/**
 * Ключ сравнения интервалов: название без регистра, длительность и
 * нормализованный цвет. Годится и для отсева дублей стандартных пресетов,
 * и для схлопывания одинаковых пользовательских чипов.
 */
private fun specKey(name: String, durationSeconds: Int, colorHex: String) =
    Triple(name.trim().lowercase(), durationSeconds, normalizeIntervalColorHex(colorHex))
