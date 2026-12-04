package com.pulsetimer.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pulsetimer.data.dao.TimerDao
import com.pulsetimer.data.entity.IntervalEntity
import com.pulsetimer.data.entity.SessionIntervalLogEntity
import com.pulsetimer.data.entity.SessionLogEntity
import com.pulsetimer.data.entity.TemplateEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        TemplateEntity::class,
        IntervalEntity::class,
        SessionLogEntity::class,
        SessionIntervalLogEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun timerDao(): TimerDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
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
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE templates ADD COLUMN iconEmoji TEXT NOT NULL DEFAULT '🏋️'")
                db.execSQL("ALTER TABLE intervals ADD COLUMN iconEmoji TEXT NOT NULL DEFAULT '⏱️'")
            }
        }

        /**
         * v3 → v4: ручной порядок тренировок + детальная история сессий.
         *
         * `exportSchema = false`, поэтому SQL написан вручную и должен ТОЧНО
         * совпадать с объявлениями сущностей (`@ColumnInfo(defaultValue = ...)`),
         * иначе Room упадёт на валидации схемы сразу после миграции.
         */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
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
        private val MIGRATION_4_5 = object : Migration(4, 5) {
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
         * `exportSchema = false`, поэтому SQL собран вручную и обязан совпадать
         * с объявлением [SessionLogEntity].
         */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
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
                db.execSQL("DROP TABLE session_logs")
                db.execSQL("ALTER TABLE session_logs_new RENAME TO session_logs")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_session_logs_templateId " +
                        "ON session_logs(templateId)"
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "pulse_timer_database"
                )
                    .addMigrations(MIGRATION_1_2)
                    .addMigrations(MIGRATION_2_3)
                    .addMigrations(MIGRATION_3_4)
                    .addMigrations(MIGRATION_4_5)
                    .addMigrations(MIGRATION_5_6)
                    .addCallback(DatabaseCallback(context.applicationContext))
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class DatabaseCallback(
        private val context: Context
    ) : RoomDatabase.Callback() {

        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            val database = getDatabase(context)
            CoroutineScope(Dispatchers.IO).launch {
                prepopulateDatabase(database.timerDao())
            }
        }

        private suspend fun prepopulateDatabase(dao: TimerDao) {
            val tabataTemplate = TemplateEntity(
                name = "Табата",
                description = "20 сек работы / 10 сек отдыха, 8 раундов"
            )
            val tabataId = dao.insertTemplateWithNextSortOrder(tabataTemplate)

            val tabataIntervals = mutableListOf<IntervalEntity>()
            for (i in 0 until 8) {
                tabataIntervals.add(
                    IntervalEntity(
                        templateId = tabataId,
                        name = "Работа",
                        durationSeconds = 20,
                        colorHex = "#FF3B30",
                        orderIndex = i * 2
                    )
                )
                tabataIntervals.add(
                    IntervalEntity(
                        templateId = tabataId,
                        name = "Отдых",
                        durationSeconds = 10,
                        colorHex = "#007AFF",
                        orderIndex = i * 2 + 1
                    )
                )
            }
            dao.insertIntervals(tabataIntervals)

            val circuitTemplate = TemplateEntity(
                name = "Круговая",
                description = "30 сек работы / 30 сек отдыха, 3 раунда"
            )
            val circuitId = dao.insertTemplateWithNextSortOrder(circuitTemplate)

            val circuitIntervals = mutableListOf<IntervalEntity>()
            for (i in 0 until 3) {
                circuitIntervals.add(
                    IntervalEntity(
                        templateId = circuitId,
                        name = "Работа",
                        durationSeconds = 30,
                        colorHex = "#FF3B30",
                        orderIndex = i * 2
                    )
                )
                circuitIntervals.add(
                    IntervalEntity(
                        templateId = circuitId,
                        name = "Отдых",
                        durationSeconds = 30,
                        colorHex = "#007AFF",
                        orderIndex = i * 2 + 1
                    )
                )
            }
            dao.insertIntervals(circuitIntervals)
        }
    }
}