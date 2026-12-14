package de.dh.daps.core.repository.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import de.dh.daps.common.ID_MEAL_FAST
import de.dh.daps.common.ID_MEAL_HIGH_FAT
import de.dh.daps.common.ID_MEAL_SLOW
import de.dh.daps.common.ID_MEAL_STANDARD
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

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Table: meal
        db.execSQL("ALTER TABLE `meal` RENAME COLUMN `carbGrams` TO `carb_grams`")
        db.execSQL("ALTER TABLE `meal` RENAME COLUMN `administeredInsulinAmount` TO `administered_insulin_amount`")

        // Table: core_insights
        db.execSQL("ALTER TABLE `core_insights` RENAME COLUMN `bgOriginal` TO `bg_original`")
        db.execSQL("ALTER TABLE `core_insights` RENAME COLUMN `bgFiltered` TO `bg_filtered`")
        db.execSQL("ALTER TABLE `core_insights` RENAME COLUMN `deviationPerTick` TO `deviation_per_tick`")
        db.execSQL("ALTER TABLE `core_insights` RENAME COLUMN `futureActiveInsulin` TO `future_active_insulin`")
        db.execSQL("ALTER TABLE `core_insights` RENAME COLUMN `futureActiveCarbs` TO `future_active_carbs`")
        db.execSQL("ALTER TABLE `core_insights` RENAME COLUMN `predictedBgAtCorrection` TO `predicted_bg_at_correction`")
        db.execSQL("ALTER TABLE `core_insights` RENAME COLUMN `targetBg` TO `target_bg`")
        db.execSQL("ALTER TABLE `core_insights` RENAME COLUMN `actionBolus` TO `action_bolus`")
        db.execSQL("ALTER TABLE `core_insights` RENAME COLUMN `actionTempBasalPercent` TO `action_temp_basal_percent`")
        db.execSQL("ALTER TABLE `core_insights` RENAME COLUMN `actionTempBasalDuration` TO `action_temp_basal_duration`")

        // Table: wakeup_metrics
        db.execSQL("ALTER TABLE `wakeup_metrics` RENAME COLUMN `wakeupId` TO `wakeup_id`")
        db.execSQL("ALTER TABLE `wakeup_metrics` RENAME COLUMN `scheduledTime` TO `scheduled_time`")
        db.execSQL("ALTER TABLE `wakeup_metrics` RENAME COLUMN `dispatchTime` TO `dispatch_time`")
        db.execSQL("ALTER TABLE `wakeup_metrics` RENAME COLUMN `onWakeupStartTime` TO `on_wakeup_start_time`")
        db.execSQL("ALTER TABLE `wakeup_metrics` RENAME COLUMN `onWakeupEndTime` TO `on_wakeup_end_time`")

        // Table: tick_metrics
        db.execSQL("ALTER TABLE `tick_metrics` RENAME COLUMN `handlerName` TO `handler_name`")
        db.execSQL("ALTER TABLE `tick_metrics` RENAME COLUMN `startTime` TO `start_time`")
        db.execSQL("ALTER TABLE `tick_metrics` RENAME COLUMN `endTime` TO `end_time`")

        // Table: retention_settings
        db.execSQL("ALTER TABLE `retention_settings` RENAME COLUMN `glucoseReadings` TO `glucose_readings`")
        db.execSQL("ALTER TABLE `retention_settings` RENAME COLUMN `therapyHistory` TO `therapy_history`")
        db.execSQL("ALTER TABLE `retention_settings` RENAME COLUMN `deviceHardwareLogs` TO `device_hardware_logs`")
        db.execSQL("ALTER TABLE `retention_settings` RENAME COLUMN `reminders` TO `reminders`")
        db.execSQL("ALTER TABLE `retention_settings` RENAME COLUMN `systemMetrics` TO `system_metrics`")
        db.execSQL("ALTER TABLE `retention_settings` RENAME COLUMN `other` TO `other`")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            UPDATE `meal_type` 
            SET `curve_components` = '[(weight=100;peak=25;riseTau=12;decayTau=45)]', `cat` = 120 
            WHERE `id` = '$ID_MEAL_FAST'
        """.trimIndent())

        db.execSQL("""
            UPDATE `meal_type` 
            SET `curve_components` = '[(weight=70;peak=75;riseTau=25;decayTau=65);(weight=30;peak=150;riseTau=50;decayTau=105)]', `cat` = 360 
            WHERE `id` = '$ID_MEAL_STANDARD'
        """.trimIndent())

        db.execSQL("""
            UPDATE `meal_type` 
            SET `curve_components` = '[(weight=35;peak=60;riseTau=20;decayTau=60);(weight=65;peak=240;riseTau=80;decayTau=150)]', `cat` = 540 
            WHERE `id` = '$ID_MEAL_HIGH_FAT'
        """.trimIndent())

        db.execSQL("""
            UPDATE `meal_type` 
            SET `curve_components` = '[(weight=40;peak=120;riseTau=40;decayTau=75);(weight=60;peak=300;riseTau=100;decayTau=150)]', `cat` = 600 
            WHERE `id` = '$ID_MEAL_SLOW'
        """.trimIndent())

        // Migrate any custom user-created meal types
        val cursor = db.query(
            "SELECT id, curve_components, cat FROM `meal_type` WHERE `id` NOT IN ('$ID_MEAL_FAST', '$ID_MEAL_STANDARD', '$ID_MEAL_HIGH_FAT', '$ID_MEAL_SLOW')"
        )
        cursor.use {
            val idIdx = cursor.getColumnIndex("id")
            val componentsIdx = cursor.getColumnIndex("curve_components")
            val catIdx = cursor.getColumnIndex("cat")

            while (cursor.moveToNext()) {
                val id = cursor.getString(idIdx)
                val rawComponents = cursor.getString(componentsIdx) ?: ""
                val cat = if (catIdx != -1 && !cursor.isNull(catIdx)) cursor.getInt(catIdx) else 180

                val updatedComponents = migrateCustomMealTypeComponents(rawComponents, cat)
                db.execSQL(
                    "UPDATE `meal_type` SET `curve_components` = ? WHERE `id` = ?",
                    arrayOf(updatedComponents, id)
                )
            }
        }
    }

    private fun migrateCustomMealTypeComponents(rawComponents: String, cat: Int): String {
        val componentsStr = rawComponents.removeSurrounding("[", "]")
        if (componentsStr.isBlank()) return rawComponents

        val list = componentsStr.split(");(").map { componentStr ->
            val cleanStr = componentStr.removePrefix("(").removeSuffix(")")
            val props = cleanStr.split(";").associate {
                val parts = it.split("=")
                if (parts.size == 2) parts[0] to parts[1] else "" to ""
            }

            val peak = props["peak"]?.toIntOrNull() ?: 30

            // Derive riseTau if missing/zero: in the middle of peakMinutes (peak / 2)
            var riseTau = props["riseTau"]?.toIntOrNull() ?: 0
            if (riseTau <= 0) {
                riseTau = (peak / 2).coerceIn(1, maxOf(1, peak - 1))
            }

            // Derive decayTau if missing/zero: based on remaining absorption time (cat - peak) / 2
            var decayTau = props["decayTau"]?.toIntOrNull() ?: 0
            if (decayTau <= 0) {
                decayTau = if (cat > peak) {
                    ((cat - peak) / 2).coerceAtLeast(15)
                } else {
                    maxOf(45, peak)
                }
            }

            val weight = props["weight"]?.toIntOrNull() ?: 100

            "(weight=$weight;peak=$peak;riseTau=$riseTau;decayTau=$decayTau)"
        }

        return list.joinToString(";", prefix = "[", postfix = "]")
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
], version = 7)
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
        const val CURRENT_DATABASE_VERSION = "7.0"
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
                        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)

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