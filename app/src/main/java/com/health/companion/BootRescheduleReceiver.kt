package com.health.companion

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.health.companion.core.domain.repository.MedicationRepository
import com.health.companion.core.reminder.MedicationReminderScheduler
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Re-schedules all saved medication reminders after a device reboot, since alarms set via
 * AlarmManager do not survive a restart. Uses the same [MedicationReminderScheduler] as the
 * save flow so scheduling logic isn't duplicated.
 *
 * Dependencies are pulled via a Hilt [EntryPoint] rather than `@AndroidEntryPoint` field
 * injection — the latter requires `super.onReceive(...)`, which doesn't compile against the
 * abstract [BroadcastReceiver.onReceive] under Kotlin/KSP.
 */
class BootRescheduleReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface BootReceiverEntryPoint {
        fun medicationRepository(): MedicationRepository
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val repository = EntryPointAccessors
            .fromApplication(context.applicationContext, BootReceiverEntryPoint::class.java)
            .medicationRepository()

        // DB read + scheduling must outlive onReceive, so keep the broadcast alive.
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                repository.observeActiveReminders().first().forEach { reminder ->
                    MedicationReminderScheduler.scheduleReminderAlarm(context, reminder)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
