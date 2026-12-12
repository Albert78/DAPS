package de.dh.daps.core.aps

import de.dh.daps.common.domain.model.data.BgDelta
import de.dh.daps.common.domain.model.data.Minutes

/**
 * Timespan until last BG value when the Core will mark the BG as stale.
 */
val STALE_BG_THRESHOLD = Minutes(12)

const val SWITCH_OFF_ALGORITHM_INVALID_VALUES_THRESHOLD_IN_MINUTES = 15

// For safety, only correct that part of the BG error.
const val AGGRESSIVENESS_ERROR_CORRECTION = 0.9

const val DEVIATION_DECAY_FACTOR_PER_TICK = 0.8

val LOW_WARNING_LOOKAHEAD = Minutes(25)
val LOW_RECOVERY_LOOKAHEAD = Minutes(30)
val BOLUS_CALCULATOR_LOW_PREDICTION_LOOKAHEAD = Minutes(30)

val LOW_BG_SAFETY_MARGIN = BgDelta.fromMgDl(5)
val LOW_TEMP_BASAL_TRIGGER = BgDelta.fromMgDl(0)
val ZERO_TEMP_BASAL_TRIGGER = BgDelta.fromMgDl(-20)

val CORRECTION_ALLOWED_DROP_BELOW_TARGET = BgDelta.fromMgDl(10)
val RAISING_RETURN_TO_NORMAL_BASAL_TRIGGER = BgDelta.fromMgDl(10)
val HIGH_CORRECTION_BOLUS_TRIGGER = BgDelta.fromMgDl(5)
val REDUCED_CORRECTION_DELTA = BgDelta.fromMgDl(10)
const val REDUCED_CORRECTION_FACTOR = 0.5

val STALE_DEFERRED_BOLUS_THRESHOLD = Minutes(45)
val LATE_DEFERRED_BOLUS_THRESHOLD = Minutes(15)

const val CARBS_SUGGESTION_ROUND_TO_GRAMS = 5.0