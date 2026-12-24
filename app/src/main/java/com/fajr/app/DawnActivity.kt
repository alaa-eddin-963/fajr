package com.fajr.app

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fajr.app.log.PrayerLog
import com.fajr.app.log.PrayerStatus
import com.fajr.app.prayer.Phase
import com.fajr.app.reminder.DawnScreen
import com.fajr.app.ui.screens.DawnCountdownScreen
import com.fajr.app.ui.theme.FajrTheme
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Wakes the display at Fajr, above the lock screen, and stays lit until sunrise or until closed. */
class DawnActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // The background is always dark, so the system bar icons must always be light.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))

        val snapshot = DawnScreen.snapshot(this)
        if (snapshot == null) {
            close()
            return
        }
        val times = snapshot.times

        setContent {
            FajrTheme {
                var now by remember { mutableStateOf(Instant.now()) }
                LaunchedEffect(Unit) {
                    while (now < times.sunrise) {
                        delay(1000 - (System.currentTimeMillis() % 1000) + 5)
                        now = Instant.now()
                    }
                    close()
                }
                val window = Duration.between(times.fajr, times.sunrise).toMillis().coerceAtLeast(1)
                val passed = Duration.between(times.fajr, now).toMillis()
                DawnCountdownScreen(
                    isFajrTime = snapshot.phase == Phase.FAJR_WINDOW,
                    remaining = Duration.between(now, times.sunrise).let { if (it.isNegative) Duration.ZERO else it },
                    progress = (passed.toFloat() / window).coerceIn(0f, 1f),
                    sunrise = times.sunrise,
                    zone = ZoneId.systemDefault(),
                    onPrayed = {
                        val day = times.sunrise.atZone(ZoneId.systemDefault()).toLocalDate()
                        PrayerLog.get(this).set(day, PrayerStatus.ON_TIME)
                        close()
                    },
                    onClose = ::close,
                )
            }
        }
    }

    private fun close() {
        DawnScreen.dismiss(this)
        finishAndRemoveTask()
    }
}
