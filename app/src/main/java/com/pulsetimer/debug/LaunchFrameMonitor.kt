package com.pulsetimer.debug

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import android.view.WindowManager
import androidx.annotation.RequiresApi

/**
 * Снимает кадровые метрики окна в окне анимации запуска и печатает одну сводку.
 *
 * Зачем свой слушатель, а не Perfetto снаружи: нужен ответ «какой кадр съеден и
 * кем» именно в интервале 0–900 мс, без ручной записи трейса. `FrameMetrics`
 * отдаёт и длительность кадра, и разбивку по фазам, поэтому сводка сразу
 * говорит, виноват главный поток (композиция/лейаут) или RenderThread/GPU.
 *
 * Включается только для debuggable-сборки: в релизе слушатель не ставится.
 */
@RequiresApi(Build.VERSION_CODES.N)
class LaunchFrameMonitor private constructor(
    private val vsyncMicros: Long
) : Window.OnFrameMetricsAvailableListener {

    private val samples = ArrayList<FrameSample>(MAX_FRAMES)
    private var window: Window? = null
    private var finished = false

    override fun onFrameMetricsAvailable(
        source: Window?,
        metrics: FrameMetrics,
        dropCount: Int
    ) {
        if (finished) return
        if (samples.size >= MAX_FRAMES) {
            finishAndLog("limit")
            return
        }
        samples += FrameSample(
            total = metrics.getMetric(FrameMetrics.TOTAL_DURATION),
            animation = metrics.getMetric(FrameMetrics.ANIMATION_DURATION),
            layout = metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION),
            draw = metrics.getMetric(FrameMetrics.DRAW_DURATION),
            sync = metrics.getMetric(FrameMetrics.SYNC_DURATION),
            command = metrics.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION),
            swap = metrics.getMetric(FrameMetrics.SWAP_BUFFERS_DURATION),
            // GPU_DURATION появился в Android 12.
            gpu = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                metrics.getMetric(FrameMetrics.GPU_DURATION)
            } else {
                0L
            }
        )
    }

    /** Снимает слушатель и печатает сводку один раз. */
    fun finishAndLog(reason: String) {
        if (finished) return
        finished = true
        window?.removeOnFrameMetricsAvailableListener(this)
        window = null
        Log.i(TAG, LaunchFrameSummary(samples.toList(), vsyncMicros).report(reason))
    }

    companion object {
        private const val TAG = "LaunchFrames"

        /** Больше двух секунд анимации не бывает, лишние кадры только память. */
        private const val MAX_FRAMES = 2048

        /**
         * Ставит слушатель на окно.
         *
         * Период обновления берётся у текущего дисплея: на 120 Гц бюджет кадра
         * 8.3 мс, и порог 16.7 мс скрыл бы половину рывков.
         */
        fun install(window: Window): LaunchFrameMonitor {
            val monitor = LaunchFrameMonitor(vsyncMicros(window.context))
            monitor.window = window
            window.addOnFrameMetricsAvailableListener(monitor, Handler(Looper.getMainLooper()))
            return monitor
        }

        @Suppress("DEPRECATION")
        private fun vsyncMicros(context: Context): Long {
            val manager = context.getSystemService(WindowManager::class.java)
            val refreshRate = manager?.defaultDisplay?.refreshRate?.takeIf { it > 0f } ?: 60f
            return (1_000_000f / refreshRate).toLong()
        }
    }
}

/** Признак отладочной сборки: `BuildConfig` в проекте не включён. */
internal fun Context.isDebuggableBuild(): Boolean =
    (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
