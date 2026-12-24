package de.privat.uhr.alarm.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import de.privat.uhr.bedtime.data.BedtimeDao
import de.privat.uhr.bedtime.data.BedtimeNightEntity
import de.privat.uhr.bedtime.data.BedtimeSettingsEntity
import de.privat.uhr.bedtime.data.MoodDao
import de.privat.uhr.bedtime.data.MoodEntity
import de.privat.uhr.timer.data.TimerDao
import de.privat.uhr.timer.data.TimerEntity

@Database(entities = [AlarmEntity::class, TimerEntity::class, BedtimeSettingsEntity::class, BedtimeNightEntity::class, MoodEntity::class, DaysOffEntity::class], version = 6, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun timerDao(): TimerDao
    abstract fun bedtimeDao(): BedtimeDao
    abstract fun moodDao(): MoodDao
    abstract fun daysOffDao(): DaysOffDao

    companion object {
        const val NAME = "uhr.db"
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).build()

        /** v2: mehrere Timer (vorher ein einzelner Timer im DataStore). */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `timers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`label` TEXT NOT NULL, `durationMillis` INTEGER NOT NULL, `totalMillis` INTEGER NOT NULL, " +
                        "`endAtEpochMillis` INTEGER, `pausedRemainingMillis` INTEGER, `createdAt` INTEGER NOT NULL)",
                )
            }
        }

        /** v3: bedtime settings, one row per weekday, and the kind of an alarm (normal or bedtime). */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `alarms` ADD COLUMN `kind` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `bedtime_settings` (`id` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, " +
                        "`bedMinute` INTEGER NOT NULL, `wakeMinute` INTEGER NOT NULL, `reminder1` INTEGER, `reminder2` INTEGER, " +
                        "`dnd` INTEGER NOT NULL, `grayscale` INTEGER NOT NULL, `dimWallpaper` INTEGER NOT NULL, " +
                        "`darkTheme` INTEGER NOT NULL, `aodOff` INTEGER NOT NULL, `pauseUntilEpochDay` INTEGER, " +
                        "`skippedEpochDay` INTEGER, `startedEarlyAtMillis` INTEGER, `endedByHandEpochDay` INTEGER, " +
                        "`zenRuleId` TEXT, `filterSetByUs` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `bedtime_nights` (`dayOfWeek` INTEGER NOT NULL, `bedOn` INTEGER NOT NULL, " +
                        "`alarmOn` INTEGER NOT NULL, `ownBedMinute` INTEGER, `ownWakeMinute` INTEGER, PRIMARY KEY(`dayOfWeek`))",
                )
            }
        }

        /** v4: the bedtime mode can start before bed time (minutes, 0 = at bed time). */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `bedtime_settings` ADD COLUMN `modeLeadMinutes` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v5: sunrise and mood question settings, and the mood answers of the last seven mornings. */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `bedtime_settings` ADD COLUMN `sunrise` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `bedtime_settings` ADD COLUMN `sunriseMinutes` INTEGER NOT NULL DEFAULT 15")
                db.execSQL("ALTER TABLE `bedtime_settings` ADD COLUMN `sunriseHandledWakeMillis` INTEGER")
                db.execSQL("ALTER TABLE `bedtime_settings` ADD COLUMN `askMood` INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `mood_entries` (`epochDay` INTEGER NOT NULL, `value` INTEGER NOT NULL, " +
                        "`atMillis` INTEGER NOT NULL, PRIMARY KEY(`epochDay`))",
                )
            }
        }

        /** v6: days off, and per alarm a date and the exception from days off. */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `alarms` ADD COLUMN `dateEpochDay` INTEGER")
                db.execSQL("ALTER TABLE `alarms` ADD COLUMN `ringOnDaysOff` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `days_off` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`firstEpochDay` INTEGER NOT NULL, `lastEpochDay` INTEGER NOT NULL)",
                )
            }
        }
    }
}
