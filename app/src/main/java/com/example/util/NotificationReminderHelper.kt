package com.example.util

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.model.PrayerTimeSlot
import java.util.Calendar

class PrayerReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val slotKey = intent.getStringExtra(EXTRA_PRAYER_KEY) ?: PrayerTimeSlot.SUBUH.key
        val slot = PrayerTimeSlot.fromKey(slotKey)
        NotificationReminderHelper.showPrayerNotification(context, slot)
    }

    companion object {
        const val EXTRA_PRAYER_KEY = "extra_prayer_key"
    }
}

object NotificationReminderHelper {
    private const val CHANNEL_ID = "prayer_reminder_channel"
    private const val CHANNEL_NAME = "Pengingat Salat 5 Waktu"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Pengingat waktu salat dan pengisian absensi siswa SDN Plosogede 1"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun showPrayerNotification(context: Context, slot: PrayerTimeSlot) {
        ensureChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            slot.ordinal + 100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Waktunya ${slot.label} • SDN Plosogede 1")
            .setContentText("Ayo laksanakan ${slot.label} tepat waktu dan unggah foto bukti absensimu!")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        manager.notify(slot.ordinal + 500, notification)
    }

    fun scheduleDailyReminder(context: Context, slot: PrayerTimeSlot, enabled: Boolean) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, PrayerReminderReceiver::class.java).apply {
            putExtra(PrayerReminderReceiver.EXTRA_PRAYER_KEY, slot.key)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            slot.ordinal + 200,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!enabled) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val (hour, minute) = when (slot) {
            PrayerTimeSlot.SUBUH -> 4 to 30
            PrayerTimeSlot.ZUHUR -> 12 to 0
            PrayerTimeSlot.ASAR -> 15 to 15
            PrayerTimeSlot.MAGRIB -> 17 to 50
            PrayerTimeSlot.ISYA -> 19 to 10
        }

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }
}
