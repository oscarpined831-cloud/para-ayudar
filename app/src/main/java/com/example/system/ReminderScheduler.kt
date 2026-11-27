package com.example.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.local.MedicationEntity
import com.example.data.local.MedicationScheduler

object ReminderScheduler {

    /**
     * Schedules the next local notification reminder using setAndAllowWhileIdle
     * (compliant without requiring restricted SCHEDULE_EXACT_ALARM permissions).
     */
    fun scheduleNextReminder(context: Context, medication: MedicationEntity) {
        if (!medication.remindersEnabled || medication.remainingDoses <= 0 || medication.id <= 0L) {
            cancelReminder(context, medication.id)
            return
        }
        MedicationReminderReceiver.ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtMillis = MedicationScheduler.calculateNextTriggerMillis(medication)
        val pendingIntent = buildPendingIntent(context, medication)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent
        )
    }

    fun cancelReminder(context: Context, medicationId: Long) {
        if (medicationId <= 0L) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, MedicationReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            medicationId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun buildPendingIntent(context: Context, medication: MedicationEntity): PendingIntent {
        val intent = Intent(context, MedicationReminderReceiver::class.java).apply {
            putExtra(MedicationReminderReceiver.EXTRA_MED_ID, medication.id)
            putExtra(MedicationReminderReceiver.EXTRA_MED_NAME, medication.name)
            putExtra(MedicationReminderReceiver.EXTRA_DOSE_AMOUNT, medication.doseAmount)
            putExtra(MedicationReminderReceiver.EXTRA_REMAINING_DOSES, medication.remainingDoses)
        }
        return PendingIntent.getBroadcast(
            context,
            medication.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
