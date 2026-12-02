package de.dh.daps.core.repository

import android.content.Context
import de.dh.daps.common.ID_INSULIN_NOVORAPID
import de.dh.daps.common.domain.model.alarm.getDefaultAlertProfiles
import de.dh.daps.common.domain.model.engine.CurrentSettings
import de.dh.daps.common.domain.model.therapy.getDefaultBgBlocks
import de.dh.daps.common.domain.model.therapy.getDefaultInsulinProfile
import de.dh.daps.common.domain.model.therapy.getDefaultInsulinTypes
import de.dh.daps.common.domain.model.therapy.getDefaultMealTypes
import de.dh.daps.common.domain.model.food.FoodItem
import de.dh.daps.common.domain.model.therapy.getDefaultTherapyAdjustments

object DatabaseInitializer {
    suspend fun isInitialized(
        therapyRepository: TherapyRepository,
        settingsRepository: SettingsRepository
    ): Boolean {
        val settings = settingsRepository.getCurrentSettings()
        val therapySettings = therapyRepository.getCurrentTherapySettingsOrNull()
        return settings != null && therapySettings != null
    }

    suspend fun initialize(
        context: Context,
        treatmentRepository: TreatmentRepository,
        therapyRepository: TherapyRepository,
        settingsRepository: SettingsRepository,
        alertProfileRepository: AlertProfileRepository,
        foodRepository: FoodRepository? = null
    ) {
        initializeDefaultData(context, treatmentRepository, therapyRepository, settingsRepository, alertProfileRepository, foodRepository)
    }

    suspend fun initializeDefaultData(
        context: Context,
        treatmentRepository: TreatmentRepository,
        therapyRepository: TherapyRepository,
        settingsRepository: SettingsRepository,
        alertProfileRepository: AlertProfileRepository,
        foodRepository: FoodRepository? = null
    ) {
        initializeInsulinTypes(context, treatmentRepository)
        initializeMealTypes(context, treatmentRepository)
        initializeDefaultInsulinProfileAndCurrentTherapy(context, therapyRepository)
        initializeSettings(settingsRepository)
        initializeDefaultAlertProfiles(context, alertProfileRepository)
        initializeDefaultTherapyAdjustments(context, therapyRepository)
        foodRepository?.let { initializeDemoFoodItems(it) }
    }

    suspend fun ensureMinimumSettings(
        context: Context,
        treatmentRepository: TreatmentRepository,
        therapyRepository: TherapyRepository,
        settingsRepository: SettingsRepository,
        alertProfileRepository: AlertProfileRepository
    ) {
        initializeInsulinTypes(context, treatmentRepository)
        initializeMealTypes(context, treatmentRepository)
        initializeSettings(settingsRepository)
        initializeDefaultAlertProfiles(context, alertProfileRepository)
        initializeDefaultTherapyAdjustments(context, therapyRepository)
    }

    private suspend fun initializeInsulinTypes(context: Context, repository: TreatmentRepository) {
        if (repository.getAllInsulinTypes().isNotEmpty()) {
            return
        }
        getDefaultInsulinTypes(context).forEach {
            repository.insertOrUpdateInsulinType(it)
        }
    }

    private suspend fun initializeMealTypes(context: Context, repository: TreatmentRepository) {
        if (repository.getAllMealTypes().isNotEmpty()) {
            return
        }
        getDefaultMealTypes(context).forEach {
            repository.insertOrUpdateMealType(it)
        }
    }

    private suspend fun initializeDefaultInsulinProfileAndCurrentTherapy(context: Context, repository: TherapyRepository) {
        val insulinTypes = repository.getAllInsulinTypes()
        if (insulinTypes.isEmpty()) return

        val defaultInsulinType = insulinTypes.firstOrNull { it.id == ID_INSULIN_NOVORAPID } ?: insulinTypes.first()

        var profiles = repository.getAllInsulinProfiles()
        if (profiles.isEmpty()) {
            val normalProfile = getDefaultInsulinProfile(context, defaultInsulinType)
            repository.insertInsulinProfile(normalProfile)
            profiles = listOf(normalProfile)
        }

        if (repository.getCurrentTherapySettingsOrNull() == null) {
            val activeProfile = profiles.first()

            repository.updateCurrentTherapySettings(
                insulinProfileId = activeProfile.id,
                defaultBgBlocks = getDefaultBgBlocks()
            )
        }
    }

    private suspend fun initializeSettings(repository: SettingsRepository) {
        if (repository.getCurrentSettings() == null) {
            repository.updateCurrentSettings(CurrentSettings())
        }
    }

    private suspend fun initializeDefaultAlertProfiles(context: Context, repository: AlertProfileRepository) {
        if (repository.getAllAlertProfiles().isNotEmpty()) {
            return
        }
        getDefaultAlertProfiles(context).forEach { profile ->
            val id = repository.insertAlertProfile(profile)
            if (profile.isDefault) {
                repository.setActiveAlertProfile(id)
            }
        }
    }

    private suspend fun initializeDefaultTherapyAdjustments(context: Context, repository: TherapyRepository) {
        if (repository.getAllTherapyAdjustments().isNotEmpty()) {
            return
        }
        getDefaultTherapyAdjustments(context).forEach { adjustment ->
            repository.insertTherapyAdjustment(adjustment)
        }
    }

    private suspend fun initializeDemoFoodItems(repository: FoodRepository) {
        if (repository.getAllFoodItems().isNotEmpty()) {
            return
        }
        val demoItems = listOf(
            FoodItem(
                name = "Apfel",
                description = "Frischer Apfel, mittelgroß",
                portionSize = "1 Stück (ca. 150g)",
                carbsGrams = 18.0,
                category = "Obst",
                isFavorite = true
            ),
            FoodItem(
                name = "Vollkornbrot",
                description = "Feines Vollkornbrot",
                portionSize = "1 Scheibe (ca. 50g)",
                carbsGrams = 20.0,
                category = "Brot",
                isFavorite = true
            ),
            FoodItem(
                name = "Spaghetti gekocht",
                description = "Hartweizengrieß Spaghetti gekocht",
                portionSize = "100g",
                carbsGrams = 25.0,
                category = "Teigwaren",
                isFavorite = false
            )
        )
        demoItems.forEach { repository.saveFoodItem(it) }
    }
}