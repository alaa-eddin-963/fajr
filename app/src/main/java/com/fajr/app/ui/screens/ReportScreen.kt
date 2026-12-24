package com.fajr.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fajr.app.R
import com.fajr.app.log.PrayerReport
import com.fajr.app.log.PrayerStatus
import com.fajr.app.ui.theme.Fajr
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

@StringRes
fun statusName(s: PrayerStatus): Int = when (s) {
    PrayerStatus.ON_TIME -> R.string.status_on_time
    PrayerStatus.MADE_UP -> R.string.status_made_up
    PrayerStatus.MISSED -> R.string.status_missed
    PrayerStatus.EXCUSED -> R.string.status_excused
}

/** The user's own Fajr record. [latest] is the most recent morning whose Fajr has entered. */
@Composable
fun ReportScreen(
    log: Map<LocalDate, PrayerStatus>,
    latest: LocalDate,
    onBack: () -> Unit,
    onAnswer: (LocalDate, PrayerStatus?) -> Unit,
) {
    var month by rememberSaveable { mutableStateOf(YearMonth.from(latest)) }
    var editing by rememberSaveable { mutableStateOf<LocalDate?>(null) }

    Column(Modifier.fillMaxSize().background(ScreenBackground).safeDrawingPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Fajr.GoldPale)
            }
            Text(stringResource(R.string.my_fajr), style = MaterialTheme.typography.titleMedium, color = Fajr.Ivory)
        }
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 480.dp)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Summary(log, month, latest)
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Fajr.EmeraldDeep.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                    .padding(12.dp),
            ) {
                MonthHeader(month, canGoForward = month < YearMonth.from(latest)) { month = month.plusMonths(it) }
                MonthGrid(log, month, latest) { editing = it }
                Spacer(Modifier.height(12.dp))
                Legend()
            }
            Text(
                stringResource(R.string.report_help),
                style = MaterialTheme.typography.bodySmall, color = Fajr.Muted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    editing?.let { day ->
        AnswerDialog(day, log[day], onDismiss = { editing = null }) { onAnswer(day, it); editing = null }
    }
}

@Composable
private fun Summary(log: Map<LocalDate, PrayerStatus>, month: YearMonth, latest: LocalDate) {
    val current = PrayerReport.month(log, month)
    val previous = PrayerReport.month(log, month.minusMonths(1))
    val streak = PrayerReport.streak(log, latest)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (current.recorded == 0) {
            Text(
                stringResource(R.string.report_empty),
                style = MaterialTheme.typography.bodyMedium, color = Fajr.Muted, textAlign = TextAlign.Center,
            )
        } else {
            Text(
                stringResource(R.string.report_count, current.onTime, current.recorded),
                style = MaterialTheme.typography.displaySmall, color = Fajr.Ivory,
            )
            Text(stringResource(R.string.report_count_label), style = MaterialTheme.typography.bodyMedium, color = Fajr.Gold)
        }
        if (previous.recorded > 0) {
            Text(
                stringResource(R.string.report_previous, previous.onTime, previous.recorded),
                style = MaterialTheme.typography.bodySmall, color = Fajr.Muted,
            )
        }
        if (streak >= 2) {
            Text(
                pluralStringResource(R.plurals.report_streak, streak, streak),
                style = MaterialTheme.typography.bodySmall, color = Fajr.Muted,
            )
        }
    }
}

@Composable
private fun MonthHeader(month: YearMonth, canGoForward: Boolean, onMove: (Long) -> Unit) {
    val locale = Locale.getDefault()
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onMove(-1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_month), tint = Fajr.GoldPale)
        }
        Text(
            DateTimeFormatter.ofPattern("LLLL yyyy", locale).withDecimalStyle(DecimalStyle.of(locale)).format(month),
            color = Fajr.Ivory, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { onMove(1) }, enabled = canGoForward) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_month),
                tint = if (canGoForward) Fajr.GoldPale else Fajr.Muted.copy(alpha = 0.3f),
            )
        }
    }
}

@Composable
private fun MonthGrid(log: Map<LocalDate, PrayerStatus>, month: YearMonth, latest: LocalDate, onPick: (LocalDate) -> Unit) {
    val locale = Locale.getDefault()
    val firstDay = WeekFields.of(locale).firstDayOfWeek
    val lead = (month.atDay(1).dayOfWeek.value - firstDay.value + 7) % 7
    val weeks = (lead + month.lengthOfMonth() + 6) / 7

    Row(Modifier.fillMaxWidth()) {
        repeat(7) { i ->
            Text(
                firstDay.plus(i.toLong()).getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                style = MaterialTheme.typography.labelSmall, color = Fajr.Muted, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clearAndSetSemantics { },
            )
        }
    }
    repeat(weeks) { week ->
        Row(Modifier.fillMaxWidth()) {
            repeat(7) { i ->
                val number = week * 7 + i - lead + 1
                Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                    if (number in 1..month.lengthOfMonth()) {
                        val day = month.atDay(number)
                        DayCell(day, log[day], PrayerReport.isEditable(day, latest)) { onPick(day) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(day: LocalDate, status: PrayerStatus?, editable: Boolean, onClick: () -> Unit) {
    val locale = Locale.getDefault()
    val description = formatDay(day) + ", " + stringResource(status?.let(::statusName) ?: R.string.status_none)
    Box(
        Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .then(if (editable) Modifier.clickable(onClick = onClick) else Modifier)
            .clearAndSetSemantics {
                contentDescription = description
                if (editable) onClick { onClick(); true }
            }
            .padding(4.dp)
            .statusMark(status),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            String.format(locale, "%d", day.dayOfMonth),
            style = MaterialTheme.typography.bodySmall,
            color = when {
                status == PrayerStatus.ON_TIME -> Fajr.EmeraldDeep
                status != null || editable -> Fajr.Ivory
                else -> Fajr.Muted.copy(alpha = 0.6f)
            },
        )
    }
}

/** Gold for prayers, quiet greys for the rest: nothing here should look like a warning. */
private fun Modifier.statusMark(status: PrayerStatus?): Modifier = when (status) {
    PrayerStatus.ON_TIME -> background(Fajr.Gold, CircleShape)
    PrayerStatus.MADE_UP -> border(2.dp, Fajr.Gold, CircleShape)
    PrayerStatus.MISSED -> background(Fajr.Muted.copy(alpha = 0.25f), CircleShape)
    PrayerStatus.EXCUSED -> border(1.dp, Fajr.Muted.copy(alpha = 0.6f), CircleShape)
    null -> this
}

@Composable
private fun Legend() {
    PrayerStatus.entries.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth()) {
            pair.forEach { status ->
                Row(
                    Modifier.weight(1f).padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(14.dp).statusMark(status))
                    Text(stringResource(statusName(status)), style = MaterialTheme.typography.bodySmall, color = Fajr.Muted)
                }
            }
        }
    }
}

/** "Did you pray Fajr?" for one morning. Picking an answer saves it straight away. */
@Composable
fun AnswerDialog(day: LocalDate, current: PrayerStatus?, onDismiss: () -> Unit, onAnswer: (PrayerStatus?) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Fajr.EmeraldSurface,
        title = { Text(stringResource(R.string.did_you_pray), color = Fajr.Ivory) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(formatDay(day), style = MaterialTheme.typography.bodySmall, color = Fajr.Muted)
                Spacer(Modifier.height(8.dp))
                PrayerStatus.entries.forEach { status ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { onAnswer(status) },
                    ) {
                        RadioButton(
                            selected = current == status,
                            onClick = { onAnswer(status) },
                            colors = RadioButtonDefaults.colors(selectedColor = Fajr.Gold, unselectedColor = Fajr.Muted),
                        )
                        Column {
                            Text(stringResource(statusName(status)), color = Fajr.Ivory)
                            if (status == PrayerStatus.EXCUSED) {
                                Text(
                                    stringResource(R.string.excused_help),
                                    style = MaterialTheme.typography.bodySmall, color = Fajr.Muted,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = Fajr.Muted) }
        },
        dismissButton = if (current == null) null else {
            { TextButton(onClick = { onAnswer(null) }) { Text(stringResource(R.string.clear_answer), color = Fajr.Muted) } }
        },
    )
}

private fun formatDay(day: LocalDate): String {
    val locale = Locale.getDefault()
    return DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)
        .withDecimalStyle(DecimalStyle.of(locale)).format(day)
}
