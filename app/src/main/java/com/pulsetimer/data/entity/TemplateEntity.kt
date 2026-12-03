package com.pulsetimer.data.entity

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.PrimaryKey

@Entity(tableName = "templates")
data class TemplateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val description: String,
    val createdAt: Long = System.currentTimeMillis(),
    /**
     * Пользовательский порядок карточек на главном экране.
     * Чем БОЛЬШЕ значение, тем раньше карточка в списке
     * (`ORDER BY sortOrder DESC`), поэтому новая тренировка получает
     * `max + 1` и встаёт первой — как было до появления ручной сортировки.
     */
    @ColumnInfo(defaultValue = "0")
    val sortOrder: Int = 0,
    @ColumnInfo(defaultValue = "'🏋️'")
    val iconEmoji: String = "🏋️",
    /**
     * Ключ значка из набора тренировок (`DUMBBELL`, `WEIGHT`, `TIMER`, …).
     *
     * Эмодзи остаётся в базе для совместимости со старыми записями: если ключ
     * неизвестен, экран подбирает его по `iconEmoji`. Значение по умолчанию
     * должны совпадать с `@ColumnInfo`, иначе Room упадёт на валидации схемы.
     */
    @ColumnInfo(defaultValue = "'DUMBBELL'")
    val iconKey: String = "DUMBBELL",
    @ColumnInfo(defaultValue = "'COLOR'")
    val backgroundType: String = "COLOR",
    @ColumnInfo(defaultValue = "''")
    val backgroundValue: String = "",
    val audioUri: String? = null,
    @ColumnInfo(defaultValue = "1")
    val vibrationPatternId: Int = 1
)