package com.example.system

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class MedicationReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val medId = intent.getLongExtra(EXTRA_MED_ID, 0L)
        val medName = intent.getStringExtra(EXTRA_MED_NAME) ?: return
        val doseAmount = intent.getStringExtra(EXTRA_DOSE_AMOUNT).orEmpty()
        val remaining = intent.getIntExtra(EXTRA_REMAINING_DOSES, 0)

        ensureChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPerm) return
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            medId.toInt(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = buildString {
            append("Toca tomar $doseAmount.")
            if (remaining > 0) {
                append(" Te faltan $remaining dosis.")
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mediguia_emblem)
            .setContentTitle("Hora de tu medicamento: $medName")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(
            NOTIFICATION_BASE_ID + medId.toInt(),
            notification
        )
    }

    companion object {
        const val CHANNEL_ID = "mediguia_dose_reminders"
        const val EXTRA_MED_ID = "extra_med_id"
        const val EXTRA_MED_NAME = "extra_med_name"
        const val EXTRA_DOSE_AMOUNT = "extra_dose_amount"
        const val EXTRA_REMAINING_DOSES = "extra_remaining_doses"
        private const val NOTIFICATION_BASE_ID = 4100

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Recordatorios de medicamentos",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Avisos puntuales para tus tomas de medicamentos de MediGuía"
                }
                manager?.createNotificationChannel(channel)
            }
        }
    }
}
