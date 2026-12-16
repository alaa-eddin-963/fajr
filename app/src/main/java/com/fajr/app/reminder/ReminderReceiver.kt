package com.fajr.app.reminder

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
import com.fajr.app.MainActivity
import com.fajr.app.R
import com.fajr.app.data.SettingsStore
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val kind = runCatching { ReminderKind.valueOf(intent.getStringExtra(ReminderScheduler.EXTRA_KIND) ?: "") }.getOrNull()
        val at = intent.getLongExtra(ReminderScheduler.EXTRA_AT, 0L)

        // Skip stale alarms (e.g. delivered long after the device was off).
        val fresh = at == 0L || Instant.now().toEpochMilli() - at < 30 * 60_000L
        if (kind != null && fresh) notify(context, kind)

        ReminderScheduler.rescheduleAll(context)
    }

    private fun notify(context: Context, kind: ReminderKind) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        ensureChannel(context)
        val settings = SettingsStore.get(context).current
        val today = settings.dawnTimes(java.time.LocalDate.now())
        val timeFmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

        val (title, text) = when (kind) {
            ReminderKind.FAJR -> {
                val sunrise = today?.sunrise?.atZone(ZoneId.systemDefault())?.format(timeFmt) ?: ""
                context.getString(R.string.notif_fajr_title) to context.getString(R.string.notif_fajr_text, sunrise)
            }
            ReminderKind.SUNRISE -> {
                // State the real time left: an inexact alarm may arrive a little early.
                val left = today?.sunrise?.let { java.time.Duration.between(Instant.now(), it).toMinutes().toInt() }
                    ?.coerceAtLeast(1) ?: settings.sunriseReminderMinutes
                context.getString(R.string.notif_sunrise_title) to context.getString(R.string.notif_sunrise_text, left)
            }
        }

        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFFE8BD70.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(kind.requestCode, notification)
    }

    companion object {
        const val CHANNEL_ID = "dawn_reminders"

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = context.getString(R.string.channel_description) }
            nm.createNotificationChannel(channel)
        }
    }
}

/** Alarms are cleared on reboot and drift when the clock or time zone changes: put them back. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.rescheduleAll(context)
    }
}
