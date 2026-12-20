package de.dh.daps.common.domain.model.therapy

import android.content.Context
import de.dh.daps.common.DEFAULT_BASAL_UNITS_PER_HOUR
import de.dh.daps.common.DEFAULT_BG_LOW_THRESHOLD_MGDL
import de.dh.daps.common.DEFAULT_BG_TARGET_MGDL
import de.dh.daps.common.DEFAULT_CR_GRAM_PER_UNIT
import de.dh.daps.common.DEFAULT_ISF_MGDL_PER_UNIT
import de.dh.daps.common.ID_INSULIN_APIDRA
import de.dh.daps.common.ID_INSULIN_FIASP
import de.dh.daps.common.ID_INSULIN_HUMALOG
import de.dh.daps.common.ID_INSULIN_LYUMJEV
import de.dh.daps.common.ID_INSULIN_NOVORAPID
import de.dh.daps.common.ID_MEAL_FAST
import de.dh.daps.common.ID_MEAL_HIGH_FAT
import de.dh.daps.common.ID_MEAL_SLOW
import de.dh.daps.common.ID_MEAL_STANDARD
import de.dh.daps.common.R
import de.dh.daps.common.domain.model.data.BgBlock
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.data.Block
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.food.FoodItem

val FAST_KE_DEFAULT_PEAK = Minutes(25)

fun getDefaultInsulinTypes(context: Context): List<InsulinType> = listOf(
    InsulinType(
        id = ID_INSULIN_NOVORAPID,
        name = context.getString(R.string.insulin_type_novorapid_name),
        activeSubstance = context.getString(R.string.insulin_type_aspart_substance),
        dia = Minutes.ofHours(5),
        peak = Minutes(75)
    ),
    InsulinType(
        id = ID_INSULIN_FIASP,
        name = context.getString(R.string.insulin_type_fiasp_name),
        activeSubstance = context.getString(R.string.insulin_type_aspart_substance),
        dia = Minutes.ofHours(4),
        peak = Minutes(55)
    ),
    InsulinType(
        id = ID_INSULIN_HUMALOG,
        name = context.getString(R.string.insulin_type_humalog_name),
        activeSubstance = context.getString(R.string.insulin_type_lispro_substance),
        dia = Minutes.ofHours(5),
        peak = Minutes(60)
    ),
    InsulinType(
        id = ID_INSULIN_LYUMJEV,
        name = context.getString(R.string.insulin_type_lyumjev_name),
        activeSubstance = context.getString(R.string.insulin_type_lispro_substance),
        dia = Minutes.ofHours(5),
        peak = Minutes(45)
    ),
    InsulinType(
        id = ID_INSULIN_APIDRA,
        name = context.getString(R.string.insulin_type_apidra_name),
        activeSubstance = context.getString(R.string.insulin_type_glulisine_substance),
        dia = Minutes.ofHours(5),
        peak = Minutes(60)
    ),
)

fun getDefaultFastMealType(context: Context): MealType = MealType(
    id = ID_MEAL_FAST,
    name = context.getString(R.string.meal_type_fast_carbs_name),
    components = listOf(
        CarbCurveComponentData(weight = 100, peakMinutes = FAST_KE_DEFAULT_PEAK, riseTau = Minutes(12), decayTau = Minutes(45))
    ),
    cat = Minutes(120),
    favoriteSortOrder = 0
)

fun getDefaultStandardMealType(context: Context): MealType = MealType(
    id = ID_MEAL_STANDARD,
    name = context.getString(R.string.meal_type_standard_meal_name),
    components = listOf(
        CarbCurveComponentData(weight = 70, peakMinutes = Minutes(75), riseTau = Minutes(25), decayTau = Minutes(65)),
        CarbCurveComponentData(weight = 30, peakMinutes = Minutes(150), riseTau = Minutes(50), decayTau = Minutes(105))
    ),
    cat = Minutes.ofHours(6),
    favoriteSortOrder = 1
)

fun getDefaultHighFatMealType(context: Context): MealType = MealType(
    id = ID_MEAL_HIGH_FAT,
    name = context.getString(R.string.meal_type_high_fat_meal_name),
    components = listOf(
        CarbCurveComponentData(weight = 35, peakMinutes = Minutes(60), riseTau = Minutes(20), decayTau = Minutes(60)),
        CarbCurveComponentData(weight = 65, peakMinutes = Minutes(240), riseTau = Minutes(80), decayTau = Minutes(150))
    ),
    cat = Minutes.ofHours(9),
    favoriteSortOrder = 2
)

fun getDefaultSlowMealType(context: Context): MealType = MealType(
    id = ID_MEAL_SLOW,
    name = context.getString(R.string.meal_type_slow_meal_name),
    components = listOf(
        CarbCurveComponentData(weight = 40, peakMinutes = Minutes(120), riseTau = Minutes(40), decayTau = Minutes(75)),
        CarbCurveComponentData(weight = 60, peakMinutes = Minutes(300), riseTau = Minutes(100), decayTau = Minutes(150))
    ),
    cat = Minutes.ofHours(10),
    favoriteSortOrder = 3
)

fun getDefaultMealTypes(context: Context): List<MealType> = listOf(
    getDefaultFastMealType(context),
    getDefaultStandardMealType(context),
    getDefaultHighFatMealType(context),
    getDefaultSlowMealType(context)
)

fun getDefaultBgBlocks(): List<BgBlock> = listOf(
    BgBlock(
        Minutes.ofHours(24),
        BgValue.fromMgDl(DEFAULT_BG_TARGET_MGDL),
        BgValue.fromMgDl(DEFAULT_BG_LOW_THRESHOLD_MGDL)
    )
)

fun getDefaultInsulinProfile(context: Context, insulinTypes: List<InsulinType>): InsulinProfile = InsulinProfile(
    name = context.getString(R.string.profile_default_normal_name),
    basalBlocks = listOf(
        Block(
            Minutes.ofHours(24),
            DEFAULT_BASAL_UNITS_PER_HOUR
        )
    ),
    isfBlocks = listOf(Block(Minutes.ofHours(24), DEFAULT_ISF_MGDL_PER_UNIT)),
    crBlocks = listOf(Block(Minutes.ofHours(24), DEFAULT_CR_GRAM_PER_UNIT)),
    insulinSettings = insulinTypes.map { type ->
        ProfileInsulinSetting(
            insulinType = type,
            dia = type.dia,
            peak = type.peak
        )
    }
)

fun getDefaultInsulinProfile(context: Context, insulinType: InsulinType): InsulinProfile =
    getDefaultInsulinProfile(context, listOf(insulinType))

fun getDefaultTherapyAdjustments(context: Context): List<TherapyAdjustment> = listOf(
    TherapyAdjustment(name = context.getString(R.string.therapy_adjustment_preset_biking), percentage = -30, targetBgMgDl = 150, lowThresholdMgDl = 100),
    TherapyAdjustment(name = context.getString(R.string.therapy_adjustment_preset_climbing), percentage = -40, targetBgMgDl = 160, lowThresholdMgDl = 110),
    TherapyAdjustment(name = context.getString(R.string.therapy_adjustment_preset_alcohol), percentage = -15, targetBgMgDl = 120, lowThresholdMgDl = 80),
    TherapyAdjustment(name = context.getString(R.string.therapy_adjustment_preset_sick), percentage = 30),
    TherapyAdjustment(name = context.getString(R.string.therapy_adjustment_preset_stress), percentage = 20, targetBgMgDl = 115, lowThresholdMgDl = 75)
)

fun getDefaultFoodItems(context: Context): List<FoodItem> = listOf(
    FoodItem(
        id = 1,
        name = context.getString(R.string.food_item_default_muesli_name),
        description = context.getString(R.string.food_item_default_muesli_description),
        portionSize = context.getString(R.string.food_item_default_muesli_portion_size),
        mealTypeId = ID_MEAL_STANDARD,
        carbsGrams = 180.0,
        category = context.getString(R.string.food_item_default_muesli_category),
        isFavorite = true
    ),
    FoodItem(
        id = 2,
        name = context.getString(R.string.food_item_default_whole_wheat_bread_name),
        description = context.getString(R.string.food_item_default_whole_wheat_bread_description),
        portionSize = context.getString(R.string.food_item_default_whole_wheat_bread_portion_size),
        mealTypeId = ID_MEAL_STANDARD,
        carbsGrams = 50.0,
        category = context.getString(R.string.food_item_default_whole_wheat_bread_category),
        isFavorite = true
    ),
    FoodItem(
        id = 3,
        name = context.getString(R.string.food_item_default_pizza_name),
        description = "",
        portionSize = context.getString(R.string.food_item_default_pizza_portion_size),
        mealTypeId = ID_MEAL_HIGH_FAT,
        carbsGrams = 100.0,
        category = context.getString(R.string.food_item_default_pizza_category),
        isFavorite = false
    )
)