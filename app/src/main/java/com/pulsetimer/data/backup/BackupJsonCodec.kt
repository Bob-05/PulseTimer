package com.pulsetimer.data.backup

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Чтение и запись JSON-файлов резервной копии.
 *
 * Используется `org.json` из Android SDK: новых runtime-зависимостей не нужно,
 * а для JVM-тестов в `testImplementation` подключён эталонный `org.json:json`.
 *
 * Всё, что приходит из файла, считается недоверенным: строки обрезаются,
 * длительности ограничиваются, цвета проверяются, неизвестные значения
 * заменяются безопасными. Благодаря этому импорт не может создать запись,
 * на которой упадёт интерфейс.
 */
object BackupJsonCodec {

    /** Максимальное число тренировок в файле. */
    private const val MAX_TEMPLATES = 500

    /** Максимальное число записей истории в файле. */
    private const val MAX_SESSIONS = 20_000

    /** Максимальное число интервалов внутри одной тренировки или сессии. */
    private const val MAX_INTERVALS_PER_ITEM = 500

    private const val MAX_NAME_LENGTH = 120
    private const val MAX_DESCRIPTION_LENGTH = 2_000
    private const val MAX_URI_LENGTH = 2_048
    private const val MAX_EMOJI_CODE_POINTS = 8
    private const val MAX_DURATION_SECONDS = 7 * 24 * 60 * 60
    private const val MAX_INTERVAL_INDEX = 10_000

    private const val DEFAULT_COLOR = "#FF3B30"
    private const val DEFAULT_TEMPLATE_EMOJI = "🏋️"
    private const val DEFAULT_INTERVAL_EMOJI = "⏱️"
    private const val DEFAULT_ICON_KEY = "DUMBBELL"
    private const val DEFAULT_NAME = "Без названия"
    private const val DEFAULT_INTERVAL_NAME = "Интервал"

    private val COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")
    private val ICON_KEY_REGEX = Regex("^[A-Z0-9_]{1,32}$")
    private val BACKGROUND_TYPES = setOf("COLOR", "CUSTOM_IMAGE", "VIDEO")

    /** Сериализует тренировки в JSON с отступами — файл читаем глазами. */
    fun encodeWorkouts(backup: WorkoutsBackup): String =
        document(BackupKind.WORKOUTS, backup.exportedAt) { root ->
            val templates = JSONArray()
            backup.templates.forEach { template -> templates.put(template.toJson()) }
            root.put("templates", templates)
        }

    /** Сериализует историю в JSON с отступами. */
    fun encodeHistory(backup: HistoryBackup): String =
        document(BackupKind.HISTORY, backup.exportedAt) { root ->
            val sessions = JSONArray()
            backup.sessions.forEach { session -> sessions.put(session.toJson()) }
            root.put("sessions", sessions)
        }

    /**
     * Разбирает файл и проверяет его тип.
     *
     * @throws BackupFormatException если это не JSON PulseTimer, версия схемы
     *   не поддерживается или структура повреждена.
     */
    fun decode(text: String): DecodedBackup {
        val root = try {
            JSONObject(text)
        } catch (error: JSONException) {
            throw BackupFormatException("Файл не является корректным JSON", error)
        }

        val app = root.optString("app", "")
        if (app.isNotBlank() && app != BACKUP_APP_NAME) {
            throw BackupFormatException("Файл создан другим приложением")
        }

        val version = root.optInt("schemaVersion", 0)
        if (version !in 1..BACKUP_SCHEMA_VERSION) {
            throw BackupFormatException("Неподдерживаемая версия файла: $version")
        }

        return when (val kind = root.optString("kind", "").trim().lowercase()) {
            BackupKind.WORKOUTS.wireValue -> DecodedBackup.Workouts(readWorkouts(root))
            BackupKind.HISTORY.wireValue -> DecodedBackup.History(readHistory(root))
            else -> throw BackupFormatException(
                if (kind.isEmpty()) "В файле не указан тип данных" else "Неизвестный тип файла: $kind"
            )
        }
    }

    // --- Чтение ---

    private fun readWorkouts(root: JSONObject): WorkoutsBackup {
        val array = root.array("templates", MAX_TEMPLATES)
        val templates = buildList(array.length()) {
            for (index in 0 until array.length()) {
                add(readTemplate(array.objectAt(index)))
            }
        }
        return WorkoutsBackup(
            exportedAt = root.optLong("exportedAt", 0L),
            templates = templates
        )
    }

    private fun readTemplate(json: JSONObject): BackupTemplate = BackupTemplate(
        name = json.text("name", MAX_NAME_LENGTH, DEFAULT_NAME),
        description = json.text("description", MAX_DESCRIPTION_LENGTH, ""),
        createdAt = json.optLong("createdAt", 0L).coerceAtLeast(0L),
        iconEmoji = json.text("iconEmoji", MAX_EMOJI_CODE_POINTS, DEFAULT_TEMPLATE_EMOJI),
        iconKey = json.iconKey(),
        backgroundType = json.backgroundType(),
        backgroundValue = json.text("backgroundValue", MAX_URI_LENGTH, ""),
        audioUri = json.optionalText("audioUri", MAX_URI_LENGTH),
        vibrationPatternId = json.optInt("vibrationPatternId", 1).coerceIn(0, 3),
        intervals = json.intervalArray().mapObjects(::readInterval)
    )

    private fun readInterval(json: JSONObject): BackupInterval = BackupInterval(
        name = json.text("name", MAX_NAME_LENGTH, DEFAULT_INTERVAL_NAME),
        durationSeconds = json.optInt("durationSeconds", 0).coerceIn(0, MAX_DURATION_SECONDS),
        colorHex = json.colorHex(),
        iconEmoji = json.text("iconEmoji", MAX_EMOJI_CODE_POINTS, DEFAULT_INTERVAL_EMOJI),
        backgroundType = json.backgroundType(),
        backgroundValue = json.text("backgroundValue", MAX_URI_LENGTH, ""),
        audioUri = json.optionalText("audioUri", MAX_URI_LENGTH),
        vibrationPatternId = json.optInt("vibrationPatternId", 1).coerceIn(0, 3)
    )

    private fun readHistory(root: JSONObject): HistoryBackup {
        val array = root.array("sessions", MAX_SESSIONS)
        val sessions = buildList(array.length()) {
            for (index in 0 until array.length()) {
                add(readSession(array.objectAt(index)))
            }
        }
        return HistoryBackup(
            exportedAt = root.optLong("exportedAt", 0L),
            sessions = sessions
        )
    }

    private fun readSession(json: JSONObject): BackupSession = BackupSession(
        templateName = json.text("templateName", MAX_NAME_LENGTH, DEFAULT_NAME),
        startedAt = json.optLong("startedAt", 0L).coerceAtLeast(0L),
        completedAt = json.optionalTimestamp("completedAt"),
        totalDurationSeconds = json.optInt("totalDurationSeconds", 0)
            .coerceIn(0, MAX_DURATION_SECONDS),
        plannedDurationSeconds = json.optInt("plannedDurationSeconds", 0)
            .coerceIn(0, MAX_DURATION_SECONDS),
        completedIntervals = json.optInt("completedIntervals", 0)
            .coerceIn(0, MAX_INTERVAL_INDEX),
        totalIntervals = json.optInt("totalIntervals", 0).coerceIn(0, MAX_INTERVAL_INDEX),
        lastIntervalIndex = json.optInt("lastIntervalIndex", -1)
            .coerceIn(-1, MAX_INTERVAL_INDEX),
        interrupted = json.optBoolean("interrupted", false),
        iconKey = json.iconKey(),
        intervals = json.intervalArray().mapObjects(::readSessionInterval)
    )

    private fun readSessionInterval(json: JSONObject): BackupSessionInterval =
        BackupSessionInterval(
            name = json.text("name", MAX_NAME_LENGTH, DEFAULT_INTERVAL_NAME),
            iconEmoji = json.text("iconEmoji", MAX_EMOJI_CODE_POINTS, DEFAULT_INTERVAL_EMOJI),
            colorHex = json.colorHex(),
            plannedSeconds = json.optInt("plannedSeconds", 0)
                .coerceIn(0, MAX_DURATION_SECONDS),
            actualSeconds = json.optInt("actualSeconds", 0)
                .coerceIn(0, MAX_DURATION_SECONDS),
            wasSkipped = json.optBoolean("wasSkipped", false)
        )

    // --- Запись ---

    private fun document(
        kind: BackupKind,
        exportedAt: Long,
        fill: (JSONObject) -> Unit
    ): String {
        val root = JSONObject()
        root.put("app", BACKUP_APP_NAME)
        root.put("kind", kind.wireValue)
        root.put("schemaVersion", BACKUP_SCHEMA_VERSION)
        root.put("exportedAt", exportedAt)
        fill(root)
        return root.toString(2)
    }

    private fun BackupTemplate.toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("description", description)
        put("createdAt", createdAt)
        put("iconEmoji", iconEmoji)
        put("iconKey", iconKey)
        put("backgroundType", backgroundType)
        put("backgroundValue", backgroundValue)
        put("audioUri", audioUri ?: JSONObject.NULL)
        put("vibrationPatternId", vibrationPatternId)
        put("intervals", JSONArray().apply { intervals.forEach { put(it.toJson()) } })
    }

    private fun BackupInterval.toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("durationSeconds", durationSeconds)
        put("colorHex", colorHex)
        put("iconEmoji", iconEmoji)
        put("backgroundType", backgroundType)
        put("backgroundValue", backgroundValue)
        put("audioUri", audioUri ?: JSONObject.NULL)
        put("vibrationPatternId", vibrationPatternId)
    }

    private fun BackupSession.toJson(): JSONObject = JSONObject().apply {
        put("templateName", templateName)
        put("startedAt", startedAt)
        put("completedAt", completedAt ?: JSONObject.NULL)
        put("totalDurationSeconds", totalDurationSeconds)
        put("plannedDurationSeconds", plannedDurationSeconds)
        put("completedIntervals", completedIntervals)
        put("totalIntervals", totalIntervals)
        put("lastIntervalIndex", lastIntervalIndex)
        put("interrupted", interrupted)
        put("iconKey", iconKey)
        put("intervals", JSONArray().apply { intervals.forEach { put(it.toJson()) } })
    }

    private fun BackupSessionInterval.toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("iconEmoji", iconEmoji)
        put("colorHex", colorHex)
        put("plannedSeconds", plannedSeconds)
        put("actualSeconds", actualSeconds)
        put("wasSkipped", wasSkipped)
    }

    // --- Мелкие помощники разбора ---

    private fun JSONObject.array(name: String, limit: Int): JSONArray {
        val array = optJSONArray(name) ?: return JSONArray()
        if (array.length() > limit) {
            throw BackupFormatException("Файл содержит слишком много записей")
        }
        return array
    }

    private fun JSONObject.intervalArray(): JSONArray =
        array("intervals", MAX_INTERVALS_PER_ITEM)

    private fun JSONArray.objectAt(index: Int): JSONObject =
        optJSONObject(index) ?: throw BackupFormatException("Повреждена структура файла")

    private fun <T> JSONArray.mapObjects(transform: (JSONObject) -> T): List<T> =
        buildList(length()) {
            for (index in 0 until length()) {
                add(transform(objectAt(index)))
            }
        }

    private fun JSONObject.text(name: String, maxLength: Int, fallback: String): String {
        if (!has(name) || isNull(name)) return fallback
        return sanitizeText(optString(name, ""), maxLength).ifBlank { fallback }
    }

    private fun JSONObject.optionalText(name: String, maxLength: Int): String? {
        if (!has(name) || isNull(name)) return null
        return sanitizeText(optString(name, ""), maxLength).ifBlank { null }
    }

    private fun JSONObject.optionalTimestamp(name: String): Long? {
        if (!has(name) || isNull(name)) return null
        return optLong(name, 0L).takeIf { it > 0L }
    }

    private fun JSONObject.iconKey(): String {
        val raw = optString("iconKey", "").trim().uppercase()
        return if (ICON_KEY_REGEX.matches(raw)) raw else DEFAULT_ICON_KEY
    }

    private fun JSONObject.backgroundType(): String {
        val raw = optString("backgroundType", "COLOR").trim().uppercase()
        return if (raw in BACKGROUND_TYPES) raw else "COLOR"
    }

    private fun JSONObject.colorHex(): String {
        val raw = optString("colorHex", "").trim()
        return if (COLOR_REGEX.matches(raw)) raw.uppercase() else DEFAULT_COLOR
    }

    /**
     * Обрезает строку по числу символов Unicode, а не единиц `Char`: иначе
     * лимит мог бы разрезать суррогатную пару эмодзи и испортить значок.
     */
    private fun sanitizeText(raw: String, maxLength: Int): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.codePointCount(0, trimmed.length) <= maxLength) return trimmed
        val end = trimmed.offsetByCodePoints(0, maxLength)
        return trimmed.substring(0, end).trim()
    }
}
