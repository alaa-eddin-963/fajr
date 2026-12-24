package com.fajr.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fajr.app.R
import com.fajr.app.prayer.Phase
import com.fajr.app.ui.theme.Fajr
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Shown above the lock screen at Fajr: the countdown to sunrise and nothing else to deal with. */
@Composable
fun DawnCountdownScreen(
    isFajrTime: Boolean,
    remaining: Duration,
    progress: Float,
    sunrise: Instant,
    zone: ZoneId,
    onPrayed: () -> Unit,
    onClose: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(ScreenBackground).safeDrawingPadding()) {
        DawnLayout(Phase.FAJR_WINDOW, progress, Modifier.padding(horizontal = 24.dp)) {
            if (isFajrTime) {
                Text(stringResource(R.string.fajr_time_now), style = MaterialTheme.typography.headlineSmall, color = Fajr.GoldPale)
                Spacer(Modifier.height(20.dp))
            }
            Text(stringResource(R.string.until_sunrise).uppercase(), style = MaterialTheme.typography.labelMedium, color = Fajr.Gold)
            Text(formatCountdown(remaining), style = MaterialTheme.typography.displayLarge, color = Fajr.Ivory, maxLines = 1)
            Text(
                stringResource(R.string.notif_fajr_text, formatTime(sunrise, zone)),
                style = MaterialTheme.typography.bodyMedium, color = Fajr.Muted,
            )
            Spacer(Modifier.height(40.dp))
            // Hidden when the screen is only being tried out at another time of day.
            if (isFajrTime) {
                PrayedButton(onPrayed)
                Spacer(Modifier.height(12.dp))
            }
            OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(R.string.close), color = Fajr.GoldPale)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun PrayedButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Fajr.Gold, contentColor = Fajr.EmeraldDeep),
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) { Text(stringResource(R.string.i_prayed)) }
}
