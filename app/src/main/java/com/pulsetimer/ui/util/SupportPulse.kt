package com.pulsetimer.ui.util

import android.content.Context
import android.provider.Settings
import kotlin.math.PI
import kotlin.math.sin

/**
 * Пульс сердца для кнопки поддержки проекта в настройках.
 *
 * Тематика PulseTimer — пульс и интервалы, поэтому кнопку поддержки
 * сопровождает сердце с ударом: три спокойных удара, когда строка появляется
 * на экране, затем отдых. Конечное число ударов (вместо бесконечной анимации)
 * привлекает внимание, но не оставляет на экране постоянное движение.
 *
 * Все расчёты — чистые функции от доли цикла: их можно проверить JVM-тестом
 * без Compose. В UI прогресс анимации читается внутри `graphicsLayer {}`,
 * поэтому кадры не вызывают рекомпозицию строки.
 */

/** Длительность одного удара сердца — 1400 мс, спокойный пульс около 43 уд/мин. */
const val SUPPORT_PULSE_BEAT_MILLIS = 1400

/** Сколько ударов сердце делает, когда строка поддержки появляется на экране. */
const val SUPPORT_PULSE_BEATS = 3

/** Доля цикла, за которую кольцо-пульс успевает появиться и погаснуть. */
private const val SUPPORT_PULSE_RING_SPAN = 0.55f

/** Максимальный масштаб сердца в первый и второй «тук». */
private const val SUPPORT_PULSE_LOUD_BEAT_SCALE = 1.18f
private const val SUPPORT_PULSE_SOFT_BEAT_SCALE = 1.09f

/** Куда и насколько расходится кольцо-пульс за удар и каким стартует. */
private const val SUPPORT_PULSE_RING_MAX_SCALE = 1.5f
private const val SUPPORT_PULSE_RING_MAX_ALPHA = 0.45f

/**
 * Масштаб сердца в момент [cycleProgress] внутри одного удара (0..1).
 *
 * Двойной «тук-тук»: сильный удар в первые 12 % цикла, короткий второй — на
 * 26–34 %, остальное время сердце отдыхает. Границы сегментов сглажены
 * smoothstep, поэтому на стыках нет рывков. Начало и конец цикла — масштаб 1,
 * так что повтор цикла и финальный кадр выглядят как статичное сердце.
 */
fun supportHeartScale(cycleProgress: Float): Float {
    val p = cycleProgress.mod(1f)
    return when {
        p < 0.12f -> lerp(1f, SUPPORT_PULSE_LOUD_BEAT_SCALE, smoothstep(p / 0.12f))
        p < 0.26f -> lerp(
            SUPPORT_PULSE_LOUD_BEAT_SCALE,
            1f,
            smoothstep((p - 0.12f) / 0.14f)
        )
        p < 0.34f -> lerp(1f, SUPPORT_PULSE_SOFT_BEAT_SCALE, smoothstep((p - 0.26f) / 0.08f))
        p < 0.48f -> lerp(
            SUPPORT_PULSE_SOFT_BEAT_SCALE,
            1f,
            smoothstep((p - 0.34f) / 0.14f)
        )
        else -> 1f
    }
}

/** Масштаб кольца-пульса: от размера сердца до [SUPPORT_PULSE_RING_MAX_SCALE]. */
fun supportPulseRingScale(cycleProgress: Float): Float {
    val q = ringSpanProgress(cycleProgress)
    return 1f + (SUPPORT_PULSE_RING_MAX_SCALE - 1f) * q
}

/**
 * Прозрачность кольца-пульса: 0 в начале и конце удара, максимум в середине.
 *
 * Нули на краях важны: в покое кольцо не видно, поэтому статичный кадр при
 * отключённых анимациях и финальный кадр после серии ударов совпадают.
 */
fun supportPulseRingAlpha(cycleProgress: Float): Float {
    val q = ringSpanProgress(cycleProgress)
    if (q <= 0f || q >= 1f) return 0f
    return SUPPORT_PULSE_RING_MAX_ALPHA * sin(PI.toFloat() * q)
}

/**
 * Включены ли анимации в системе.
 *
 * «Удаление анимаций» в настройках доступности выставляет масштаб анимаций в 0.
 * В этом случае сердце остаётся статичным: движение не должно быть
 * единственным способом заметить кнопку — подпись «Поддержать» видна всегда.
 */
fun isSupportPulseEnabled(animatorDurationScale: Float): Boolean = animatorDurationScale > 0f

/**
 * Системный масштаб анимаций (`Settings.Global.ANIMATOR_DURATION_SCALE`).
 *
 * Если настройку не удалось прочитать, считаем анимации включёнными: лучше
 * показать привычное поведение, чем уронить экран настроек.
 */
fun readAnimatorDurationScale(context: Context): Float = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
}.getOrDefault(1f)

private fun ringSpanProgress(cycleProgress: Float): Float =
    (cycleProgress.mod(1f) / SUPPORT_PULSE_RING_SPAN).coerceIn(0f, 1f)

private fun smoothstep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

private fun lerp(from: Float, to: Float, fraction: Float): Float =
    from + (to - from) * fraction
