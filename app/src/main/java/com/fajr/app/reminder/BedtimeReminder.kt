package com.fajr.app.reminder

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.fajr.app.MainActivity
import com.fajr.app.R
import com.fajr.app.data.SettingsStore
import com.fajr.app.prayer.Phase
import com.fajr.app.ui.screens.formatTime
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.roundToInt

/** The evening nudge: when Fajr is, and how much sleep is left if the user goes to bed now. */
object BedtimeReminder {
    // Android fixes a channel's sound once it exists, so the sound switch picks between two.
    private const val CHANNEL_SOUND = "bedtime"
    private const val CHANNEL_SILENT = "bedtime_silent"
    private const val NOTIFICATION_ID = 2

    private val ENCOURAGEMENTS = listOf(R.string.hadith_two_rakahs, R.string.hadith_protection, R.string.hadith_two_cool)

    fun next(now: ZonedDateTime, bedtimeMinutes: Int): ZonedDateTime {
        val time = LocalTime.of(bedtimeMinutes / 60, bedtimeMinutes % 60)
        val today = now.toLocalDate().atTime(time).atZone(now.zone)
        return if (today > now) today else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
    }

    @SuppressLint("MissingPermission") // checked by canNotify
    fun show(context: Context) {
        val settings = SettingsStore.get(context).current
        val snapshot = DawnScreen.snapshot(context) ?: return
        // A badly delayed alarm must not send anyone to bed once Fajr has come.
        if (!settings.bedtimeReminder || snapshot.phase == Phase.FAJR_WINDOW || !DawnScreen.canNotify(context)) return
        val now = Instant.now()
        val hours = (Duration.between(now, snapshot.times.fajr).toMinutes() / 60.0).roundToInt()
        if (hours !in 1..14) return

        val channel = if (settings.bedtimeSound) CHANNEL_SOUND else CHANNEL_SILENT
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(
                channel,
                context.getString(if (settings.bedtimeSound) R.string.channel_bedtime else R.string.channel_bedtime_silent),
                if (settings.bedtimeSound) NotificationManager.IMPORTANCE_DEFAULT else NotificationManager.IMPORTANCE_LOW,
            )
        )
        val text = context.resources.getQuantityString(R.plurals.bedtime_text, hours, hours)
        val hadith = context.getString(ENCOURAGEMENTS[(LocalDate.now().toEpochDay() % ENCOURAGEMENTS.size).toInt()])
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFFE8BD70.toInt())
            .setContentTitle(context.getString(R.string.bedtime_title, formatTime(snapshot.times.fajr, ZoneId.systemDefault())))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$text\n\n$hadith"))
            .setTimeoutAfter(Duration.between(now, snapshot.times.fajr).toMillis())
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    context, 3, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            )
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}
