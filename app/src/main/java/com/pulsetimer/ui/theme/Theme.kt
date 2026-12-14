package com.pulsetimer.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.pulsetimer.data.THEME_DARK
import com.pulsetimer.data.THEME_LIGHT
import com.pulsetimer.data.THEME_SYSTEM

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF939DE0),
    onPrimary = Color(0xFF15171B),
    primaryContainer = Color(0xFF262A3F),
    onPrimaryContainer = Color(0xFF939DE0),
    secondary = Color(0xFFC34962),
    onSecondary = Color(0xFF15171B),
    secondaryContainer = Color(0xFF472A33),
    onSecondaryContainer = Color(0xFFFF9BB0),
    tertiary = Color(0xFF83DDB3),
    onTertiary = Color(0xFF15171B),
    tertiaryContainer = Color(0xFF203D34),
    onTertiaryContainer = Color(0xFF83DDB3),
    background = Color(0xFF15171B),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF2B2F36),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF202329),
    onSurfaceVariant = Color(0xFFA8B0BD),
    outline = Color(0xFF3C424C),
    outlineVariant = Color(0xFF3C424C),
    error = Color(0xFFFF9BB0),
    onError = Color(0xFF15171B),
    errorContainer = Color(0xFF472A33),
    onErrorContainer = Color(0xFFFF9BB0),
    scrim = Color(0xFF000000)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF5964B1),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE7E9FA),
    onPrimaryContainer = Color(0xFF4A55A8),
    secondary = Color(0xFFC34962),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFBE5EB),
    onSecondaryContainer = Color(0xFF8A2945),
    tertiary = Color(0xFF246348),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDFF2E9),
    onTertiaryContainer = Color(0xFF246348),
    background = Color(0xFFF3F4F7),
    onBackground = Color(0xFF202329),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF202329),
    surfaceVariant = Color(0xFFE9ECF1),
    onSurfaceVariant = Color(0xFF5D6675),
    outline = Color(0xFFD5DAE2),
    outlineVariant = Color(0xFFD5DAE2),
    error = Color(0xFF8A2945),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBE5EB),
    onErrorContainer = Color(0xFF8A2945),
    scrim = Color(0xFF000000)
)

/**
 * Палитра приложения из утверждённых макетов.
 *
 * Семейства значков и интервалов: «Ягода» (силовые, работа), «Фиолет»
 * (интервалы), «Мята» (кардио, отдых), «Золото» (темп, подготовка). У каждого
 * семейства три значения: `display` — заливка свотча и иконки, `container` —
 * мягкий тинт подложки, `onContainer` — текст и глиф на этом тинте.
 *
 * Сырые значения — только здесь, в `ui/theme`.
 */
@Immutable
data class PulseTimerColors(
    /** Фон экрана и нижних листов. */
    val screenBackground: Color,
    /** Карточка, секция, нижний лист. */
    val card: Color,
    /** Вложенная поверхность: дорожка прогресса, поле, трек сегментов. */
    val inset: Color,
    /** Граница 1 dp вместо тени. */
    val border: Color,
    /** Акцент: главное действие, активный сегмент, кнопка «+». */
    val accent: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    /**
     * Градиент марки — те же два цвета и то же направление, что в
     * `res/drawable/pulsetimer_logo.xml`.
     *
     * Марка — единственное место, где градиент разрешён: это сам знак, а не
     * декоративный фон. Значения одинаковы в обеих темах, потому что логотип —
     * один и тот же ассет; меняется только подложка под ним.
     */
    val logoGradientStart: Color,
    val logoGradientEnd: Color,
    /** Семейство «Ягода»: силовые, работа, удаление. */
    val berry: Color,
    val berryContainer: Color,
    val berryOnContainer: Color,
    /** Текст и глиф на сплошной заливке «Ягода» — разрушающая кнопка диалога. */
    val onBerry: Color,
    /** Контрастный текст на светлой фазе (контрастная палитра карточки). */
    val onPhaseLight: Color,
    /** Контрастный текст на тёмной фазе (контрастная палитра карточки). */
    val onPhaseDark: Color,
    /** Семейство «Фиолет»: интервалы, главный акцент. */
    val purple: Color,
    val purpleContainer: Color,
    val purpleOnContainer: Color,
    /** Семейство «Мята»: кардио, отдых. */
    val mint: Color,
    val mintContainer: Color,
    val mintOnContainer: Color,
    /** Семейство «Золото»: темп, подготовка. */
    val gold: Color,
    val goldContainer: Color,
    val goldOnContainer: Color,
    /**
     * Превью плитки «Светлая» в настройках темы: фон и акцент.
     *
     * Плитка показывает не текущую палитру, а ту, которую выберет пользователь,
     * поэтому цвета светлой и тёмной тем живут здесь и не зависят от активной
     * схемы.
     */
    val themePreviewSurfaceLight: Color,
    val themePreviewAccentLight: Color,
    /** Превью плитки «Тёмная» в настройках темы: фон и акцент. */
    val themePreviewSurfaceDark: Color,
    val themePreviewAccentDark: Color
) {
    // Имена прежней палитры удалены: экраны переведены на новые токены,
    // и алиасы больше никем не читаются.
}

private val DarkPulseColors = PulseTimerColors(
    screenBackground = Color(0xFF15171B),
    card = Color(0xFF2B2F36),
    inset = Color(0xFF202329),
    border = Color(0xFF3C424C),
    accent = Color(0xFF939DE0),
    onAccent = Color(0xFF15171B),
    textPrimary = Color(0xFFF3F4F6),
    textSecondary = Color(0xFFA8B0BD),
    logoGradientStart = Color(0xFFC34962),
    logoGradientEnd = Color(0xFF5166B8),
    berry = Color(0xFFC34962),
    berryContainer = Color(0xFF472A33),
    berryOnContainer = Color(0xFFFF9BB0),
    onBerry = Color(0xFFFFFFFF),
    onPhaseLight = Color(0xFF15171B),
    onPhaseDark = Color(0xFFFFFFFF),
    purple = Color(0xFF939DE0),
    purpleContainer = Color(0xFF262A3F),
    purpleOnContainer = Color(0xFF939DE0),
    mint = Color(0xFF83DDB3),
    mintContainer = Color(0xFF203D34),
    mintOnContainer = Color(0xFF83DDB3),
    gold = Color(0xFFEBC779),
    goldContainer = Color(0xFF3E3523),
    goldOnContainer = Color(0xFFEBC779),
    themePreviewSurfaceLight = Color(0xFFF3F4F7),
    themePreviewAccentLight = Color(0xFF5964B1),
    themePreviewSurfaceDark = Color(0xFF15171B),
    themePreviewAccentDark = Color(0xFF939DE0)
)

private val LightPulseColors = PulseTimerColors(
    screenBackground = Color(0xFFF3F4F7),
    card = Color(0xFFFFFFFF),
    inset = Color(0xFFE9ECF1),
    border = Color(0xFFD5DAE2),
    accent = Color(0xFF5964B1),
    onAccent = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF202329),
    textSecondary = Color(0xFF5D6675),
    logoGradientStart = Color(0xFFC34962),
    logoGradientEnd = Color(0xFF5166B8),
    berry = Color(0xFFC34962),
    berryContainer = Color(0xFFFBE5EB),
    berryOnContainer = Color(0xFF8A2945),
    onBerry = Color(0xFFFFFFFF),
    onPhaseLight = Color(0xFF15171B),
    onPhaseDark = Color(0xFFFFFFFF),
    purple = Color(0xFF5964B1),
    purpleContainer = Color(0xFFE7E9FA),
    purpleOnContainer = Color(0xFF4A55A8),
    mint = Color(0xFF246348),
    mintContainer = Color(0xFFDFF2E9),
    mintOnContainer = Color(0xFF246348),
    gold = Color(0xFF74540D),
    goldContainer = Color(0xFFFAEFCD),
    goldOnContainer = Color(0xFF74540D),
    themePreviewSurfaceLight = Color(0xFFF3F4F7),
    themePreviewAccentLight = Color(0xFF5964B1),
    themePreviewSurfaceDark = Color(0xFF15171B),
    themePreviewAccentDark = Color(0xFF939DE0)
)

private val LocalPulseTimerColors = staticCompositionLocalOf { DarkPulseColors }

/** Цвета главного экрана и модальных окон текущей темы. */
val MaterialTheme.pulseColors: PulseTimerColors
    @Composable
    @ReadOnlyComposable
    get() = LocalPulseTimerColors.current

/**
 * Форма нижнего листа: скругление 24 только сверху.
 *
 * `Shapes` Material 3 не умеет «только сверху», а сырой `RoundedCornerShape` в
 * разметке запрещён, поэтому форма листа живёт рядом с остальными токенами.
 */
val MaterialTheme.sheetShape: RoundedCornerShape
    @Composable
    @ReadOnlyComposable
    get() = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

/** Четыре семейства цвета интервала — свотчи в настройках интервала. */
const val INTERVAL_COLOR_BERRY = "#C34962"
const val INTERVAL_COLOR_PURPLE = "#939DE0"
const val INTERVAL_COLOR_MINT = "#83DDB3"
const val INTERVAL_COLOR_GOLD = "#EBC779"

/**
 * Варианты цвета интервала в модальных окнах.
 *
 * Значения — семейства из легенды макетов. Старые записи в базе хранят яркие
 * цвета (`#FF3B30`, `#007AFF`), поэтому при отрисовке они приводятся к этой
 * палитре через [normalizeIntervalColorHex]: миграция базы не нужна, а новые
 * интервалы сразу сохраняются в эталонных цветах.
 */
val intervalColorOptions: List<Pair<String, String>> = listOf(
    INTERVAL_COLOR_BERRY to "Ягода",
    INTERVAL_COLOR_PURPLE to "Фиолет",
    INTERVAL_COLOR_MINT to "Мята",
    INTERVAL_COLOR_GOLD to "Золото"
)

/** Пара «тинт подложки / текст на тинте» для строки интервала. */
data class IntervalTone(val container: Color, val content: Color)

/**
 * Приводит старый цвет интервала к палитре эталона.
 *
 * В базе могли остаться яркие цвета прежней палитры (`#FF3B30`, `#007AFF`).
 * Окно настроек интервала сравнивает выбранный цвет с вариантами списка,
 * поэтому без нормализации ни один кружок не выглядел бы выбранным.
 */
fun normalizeIntervalColorHex(hex: String): String = when (hex.uppercase()) {
    "#FF3B30", "#9C3436", "#A63A32", INTERVAL_COLOR_BERRY -> INTERVAL_COLOR_BERRY
    "#007AFF", "#2C5594", "#34C759", "#349C5A", "#2E7D4F", INTERVAL_COLOR_MINT -> INTERVAL_COLOR_MINT
    "#FFCC00", "#FFC928", "#B8860B", INTERVAL_COLOR_GOLD -> INTERVAL_COLOR_GOLD
    "#AF52DE", "#A31ACA", "#8A1FB0", INTERVAL_COLOR_PURPLE -> INTERVAL_COLOR_PURPLE
    else -> hex.uppercase()
}

/** Тинт подложки и цвет текста строки интервала по цвету из базы. */
fun PulseTimerColors.intervalTone(hex: String): IntervalTone =
    when (normalizeIntervalColorHex(hex)) {
        INTERVAL_COLOR_BERRY -> IntervalTone(berryContainer, berryOnContainer)
        INTERVAL_COLOR_MINT -> IntervalTone(mintContainer, mintOnContainer)
        INTERVAL_COLOR_GOLD -> IntervalTone(goldContainer, goldOnContainer)
        else -> IntervalTone(purpleContainer, purpleOnContainer)
    }

/** Насыщенный цвет семейства: заливка свотча и глифа. */
fun PulseTimerColors.intervalColor(hex: String): Color =
    when (normalizeIntervalColorHex(hex)) {
        INTERVAL_COLOR_BERRY -> berry
        INTERVAL_COLOR_MINT -> mint
        INTERVAL_COLOR_GOLD -> gold
        else -> purple
    }

/**
 * Формы приложения: лист — 24, карточка/секция — 18, строка/поле/кнопка/чип — 12.
 * Больше двух радиусов на экран не используем.
 */
private val PulseShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

/**
 * Тема приложения. [THEME_SYSTEM] не заводит третью палитру: она выбирает
 * светлую или тёмную по системной настройке и сама переключается, когда
 * система меняет оформление (активность переживает смену `uiMode`, поэтому
 * `LocalConfiguration` обновляется без пересоздания).
 */
@Composable
fun PulseTimerTheme(
    themeName: String = THEME_DARK,
    content: @Composable () -> Unit
) {
    val isLight = when (themeName) {
        THEME_LIGHT -> true
        THEME_SYSTEM -> !isSystemInDarkTheme()
        else -> false
    }
    val colorScheme = if (isLight) LightColorScheme else DarkColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // Цвет системных панелей рисует контент (edge-to-edge), а здесь
            // переключается только контраст иконок и текста в них.
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = isLight
            controller.isAppearanceLightNavigationBars = isLight
        }
    }

    val pulseColors = if (isLight) LightPulseColors else DarkPulseColors

    CompositionLocalProvider(LocalPulseTimerColors provides pulseColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = PulseShapes,
            content = content
        )
    }
}