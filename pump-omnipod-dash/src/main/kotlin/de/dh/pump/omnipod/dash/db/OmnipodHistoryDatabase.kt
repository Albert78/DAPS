package de.dh.pump.omnipod.dash.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `omnipod_history` RENAME COLUMN `timestampMs` TO `timestamp_ms`")
        db.execSQL("ALTER TABLE `omnipod_history` RENAME COLUMN `eventType` TO `event_type`")
        db.execSQL("ALTER TABLE `omnipod_history` RENAME COLUMN `detailText` TO `detail_text`")
        db.execSQL("ALTER TABLE `omnipod_history` RENAME COLUMN `unitsDelivered` TO `units_delivered`")
    }
}

@Database(entities = [OmnipodHistoryEntity::class], version = 2, exportSchema = false)
@TypeConverters(OmnipodHistoryConverters::class)
abstract class OmnipodHistoryDatabase : RoomDatabase() {
    abstract fun historyDao(): OmnipodHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: OmnipodHistoryDatabase? = null

        fun getInstance(context: Context): OmnipodHistoryDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    OmnipodHistoryDatabase::class.java,
                    "omnipod_history_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}