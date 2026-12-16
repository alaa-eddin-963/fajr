package com.fajr.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.fajr.app.data.Settings
import com.fajr.app.data.SettingsStore
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class ReminderKind(val requestCode: Int) { FAJR(1), SUNRISE(2) }

/** Keeps exactly one pending alarm per reminder kind, always pointing at the next occurrence. */
object ReminderScheduler {

    const val EXTRA_KIND = "kind"
    const val EXTRA_AT = "at"
    private const val WINDOW_MS = 10 * 60_000L

    fun rescheduleAll(context: Context) {
        val settings = SettingsStore.get(context).current
        schedule(context, ReminderKind.FAJR, if (settings.fajrReminder) nextFajr(settings) else null)
        schedule(context, ReminderKind.SUNRISE, if (settings.sunriseReminder) nextSunriseWarning(settings) else null)
    }

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        return context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    internal fun nextFajr(s: Settings, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): Instant? =
        nextOccurrence(now, zone) { d -> s.dawnTimes(d)?.fajr }

    internal fun nextSunriseWarning(s: Settings, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): Instant? =
        nextOccurrence(now, zone) { d ->
            s.dawnTimes(d)?.let { t ->
                val warn = t.sunrise.minus(Duration.ofMinutes(s.sunriseReminderMinutes.toLong()))
                // never warn before Fajr has even started
                if (warn > t.fajr) warn else null
            }
        }

    private fun nextOccurrence(now: Instant, zone: ZoneId, at: (LocalDate) -> Instant?): Instant? {
        val today = now.atZone(zone).toLocalDate()
        for (offset in 0L..2L) {
            val t = at(today.plusDays(offset)) ?: continue
            if (t > now.plusSeconds(5)) return t
        }
        return null
    }

    private fun schedule(context: Context, kind: ReminderKind, at: Instant?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction("com.fajr.app.REMINDER_${kind.name}")
            .putExtra(EXTRA_KIND, kind.name)
            .putExtra(EXTRA_AT, at?.toEpochMilli() ?: 0L)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pending = PendingIntent.getBroadcast(context, kind.requestCode, intent, flags)

        alarms.cancel(pending)
        if (at == null) return

        val millis = at.toEpochMilli()
        if (canScheduleExact(context)) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
        } else {
            // Without exact alarms, an inexact alarm can be deferred by up to an hour. A 10-minute
            // window is the tightest Android allows. Fajr's window opens at Fajr so it never fires
            // before Fajr enters; the sunrise warning's window closes at its target so it is never late.
            val start = when (kind) {
                ReminderKind.FAJR -> millis
                ReminderKind.SUNRISE -> millis - WINDOW_MS
            }
            alarms.setWindow(AlarmManager.RTC_WAKEUP, start, WINDOW_MS, pending)
        }
    }
}
