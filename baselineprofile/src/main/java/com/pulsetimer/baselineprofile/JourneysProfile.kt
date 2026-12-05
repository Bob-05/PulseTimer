package com.pulsetimer.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Профиль горячих экранов PulseTimer — не только запуска.
 *
 * [StartupProfile] закрывает холодный старт, но неплавность чувствуется и
 * позже: свайп пейджера тренировок, лента интервалов внутри карточки, лист
 * «Интервалы» и интерполяции перехода между фазами на экране отсчёта. Без
 * профиля этот код компилируется на ходу — ровно в тех кадрах, ради которых
 * анимация и существует.
 *
 * Все шаги «best-effort»: если элемента на экране нет (другое состояние
 * приложения, пустой список тренировок), шаг просто пропускается — прогон не
 * падает и профиль остаётся валидным.
 *
 * Запуск (нужно подключённое устройство):
 * `.\\gradlew.bat :app:generateBaselineProfile`
 */
@RunWith(AndroidJUnit4::class)
class JourneysProfile {

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun mainScreenAndExecution() = baselineProfileRule.collect(packageName = PACKAGE_NAME) {
        pressHome()
        startActivityAndWait()
        device.waitForIdle()

        // Первый запуск начинается с согласия и онбординга. На уже настроенном
        // устройстве этих кнопок нет, и шаги пропускаются.
        ONBOARDING_LABELS.forEach { label -> clickIfShown(device, label) }

        val width = device.displayWidth
        val height = device.displayHeight
        val swipeY = (height * 0.45f).toInt()

        // Пейджер тренировок: композиция карточки, лента интервалов и анимация
        // появления — вперёд и назад.
        repeat(2) { index ->
            val forward = index == 0
            val fromX = (width * if (forward) 0.85f else 0.15f).toInt()
            val toX = (width * if (forward) 0.15f else 0.85f).toInt()
            device.swipe(fromX, swipeY, toX, swipeY, SWIPE_STEPS)
            device.waitForIdle()
        }

        // Лист «Интервалы»: открытие, прокрутка ленты, закрытие.
        clickIfShown(device, "Изменить", timeoutMillis = 1_000)
        device.swipe(
            (width * 0.5f).toInt(),
            (height * 0.7f).toInt(),
            (width * 0.5f).toInt(),
            (height * 0.4f).toInt(),
            SWIPE_STEPS
        )
        device.waitForIdle()
        device.pressBack()
        device.waitForIdle()

        // Экран отсчёта: первый кадр фазы, пауза/возврат, переход между
        // интервалами свайпом и закрытие тренировки.
        clickIfShown(device, "СТАРТ", timeoutMillis = 1_000)
        device.waitForIdle()
        clickIfShown(device, "Пауза")
        clickIfShown(device, "Продолжить")
        device.swipe(
            (width * 0.85f).toInt(),
            (height * 0.6f).toInt(),
            (width * 0.15f).toInt(),
            (height * 0.6f).toInt(),
            SWIPE_STEPS
        )
        device.waitForIdle()
        clickIfShown(device, "Закрыть")
        pressHome()
    }

    private companion object {
        /** applicationId, а не namespace: на устройстве ставится он. */
        const val PACKAGE_NAME = "com.bahtiarazizov.pulsetimer"

        /** Кнопки согласия и онбординга — те же, что в [StartupProfile]. */
        val ONBOARDING_LABELS = listOf("Принять", "Продолжить", "Пропустить")

        /** Кадров в свайпе: достаточно, чтобы проигрались инерция и анимации. */
        const val SWIPE_STEPS = 20
    }
}

/**
 * Нажимает элемент по подстроке подписи, если он есть на экране.
 *
 * Возвращает `true`, если нажатие произошло: вызывающий код не должен падать,
 * когда экран в другом состоянии (например, список тренировок пуст).
 */
private fun clickIfShown(
    device: UiDevice,
    text: String,
    timeoutMillis: Long = 700
): Boolean {
    val item = device.wait(Until.findObject(By.textContains(text)), timeoutMillis) ?: return false
    item.click()
    device.waitForIdle()
    return true
}
