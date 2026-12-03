package com.pulsetimer.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.graphics.toColorInt
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFA7C4B2),
    onPrimary = Color(0xFF161918),
    primaryContainer = Color(0xFF385C47),
    onPrimaryContainer = Color(0xFFE8F1EB),
    secondary = Color(0xFF5964B1),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF2C2F4A),
    onSecondaryContainer = Color(0xFFE3E4F5),
    tertiary = Color(0xFFFFC928),
    onTertiary = Color(0xFF161918),
    background = Color(0xFF161918),
    onBackground = Color.White,
    surface = Color(0xFF35343A),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF4C4B51),
    onSurfaceVariant = Color(0xFFCAC4D0),
    outline = Color(0xFF838287),
    outlineVariant = Color(0xFF424A45),
    error = Color(0xFFF2B8B6),
    onError = Color(0xFF161918),
    errorContainer = Color(0xFF5C1A1A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF557967),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8DCCF),
    onPrimaryContainer = Color(0xFF10201A),
    secondary = Color(0xFF4A55A8),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE0F7),
    onSecondaryContainer = Color(0xFF141A3D),
    tertiary = Color(0xFF846A4E),
    onTertiary = Color.White,
    background = Color(0xFFF6F5F1),
    onBackground = Color(0xFF1A1C1B),
    surface = Color(0xFFFFFEFB),
    onSurface = Color(0xFF1A1C1B),
    surfaceVariant = Color(0xFFECEBE5),
    onSurfaceVariant = Color(0xFF4F5552),
    outline = Color(0xFF7A7E7B),
    outlineVariant = Color(0xFFCAC4C0),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val GrayColorScheme = DarkColorScheme.copy(
    background = Color(0xFF252626),
    surface = Color(0xFF303232),
    surfaceVariant = Color(0xFF3A3D3D)
)

/**
 * Палитра главного экрана и модальных окон.
 *
 * Material-схема описывает роли интерфейса, но у эталонного макета главного
 * экрана есть собственные цвета поверхностей и акцентов (карточка тренировки,
 * контейнер интервалов, «СТАРТ», логотип). Держим их отдельным набором токенов:
 * так остальные экраны продолжают жить на прежней схеме, а главный экран
 * совпадает с эталоном. Сырые значения — только здесь, в `ui/theme`.
 */
@Immutable
data class PulseTimerColors(
    /** Фон главного экрана и модальных окон. */
    val screenBackground: Color,
    /** Карточка тренировки. */
    val workoutCard: Color,
    /** Контейнер списка интервалов внутри карточки. */
    val intervalList: Color,
    /** Акцент: «СТАРТ», кнопка «+», кнопка списка интервалов. */
    val accent: Color,
    /** Текст и иконки на акценте. */
    val onAccent: Color,
    /** Текст на цветной строке интервала. */
    val onInterval: Color,
    val intervalGreen: Color,
    val intervalRed: Color,
    val intervalBlue: Color,
    val intervalYellow: Color,
    val intervalPurple: Color,
    val logoLineStart: Color,
    val logoLineEnd: Color,
    val logoText: Color,
    val gear: Color,
    val trash: Color,
    val pagerArrowDisabled: Color,
    val startTextStart: Color,
    val startTextMiddle: Color,
    val startTextEnd: Color
)

private val OledPulseColors = PulseTimerColors(
    screenBackground = Color(0xFF161918),
    workoutCard = Color(0xFF35343A),
    intervalList = Color(0xFF4C4B51),
    accent = Color(0xFFA7C4B2),
    onAccent = Color(0xFF161918),
    onInterval = Color(0xFFFFFFFF),
    intervalGreen = Color(0xFF349C5A),
    intervalRed = Color(0xFF9C3436),
    intervalBlue = Color(0xFF2C5594),
    intervalYellow = Color(0xFFFFC928),
    intervalPurple = Color(0xFFA31ACA),
    logoLineStart = Color(0xFFC34962),
    logoLineEnd = Color(0xFF5166B8),
    logoText = Color(0xFF5964B1),
    gear = Color(0xFFCAC4D0),
    trash = Color(0xFFF2B8B6),
    pagerArrowDisabled = Color(0xFF838287),
    startTextStart = Color(0xFF0D40F2),
    startTextMiddle = Color(0xFF4F29E6),
    startTextEnd = Color(0xFFA61AC9)
)

private val GrayPulseColors = OledPulseColors.copy(
    screenBackground = Color(0xFF252626),
    workoutCard = Color(0xFF303232),
    intervalList = Color(0xFF3A3D3D)
)

private val LightPulseColors = PulseTimerColors(
    screenBackground = Color(0xFFF6F5F1),
    workoutCard = Color(0xFFFFFEFB),
    intervalList = Color(0xFFECEBE5),
    accent = Color(0xFF7FA08C),
    onAccent = Color(0xFF10201A),
    onInterval = Color(0xFFFFFFFF),
    intervalGreen = Color(0xFF2E7D4F),
    intervalRed = Color(0xFFA63A32),
    intervalBlue = Color(0xFF2C5594),
    intervalYellow = Color(0xFFB8860B),
    intervalPurple = Color(0xFF8A1FB0),
    logoLineStart = Color(0xFFC34962),
    logoLineEnd = Color(0xFF5166B8),
    logoText = Color(0xFF4A55A8),
    gear = Color(0xFF4F5552),
    trash = Color(0xFFB3261E),
    pagerArrowDisabled = Color(0xFF9E9E9E),
    startTextStart = Color(0xFF0D40F2),
    startTextMiddle = Color(0xFF4F29E6),
    startTextEnd = Color(0xFFA61AC9)
)

private val LocalPulseTimerColors = staticCompositionLocalOf { OledPulseColors }

/** Цвета главного экрана и модальных окон текущей темы. */
val MaterialTheme.pulseColors: PulseTimerColors
    @Composable
    @ReadOnlyComposable
    get() = LocalPulseTimerColors.current

/**
 * Варианты цвета интервала в редакторе и модальном окне настроек интервала.
 *
 * Значения — из эталонного макета. Старые записи в базе хранят яркие цвета
 * (`#FF3B30`, `#007AFF`), поэтому при отрисовке они приводятся к этой палитре
 * через [intervalColor]: миграция базы не нужна, а новые интервалы сразу
 * сохраняются в эталонных цветах.
 */
val intervalColorOptions: List<Pair<String, String>> = listOf(
    "#9C3436" to "Красный",
    "#2C5594" to "Синий",
    "#349C5A" to "Зелёный",
    "#FFC928" to "Жёлтый",
    "#A31ACA" to "Фиолетовый"
)

/** Цвет интервала из базы, приведённый к палитре текущей темы. */
fun PulseTimerColors.intervalColor(hex: String): Color = when (hex.uppercase()) {
    "#FF3B30", "#9C3436" -> intervalRed
    "#007AFF", "#2C5594" -> intervalBlue
    "#34C759", "#349C5A" -> intervalGreen
    "#FFCC00", "#FFC928" -> intervalYellow
    "#AF52DE", "#A31ACA" -> intervalPurple
    else -> runCatching { Color(hex.toColorInt()) }.getOrDefault(intervalBlue)
}

/**
 * Приводит старый цвет интервала к палитре эталона.
 *
 * В базе могли остаться яркие цвета прежней палитры (`#FF3B30`, `#007AFF`).
 * Окно настроек интервала сравнивает выбранный цвет с вариантами списка,
 * поэтому без нормализации ни один кружок не выглядел бы выбранным.
 */
fun normalizeIntervalColorHex(hex: String): String = when (hex.uppercase()) {
    "#FF3B30", "#9C3436" -> "#9C3436"
    "#007AFF", "#2C5594" -> "#2C5594"
    "#34C759", "#349C5A" -> "#349C5A"
    "#FFCC00", "#FFC928" -> "#FFC928"
    "#AF52DE", "#A31ACA" -> "#A31ACA"
    else -> hex.uppercase()
}

@Composable
fun PulseTimerTheme(
    themeName: String = "OLED",
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeName) {
        "LIGHT" -> LightColorScheme
        "GRAY" -> GrayColorScheme
        else -> DarkColorScheme.copy(
            background = Color(0xFF000000),
            surface = Color(0xFF1C1C1E),
            onBackground = Color.White,
            onSurface = Color.White
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars =
                themeName == "LIGHT"
        }
    }

    val pulseColors = when (themeName) {
        "LIGHT" -> LightPulseColors
        "GRAY" -> GrayPulseColors
        else -> OledPulseColors
    }

    CompositionLocalProvider(LocalPulseTimerColors provides pulseColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}