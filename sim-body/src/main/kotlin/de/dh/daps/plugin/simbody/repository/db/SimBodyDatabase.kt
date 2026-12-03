package de.dh.daps.plugin.simbody.repository.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `sim_history` RENAME COLUMN `bgMgDl` TO `bg_mg_dl`")
        db.execSQL("ALTER TABLE `sim_history` RENAME COLUMN `carbImpact` TO `carb_impact`")
        db.execSQL("ALTER TABLE `sim_history` RENAME COLUMN `insulinImpact` TO `insulin_impact`")
        db.execSQL("ALTER TABLE `sim_history` RENAME COLUMN `endogenousImpact` TO `endogenous_impact`")
        db.execSQL("ALTER TABLE `sim_history` RENAME COLUMN `exerciseImpact` TO `exercise_impact`")
        db.execSQL("ALTER TABLE `sim_history` RENAME COLUMN `stressImpact` TO `stress_impact`")

        db.execSQL("ALTER TABLE `simulation_state` RENAME COLUMN `lastSimulationTimestamp` TO `last_simulation_timestamp`")
        db.execSQL("ALTER TABLE `simulation_state` RENAME COLUMN `exerciseIntensity` TO `exercise_intensity`")
        db.execSQL("ALTER TABLE `simulation_state` RENAME COLUMN `stressLevel` TO `stress_level`")
        db.execSQL("ALTER TABLE `simulation_state` RENAME COLUMN `illnessFactor` TO `illness_factor`")
        db.execSQL("ALTER TABLE `simulation_state` RENAME COLUMN `isSensorEnabled` TO `is_sensor_enabled`")
        db.execSQL("ALTER TABLE `simulation_state` RENAME COLUMN `sensorNoiseFactor` TO `sensor_noise_factor`")
        db.execSQL("ALTER TABLE `simulation_state` RENAME COLUMN `sensorDrift` TO `sensor_drift`")

        db.execSQL("ALTER TABLE `sim_events` RENAME COLUMN `detailId` TO `detail_id`")
        db.execSQL("ALTER TABLE `sim_events` RENAME COLUMN `insulinOrigin` TO `insulin_origin`")

        db.execSQL("ALTER TABLE `body_profiles` RENAME COLUMN `isfBlocks` TO `isf_blocks`")
        db.execSQL("ALTER TABLE `body_profiles` RENAME COLUMN `crBlocks` TO `cr_blocks`")
        db.execSQL("ALTER TABLE `body_profiles` RENAME COLUMN `liverGlucoseOutputBlocks` TO `liver_glucose_output_blocks`")
        db.execSQL("ALTER TABLE `body_profiles` RENAME COLUMN `isActive` TO `is_active`")

        db.execSQL("ALTER TABLE `pump_state` RENAME COLUMN `batteryLevel` TO `battery_level`")
        db.execSQL("ALTER TABLE `pump_state` RENAME COLUMN `reservoirLevel` TO `reservoir_level`")
        db.execSQL("ALTER TABLE `pump_state` RENAME COLUMN `isOccluded` TO `is_occluded`")
        db.execSQL("ALTER TABLE `pump_state` RENAME COLUMN `isPrimed` TO `is_primed`")
        db.execSQL("ALTER TABLE `pump_state` RENAME COLUMN `hasHardwareError` TO `has_hardware_error`")
        db.execSQL("ALTER TABLE `pump_state` RENAME COLUMN `isBroken` TO `is_broken`")
        db.execSQL("ALTER TABLE `pump_state` RENAME COLUMN `isSuspended` TO `is_suspended`")
        db.execSQL("ALTER TABLE `pump_state` RENAME COLUMN `lastBasalDeliveryTimestamp` TO `last_basal_delivery_timestamp`")
        db.execSQL("ALTER TABLE `pump_state` RENAME COLUMN `tempBasalPercent` TO `temp_basal_percent`")
        db.execSQL("ALTER TABLE `pump_state` RENAME COLUMN `tempBasalExpiry` TO `temp_basal_expiry`")

        db.execSQL("ALTER TABLE `pump_history` RENAME COLUMN `deliveryType` TO `delivery_type`")
    }
}

@Database(entities = [
    SimHistoryEntity::class,
    SimulationStateEntity::class,
    SimEventEntity::class,
    BodyProfileEntity::class,
    PumpStateEntity::class,
    PumpHistoryEntity::class
], version = 2)
@TypeConverters(SimBodyTypeConverters::class)
abstract class SimBodyDatabase : RoomDatabase() {
    abstract fun impactDao(): SimBodyDao
    abstract fun pumpDao(): PumpDao

    companion object {
        private const val DATABASE_NAME = "SimBodyDatabase.db"

        @Volatile
        private var INSTANCE: SimBodyDatabase? = null

        fun getInstance(context: Context): SimBodyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SimBodyDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build().also { INSTANCE = it }
            }
        }
    }
}