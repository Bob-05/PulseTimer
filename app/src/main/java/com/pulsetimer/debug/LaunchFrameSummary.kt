package com.pulsetimer.debug

import java.util.Locale

/**
 * Замеры одного кадра из `FrameMetrics`, микросекунды.
 *
 * Отдельный тип, а не `FrameMetrics` напрямую: агрегацию нужно проверять обычным
 * JVM-тестом, без устройства и Android API.
 */
data class FrameSample(
    val total: Long,
    val animation: Long,
    val layout: Long,
    val draw: Long,
    val sync: Long,
    val command: Long,
    val swap: Long,
    val gpu: Long
) {
    /** Работа главного потока: анимация, измерение и запись DisplayList. */
    val mainThread: Long get() = animation + layout + draw

    /** Работа RenderThread и GPU: синхронизация, команды, обмен буферами. */
    val renderThread: Long get() = sync + command + swap + gpu
}

/**
 * Сводка кадров окна запуска.
 *
 * Порог «рывка» считается от реального периода обновления экрана, а не от
 * 16.7 мс: на 120 Гц бюджет кадра 8.3 мс, и кадр 12 мс там уже пропущен, хотя
 * на 60 Гц он в норме.
 */
class LaunchFrameSummary(
    private val samples: List<FrameSample>,
    private val vsyncMicros: Long
) {

    val frameCount: Int get() = samples.size

    /** Кадр дольше периода обновления — vsync пропущен, виден рывок. */
    val jankyCount: Int
        get() = samples.count { it.total > vsyncMicros }

    /** Кадр дольше двух периодов — полноценный пропуск кадра. */
    val missedCount: Int
        get() = samples.count { it.total > vsyncMicros * 2 }

    /**
     * Что съедало кадры: главный поток или RenderThread/GPU.
     *
     * Кадр относят к виновнику, если его вклад больше 3/4 бюджета: при 8.3 мс
     * это 6.2 мс одной фазы — уже гарантированный пропуск.
     */
    val mainThreadBoundFrames: Int
        get() = samples.count { it.mainThread * 4 >= vsyncMicros * 3 }

    val renderThreadBoundFrames: Int
        get() = samples.count {
            it.renderThread * 4 >= vsyncMicros * 3 && it.mainThread * 4 < vsyncMicros * 3
        }

    /** Готовая строка для logcat: одна запись вместо сотни. */
    fun report(reason: String): String {
        if (samples.isEmpty()) return "launch window ($reason): no frames captured"
        val totals = samples.map { it.total }
        val main = samples.map { it.mainThread }
        val render = samples.map { it.renderThread }
        val worst = samples.maxByOrNull { it.total }!!
        val worstOwner = if (worst.mainThread * 4 >= vsyncMicros * 3) "main" else "render"
        return buildString {
            append("launch window ($reason): ")
            append("frames=$frameCount ")
            append("vsync=").append(ms(vsyncMicros)).append("ms ")
            append("janky=$jankyCount ").append("missed=$missedCount ")
            append("mainBound=$mainThreadBoundFrames renderBound=$renderThreadBoundFrames | ")
            append("total p50=").append(ms(percentile(totals, 50)))
            append(" p90=").append(ms(percentile(totals, 90)))
            append(" max=").append(ms(percentile(totals, 100))).append("ms | ")
            append("main p50: animation=").append(ms(percentile(samples.map { it.animation }, 50)))
            append(" layout=").append(ms(percentile(samples.map { it.layout }, 50)))
            append(" draw=").append(ms(percentile(samples.map { it.draw }, 50))).append(" | ")
            append("render p50: sync=").append(ms(percentile(samples.map { it.sync }, 50)))
            append(" command=").append(ms(percentile(samples.map { it.command }, 50)))
            append(" swap=").append(ms(percentile(samples.map { it.swap }, 50)))
            append(" gpu=").append(ms(percentile(samples.map { it.gpu }, 50))).append("ms | ")
            append("worst=").append(ms(worst.total)).append("ms ($worstOwner) ")
            append("main p50=").append(ms(percentile(main, 50)))
            append(" render p50=").append(ms(percentile(render, 50))).append("ms")
        }
    }

    private companion object {
        /** Ближайший ранг: для окна в десятки кадров интерполяция не нужна. */
        fun percentile(values: List<Long>, percent: Int): Long {
            if (values.isEmpty()) return 0L
            val sorted = values.sorted()
            val rank = ((percent / 100.0) * sorted.size).toInt()
            return sorted[rank.coerceIn(0, sorted.lastIndex)]
        }

        fun ms(micros: Long): String = String.format(Locale.US, "%.1f", micros / 1000.0)
    }
}
