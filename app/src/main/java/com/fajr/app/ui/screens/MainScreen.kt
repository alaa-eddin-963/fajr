package com.fajr.app.ui.screens

import android.icu.util.IslamicCalendar
import android.icu.util.ULocale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fajr.app.R
import com.fajr.app.log.PrayerStatus
import com.fajr.app.prayer.Phase
import com.fajr.app.ui.DawnUiState
import com.fajr.app.ui.theme.Fajr
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import java.util.Date
import java.util.Locale

val ScreenBackground = Brush.verticalGradient(listOf(Fajr.EmeraldDeep, Fajr.Emerald, Fajr.EmeraldLight))

@Composable
fun MainScreen(
    state: DawnUiState,
    locating: Boolean,
    locationFailed: Boolean,
    needsPermission: Boolean,
    onUseLocation: () -> Unit,
    onEnterManually: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenReport: () -> Unit,
    onAnswer: (LocalDate, PrayerStatus?) -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .safeDrawingPadding()
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            TopBar(state.settings.place?.name, onOpenReport, onOpenSettings)

            val snapshot = state.snapshot
            if (state.settings.place == null || snapshot == null) {
                Welcome(
                    noTimes = state.settings.place != null,
                    locating = locating,
                    failed = locationFailed,
                    onUseLocation = onUseLocation,
                    onEnterManually = onEnterManually,
                )
                return@Column
            }

            Spacer(Modifier.height(8.dp))
            DateLine()
            if (needsPermission) {
                TextButton(onClick = onOpenSettings, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(R.string.setup_needed), color = Fajr.Gold)
                }
            }
            DawnLayout(snapshot.phase, snapshot.progress) {
                Text(
                    text = stringResource(
                        when (snapshot.phase) {
                            Phase.BEFORE_FAJR, Phase.DAY -> R.string.until_fajr
                            Phase.FAJR_WINDOW -> R.string.until_sunrise
                        }
                    ).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Fajr.Gold,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = formatCountdown(snapshot.remaining),
                    style = MaterialTheme.typography.displayLarge,
                    color = Fajr.Ivory,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                if (snapshot.phase == Phase.FAJR_WINDOW) {
                    Text(
                        stringResource(R.string.fajr_time_now),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Fajr.Muted,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(Modifier.height(24.dp))
                if (snapshot.phase != Phase.BEFORE_FAJR) {
                    CheckIn(state.today, state.log[state.today], snapshot.phase == Phase.FAJR_WINDOW, onAnswer)
                    Spacer(Modifier.height(16.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                    TimeCard(
                        label = stringResource(R.string.fajr),
                        time = formatTime(snapshot.times.fajr, state.zone),
                        highlighted = snapshot.phase != Phase.FAJR_WINDOW,
                        note = if (snapshot.times.fajrEstimated) stringResource(R.string.estimated) else null,
                        modifier = Modifier.weight(1f),
                    )
                    TimeCard(
                        label = stringResource(R.string.sunrise),
                        time = formatTime(snapshot.times.sunrise, state.zone),
                        highlighted = snapshot.phase == Phase.FAJR_WINDOW,
                        note = null,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(
                        if (snapshot.phase == Phase.DAY) R.string.showing_tomorrow else R.string.showing_today
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = Fajr.Muted.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** This morning's Fajr: one tap while there is still time, a question once the sun is up. */
@Composable
private fun CheckIn(today: LocalDate, status: PrayerStatus?, inWindow: Boolean, onAnswer: (LocalDate, PrayerStatus?) -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    if (status == null && inWindow) {
        PrayedButton { onAnswer(today, PrayerStatus.ON_TIME) }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(Fajr.EmeraldDeep.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Text(
                stringResource(
                    when (status) {
                        null -> R.string.did_you_pray_today
                        PrayerStatus.ON_TIME -> R.string.answered_on_time
                        PrayerStatus.MADE_UP -> R.string.answered_made_up
                        PrayerStatus.MISSED -> R.string.answered_missed
                        PrayerStatus.EXCUSED -> R.string.answered_excused
                    }
                ),
                style = MaterialTheme.typography.bodyMedium, color = Fajr.Ivory, modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { asking = true }) {
                Text(stringResource(if (status == null) R.string.answer else R.string.change), color = Fajr.Gold)
            }
        }
    }
    if (asking) {
        AnswerDialog(today, status, onDismiss = { asking = false }) { onAnswer(today, it); asking = false }
    }
}

@Composable
private fun TopBar(placeName: String?, onOpenReport: () -> Unit, onOpenSettings: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.app_brand), style = MaterialTheme.typography.titleLarge, color = Fajr.Gold)
            if (placeName != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocationOn, null, tint = Fajr.Muted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(placeName, style = MaterialTheme.typography.bodySmall, color = Fajr.Muted)
                }
            }
        }
        IconButton(onClick = onOpenReport) {
            Icon(Icons.Filled.DateRange, stringResource(R.string.my_fajr), tint = Fajr.GoldPale)
        }
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Filled.Settings, stringResource(R.string.settings), tint = Fajr.GoldPale)
        }
    }
}

@Composable
private fun DateLine() {
    val locale = Locale.getDefault()
    val gregorian = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale).withDecimalStyle(DecimalStyle.of(locale))
        .format(java.time.LocalDate.now())
    val hijri = hijriDate(locale)
    Text(
        text = "$gregorian · $hijri",
        style = MaterialTheme.typography.bodySmall,
        color = Fajr.Muted,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
    )
}

/** Hijri date via ICU's tabular Umm al-Qura calendar (no network needed). */
private fun hijriDate(locale: Locale): String {
    val uLocale = ULocale.forLocale(locale).setKeywordValue("calendar", "islamic-umalqura")
    val cal = IslamicCalendar(uLocale).apply {
        calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
        time = Date()
    }
    val fmt = android.icu.text.DateFormat.getDateInstance(cal, android.icu.text.DateFormat.LONG, uLocale)
    return fmt.format(cal.time)
}

@Composable
private fun TimeCard(label: String, time: String, highlighted: Boolean, note: String?, modifier: Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .background(if (highlighted) Fajr.EmeraldSurface else Fajr.EmeraldDeep.copy(alpha = 0.4f), shape)
            .border(1.dp, if (highlighted) Fajr.Gold.copy(alpha = 0.55f) else Fajr.Gold.copy(alpha = 0.12f), shape)
            .padding(vertical = 18.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = if (highlighted) Fajr.Gold else Fajr.Muted)
        Spacer(Modifier.height(6.dp))
        Text(time, style = MaterialTheme.typography.headlineSmall, color = Fajr.Ivory)
        if (note != null) {
            Text(note, style = MaterialTheme.typography.labelSmall, color = Fajr.Muted)
        }
    }
}

@Composable
private fun Welcome(
    noTimes: Boolean,
    locating: Boolean,
    failed: Boolean,
    onUseLocation: () -> Unit,
    onEnterManually: () -> Unit,
) {
    DawnLayout(Phase.FAJR_WINDOW, 0.7f) {
        Text(
            stringResource(if (noTimes) R.string.no_times_here else R.string.welcome_title),
            style = MaterialTheme.typography.headlineSmall,
            color = Fajr.Ivory,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(if (failed) R.string.location_failed else R.string.welcome_body),
            style = MaterialTheme.typography.bodyMedium,
            color = Fajr.Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = onUseLocation,
            enabled = !locating,
            colors = ButtonDefaults.buttonColors(containerColor = Fajr.Gold, contentColor = Fajr.EmeraldDeep),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            if (locating) CircularProgressIndicator(Modifier.size(22.dp), color = Fajr.Gold, strokeWidth = 2.dp)
            else Text(stringResource(R.string.use_my_location))
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onEnterManually, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(stringResource(R.string.enter_manually), color = Fajr.GoldPale)
        }
        Spacer(Modifier.height(24.dp))
    }
}

fun formatCountdown(d: Duration): String {
    val total = d.seconds
    return String.format(Locale.getDefault(), "%02d:%02d:%02d", total / 3600, (total % 3600) / 60, total % 60)
}

fun formatTime(i: Instant, zone: ZoneId): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault())
        .withDecimalStyle(DecimalStyle.of(Locale.getDefault())).format(i.atZone(zone))
