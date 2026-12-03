package de.dh.daps.core.repository.db.mappers

import de.dh.daps.core.aps.CoreInsight
import de.dh.daps.core.repository.TickHandlerMetric
import de.dh.daps.core.repository.WakeupMetric
import de.dh.daps.core.repository.db.entities.CoreInsightEntity
import de.dh.daps.core.repository.db.entities.TickMetricEntity
import de.dh.daps.core.repository.db.entities.WakeupMetricEntity

fun WakeupMetric.toEntity() = WakeupMetricEntity(
    tag = tag,
    wakeup_id = wakeupId?.toInt(),
    scheduled_time = scheduledTime,
    dispatch_time = dispatchTime,
    on_wakeup_start_time = onWakeupStartTime,
    on_wakeup_end_time = onWakeupEndTime
)

fun TickHandlerMetric.toEntity() = TickMetricEntity(
    tick = tick,
    handler_name = handlerName,
    start_time = startTime,
    end_time = endTime
)

fun CoreInsight.toEntity() = CoreInsightEntity(
    timestamp = timestamp,
    bg_original = bgOriginal,
    bg_filtered = bgFiltered,
    deviation_per_tick = deviationPerTick,
    future_active_insulin = futureActiveInsulin,
    future_active_carbs = futureActiveCarbs,
    predicted_bg_at_correction = predictedBgAtCorrection,
    target_bg = targetBg,
    isf = isf,
    cr = cr,
    action_bolus = actionBolus,
    action_temp_basal_percent = actionTempBasalPercent,
    action_temp_basal_duration = actionTempBasalDuration,
    reasoning = reasoning
)

fun CoreInsightEntity.toDomain() = CoreInsight(
    timestamp = timestamp,
    bgOriginal = bg_original,
    bgFiltered = bg_filtered,
    deviationPerTick = deviation_per_tick,
    futureActiveInsulin = future_active_insulin,
    futureActiveCarbs = future_active_carbs,
    predictedBgAtCorrection = predicted_bg_at_correction,
    targetBg = target_bg,
    isf = isf,
    cr = cr,
    reasoning = reasoning,
    actionBolus = action_bolus,
    actionTempBasalPercent = action_temp_basal_percent,
    actionTempBasalDuration = action_temp_basal_duration
)