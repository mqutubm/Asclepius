package com.health.companion.core.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.health.companion.core.model.MedicationReminder
import java.util.Calendar

/**
 * Shared scheduling logic for medication reminder alarms.
 *
 * Lives in its own Android library module so it can be called from both the save flow
 * (AssistantViewModel, in :feature:assistant) and the boot re-scheduler
 * (BootRescheduleReceiver, in :app) without either depending on the other.
 *
 * The alarm targets the app's MedicationReminderReceiver by fully-qualified class name
 * ([RECEIVER_CLASS]) so this module needs no compile-time dependency on :app.
 */
object MedicationReminderScheduler {

    /** Fully-qualified name of the receiver in :app that posts the notification. */
    const val RECEIVER_CLASS = "com.health.companion.MedicationReminderReceiver"

    const val EXTRA_MEDICATION_NAME = "medicationName"
    const val EXTRA_DOSAGE = "dosage"
    const val EXTRA_REMINDER_ID = "reminderId"

    /**
     * Stable Int id derived from the reminder's persistent (UUID) id. Used as both the
     * PendingIntent request code and the notification id, so re-scheduling the same
     * reminder replaces its alarm/notification rather than duplicating it.
     */
    fun notificationId(reminder: MedicationReminder): Int = reminder.id.hashCode()

    /**
     * Schedules a one-time alarm for [reminder] at its next occurrence.
     *
     * Trigger time is today at the reminder's hour:minute if that hasn't passed yet,
     * otherwise the same time tomorrow. Prefers exact alarms
     * ([AlarmManager.setExactAndAllowWhileIdle]) when permitted and falls back to an
     * inexact alarm ([AlarmManager.setAndAllowWhileIdle]) otherwise.
     *
     * NOTE: This schedules a single (one-shot) alarm. Daily repetition is a future
     * enhancement — e.g. have the receiver re-schedule for the next day after firing.
     */
    fun scheduleReminderAlarm(context: Context, reminder: MedicationReminder) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val requestCode = notificationId(reminder)

        val intent = Intent().apply {
            setClassName(context.packageName, RECEIVER_CLASS)
            putExtra(EXTRA_MEDICATION_NAME, reminder.name)
            putExtra(EXTRA_DOSAGE, reminder.dosage)
            putExtra(EXTRA_REMINDER_ID, requestCode)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val triggerAtMillis = nextTriggerMillis(reminder.timeMillis)

        // Use exact alarms when allowed; on Android 12+ exact scheduling may be denied,
        // and the permission can also be revoked at runtime (SecurityException) — fall
        // back to an inexact alarm in both cases.
        val canScheduleExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()
        try {
            if (canScheduleExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    /**
     * Next trigger time: today at the hour:minute encoded in [reminderTimeMillis] if that
     * is still in the future, otherwise the same time tomorrow.
     */
    private fun nextTriggerMillis(reminderTimeMillis: Long): Long {
        val now = Calendar.getInstance()
        val source = Calendar.getInstance().apply { timeInMillis = reminderTimeMillis }
        val trigger = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, source.get(Calendar.HOUR_OF_DAY))
            set(Calendar.MINUTE, source.get(Calendar.MINUTE))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (trigger.timeInMillis <= now.timeInMillis) {
            trigger.add(Calendar.DAY_OF_YEAR, 1)
        }
        return trigger.timeInMillis
    }
}
