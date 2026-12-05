package com.pulsetimer.data.backup

/**
 * Тексты итогов импорта.
 *
 * Собраны отдельно от UI: грамматику проще проверить обычным JVM-тестом, а
 * экран не разрастается словоформами.
 */
internal fun workoutImportMessage(report: WorkoutImportReport): String {
    val parts = mutableListOf(
        "Добавлено ${report.templatesAdded} " +
            pluralRu(report.templatesAdded, "тренировка", "тренировки", "тренировок")
    )
    if (report.intervalsAdded > 0) {
        parts += "интервалов: ${report.intervalsAdded}"
    }
    if (report.templatesSkipped > 0) {
        parts += "пропущено дублей: ${report.templatesSkipped}"
    }
    return parts.joinToString(", ")
}

internal fun historyImportMessage(report: HistoryImportReport): String {
    val parts = mutableListOf(
        "Добавлено ${report.sessionsAdded} " +
            pluralRu(report.sessionsAdded, "запись", "записи", "записей")
    )
    if (report.sessionsSkipped > 0) {
        parts += "пропущено дублей: ${report.sessionsSkipped}"
    }
    if (report.sessionsAdded > 0 && report.linkedToTemplates == 0) {
        parts += "тренировки не найдены, повтор будет недоступен"
    }
    return parts.joinToString(", ")
}

/** Русская форма множественного числа для числа [count]. */
internal fun pluralRu(count: Int, one: String, few: String, many: String): String = when {
    count % 100 in 11..14 -> many
    count % 10 == 1 -> one
    count % 10 in 2..4 -> few
    else -> many
}
