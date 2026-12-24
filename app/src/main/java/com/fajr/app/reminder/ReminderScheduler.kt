package com.fajr.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.fajr.app.data.Settings
import com.fajr.app.data.SettingsStore
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** Keeps one pending alarm for the next Fajr and one for the next bedtime. */
object ReminderScheduler {

    fun rescheduleAll(context: Context) {
        val settings = SettingsStore.get(context).current
        schedule(context, 1, ReminderReceiver.ACTION_FAJR, if (settings.fajrReminder) nextFajr(settings) else null)
        val bedtime = settings.bedtimeReminder && settings.place != null
        schedule(
            context, 2, ReminderReceiver.ACTION_BEDTIME,
            if (bedtime) BedtimeReminder.next(ZonedDateTime.now(), settings.bedtimeMinutes).toInstant() else null,
        )
    }

    /** Replaces the alarm for [action], or only cancels it when [time] is null. */
    private fun schedule(context: Context, requestCode: Int, action: String, time: Instant?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = PendingIntent.getBroadcast(
            context, requestCode,
            Intent(context, ReminderReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarms.cancel(pending)

        val at = time?.toEpochMilli() ?: return
        if (canScheduleExact(context)) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            // Inexact: never early, but the system may deliver it late. It must still be allowed
            // while idle, because at Fajr the phone has usually been in Doze for hours.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    fun canScheduleExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun nextFajr(s: Settings): Instant? {
        val now = Instant.now()
        val today = now.atZone(ZoneId.systemDefault()).toLocalDate()
        return (0L..2L).firstNotNullOfOrNull { offset ->
            s.dawnTimes(today.plusDays(offset))?.fajr?.takeIf { it > now }
        }
    }
}
