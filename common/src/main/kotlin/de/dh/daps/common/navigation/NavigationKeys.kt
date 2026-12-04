package de.dh.daps.common.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable object DashboardRoute : NavKey
@Serializable object HistoryRoute : NavKey
@Serializable object PermissionsRoute : NavKey
@Serializable object PreferencesMainRoute : NavKey
@Serializable object AppDataRoute : NavKey
@Serializable object DataRetentionRoute : NavKey
@Serializable object InsulinProfilesRoute : NavKey
@Serializable data class InsulinProfileEditorRoute(val profileId: Long? = null, val isCopy: Boolean = false, val newName: String? = null) : NavKey
@Serializable object CurrentTherapySettingsRoute : NavKey
@Serializable object MealCorrectionBolusRoute : NavKey
@Serializable data class HistoricalMealRoute(val mealId: Long) : NavKey
@Serializable object MealsRoute : NavKey
@Serializable object MealTypesRoute : NavKey
@Serializable data class MealTypeEditorRoute(val mealTypeId: String? = null) : NavKey
@Serializable object InsulinHistoryRoute : NavKey
@Serializable object RemindersRoute : NavKey
@Serializable object PastRemindersRoute : NavKey
@Serializable data class ReminderEditorRoute(val reminderId: Long? = null) : NavKey
@Serializable object FoodLibraryRoute : NavKey
@Serializable data class FoodEditorRoute(val foodId: Long? = null) : NavKey
@Serializable data class FoodPhotoDetailRoute(
    val title: String,
    val subTitle: String = "",
    val imagePaths: List<String>,
    val initialIndex: Int = 0
) : NavKey
@Serializable object BgEditorRoute : NavKey
@Serializable object TherapyAdjustmentRoute : NavKey
@Serializable object ScheduledTherapyAdjustmentRoute : NavKey
@Serializable object TherapyAdjustmentPresetsRoute : NavKey
@Serializable data class TherapyAdjustmentEditorRoute(val adjustmentId: Long? = null) : NavKey
enum class SystemControlTab {
    OVERVIEW,
    GLUCOSE_SOURCE,
    PUMP
}

@Serializable data class SystemControlRoute(
    val initialTab: SystemControlTab = SystemControlTab.OVERVIEW
) : NavKey
@Serializable object PumpSetupRoute : NavKey
@Serializable object GlucoseSourceSetupRoute : NavKey
@Serializable object PumpSettingsRoute : NavKey
@Serializable object GlucoseSourceSettingsRoute : NavKey
@Serializable object CoreDecisionsRoute : NavKey
@Serializable object MasterDataRoute : NavKey
@Serializable object InsulinTypesRoute : NavKey
@Serializable data class InsulinTypeEditorRoute(val insulinTypeId: String? = null) : NavKey
@Serializable object AlertProfilesRoute : NavKey
@Serializable data class AlertProfileEditorRoute(val profileId: Long? = null) : NavKey
enum class ManualControlInitialDialog { NONE, BOLUS, TEMP_BASAL }

@Serializable data class ManualControlRoute(
    val initialDialog: ManualControlInitialDialog = ManualControlInitialDialog.NONE
) : NavKey