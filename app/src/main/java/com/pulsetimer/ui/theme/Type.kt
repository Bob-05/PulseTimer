package com.pulsetimer.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * Типографика PulseTimer.
 *
 * Шкала из утверждённых макетов: 12/14/16/20/24/28/32/48/64/96. Роли Material 3
 * используются как есть — экраны берут только `MaterialTheme.typography.*`, а
 * не задают `fontSize` в разметке.
 *
 * Правила из дизайн-системы:
 *  - заголовки и таймеры — Black Italic с отрицательным трекингом
 *    (−3 %, у таймеров −4 %);
 *  - значения и подписи кнопок — Bold;
 *  - вторичный текст — Light;
 *  - вспомогательный текст — 12 sp.
 *
 * Своего шрифта в проекте нет, поэтому Black Italic синтезируется из
 * `FontFamily.Default`; визуальную проверку делаем на устройстве.
 */
private fun pulseStyle(
    size: Int,
    weight: FontWeight,
    lineHeight: Int = (size * 1.25f).roundToInt(),
    italic: Boolean = false,
    tracking: Float = 0f
): TextStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
    letterSpacing = tracking.em
)

val Typography = Typography(
    /** Таймер на экране тренировки. */
    displayLarge = pulseStyle(96, FontWeight.Black, 104, italic = true, tracking = -0.04f),
    /** Таймер на главном экране. */
    displayMedium = pulseStyle(64, FontWeight.Black, 72, italic = true, tracking = -0.04f),
    displaySmall = pulseStyle(48, FontWeight.Black, 56, italic = true, tracking = -0.03f),
    /** Название тренировки, заголовок онбординга. */
    headlineLarge = pulseStyle(32, FontWeight.Black, 40, italic = true, tracking = -0.03f),
    /** Заголовок экрана и нижнего листа. */
    headlineMedium = pulseStyle(28, FontWeight.Black, 34, italic = true, tracking = -0.03f),
    /** Название тренировки на карточке активной сессии. */
    headlineSmall = pulseStyle(24, FontWeight.Black, 30, italic = true, tracking = -0.03f),
    /** Заголовок диалога. */
    titleLarge = pulseStyle(20, FontWeight.Bold, 26),
    /** Кнопки, названия интервалов, значение поля. */
    titleMedium = pulseStyle(16, FontWeight.Bold, 22),
    titleSmall = pulseStyle(14, FontWeight.Bold, 18),
    /** Длинный текст и описания. */
    bodyLarge = pulseStyle(16, FontWeight.Normal, 22),
    bodyMedium = pulseStyle(14, FontWeight.Normal, 20),
    /** Сводки, подсказки, подписи под полями. */
    bodySmall = pulseStyle(12, FontWeight.Light, 16),
    /** Сегменты, чипы. */
    labelLarge = pulseStyle(14, FontWeight.Bold, 18),
    labelMedium = pulseStyle(12, FontWeight.Bold, 16),
    labelSmall = pulseStyle(12, FontWeight.Light, 16)
)