package com.fajr.app.reminder

import android.Manifest
import android.annotation.SuppressLint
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
import com.fajr.app.DawnActivity
import com.fajr.app.R
import com.fajr.app.data.SettingsStore
import com.fajr.app.prayer.DawnPhaseResolver
import com.fajr.app.prayer.DawnSnapshot
import com.fajr.app.prayer.Phase
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // A late alarm is still useful while there is time to pray, and useless after sunrise.
        if (intent.action == ACTION_FAJR && DawnScreen.snapshot(context)?.phase == Phase.FAJR_WINDOW) {
            DawnScreen.show(context)
        }
        if (intent.action == ACTION_BEDTIME) BedtimeReminder.show(context)
        ReminderScheduler.rescheduleAll(context)
    }

    companion object {
        const val ACTION_FAJR = "com.fajr.app.REMINDER_FAJR"
        const val ACTION_BEDTIME = "com.fajr.app.REMINDER_BEDTIME"
    }
}

/** Alarms are cleared on reboot and drift when the clock or time zone changes: put them back. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.rescheduleAll(context)
    }
}

/**
 * Lights the screen and shows the countdown to sunrise, without any sound or vibration.
 *
 * Android only lets an app turn the screen on from the background through a full-screen
 * notification. While the phone is already in use it shows a silent banner instead.
 */
object DawnScreen {
    private const val CHANNEL = "dawn_screen"
    private const val NOTIFICATION_ID = 1
    /** Channels of earlier builds, which made sound. */
    private val OLD_CHANNELS = listOf("dawn_reminders", "fajr_alarm", "fajr_gentle", "sunrise_warning")

    fun snapshot(context: Context): DawnSnapshot? {
        val settings = SettingsStore.get(context).current
        return DawnPhaseResolver.resolve(Instant.now(), ZoneId.systemDefault()) { settings.dawnTimes(it) }
    }

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        OLD_CHANNELS.forEach(nm::deleteNotificationChannel)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.channel_dawn), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.channel_dawn_description)
                setSound(null, null)
                enableVibration(false)
            }
        )
    }

    fun canNotify(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED)

    fun canUseFullScreen(context: Context): Boolean =
        Build.VERSION.SDK_INT < 34 ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    @SuppressLint("MissingPermission") // checked by canNotify
    fun show(context: Context) {
        val sunrise = snapshot(context)?.times?.sunrise ?: return
        if (!canNotify(context)) return
        ensureChannel(context)

        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, DawnActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFFE8BD70.toInt())
            .setContentTitle(context.getString(R.string.notif_fajr_title))
            .setContentText(context.getString(R.string.until_sunrise))
            .setWhen(sunrise.toEpochMilli())
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setTimeoutAfter(Duration.between(Instant.now(), sunrise).toMillis().coerceAtLeast(1))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    fun dismiss(context: Context) = NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
}
