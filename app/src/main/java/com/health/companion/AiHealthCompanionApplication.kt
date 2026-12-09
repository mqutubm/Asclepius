package com.health.companion

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class AiHealthCompanionApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createMedicationReminderChannel()
    }

    /**
     * Notification channel for medication reminders. Creating a channel is idempotent, so
     * doing it on every launch is safe. Required (API 26+) before any reminder can be posted.
     */
    private fun createMedicationReminderChannel() {
        val channel = NotificationChannel(
            MedicationReminderReceiver.CHANNEL_ID,
            "Medication Reminders",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Reminders to take your medication"
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}
