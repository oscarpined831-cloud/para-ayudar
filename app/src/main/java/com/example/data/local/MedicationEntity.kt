package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

@Entity(tableName = "medications")
data class MedicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val doseAmount: String,          // Cuánto tomar (e.g. "1 tableta (500 mg)")
    val intervalHours: Int,          // Cada cuánto (e.g. 8 = cada 8 horas)
    val firstDoseHour: Int,          // Hora inicial (0..23)
    val firstDoseMinute: Int,        // Minuto inicial (0..59)
    val totalDoses: Int,             // Total de dosis recetadas del tratamiento
    val remainingDoses: Int,         // Cuántas dosis faltan por tomar
    val packageDoses: Int = 0,       // Cuántas dosis trae la caja/frasco (0 = igual al total)
    val remindersEnabled: Boolean = true,
    val startEpochMillis: Long = System.currentTimeMillis(),
    val notes: String = "",
    val lastTakenEpochMillis: Long? = null,
    val alarmConfigured: Boolean = false,
    val calendarSynced: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    /** Dosis compradas efectivas (si no se indicó caja, asume la cantidad recetada). */
    val effectivePackageDoses: Int
        get() = if (packageDoses > 0) packageDoses else totalDoses

    /** Dosis que ya se tomaron hasta el momento. */
    val takenDoses: Int
        get() = (totalDoses - remainingDoses).coerceAtLeast(0)

    /**
     * Diferencia entre la caja y lo recetado:
     * > 0 => sobran dosis al terminar el tratamiento
     * < 0 => faltan dosis por comprar para completar el tratamiento
     * 0   => caja exacta
     */
    val surplusOrShortage: Int
        get() = effectivePackageDoses - totalDoses

    /** Cuántas unidades físicas quedan actualmente en la caja. */
    val physicalBoxRemaining: Int
        get() = (effectivePackageDoses - takenDoses).coerceAtLeast(0)
}

data class DoseTime(
    val hour: Int,
    val minute: Int
) {
    fun format24h(): String = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)

    fun format12h(): String {
        val period = if (hour < 12) "a. m." else "p. m."
        val displayHour = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", displayHour, minute, period)
    }
}

data class TodayScheduleSlot(
    val medicationId: Long,
    val medicationName: String,
    val doseAmount: String,
    val time: DoseTime,
    val isPast: Boolean
)

object MedicationScheduler {

    /**
     * Calcula los horarios diarios de toma a partir de la hora inicial y el intervalo en horas.
     */
    fun calculateDailyTimes(
        firstHour: Int,
        firstMinute: Int,
        intervalHours: Int
    ): List<DoseTime> {
        val safeInterval = intervalHours.coerceIn(1, 72)
        if (safeInterval >= 24) {
            return listOf(DoseTime(firstHour.coerceIn(0, 23), firstMinute.coerceIn(0, 59)))
        }
        val times = mutableListOf<DoseTime>()
        val startMinutes = firstHour.coerceIn(0, 23) * 60 + firstMinute.coerceIn(0, 59)
        val stepMinutes = safeInterval * 60
        var offset = 0
        while (offset < 24 * 60 && times.size < 24) {
            val totalMin = (startMinutes + offset) % (24 * 60)
            times.add(DoseTime(totalMin / 60, totalMin % 60))
            offset += stepMinutes
        }
        return times.distinct().sortedBy { it.hour * 60 + it.minute }
    }

    /**
     * Calcula la fecha estimada en que termina el tratamiento según dosis restantes e intervalo.
     */
    fun calculateEndEpochMillis(
        startEpochMillis: Long,
        remainingDoses: Int,
        intervalHours: Int,
        lastTakenEpochMillis: Long?
    ): Long {
        if (remainingDoses <= 0) return lastTakenEpochMillis ?: startEpochMillis
        val anchor = max(startEpochMillis, lastTakenEpochMillis ?: startEpochMillis)
        val remainingIntervals = (remainingDoses - 1).coerceAtLeast(0)
        val hoursLeft = remainingIntervals.toLong() * intervalHours.coerceIn(1, 168).toLong()
        return anchor + hoursLeft * 3_600_000L
    }

    fun formatEndDate(epochMillis: Long): String {
        val formatter = SimpleDateFormat("d 'de' MMM yyyy", Locale("es", "MX"))
        return formatter.format(Date(epochMillis))
    }

    fun formatFrequency(intervalHours: Int): String = when (intervalHours) {
        1 -> "Cada hora"
        24 -> "Cada 24 horas (1 vez al día)"
        48 -> "Cada 48 horas (cada 2 días)"
        else -> "Cada $intervalHours horas"
    }

    fun formatStockBalance(totalDoses: Int, packageDoses: Int): String {
        val effectiveBox = if (packageDoses > 0) packageDoses else totalDoses
        val diff = effectiveBox - totalDoses
        return when {
            diff > 0 -> "Te sobran $diff ${if (diff == 1) "dosis" else "dosis"} de la caja"
            diff < 0 -> "Te faltan ${abs(diff)} por surtir"
            else -> "Caja exacta ($effectiveBox dosis)"
        }
    }

    /**
     * Encuentra el siguiente horario del día a partir de la hora actual del dispositivo.
     */
    fun findNextDoseTime(times: List<DoseTime>, now: Calendar = Calendar.getInstance()): DoseTime? {
        if (times.isEmpty()) return null
        val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        return times.firstOrNull { it.hour * 60 + it.minute >= nowMinutes } ?: times.first()
    }

    /**
     * Devuelve el timestamp exacto (epoch ms) de la próxima dosis futura para programar recordatorios.
     */
    fun calculateNextTriggerMillis(
        medication: MedicationEntity,
        now: Calendar = Calendar.getInstance()
    ): Long {
        val times = calculateDailyTimes(
            firstHour = medication.firstDoseHour,
            firstMinute = medication.firstDoseMinute,
            intervalHours = medication.intervalHours
        )
        val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val upcomingToday = times.firstOrNull { it.hour * 60 + it.minute > nowMinutes }
        val targetTime = upcomingToday ?: times.first()

        val targetCal = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, targetTime.hour)
            set(Calendar.MINUTE, targetTime.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (upcomingToday == null) {
                add(Calendar.DAY_OF_YEAR, if (medication.intervalHours >= 48) (medication.intervalHours / 24) else 1)
            }
        }
        return targetCal.timeInMillis
    }

    /**
     * Construye la agenda cronológica del día actual combinando todos los medicamentos activos.
     */
    fun buildTodaySchedule(
        medications: List<MedicationEntity>,
        now: Calendar = Calendar.getInstance()
    ): List<TodayScheduleSlot> {
        val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        return medications
            .filter { it.remainingDoses > 0 }
            .flatMap { med ->
                calculateDailyTimes(med.firstDoseHour, med.firstDoseMinute, med.intervalHours).map { slotTime ->
                    TodayScheduleSlot(
                        medicationId = med.id,
                        medicationName = med.name,
                        doseAmount = med.doseAmount,
                        time = slotTime,
                        isPast = (slotTime.hour * 60 + slotTime.minute) < nowMinutes
                    )
                }
            }
            .sortedWith(compareBy<TodayScheduleSlot> { it.time.hour * 60 + it.time.minute }.thenBy { it.medicationName })
    }

    fun estimateDurationDays(totalDoses: Int, intervalHours: Int): Int {
        val totalHours = (totalDoses.coerceAtLeast(1) - 1) * intervalHours.coerceAtLeast(1)
        return (totalHours / 24) + 1
    }
}
