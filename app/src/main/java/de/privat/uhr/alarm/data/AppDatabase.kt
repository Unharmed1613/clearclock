package de.privat.uhr.alarm.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import de.privat.uhr.timer.data.TimerDao
import de.privat.uhr.timer.data.TimerEntity

@Database(entities = [AlarmEntity::class, TimerEntity::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun timerDao(): TimerDao

    companion object {
        const val NAME = "uhr.db"
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME).addMigrations(MIGRATION_1_2).build()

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
    }
}
