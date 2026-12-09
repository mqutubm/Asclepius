package com.health.companion

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.health.companion.core.reminder.MedicationReminderScheduler

/**
 * Posts the medication reminder notification when an alarm fires. Scheduled by
 * [MedicationReminderScheduler]; the matching channel is created in
 * [AiHealthCompanionApplication].
 */
class MedicationReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val medicationName = intent.getStringExtra(MedicationReminderScheduler.EXTRA_MEDICATION_NAME)
            ?: "your medication"
        val dosage = intent.getStringExtra(MedicationReminderScheduler.EXTRA_DOSAGE).orEmpty()
        val reminderId = intent.getIntExtra(MedicationReminderScheduler.EXTRA_REMINDER_ID, 0)

        // On Android 13+ posting requires the runtime POST_NOTIFICATIONS grant.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            // No custom launcher icon exists in this project, so use a stock reminder icon.
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Time to take $medicationName")
            .setContentText("Dosage: $dosage")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(reminderId, notification)
    }

    companion object {
        const val CHANNEL_ID = "medication_reminders"
    }
}
