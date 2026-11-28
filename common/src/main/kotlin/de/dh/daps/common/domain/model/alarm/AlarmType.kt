package de.dh.daps.common.domain.model.alarm

/**
 * Concrete types of alarms supported by the system.
 */
enum class AlarmType(
    val defaultSeverity: AlarmSeverity,
    val category: AlarmCategory,
    val isSafetyCritical: Boolean = false,
    val suppressDuringQuietHours: Boolean = false
) {
    CRITICAL_LOW_BG(
        defaultSeverity = AlarmSeverity.CRITICAL,
        category = AlarmCategory.GLUCOSE,
        isSafetyCritical = true
    ),
    LOW_BG(
        defaultSeverity = AlarmSeverity.WARNING,
        category = AlarmCategory.GLUCOSE
    ),
    HIGH_BG(
        defaultSeverity = AlarmSeverity.WARNING,
        category = AlarmCategory.GLUCOSE
    ),
    PUMP_OCCLUSION(
        defaultSeverity = AlarmSeverity.CRITICAL,
        category = AlarmCategory.PUMP,
        isSafetyCritical = true
    ),
    PUMP_SUSPENDED(
        defaultSeverity = AlarmSeverity.CRITICAL,
        category = AlarmCategory.PUMP,
        isSafetyCritical = true
    ),
    PUMP_LOW_INSULIN(
        defaultSeverity = AlarmSeverity.WARNING,
        category = AlarmCategory.PUMP
    ),
    PUMP_LOW_BATTERY(
        defaultSeverity = AlarmSeverity.WARNING,
        category = AlarmCategory.PUMP
    ),
    PUMP_STALE_BOND(
        defaultSeverity = AlarmSeverity.WARNING,
        category = AlarmCategory.PUMP
    ),
    PUMP_CATHETER_CHANGE_WARN(
        defaultSeverity = AlarmSeverity.WARNING,
        category = AlarmCategory.PUMP
    ),
    PUMP_CATHETER_CHANGE_EXPIRED(
        defaultSeverity = AlarmSeverity.WARNING,
        category = AlarmCategory.PUMP
    ),
    PUMP_PATCH_CHANGE_WARN(
        defaultSeverity = AlarmSeverity.WARNING,
        category = AlarmCategory.PUMP
    ),
    PUMP_PATCH_CHANGE_EXPIRED(
        defaultSeverity = AlarmSeverity.CRITICAL,
        category = AlarmCategory.PUMP,
        isSafetyCritical = true
    ),
    PUMP_MAINTENANCE_EXCEEDED(
        defaultSeverity = AlarmSeverity.CRITICAL,
        category = AlarmCategory.PUMP,
        isSafetyCritical = true
    ),
    PUMP_COORDINATOR_ERROR(
        defaultSeverity = AlarmSeverity.CRITICAL,
        category = AlarmCategory.PUMP,
        isSafetyCritical = true
    ),
    CGM_SIGNAL_LOSS(
        defaultSeverity = AlarmSeverity.WARNING,
        category = AlarmCategory.CGM
    ),
    CGM_EXPIRED(
        defaultSeverity = AlarmSeverity.WARNING,
        category = AlarmCategory.CGM
    ),
    CGM_SENSOR_ERROR(
        defaultSeverity = AlarmSeverity.WARNING,
        category = AlarmCategory.CGM
    ),
    CGM_STALE_BOND(
        defaultSeverity = AlarmSeverity.WARNING,
        category = AlarmCategory.CGM
    ),
    SYSTEM_BATTERY_LOW(
        defaultSeverity = AlarmSeverity.INFO,
        category = AlarmCategory.SYSTEM
    ),
    SYSTEM_BLUETOOTH_OFF(
        defaultSeverity = AlarmSeverity.WARNING,
        category = AlarmCategory.SYSTEM
    ),
    SYSTEM_THERAPY_SETTINGS_MISSING(
        defaultSeverity = AlarmSeverity.WARNING,
        category = AlarmCategory.SYSTEM
    ),
    CORE_ALGORITHM_INACTIVE(
        defaultSeverity = AlarmSeverity.CRITICAL,
        category = AlarmCategory.CORE,
        isSafetyCritical = true
    );

    /**
     * Set of lower-severity alarms that are subsumed when this alarm is active or snoozed.
     * For example, snoozing [CRITICAL_LOW_BG] also snoozes [LOW_BG].
     */
    val subsumedAlarms: Set<AlarmType>
        get() = when (this) {
            CRITICAL_LOW_BG -> setOf(LOW_BG)
            PUMP_CATHETER_CHANGE_EXPIRED -> setOf(PUMP_CATHETER_CHANGE_WARN)
            PUMP_PATCH_CHANGE_EXPIRED -> setOf(PUMP_PATCH_CHANGE_WARN)
            PUMP_COORDINATOR_ERROR -> setOf(CORE_ALGORITHM_INACTIVE)
            else -> emptySet()
        }
}