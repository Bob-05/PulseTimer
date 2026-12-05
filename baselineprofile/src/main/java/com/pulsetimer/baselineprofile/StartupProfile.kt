package com.pulsetimer.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Профиль холодного старта PulseTimer.
 *
 * Плавность запуска зависит не только от кода анимации: без профиля Compose,
 * Room и навигация первых кадров компилируются на ходу, и эти кадры отнимаются
 * у волны и посадки марки. Прогон записывает методы, которые реально
 * исполняются при открытии приложения, чтобы release-сборка стартовала уже
 * скомпилированной.
 *
 * Запуск (нужно подключённое устройство):
 * `.\gradlew.bat :app:generateBaselineProfile`
 */
@RunWith(AndroidJUnit4::class)
class StartupProfile {

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun startup() = baselineProfileRule.collect(packageName = PACKAGE_NAME) {
        pressHome()
        startActivityAndWait()
        device.waitForIdle()

        // Первый запуск начинается с согласия и онбординга, а профиль нужен и
        // главному экрану. Проходим экраны вперёд best-effort: если кнопки с
        // такой подписью нет, шаг просто пропускается.
        ACCEPT_LABELS.forEach { label ->
            val button = device.wait(Until.findObject(By.textContains(label)), 500)
            if (button != null) {
                button.click()
                device.waitForIdle()
            }
        }
    }

    private companion object {
        /** applicationId, а не namespace: на устройстве ставится он. */
        const val PACKAGE_NAME = "com.bahtiarazizov.pulsetimer"

        val ACCEPT_LABELS = listOf("Принять", "Продолжить", "Пропустить")
    }
}
