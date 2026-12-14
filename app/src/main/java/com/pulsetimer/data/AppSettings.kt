package com.pulsetimer.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val soundEnabled: Boolean = true,
    val voiceEnabled: Boolean = true,
    val soundVolume: Float = 0.8f,
    val toneType: String = "CLASSIC",
    val customSignalUri: String? = null,
    /** Смещение начала воспроизведения в миллисекундах для пользовательского сигнала. */
    val customSignalStartMs: Int = 0,
    val vibrationEnabled: Boolean = true,
    val vibrationProfile: String = "SPORT",
    /** Тема приложения: [THEME_LIGHT], [THEME_DARK] или [THEME_SYSTEM]. */
    val theme: String = THEME_DARK,
    /**
     * Применять правки в настройках приложения, тренировки и интервала сразу,
     * без кнопки «Сохранить». Выключенный флаг возвращает черновик с
     * «Отмена» / «Сохранить».
     */
    val autoSaveEnabled: Boolean = true,
    val animatedBackgrounds: Boolean = true,
    val intervalAnimation: String = "SLIDE",
    /** Стиль карточки интервала на экране идущей тренировки. */
    val intervalCardStyle: String = INTERVAL_CARD_STYLE_DEFAULT,
    /** Свои стили карточек в JSON; разбор — в [IntervalCardStyles]. */
    val customIntervalCardStyles: String = "[]",
    /** Зацикливать видеофон на экране тренировки. */
    val videoLoopEnabled: Boolean = true,
    /** Останавливать видеофон вместе с таймером. По умолчанию видео идёт непрерывно. */
    val videoPauseOnTimerPause: Boolean = false,
    /**
     * Раскладка списка интервалов в редакторе:
     * [EDITOR_INTERVAL_LAYOUT_COMPACT] или [EDITOR_INTERVAL_LAYOUT_DETAILED].
     */
    val editorIntervalLayout: String = EDITOR_INTERVAL_LAYOUT_COMPACT,
    val musicUri: String? = null,
    val onboardingCompleted: Boolean = false,
    /** Пользователь явно принял Политику и Соглашение на экране согласия. */
    val legalConsentAccepted: Boolean = false,
    /** Интерактивное обучение (coach marks) на главном экране пройдено. */
    val tutorialCompleted: Boolean = false,
    /** Интерактивное обучение на экране «Настройки» пройдено. */
    val settingsTutorialCompleted: Boolean = false,
    /** Интерактивное обучение в редакторе тренировки пройдено. */
    val editorTutorialCompleted: Boolean = false,
    /** Интерактивное обучение на экране идущей тренировки пройдено. */
    val executionTutorialCompleted: Boolean = false,
    /**
     * Запрос на запуск обучения из «Настроек».
     * Флаг, а не колбэк: на главный экран мы возвращаемся через popBackStack,
     * и передать туда событие напрямую нечем. Заодно из «Настроек» сбрасываются
     * флаги «пройдено» у всех экранов — обучение показывается заново целиком.
     */
    val tutorialRequested: Boolean = false,
    /**
     * Пользователь уже открывал страницу поддержки разработчика из приложения.
     * Кнопка на экране завершения тренировки после этого не повторяется, а
     * строка в настройках остаётся доступной всегда.
     */
    val supportLinkOpened: Boolean = false
)

/**
 * Значения ключа `editorIntervalLayout`: как показывать интервалы в редакторе.
 *
 * Строки, а не enum: значение лежит в SharedPreferences, и сравнение с
 * константой переживает перезапуск без миграций и парсинга.
 */
const val EDITOR_INTERVAL_LAYOUT_COMPACT = "COMPACT"
const val EDITOR_INTERVAL_LAYOUT_DETAILED = "DETAILED"

/**
 * Приводит значение ключа `editorIntervalLayout` к известному набору.
 *
 * В файле настроек могло остаться что угодно: старая сборка, ручная правка,
 * оборванная запись. Экран сравнивает строку с константой, поэтому
 * неизвестное значение молча включило бы подробный вид — нормализация
 * возвращает компактный, тот, что задан по умолчанию.
 */
fun normalizeEditorIntervalLayout(raw: String?): String =
    if (raw == EDITOR_INTERVAL_LAYOUT_DETAILED) {
        EDITOR_INTERVAL_LAYOUT_DETAILED
    } else {
        EDITOR_INTERVAL_LAYOUT_COMPACT
    }

/**
 * Значения ключа `theme`.
 *
 * Палитр по-прежнему две — светлая и тёмная; [THEME_SYSTEM] не добавляет
 * третью схему, а выбирает одну из них по системной настройке. OLED-тема
 * удалена — графитовый фон из макетов (`#15171B`) закрывает тот же сценарий.
 * Старые значения (`OLED`, `GRAY`, `CUSTOM`) приводятся к [THEME_DARK], чтобы
 * обновление не сбрасывало выбор пользователя.
 */
const val THEME_LIGHT = "LIGHT"
const val THEME_DARK = "DARK"
const val THEME_SYSTEM = "SYSTEM"

/** Приводит значение ключа `theme` к одной из поддерживаемых тем. */
fun normalizeTheme(raw: String?): String = when (raw?.uppercase()) {
    THEME_LIGHT -> THEME_LIGHT
    THEME_SYSTEM -> THEME_SYSTEM
    else -> THEME_DARK
}

object AppSettingsStore {
    private const val PREFERENCES_NAME = "pulse_timer_settings"
    private val lock = Any()
    private var preferences: SharedPreferences? = null
    private val mutableSettings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = mutableSettings.asStateFlow()

    fun initialize(context: Context): AppSettingsStore {
        synchronized(lock) {
            if (preferences == null) {
                preferences = context.applicationContext.getSharedPreferences(
                    PREFERENCES_NAME,
                    Context.MODE_PRIVATE
                )
                val prefs = preferences!!
                val hadCustomPalette = prefs.contains("customPrimary") ||
                        prefs.contains("customBackground") ||
                        prefs.contains("customSurface")
                val storedTheme = prefs.getString("theme", THEME_DARK)
                val theme = normalizeTheme(storedTheme)
                // Удалённые темы (OLED, GRAY, CUSTOM) и остатки ручной палитры
                // чистим один раз при старте: дальше экран настроек работает
                // только с двумя значениями.
                if (hadCustomPalette || storedTheme != theme) {
                    prefs.edit {
                        remove("customPrimary")
                        remove("customBackground")
                        remove("customSurface")
                        putString("theme", theme)
                    }
                }
                mutableSettings.value = readSettings(prefs)
            }
        }
        return this
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        synchronized(lock) {
            val prefs = checkNotNull(preferences) {
                "AppSettingsStore must be initialized before updating settings"
            }
            val updated = transform(mutableSettings.value)
            // Нормализуем до записи: в файл и в состояние должно уходить одно
            // и то же значение, иначе после перезапуска режим «переключится».
            val intervalLayout = normalizeEditorIntervalLayout(updated.editorIntervalLayout)
            val theme = normalizeTheme(updated.theme)
            val customCardStyles = IntervalCardStyles.decodeCustom(updated.customIntervalCardStyles)
            val cardStyle = IntervalCardStyles.normalizeId(
                updated.intervalCardStyle,
                customCardStyles
            )
            val customCardStylesJson = IntervalCardStyles.encodeCustom(customCardStyles)
            prefs.edit {
                putBoolean("soundEnabled", updated.soundEnabled)
                putBoolean("voiceEnabled", updated.voiceEnabled)
                putFloat("soundVolume", updated.soundVolume.coerceIn(0f, 1f))
                putString("toneType", updated.toneType)
                putString("customSignalUri", updated.customSignalUri)
                putInt(
                    "customSignalStartMs",
                    updated.customSignalStartMs.coerceAtLeast(0)
                )
                putBoolean("vibrationEnabled", updated.vibrationEnabled)
                putString("vibrationProfile", updated.vibrationProfile)
                putString("theme", theme)
                putBoolean("autoSaveEnabled", updated.autoSaveEnabled)
                putBoolean("animatedBackgrounds", updated.animatedBackgrounds)
                putString("intervalAnimation", updated.intervalAnimation)
                putString("intervalCardStyle", cardStyle)
                putString("customIntervalCardStyles", customCardStylesJson)
                putBoolean("videoLoopEnabled", updated.videoLoopEnabled)
                putBoolean("videoPauseOnTimerPause", updated.videoPauseOnTimerPause)
                putString("editorIntervalLayout", intervalLayout)
                putString("musicUri", updated.musicUri)
                putBoolean("onboardingCompleted", updated.onboardingCompleted)
                putBoolean("legalConsentAccepted", updated.legalConsentAccepted)
                putBoolean("tutorialCompleted", updated.tutorialCompleted)
                putBoolean("settingsTutorialCompleted", updated.settingsTutorialCompleted)
                putBoolean("editorTutorialCompleted", updated.editorTutorialCompleted)
                putBoolean("executionTutorialCompleted", updated.executionTutorialCompleted)
                putBoolean("tutorialRequested", updated.tutorialRequested)
                putBoolean("supportLinkOpened", updated.supportLinkOpened)
            }
            mutableSettings.value = updated.copy(
                soundVolume = updated.soundVolume.coerceIn(0f, 1f),
                customSignalStartMs = updated.customSignalStartMs.coerceAtLeast(0),
                editorIntervalLayout = intervalLayout,
                theme = theme,
                intervalCardStyle = cardStyle,
                customIntervalCardStyles = customCardStylesJson
            )
        }
    }

    private fun readSettings(prefs: SharedPreferences): AppSettings {
        val customCardStyles = IntervalCardStyles.decodeCustom(
            prefs.getString("customIntervalCardStyles", "[]")
        )
        return AppSettings(
            soundEnabled = prefs.getBoolean("soundEnabled", true),
            voiceEnabled = prefs.getBoolean("voiceEnabled", true),
            soundVolume = prefs.getFloat("soundVolume", 0.8f),
            toneType = prefs.getString("toneType", "CLASSIC") ?: "CLASSIC",
            customSignalUri = prefs.getString("customSignalUri", null),
            customSignalStartMs = prefs.getInt("customSignalStartMs", 0).coerceAtLeast(0),
            vibrationEnabled = prefs.getBoolean("vibrationEnabled", true),
            vibrationProfile = prefs.getString("vibrationProfile", "SPORT") ?: "SPORT",
            theme = normalizeTheme(prefs.getString("theme", THEME_DARK)),
            autoSaveEnabled = prefs.getBoolean("autoSaveEnabled", true),
            animatedBackgrounds = prefs.getBoolean("animatedBackgrounds", true),
            intervalAnimation = prefs.getString("intervalAnimation", "SLIDE") ?: "SLIDE",
            intervalCardStyle = IntervalCardStyles.normalizeId(
                prefs.getString("intervalCardStyle", INTERVAL_CARD_STYLE_DEFAULT),
                customCardStyles
            ),
            customIntervalCardStyles = IntervalCardStyles.encodeCustom(customCardStyles),
            videoLoopEnabled = prefs.getBoolean("videoLoopEnabled", true),
            videoPauseOnTimerPause = prefs.getBoolean("videoPauseOnTimerPause", false),
            editorIntervalLayout = normalizeEditorIntervalLayout(
                prefs.getString("editorIntervalLayout", EDITOR_INTERVAL_LAYOUT_COMPACT)
            ),
            musicUri = prefs.getString("musicUri", null),
            onboardingCompleted = prefs.getBoolean("onboardingCompleted", false),
            legalConsentAccepted = prefs.getBoolean("legalConsentAccepted", false),
            tutorialCompleted = prefs.getBoolean("tutorialCompleted", false),
            settingsTutorialCompleted = prefs.getBoolean("settingsTutorialCompleted", false),
            editorTutorialCompleted = prefs.getBoolean("editorTutorialCompleted", false),
            executionTutorialCompleted = prefs.getBoolean("executionTutorialCompleted", false),
            tutorialRequested = prefs.getBoolean("tutorialRequested", false),
            supportLinkOpened = prefs.getBoolean("supportLinkOpened", false)
        )
    }
}