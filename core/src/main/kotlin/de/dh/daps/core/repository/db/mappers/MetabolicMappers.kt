package de.dh.daps.core.repository.db.mappers

import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.therapy.CarbCurveComponentData
import de.dh.daps.common.domain.model.therapy.DeferredBolus
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.InsulinApplication
import de.dh.daps.common.domain.model.therapy.InsulinType
import de.dh.daps.common.domain.model.therapy.MealEntry
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.core.repository.db.entities.DeferredBolusEntity
import de.dh.daps.core.repository.db.entities.InsulinEntity
import de.dh.daps.core.repository.db.entities.InsulinTypeEntity
import de.dh.daps.core.repository.db.entities.MealEntity
import de.dh.daps.core.repository.db.entities.MealTypeEntity

// Meal Converters
fun carbCurveComponentListToString(components: List<CarbCurveComponentData>): String {
    return components.joinToString(";", prefix = "[", postfix = "]") {
        "(weight=${it.weight};peak=${it.peakMinutes.value};riseTau=${it.riseTau.value};decayTau=${it.decayTau.value})"
    }
}

fun stringToCarbCurveComponentList(value: String): List<CarbCurveComponentData> {
    val componentsStr = value.removeSurrounding("[", "]")
    if (componentsStr.isBlank()) return emptyList()
    return componentsStr.split(");(").map { componentStr ->
        val cleanStr = componentStr.removePrefix("(").removeSuffix(")")
        val props = cleanStr.split(";").associate {
            val parts = it.split("=")
            if (parts.size == 2) parts[0] to parts[1] else "" to ""
        }
        val weight = props["weight"]?.toIntOrNull() ?: 0
        val peak = props["peak"]?.toShortOrNull() ?: 0
        val riseTau = props["riseTau"]?.toShortOrNull() ?: 0
        val decayTau = props["decayTau"]?.toShortOrNull() ?: 0
        CarbCurveComponentData(weight, Minutes(peak), Minutes(riseTau), Minutes(decayTau))
    }
}

fun MealType.toEntity() = MealTypeEntity(
    id = this.id,
    name = this.name,
    symbol = this.symbol,
    curve_components = carbCurveComponentListToString(this.components),
    cat = this.cat,
    favorite_sort_order = this.favoriteSortOrder
)

fun MealTypeEntity.toModel() = MealType(
    id = this.id,
    name = this.name,
    symbol = this.symbol,
    components = stringToCarbCurveComponentList(this.curve_components),
    cat = this.cat,
    favoriteSortOrder = this.favorite_sort_order
)

fun MealEntry.toEntity() = MealEntity(
    id = this.id,
    meal_type_id = this.mealType.id,
    timestamp = this.timestamp,
    carb_grams = this.carbGrams,
    description = this.description,
    administered_insulin_amount = this.administeredInsulinAmount
)

fun MealEntity.toModel(type: MealType) = MealEntry(
    id = this.id,
    timestamp = this.timestamp,
    carbGrams = this.carb_grams,
    mealType = type,
    description = this.description,
    administeredInsulinAmount = this.administered_insulin_amount
)

// Insulin Converters
fun InsulinType.toEntity() = InsulinTypeEntity(
    id = this.id,
    name = this.name,
    active_substance = this.activeSubstance,
    peak = this.peak,
    dia = this.dia
)

fun InsulinTypeEntity.toModel() = InsulinType(
    id = this.id,
    name = this.name,
    activeSubstance = this.active_substance,
    peak = this.peak,
    dia = this.dia
)

fun InsulinApplication.toEntity() = InsulinEntity(
    id = this.id,
    timestamp = this.timestamp,
    amount = this.amount,
    insulin_type_id = this.insulinType.id,
    origin = this.origin,
    basal = this.basal,
    correction = this.correction,
    meal = this.meal,
    status = this.status,
    pump_id = this.pumpId
)

fun InsulinEntity.toModel(type: InsulinType) = InsulinApplication(
    id = this.id,
    timestamp = this.timestamp,
    amount = this.amount,
    insulinType = type,
    origin = this.origin,
    basal = this.basal,
    correction = this.correction,
    meal = this.meal,
    status = this.status,
    pumpId = this.pump_id
)

// Deferred Bolus Converters
fun DeferredBolus.toEntity() = DeferredBolusEntity(
    id = this.id,
    timestamp = this.timestamp,
    amount = this.amount.iu,
    meal_id = this.mealId
)

fun DeferredBolusEntity.toModel() = DeferredBolus(
    id = this.id,
    amount = InsulinAmount(this.amount),
    timestamp = this.timestamp,
    mealId = this.meal_id
)