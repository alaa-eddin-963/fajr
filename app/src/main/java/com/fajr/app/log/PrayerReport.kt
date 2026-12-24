package com.fajr.app.log

import java.time.LocalDate
import java.time.YearMonth

enum class PrayerStatus {
    ON_TIME,
    /** Prayed after sunrise. */
    MADE_UP,
    MISSED,
    /** Not required to pray that day: never counted for or against the user. */
    EXCUSED,
}

/** [onTime] of [recorded] mornings; excused and unanswered mornings are left out of both. */
data class MonthSummary(val onTime: Int, val recorded: Int)

object PrayerReport {
    /** How many days back, today included, an answer can still be given or corrected. */
    const val EDITABLE_DAYS = 7L

    fun month(log: Map<LocalDate, PrayerStatus>, month: YearMonth): MonthSummary {
        val counted = log.filter { (day, status) -> YearMonth.from(day) == month && status != PrayerStatus.EXCUSED }
        return MonthSummary(counted.count { it.value == PrayerStatus.ON_TIME }, counted.size)
    }

    /**
     * Mornings in a row prayed on time, up to [latest]. Excused days are stepped over, and
     * [latest] itself may still be unanswered without ending the run.
     */
    fun streak(log: Map<LocalDate, PrayerStatus>, latest: LocalDate): Int {
        var day = if (log[latest] == null) latest.minusDays(1) else latest
        var count = 0
        while (true) {
            when (log[day]) {
                PrayerStatus.ON_TIME -> count++
                PrayerStatus.EXCUSED -> Unit
                else -> return count
            }
            day = day.minusDays(1)
        }
    }

    fun isEditable(day: LocalDate, latest: LocalDate): Boolean =
        day <= latest && day > latest.minusDays(EDITABLE_DAYS)
}
