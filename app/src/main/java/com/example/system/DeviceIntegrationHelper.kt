package com.example.system

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import androidx.core.content.FileProvider
import com.example.data.local.DoseTime
import com.example.data.local.MedicationEntity
import com.example.data.local.MedicationScheduler
import java.io.File
import java.util.Calendar

object DeviceIntegrationHelper {

    /**
     * Opens the device's system Clock app pre-filled with a recurring medication alarm.
     */
    fun openSystemAlarm(
        context: Context,
        medicationName: String,
        doseAmount: String,
        time: DoseTime
    ): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, time.hour)
            putExtra(AlarmClock.EXTRA_MINUTES, time.minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, "MediGuía: $medicationName — $doseAmount")
            putExtra(
                AlarmClock.EXTRA_DAYS,
                arrayListOf(
                    Calendar.MONDAY,
                    Calendar.TUESDAY,
                    Calendar.WEDNESDAY,
                    Calendar.THURSDAY,
                    Calendar.FRIDAY,
                    Calendar.SATURDAY,
                    Calendar.SUNDAY
                )
            )
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    /**
     * Opens the device's Calendar app (zero permissions required via ACTION_INSERT)
     * pre-filled with medication dosage, schedule times, recurrence rule, and end date.
     */
    fun openSystemCalendarEvent(
        context: Context,
        medication: MedicationEntity
    ): Boolean {
        val dailyTimes = MedicationScheduler.calculateDailyTimes(
            firstHour = medication.firstDoseHour,
            firstMinute = medication.firstDoseMinute,
            intervalHours = medication.intervalHours
        )
        val startCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, medication.firstDoseHour)
            set(Calendar.MINUTE, medication.firstDoseMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endTimeMillis = startCal.timeInMillis + 20 * 60 * 1000L
        val treatmentEndMillis = MedicationScheduler.calculateEndEpochMillis(
            startEpochMillis = medication.startEpochMillis,
            remainingDoses = medication.remainingDoses,
            intervalHours = medication.intervalHours,
            lastTakenEpochMillis = medication.lastTakenEpochMillis
        )
        val durationDays = MedicationScheduler.estimateDurationDays(
            totalDoses = medication.remainingDoses.coerceAtLeast(1),
            intervalHours = medication.intervalHours
        )
        val timesJoined = dailyTimes.joinToString(", ") { it.format24h() }
        val description = buildString {
            appendLine("Medicamento: ${medication.name}")
            appendLine("Cuánto tomar: ${medication.doseAmount}")
            appendLine("Cada cuánto: ${MedicationScheduler.formatFrequency(medication.intervalHours)}")
            appendLine("Horarios del día: $timesJoined")
            appendLine("Dosis restantes: ${medication.remainingDoses} de ${medication.totalDoses}")
            appendLine("Termina aprox.: ${MedicationScheduler.formatEndDate(treatmentEndMillis)}")
            if (medication.notes.isNotBlank()) {
                appendLine("Notas: ${medication.notes}")
            }
        }

        val rrule = if (medication.intervalHours >= 48) {
            val stepDays = (medication.intervalHours / 24).coerceAtLeast(2)
            "FREQ=DAILY;INTERVAL=$stepDays;COUNT=${medication.remainingDoses.coerceAtLeast(1)}"
        } else {
            "FREQ=DAILY;COUNT=$durationDays"
        }

        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, "Tomar ${medication.name} (${medication.doseAmount})")
            putExtra(CalendarContract.Events.DESCRIPTION, description)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startCal.timeInMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endTimeMillis)
            putExtra(CalendarContract.Events.RRULE, rrule)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun createTempPhotoUri(context: Context): Uri {
        val photosDir = File(context.cacheDir, "photos").apply { mkdirs() }
        val photoFile = File(photosDir, "med_scan_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
    }
}
