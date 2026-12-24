package com.fajr.app.log

import com.fajr.app.log.PrayerStatus.EXCUSED
import com.fajr.app.log.PrayerStatus.MADE_UP
import com.fajr.app.log.PrayerStatus.MISSED
import com.fajr.app.log.PrayerStatus.ON_TIME
import com.fajr.app.reminder.BedtimeReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime

class PrayerReportTest {
    private val today = LocalDate.of(2026, 3, 10)

    /** Statuses for today, yesterday, and so on back; null is an unanswered day. */
    private fun log(vararg back: PrayerStatus?) =
        back.withIndex().mapNotNull { (i, s) -> s?.let { today.minusDays(i.toLong()) to it } }.toMap()

    @Test fun monthLeavesOutExcusedUnansweredAndOtherMonths() {
        val log = log(ON_TIME, MADE_UP, null, EXCUSED, MISSED, ON_TIME) + (LocalDate.of(2026, 2, 28) to ON_TIME)
        assertEquals(MonthSummary(2, 4), PrayerReport.month(log, YearMonth.of(2026, 3)))
        assertEquals(MonthSummary(1, 1), PrayerReport.month(log, YearMonth.of(2026, 2)))
    }

    @Test fun streakSurvivesUnansweredTodayAndExcusedDays() {
        assertEquals(3, PrayerReport.streak(log(null, ON_TIME, EXCUSED, ON_TIME, ON_TIME, MISSED, ON_TIME), today))
    }

    @Test fun streakEndsAtMissedMadeUpOrUnanswered() {
        assertEquals(0, PrayerReport.streak(log(MISSED, ON_TIME), today))
        assertEquals(1, PrayerReport.streak(log(ON_TIME, MADE_UP, ON_TIME), today))
        assertEquals(1, PrayerReport.streak(log(ON_TIME, null, ON_TIME), today))
        assertEquals(0, PrayerReport.streak(emptyMap(), today))
    }

    @Test fun onlyTheLastSevenDaysAreEditable() {
        assertTrue(PrayerReport.isEditable(today, today))
        assertTrue(PrayerReport.isEditable(today.minusDays(6), today))
        assertFalse(PrayerReport.isEditable(today.minusDays(7), today))
        assertFalse(PrayerReport.isEditable(today.plusDays(1), today))
    }

    @Test fun nextBedtimeIsTonightOrTomorrow() {
        val evening = ZonedDateTime.parse("2026-03-10T21:59:00+03:00[Asia/Damascus]")
        assertEquals("2026-03-10T22:00", BedtimeReminder.next(evening, 22 * 60).toLocalDateTime().toString())
        // Rescheduling as the alarm fires must not pick the same evening again.
        assertEquals("2026-03-11T22:00", BedtimeReminder.next(evening.plusMinutes(1), 22 * 60).toLocalDateTime().toString())
        assertEquals("2026-03-11T00:30", BedtimeReminder.next(evening, 30).toLocalDateTime().toString())
    }
}
