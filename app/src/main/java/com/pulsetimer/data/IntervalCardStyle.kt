package com.pulsetimer.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Стиль карточки интервала на экране идущей тренировки.
 *
 * Стиль — это не тема приложения, а раскладка одного экрана: какие элементы
 * показывать (название фазы, счётчик, прогресс, следующий интервал, список
 * интервалов, подсказку о свайпе), каким размером рисовать таймер, как
 * выравнивать текст и насколько тонировать фон цветом фазы.
 *
 * Встроенные стили неизменяемы: пользователь может выбрать любой из них или
 * создать свою копию с другим набором элементов. Так пресеты остаются
 * предсказуемыми, а настройки — переносимыми между версиями.
 */
data class IntervalCardStyle(
    val id: String,
    val name: String,
    val builtIn: Boolean = false,
    /** [INTERVAL_CARD_LAYOUT_STANDARD] или [INTERVAL_CARD_LAYOUT_CARD]. */
    val layout: String = INTERVAL_CARD_LAYOUT_STANDARD,
    val showPhaseName: Boolean = true,
    val showCounter: Boolean = true,
    val showProgress: Boolean = true,
    val showNextInterval: Boolean = true,
    val showIntervalList: Boolean = false,
    val showSwipeHint: Boolean = true,
    /** [INTERVAL_CARD_TIMER_LARGE], [INTERVAL_CARD_TIMER_MEDIUM] или [INTERVAL_CARD_TIMER_COMPACT]. */
    val timerSize: String = INTERVAL_CARD_TIMER_LARGE,
    /** [INTERVAL_CARD_ALIGN_CENTER] или [INTERVAL_CARD_ALIGN_START]. */
    val alignment: String = INTERVAL_CARD_ALIGN_CENTER,
    /** [INTERVAL_CARD_TINT_NONE], [INTERVAL_CARD_TINT_SUBTLE] или [INTERVAL_CARD_TINT_STRONG]. */
    val phaseTint: String = INTERVAL_CARD_TINT_SUBTLE,
    /** Палитра карточки: [INTERVAL_CARD_PALETTE_PHASE] по умолчанию. */
    val palette: String = INTERVAL_CARD_PALETTE_PHASE
)

/** Обычная раскладка: блок текста прямо на фоне. */
const val INTERVAL_CARD_LAYOUT_STANDARD = "STANDARD"

/** Блок таймера лежит на карточке `card` с рамкой. */
const val INTERVAL_CARD_LAYOUT_CARD = "CARD"

const val INTERVAL_CARD_TIMER_LARGE = "LARGE"
const val INTERVAL_CARD_TIMER_MEDIUM = "MEDIUM"
const val INTERVAL_CARD_TIMER_COMPACT = "COMPACT"

const val INTERVAL_CARD_ALIGN_CENTER = "CENTER"
const val INTERVAL_CARD_ALIGN_START = "START"

const val INTERVAL_CARD_TINT_NONE = "NONE"
const val INTERVAL_CARD_TINT_SUBTLE = "SUBTLE"
const val INTERVAL_CARD_TINT_STRONG = "STRONG"

/** Палитра карточки: как окрашивается фон и подбирается контраст текста. */
const val INTERVAL_CARD_PALETTE_PHASE = "PHASE"
const val INTERVAL_CARD_PALETTE_LEGACY_GRADIENT = "LEGACY_GRADIENT"
const val INTERVAL_CARD_PALETTE_LEGACY_FLAT = "LEGACY_FLAT"
const val INTERVAL_CARD_PALETTE_NEUTRAL = "NEUTRAL"
const val INTERVAL_CARD_PALETTE_SOLID = "SOLID"

/** Стиль по умолчанию — текущий вид экрана тренировки. */
const val INTERVAL_CARD_STYLE_DEFAULT = "CLASSIC"

/**
 * Встроенные стили и безопасный разбор пользовательских.
 *
 * Свои стили лежат в настройках одной JSON-строкой: отдельная таблица в Room
 * ради нескольких записей не нужна, а SharedPreferences уже хранит остальные
 * настройки. Всё, что приходит из файла настроек, считается недоверенным:
 * неизвестные значения заменяются дефолтными, битые записи пропускаются,
 * количество стилей и длина имени ограничены.
 */
object IntervalCardStyles {

    /** Больше двадцати своих стилей не нужно: список перестаёт читаться. */
    const val MAX_CUSTOM_STYLES = 20

    /** Длина названия стиля в списке и диалоге. */
    const val MAX_NAME_LENGTH = 40

    /** Защита от раздутого значения в SharedPreferences. */
    private const val MAX_JSON_LENGTH = 20_000

    private val CUSTOM_ID_REGEX = Regex("^custom_([0-9]{1,9})$")
    private val WHITESPACE_REGEX = Regex("\\s+")

    /** Пять готовых стилей: от текущего вида до старой карточки со списком. */
    val builtIn: List<IntervalCardStyle> = listOf(
        IntervalCardStyle(
            id = "CLASSIC",
            name = "Классика",
            builtIn = true,
            layout = INTERVAL_CARD_LAYOUT_STANDARD,
            showPhaseName = true,
            showCounter = true,
            showProgress = true,
            showNextInterval = true,
            showIntervalList = false,
            showSwipeHint = true,
            timerSize = INTERVAL_CARD_TIMER_LARGE,
            alignment = INTERVAL_CARD_ALIGN_CENTER,
            phaseTint = INTERVAL_CARD_TINT_SUBTLE,
            palette = INTERVAL_CARD_PALETTE_PHASE
        ),
        IntervalCardStyle(
            id = "MINIMAL",
            name = "Минимал",
            builtIn = true,
            layout = INTERVAL_CARD_LAYOUT_STANDARD,
            showPhaseName = true,
            showCounter = true,
            showProgress = false,
            showNextInterval = false,
            showIntervalList = false,
            showSwipeHint = true,
            timerSize = INTERVAL_CARD_TIMER_LARGE,
            alignment = INTERVAL_CARD_ALIGN_CENTER,
            phaseTint = INTERVAL_CARD_TINT_SUBTLE,
            palette = INTERVAL_CARD_PALETTE_LEGACY_GRADIENT
        ),
        IntervalCardStyle(
            id = "FOCUS",
            name = "Фокус",
            builtIn = true,
            layout = INTERVAL_CARD_LAYOUT_STANDARD,
            showPhaseName = true,
            showCounter = false,
            showProgress = false,
            showNextInterval = false,
            showIntervalList = false,
            showSwipeHint = false,
            timerSize = INTERVAL_CARD_TIMER_LARGE,
            alignment = INTERVAL_CARD_ALIGN_CENTER,
            phaseTint = INTERVAL_CARD_TINT_NONE,
            palette = INTERVAL_CARD_PALETTE_NEUTRAL
        ),
        IntervalCardStyle(
            id = "LIST",
            name = "Список",
            builtIn = true,
            layout = INTERVAL_CARD_LAYOUT_STANDARD,
            showPhaseName = true,
            showCounter = true,
            showProgress = true,
            showNextInterval = false,
            showIntervalList = true,
            showSwipeHint = false,
            timerSize = INTERVAL_CARD_TIMER_MEDIUM,
            alignment = INTERVAL_CARD_ALIGN_CENTER,
            phaseTint = INTERVAL_CARD_TINT_SUBTLE,
            palette = INTERVAL_CARD_PALETTE_PHASE
        ),
        IntervalCardStyle(
            id = "CARD",
            name = "Карточка",
            builtIn = true,
            layout = INTERVAL_CARD_LAYOUT_CARD,
            showPhaseName = true,
            showCounter = true,
            showProgress = true,
            showNextInterval = true,
            showIntervalList = false,
            showSwipeHint = true,
            timerSize = INTERVAL_CARD_TIMER_LARGE,
            alignment = INTERVAL_CARD_ALIGN_CENTER,
            phaseTint = INTERVAL_CARD_TINT_STRONG,
            palette = INTERVAL_CARD_PALETTE_PHASE
        )
    )

    /** Встроенные стили, затем свои — в порядке добавления. */
    fun all(custom: List<IntervalCardStyle>): List<IntervalCardStyle> = builtIn + custom

    /** Стиль по id; неизвестный id приводит к стилю по умолчанию. */
    fun find(id: String?, custom: List<IntervalCardStyle>): IntervalCardStyle =
        all(custom).firstOrNull { style -> style.id == id } ?: builtIn.first()

    /** Оставляет id, только если он есть среди встроенных или своих стилей. */
    fun normalizeId(raw: String?, custom: List<IntervalCardStyle>): String =
        if (all(custom).any { style -> style.id == raw }) {
            raw ?: INTERVAL_CARD_STYLE_DEFAULT
        } else {
            INTERVAL_CARD_STYLE_DEFAULT
        }

    /**
     * Разбирает JSON своих стилей.
     *
     * Битые записи и записи с чужими id пропускаются: один повреждённый стиль
     * не должен прятать остальные. Неизвестные значения полей заменяются
     * дефолтными, имя нормализуется.
     */
    fun decodeCustom(raw: String?): List<IntervalCardStyle> {
        if (raw.isNullOrBlank() || raw.length > MAX_JSON_LENGTH) return emptyList()
        val array = try {
            JSONArray(raw)
        } catch (error: JSONException) {
            return emptyList()
        }
        val result = ArrayList<IntervalCardStyle>(minOf(array.length(), MAX_CUSTOM_STYLES))
        val usedIds = HashSet<String>()
        for (index in 0 until array.length()) {
            if (result.size >= MAX_CUSTOM_STYLES) break
            val json = array.optJSONObject(index) ?: continue
            val id = json.optString("id", "").trim()
            if (!CUSTOM_ID_REGEX.matches(id) || !usedIds.add(id)) continue
            result += IntervalCardStyle(
                id = id,
                name = sanitizeName(json.optString("name", "")),
                builtIn = false,
                layout = normalizeLayout(json.optString("layout", "")),
                showPhaseName = json.optBoolean("showPhaseName", true),
                showCounter = json.optBoolean("showCounter", true),
                showProgress = json.optBoolean("showProgress", true),
                showNextInterval = json.optBoolean("showNextInterval", true),
                showIntervalList = json.optBoolean("showIntervalList", false),
                showSwipeHint = json.optBoolean("showSwipeHint", true),
                timerSize = normalizeTimerSize(json.optString("timerSize", "")),
                alignment = normalizeAlignment(json.optString("alignment", "")),
                phaseTint = normalizePhaseTint(json.optString("phaseTint", "")),
                palette = normalizePalette(json.optString("palette", ""))
            )
        }
        return result
    }

    /** Сериализует свои стили; лишние записи отбрасываются. */
    fun encodeCustom(styles: List<IntervalCardStyle>): String {
        val array = JSONArray()
        styles.take(MAX_CUSTOM_STYLES).forEach { style ->
            array.put(
                JSONObject().apply {
                    put("id", style.id)
                    put("name", style.name)
                    put("layout", style.layout)
                    put("showPhaseName", style.showPhaseName)
                    put("showCounter", style.showCounter)
                    put("showProgress", style.showProgress)
                    put("showNextInterval", style.showNextInterval)
                    put("showIntervalList", style.showIntervalList)
                    put("showSwipeHint", style.showSwipeHint)
                    put("timerSize", style.timerSize)
                    put("alignment", style.alignment)
                    put("phaseTint", style.phaseTint)
                    put("palette", style.palette)
                }
            )
        }
        return array.toString()
    }

    /** Следующий свободный id вида `custom_N`. */
    fun nextCustomId(existing: List<IntervalCardStyle>): String {
        val max = existing.mapNotNull { style ->
            CUSTOM_ID_REGEX.matchEntire(style.id)?.groupValues?.getOrNull(1)?.toIntOrNull()
        }.maxOrNull() ?: 0
        return "custom_${max + 1}"
    }

    /**
     * Сохраняет свой стиль в списке: существующий обновляется на месте (порядок
     * не меняется), новый добавляется в конец с учётом лимита. Раньше правка
     * удаляла запись и дописывала её в конец, из-за чего стиль «переезжал» и
     * выглядел как только что созданный.
     */
    fun upsert(
        existing: List<IntervalCardStyle>,
        style: IntervalCardStyle
    ): List<IntervalCardStyle> {
        val index = existing.indexOfFirst { item -> item.id == style.id }
        return if (index >= 0) {
            existing.toMutableList().also { list -> list[index] = style }
        } else {
            (existing + style).take(MAX_CUSTOM_STYLES)
        }
    }

    /** Копия стиля с новым id и именем — основа для «своего» стиля. */
    fun duplicate(
        style: IntervalCardStyle,
        name: String,
        existing: List<IntervalCardStyle>
    ): IntervalCardStyle = style.copy(
        id = nextCustomId(existing),
        name = sanitizeName(name),
        builtIn = false
    )

    /** Обрезает и схлопывает пробелы; пустое имя заменяется на «Мой стиль». */
    fun sanitizeName(raw: String): String {
        val cleaned = raw.trim().replace(WHITESPACE_REGEX, " ")
        return cleaned.take(MAX_NAME_LENGTH).ifBlank { "Мой стиль" }
    }

    fun normalizeLayout(raw: String?): String =
        if (raw == INTERVAL_CARD_LAYOUT_CARD) INTERVAL_CARD_LAYOUT_CARD
        else INTERVAL_CARD_LAYOUT_STANDARD

    fun normalizeTimerSize(raw: String?): String = when (raw) {
        INTERVAL_CARD_TIMER_MEDIUM -> INTERVAL_CARD_TIMER_MEDIUM
        INTERVAL_CARD_TIMER_COMPACT -> INTERVAL_CARD_TIMER_COMPACT
        else -> INTERVAL_CARD_TIMER_LARGE
    }

    fun normalizeAlignment(raw: String?): String =
        if (raw == INTERVAL_CARD_ALIGN_START) INTERVAL_CARD_ALIGN_START
        else INTERVAL_CARD_ALIGN_CENTER

    fun normalizePhaseTint(raw: String?): String = when (raw) {
        INTERVAL_CARD_TINT_NONE -> INTERVAL_CARD_TINT_NONE
        INTERVAL_CARD_TINT_STRONG -> INTERVAL_CARD_TINT_STRONG
        else -> INTERVAL_CARD_TINT_SUBTLE
    }

    fun normalizePalette(raw: String?): String = when (raw) {
        INTERVAL_CARD_PALETTE_LEGACY_GRADIENT -> INTERVAL_CARD_PALETTE_LEGACY_GRADIENT
        INTERVAL_CARD_PALETTE_LEGACY_FLAT -> INTERVAL_CARD_PALETTE_LEGACY_FLAT
        INTERVAL_CARD_PALETTE_NEUTRAL -> INTERVAL_CARD_PALETTE_NEUTRAL
        INTERVAL_CARD_PALETTE_SOLID -> INTERVAL_CARD_PALETTE_SOLID
        else -> INTERVAL_CARD_PALETTE_PHASE
    }
}
