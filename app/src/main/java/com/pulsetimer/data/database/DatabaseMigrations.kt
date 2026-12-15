package com.pulsetimer.data.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Миграции схемы базы данных PulseTimer.
 *
 * Карта версий:
 * - ранние версии (1.0) — схемы v1…v3;
 * - 1.1 — схема v4 (шаблоны, интервалы, история, детальные строки);
 * - 2.0 — схема v6 (`iconKey` у шаблонов, `session_logs` без FK на шаблон).
 *
 * Обновление 1.1 → 2.0 проходит цепочку `4 → 5 → 6`. Схема 2.0 совпадает с v6,
 * поэтому миграция `6 → 7` не требуется.
 *
 * Все миграции — только `ALTER TABLE` / пересоздание таблиц, без
 * `fallbackToDestructiveMigration()`: данные Пользователя должны переживать
 * обновление.
 */
object DatabaseMigrations {

    /** v1 → v2: фоны, аудио и вибрация у тренировок и интервалов. */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE templates ADD COLUMN backgroundType TEXT NOT NULL DEFAULT 'COLOR'")
            db.execSQL("ALTER TABLE templates ADD COLUMN backgroundValue TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE templates ADD COLUMN audioUri TEXT")
            db.execSQL("ALTER TABLE templates ADD COLUMN vibrationPatternId INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE intervals ADD COLUMN backgroundType TEXT NOT NULL DEFAULT 'COLOR'")
            db.execSQL("ALTER TABLE intervals ADD COLUMN backgroundValue TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE intervals ADD COLUMN audioUri TEXT")
            db.execSQL("ALTER TABLE intervals ADD COLUMN vibrationPatternId INTEGER NOT NULL DEFAULT 1")
        }
    }

    /** v2 → v3: эмодзи тренировки и интервала. */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE templates ADD COLUMN iconEmoji TEXT NOT NULL DEFAULT '🏋️'")
            db.execSQL("ALTER TABLE intervals ADD COLUMN iconEmoji TEXT NOT NULL DEFAULT '⏱️'")
        }
    }

    /**
     * v3 → v4: ручной порядок тренировок + детальная история сессий.
     *
     * SQL написан вручную и должен ТОЧНО совпадать с объявлениями сущностей
     * (`@ColumnInfo(defaultValue = ...)`), иначе Room упадёт на валидации схемы
     * сразу после миграции.
     */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // --- Ручной порядок карточек тренировок ---
            db.execSQL("ALTER TABLE templates ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            // Нормализуем порядок так, чтобы он в точности повторял прежнюю
            // сортировку `ORDER BY createdAt DESC` (0 — самая старая запись).
            // Оконные функции не используем: minSdk 28 → встречается SQLite 3.22.
            db.execSQL(
                "UPDATE templates SET sortOrder = (" +
                    "SELECT COUNT(*) FROM templates t2 " +
                    "WHERE t2.createdAt < templates.createdAt " +
                    "OR (t2.createdAt = templates.createdAt AND t2.id < templates.id))"
            )

            // --- Детальная история тренировок ---
            db.execSQL(
                "ALTER TABLE session_logs ADD COLUMN plannedDurationSeconds INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "ALTER TABLE session_logs ADD COLUMN completedIntervals INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "ALTER TABLE session_logs ADD COLUMN totalIntervals INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "ALTER TABLE session_logs ADD COLUMN lastIntervalIndex INTEGER NOT NULL DEFAULT -1"
            )
            db.execSQL(
                "ALTER TABLE session_logs ADD COLUMN interrupted INTEGER NOT NULL DEFAULT 0"
            )

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS session_interval_logs (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "sessionLogId INTEGER NOT NULL, " +
                    "name TEXT NOT NULL, " +
                    "iconEmoji TEXT NOT NULL DEFAULT '⏱️', " +
                    "colorHex TEXT NOT NULL DEFAULT '#FF3B30', " +
                    "plannedSeconds INTEGER NOT NULL, " +
                    "actualSeconds INTEGER NOT NULL DEFAULT 0, " +
                    "orderIndex INTEGER NOT NULL, " +
                    "wasSkipped INTEGER NOT NULL DEFAULT 0, " +
                    "FOREIGN KEY(sessionLogId) REFERENCES session_logs(id) ON DELETE CASCADE)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_session_interval_logs_sessionLogId " +
                    "ON session_interval_logs(sessionLogId)"
            )
        }
    }

    /**
     * v4 → v5: ключ значка тренировки.
     *
     * `iconEmoji` остаётся для совместимости, новые экраны читают `iconKey`.
     * Старым записям достаётся гантель — первый значок набора.
     */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE templates ADD COLUMN iconKey TEXT NOT NULL DEFAULT 'DUMBBELL'"
            )
        }
    }

    /**
     * v5 → v6: история переживает удаление тренировки.
     *
     * У `session_logs` был внешний ключ на `templates` с `ON DELETE CASCADE`,
     * поэтому удаление карточки стирало и её историю — хотя диалог обещает
     * обратное. Таблицу пересоздаём без ключа и добавляем снимок значка:
     * строке истории больше не нужен шаблон, чтобы нарисовать себя.
     *
     * SQL собран вручную и обязан совпадать с объявлением [SessionLogEntity].
     *
     * `session_interval_logs` ссылается на `session_logs` с `ON DELETE CASCADE`,
     * поэтому перед удалением старой таблицы дочерняя таблица тоже
     * пересоздаётся: так строки детальной истории не потеряются, даже если
     * проверка внешних ключей включена во время миграции.
     */
    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Новая таблица истории без FK на templates.
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS session_logs_new (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "templateId INTEGER NOT NULL, " +
                    "templateName TEXT NOT NULL, " +
                    "startedAt INTEGER NOT NULL, " +
                    "completedAt INTEGER, " +
                    "totalDurationSeconds INTEGER NOT NULL, " +
                    "plannedDurationSeconds INTEGER NOT NULL DEFAULT 0, " +
                    "completedIntervals INTEGER NOT NULL DEFAULT 0, " +
                    "totalIntervals INTEGER NOT NULL DEFAULT 0, " +
                    "lastIntervalIndex INTEGER NOT NULL DEFAULT -1, " +
                    "interrupted INTEGER NOT NULL DEFAULT 0, " +
                    "iconKey TEXT NOT NULL DEFAULT 'DUMBBELL')"
            )
            db.execSQL(
                "INSERT INTO session_logs_new (" +
                    "id, templateId, templateName, startedAt, completedAt, " +
                    "totalDurationSeconds, plannedDurationSeconds, completedIntervals, " +
                    "totalIntervals, lastIntervalIndex, interrupted, iconKey) " +
                    "SELECT id, templateId, templateName, startedAt, completedAt, " +
                    "totalDurationSeconds, plannedDurationSeconds, completedIntervals, " +
                    "totalIntervals, lastIntervalIndex, interrupted, 'DUMBBELL' " +
                    "FROM session_logs"
            )

            // Дочерняя таблица пересоздаётся, чтобы удаление старой
            // session_logs не сработало каскадом.
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS session_interval_logs_new (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "sessionLogId INTEGER NOT NULL, " +
                    "name TEXT NOT NULL, " +
                    "iconEmoji TEXT NOT NULL DEFAULT '⏱️', " +
                    "colorHex TEXT NOT NULL DEFAULT '#FF3B30', " +
                    "plannedSeconds INTEGER NOT NULL, " +
                    "actualSeconds INTEGER NOT NULL DEFAULT 0, " +
                    "orderIndex INTEGER NOT NULL, " +
                    "wasSkipped INTEGER NOT NULL DEFAULT 0, " +
                    "FOREIGN KEY(sessionLogId) REFERENCES session_logs(id) ON DELETE CASCADE)"
            )
            db.execSQL(
                "INSERT INTO session_interval_logs_new (" +
                    "id, sessionLogId, name, iconEmoji, colorHex, " +
                    "plannedSeconds, actualSeconds, orderIndex, wasSkipped) " +
                    "SELECT id, sessionLogId, name, iconEmoji, colorHex, " +
                    "plannedSeconds, actualSeconds, orderIndex, wasSkipped " +
                    "FROM session_interval_logs"
            )

            db.execSQL("DROP TABLE session_interval_logs")
            db.execSQL("DROP TABLE session_logs")
            db.execSQL("ALTER TABLE session_logs_new RENAME TO session_logs")
            db.execSQL(
                "ALTER TABLE session_interval_logs_new RENAME TO session_interval_logs"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_session_logs_templateId " +
                    "ON session_logs(templateId)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_session_interval_logs_sessionLogId " +
                    "ON session_interval_logs(sessionLogId)"
            )
        }
    }

    /** Все миграции в порядке возрастания версий. */
    val ALL: Array<Migration> = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6
    )
}
