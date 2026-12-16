package com.fajr.app.prayer

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class Phase {
    /** Night: waiting for Fajr. */
    BEFORE_FAJR,
    /** Fajr has entered; the time to pray runs out at sunrise. */
    FAJR_WINDOW,
    /** The sun is up; the next Fajr is tomorrow. */
    DAY,
}

data class DawnSnapshot(
    val phase: Phase,
    /** The Fajr / sunrise pair the screen should show (tomorrow's once today's sunrise has passed). */
    val times: DawnTimes,
    /** What the countdown runs to: Fajr, or sunrise during the Fajr window. */
    val target: Instant,
    val remaining: Duration,
    /** 0..1 progress of the current phase, used for the sun's position on the dawn arc. */
    val progress: Float,
)

object DawnPhaseResolver {

    fun resolve(
        now: Instant,
        zone: ZoneId,
        compute: (LocalDate) -> DawnTimes?,
    ): DawnSnapshot? {
        val today = now.atZone(zone).toLocalDate()
        val t = compute(today) ?: return null

        return when {
            now < t.fajr -> {
                // The wait for Fajr runs from the previous sunrise, matching the DAY phase across midnight.
                val prev = compute(today.minusDays(1))
                val start = prev?.sunrise ?: t.fajr.minus(Duration.ofHours(12))
                snapshot(Phase.BEFORE_FAJR, t, t.fajr, now, start)
            }
            now < t.sunrise -> snapshot(Phase.FAJR_WINDOW, t, t.sunrise, now, t.fajr)
            else -> {
                val next = compute(today.plusDays(1)) ?: return null
                snapshot(Phase.DAY, next, next.fajr, now, t.sunrise)
            }
        }
    }

    private fun snapshot(phase: Phase, times: DawnTimes, target: Instant, now: Instant, start: Instant): DawnSnapshot {
        val total = Duration.between(start, target).toMillis().coerceAtLeast(1)
        val done = Duration.between(start, now).toMillis()
        return DawnSnapshot(
            phase = phase,
            times = times,
            target = target,
            remaining = Duration.between(now, target).coerceAtLeastZero(),
            progress = (done.toFloat() / total).coerceIn(0f, 1f),
        )
    }

    private fun Duration.coerceAtLeastZero(): Duration = if (isNegative) Duration.ZERO else this
}
