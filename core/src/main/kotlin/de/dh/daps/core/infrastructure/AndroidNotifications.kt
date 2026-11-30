package de.dh.daps.core.infrastructure

import android.app.Notification
import de.dh.daps.common.domain.model.alarm.ActiveAlarmGroup
import de.dh.daps.common.domain.model.reminder.Reminder
import de.dh.daps.core.orchestration.ActiveRecommendations
import de.dh.daps.core.repository.GlucoseRepository

interface AndroidNotifications {
    fun createNotificationChannels()
    suspend fun updateRecommendationNotifications(recommendations: ActiveRecommendations)

    suspend fun showReminderNotification(reminder: Reminder)

    suspend fun showAlarmNotification(alarmGroup: ActiveAlarmGroup, isFullScreen: Boolean = true)
    fun cancelAlarmNotification()

    fun createMainAppNotification(glucoseRepository: GlucoseRepository): Notification
    fun updateMainAppNotification(glucoseRepository: GlucoseRepository)

    companion object {
        const val FOREGROUND_NOTIFICATION_ID = 1
    }
}