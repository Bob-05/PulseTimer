package com.pulsetimer.baselineprofile

import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compares edge auto-scroll with reorder-only and ordinary-scroll controls.
 *
 * Requires a dedicated device; setup adds intervals until the active workout
 * has enough rows for the edge-drag scenario.
 * Emulator runs must explicitly pass `-PallowEmulatorBenchmarks`; they are not
 * representative of physical-device performance.
 */
@RunWith(AndroidJUnit4::class)
class IntervalsAutoScrollBenchmark {

    private var expectedFinalRow = MIN_INTERVALS

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun edgeAutoScrollWhileDragging() = measureInteraction {
        dragRowToEdge(holdMillis = EDGE_HOLD_MILLIS)
        device.waitForIdle()
        // Номер строки — отдельный узел с текстом: у merged-строки списка
        // `UiObject2.text` равен null (текст лежит в content description),
        // поэтому искать нужно именно текст номера.
        val finalRow = device.wait(
            Until.findObject(By.text(expectedFinalRow.toString())),
            2_000
        )
        check(finalRow != null) {
            val descriptions = visibleIntervalRows().mapNotNull { row ->
                runCatching { row.contentDescription }.getOrNull()
            }
            val hierarchy = java.io.ByteArrayOutputStream()
                .also { runCatching { device.dumpWindowHierarchy(it) } }
                .toString("UTF-8")
            "Expected the edge drag to scroll the interval list to its final row " +
                "$expectedFinalRow; visible rows=$descriptions " +
                "hierarchy=${hierarchy.take(4_000)}"
        }
    }

    @Test
    fun reorderWithoutAutoScroll() = measureInteraction {
        dragRowWithinList(rowIndex = 1)
    }

    @Test
    fun ordinaryListScroll() = measureInteraction {
        val width = device.displayWidth
        val height = device.displayHeight
        check(
            device.swipe(
                width / 2,
                (height * 0.68f).toInt(),
                width / 2,
                (height * 0.42f).toInt(),
                SWIPE_STEPS
            )
        ) { "Expected the interval list swipe to be injected" }
    }

    private fun measureInteraction(interaction: MacrobenchmarkScope.() -> Unit) {
        benchmarkRule.measureRepeated(
            packageName = PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Partial(),
            iterations = ITERATIONS,
            setupBlock = { openIntervalsEditor() },
            measureBlock = interaction
        )
    }

    private fun MacrobenchmarkScope.openIntervalsEditor() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val grantResult = device.executeShellCommand(
                "pm grant $PACKAGE_NAME android.permission.POST_NOTIFICATIONS"
            ).trim()
            check(grantResult.isEmpty()) {
                "Could not grant POST_NOTIFICATIONS for the benchmark: $grantResult"
            }
        }

        pressHome()
        startActivityAndWait()
        device.waitForIdle()

        if (device.hasObject(By.text(INTERVALS_EDITOR_TITLE))) {
            device.pressBack()
            device.waitForIdle()
        }

        for (attempt in 0 until INTRO_ATTEMPTS) {
            val onMainScreen = device.hasObject(By.textContains(MAIN_MARKER))
            val tutorialRunning = device.hasObject(By.textContains(TUTORIAL_MARKER))
            if (onMainScreen && !tutorialRunning) break
            INTRO_LABELS.forEach { label -> clickIfShown(label) }
        }
        check(device.hasObject(By.textContains(MAIN_MARKER))) {
            "Could not reach the main screen before opening the interval editor"
        }

        val editButton = device.wait(Until.findObject(By.text("Изменить")), UI_TIMEOUT_MILLIS)
            ?: error("Could not find the interval editor button")
        editButton.click()

        var intervalCount = readIntervalCount()
        while (intervalCount < MIN_INTERVALS) {
            val addPair = device.wait(
                Until.findObject(By.text(ADD_PAIR_PRESET)),
                UI_TIMEOUT_MILLIS
            ) ?: error("Could not find the '$ADD_PAIR_PRESET' preset to prepare the benchmark")
            addPair.click()
            device.waitForIdle()
            intervalCount = readIntervalCount()
        }
        check(intervalCount >= MIN_INTERVALS) {
            "Expected at least $MIN_INTERVALS intervals, found $intervalCount"
        }
        expectedFinalRow = intervalCount
        check(visibleIntervalRows().isNotEmpty()) { "Could not find visible interval rows" }
    }

    private fun MacrobenchmarkScope.readIntervalCount(): Int {
        repeat(3) {
            val summary = device.wait(
                Until.findObject(By.textContains(INTERVAL_SUMMARY_MARKER)),
                UI_TIMEOUT_MILLIS
            ) ?: error("Could not find the interval list summary")
            try {
                val summaryText = summary.text
                return Regex("\\d+").find(summaryText)?.value?.toIntOrNull()
                    ?: error("Could not read the interval count from '$summaryText'")
            } catch (_: StaleObjectException) {
                device.waitForIdle()
            }
        }
        error("Could not read the interval list summary because it kept changing")
    }

    private fun MacrobenchmarkScope.dragRowToEdge(holdMillis: Long) {
        val rows = visibleIntervalRows()
        val row = rows.lastOrNull()
            ?: error("Could not find a visible interval row")
        val bounds = row.visibleBounds
        val x = dragHandleX(bounds)
        val startY = bounds.centerY()
        val edgeY = bounds.bottom + bounds.height() / 3
        dragWithLongPress(x, startY, x, edgeY, holdMillis)
    }

    private fun MacrobenchmarkScope.dragRowWithinList(rowIndex: Int) {
        val row = visibleIntervalRows().getOrNull(rowIndex)
            ?: error("Could not find visible interval row $rowIndex")
        val bounds = row.visibleBounds
        val x = dragHandleX(bounds)
        val startY = bounds.centerY()
        dragWithLongPress(x, startY, x, startY + bounds.height(), REORDER_HOLD_MILLIS)
    }

    private fun MacrobenchmarkScope.dragWithLongPress(
        startX: Int,
        startY: Int,
        endX: Int,
        endY: Int,
        holdMillis: Long
    ) {
        device.executeShellCommand("input motionevent DOWN $startX $startY")
        try {
            SystemClock.sleep(LONG_PRESS_MILLIS)
            device.executeShellCommand("input motionevent MOVE $endX $endY")
            SystemClock.sleep(holdMillis)
        } finally {
            device.executeShellCommand("input motionevent UP $endX $endY")
        }
    }

    private fun MacrobenchmarkScope.visibleIntervalRows(): List<UiObject2> =
        device.findObjects(By.descContains(INTERVAL_ROW_MARKER))

    private fun dragHandleX(bounds: Rect): Int = bounds.left + bounds.width() / 10

    private fun MacrobenchmarkScope.clickIfShown(text: String): Boolean {
        val button = device.wait(Until.findObject(By.textContains(text)), INTRO_CLICK_TIMEOUT_MILLIS)
            ?: return false
        button.click()
        device.waitForIdle()
        return true
    }

    private companion object {
        const val PACKAGE_NAME = "com.bahtiarazizov.pulsetimer"
        const val MAIN_MARKER = "СТАРТ"
        const val INTERVALS_EDITOR_TITLE = "Интервалы"
        const val ADD_PAIR_PRESET = "Работа + отдых"
        const val INTERVAL_SUMMARY_MARKER = "интервал"
        const val INTERVAL_ROW_MARKER = "Интервал «"
        const val TUTORIAL_MARKER = "Шаг "
        const val MIN_INTERVALS = 27
        const val EDGE_HOLD_MILLIS = 2_500L
        const val REORDER_HOLD_MILLIS = 250L
        const val LONG_PRESS_MILLIS = 700L
        const val UI_TIMEOUT_MILLIS = 5_000L
        const val INTRO_CLICK_TIMEOUT_MILLIS = 1_500L
        const val INTRO_ATTEMPTS = 8
        const val ITERATIONS = 5
        const val SWIPE_STEPS = 30

        val INTRO_LABELS = listOf("Принять", "Пропустить", "Далее", "Начать")
    }
}
