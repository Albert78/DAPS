package de.dh.daps.core.repository.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import de.dh.daps.core.repository.db.dao.AlertProfileDao
import de.dh.daps.core.repository.db.dao.FoodDao
import de.dh.daps.core.repository.db.dao.MetabolicEventsDao
import de.dh.daps.core.repository.db.dao.ProviderDao
import de.dh.daps.core.repository.db.dao.ReminderDao
import de.dh.daps.core.repository.db.dao.RetentionSettingsDao
import de.dh.daps.core.repository.db.dao.SettingsDao
import de.dh.daps.core.repository.db.dao.SystemMetricsDao
import de.dh.daps.core.repository.db.dao.TherapyDao
import de.dh.daps.core.repository.db.entities.AlertProfileEntity
import de.dh.daps.core.repository.db.entities.CoreInsightEntity
import de.dh.daps.core.repository.db.entities.CurrentSettingsEntity
import de.dh.daps.core.repository.db.entities.CurrentTherapySettingsEntity
import de.dh.daps.core.repository.db.entities.DataProviderEntity
import de.dh.daps.core.repository.db.entities.DeferredBolusEntity
import de.dh.daps.core.repository.db.entities.FoodItemEntity
import de.dh.daps.core.repository.db.entities.GlucoseReadingEntity
import de.dh.daps.core.repository.db.entities.InsulinEntity
import de.dh.daps.core.repository.db.entities.InsulinProfileEntity
import de.dh.daps.core.repository.db.entities.InsulinTypeEntity
import de.dh.daps.core.repository.db.entities.MealEntity
import de.dh.daps.core.repository.db.entities.MealTypeEntity
import de.dh.daps.core.repository.db.entities.ReminderEntity
import de.dh.daps.core.repository.db.entities.RetentionSettingsEntity
import de.dh.daps.core.repository.db.entities.ScheduledTherapyAdjustmentEntity
import de.dh.daps.core.repository.db.entities.SensorTypeEntity
import de.dh.daps.core.repository.db.entities.TherapyAdjustmentEntity
import de.dh.daps.core.repository.db.entities.TickMetricEntity
import de.dh.daps.core.repository.db.entities.WakeupMetricEntity
import java.util.concurrent.Executors

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `core_insights` RENAME COLUMN `predictedBgAtPeak` TO `predictedBgAtCorrection`")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `core_insights` RENAME COLUMN `actionTempBasalDurationInHours` TO `actionTempBasalDuration`")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `meal_type` ADD COLUMN `favorite_sort_order` INTEGER DEFAULT NULL")
        db.execSQL("UPDATE `meal_type` SET `favorite_sort_order` = `sort_order` WHERE `sort_order` < 4")
        db.execSQL("ALTER TABLE `meal_type` DROP COLUMN `sort_order`")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `food_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `portion_size` TEXT NOT NULL,
                `carbs_grams` REAL NOT NULL,
                `meal_type_id` TEXT,
                `category` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `image_paths` TEXT NOT NULL,
                `is_favorite` INTEGER NOT NULL,
                `created_at` INTEGER NOT NULL,
                `updated_at` INTEGER NOT NULL
            )
        """.trimIndent())
    }
}

@Database(entities = [
    // Providers
    SensorTypeEntity::class,
    DataProviderEntity::class,
    GlucoseReadingEntity::class,

    // Therapy
    InsulinProfileEntity::class,
    CurrentTherapySettingsEntity::class,
    ScheduledTherapyAdjustmentEntity::class,
    TherapyAdjustmentEntity::class,
    CurrentSettingsEntity::class,
    AlertProfileEntity::class,

    // Metabolic events
    MealTypeEntity::class,
    MealEntity::class,
    FoodItemEntity::class,
    ReminderEntity::class,
    InsulinTypeEntity::class,
    InsulinEntity::class,
    DeferredBolusEntity::class,
    CoreInsightEntity::class,
    WakeupMetricEntity::class,
    TickMetricEntity::class,
    RetentionSettingsEntity::class
], version = 5)
@TypeConverters(
    DbTypeConverters::class
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun providerDao(): ProviderDao
    abstract fun therapyDao(): TherapyDao
    abstract fun metabolicEventsDao(): MetabolicEventsDao
    abstract fun settingsDao(): SettingsDao
    abstract fun systemMetricsDao(): SystemMetricsDao
    abstract fun alertProfileDao(): AlertProfileDao
    abstract fun reminderDao(): ReminderDao
    abstract fun retentionSettingsDao(): RetentionSettingsDao
    abstract fun foodDao(): FoodDao

    companion object {
        const val CURRENT_DATABASE_VERSION = "5.0"
        private const val DATABASE_NAME = "ApsDatabase.db"
        private const val LOG_DB_STATEMENTS = false

        @Volatile
        private var INSTANCE: AppDatabase? = null
        private val sLock = Any()

        fun getInstance(context: Context): AppDatabase {
            synchronized(sLock) {
                if (INSTANCE == null) {
                    val dbBuilder = Room.databaseBuilder(
                        context.applicationContext,
                        AppDatabase::class.java,
                        DATABASE_NAME
                    )
                        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                        .fallbackToDestructiveMigration(true)
                        .fallbackToDestructiveMigration(true)

                    if (LOG_DB_STATEMENTS) {
                        dbBuilder.setQueryCallback({ sqlQuery, bindArgs ->
                            println("SQL Query: $sqlQuery SQL Args: $bindArgs")
                        }, Executors.newSingleThreadExecutor())
                    }
                    INSTANCE = dbBuilder.build()
                }
                return INSTANCE!!
            }
        }
    }
}