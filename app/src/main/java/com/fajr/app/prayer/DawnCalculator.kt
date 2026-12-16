package com.fajr.app.prayer

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/** Fajr and sunrise for one local date. */
data class DawnTimes(
    val date: LocalDate,
    val fajr: Instant,
    val sunrise: Instant,
    /** True when Fajr had to be estimated because the sun never reaches the Fajr angle (high latitudes). */
    val fajrEstimated: Boolean,
)

/**
 * Computes Fajr and sunrise from the sun's position, entirely on the device.
 *
 * Uses the low-precision solar coordinates from the Astronomical Almanac (accurate to about a
 * minute for 1950–2050), refined over a few iterations so each event uses the sun's position at
 * that event rather than at a fixed guess.
 */
object DawnCalculator {

    private const val SUNRISE_ANGLE = 0.833 // refraction + solar semi-diameter

    fun compute(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        method: CalculationMethod,
        fajrOffsetMinutes: Int = 0,
        elevationMeters: Double = 0.0,
    ): DawnTimes? {
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null

        val riseAngle = SUNRISE_ANGLE + 0.0347 * sqrt(elevationMeters.coerceAtLeast(0.0))
        val sunrise = eventUtcHours(date, latitude, longitude, riseAngle, morning = true, guessLocalHour = 6.0)
            ?: return null // polar day or polar night: no sunrise at all

        var estimated = false
        var fajrHours = eventUtcHours(date, latitude, longitude, method.fajrAngle, morning = true, guessLocalHour = 5.0)

        // At high latitudes in summer the sun may never get far enough below the horizon.
        // Fall back to the "angle-based" rule: Fajr is (angle / 60) of the night before sunrise.
        if (fajrHours == null || fajrHours >= sunrise) {
            val sunsetPrev = eventUtcHours(date.minusDays(1), latitude, longitude, riseAngle, morning = false, guessLocalHour = 18.0)
                ?.minus(24.0)
            val night = if (sunsetPrev != null) sunrise - sunsetPrev else return null
            fajrHours = sunrise - night * (method.fajrAngle / 60.0)
            estimated = true
        } else {
            // Even when computable, keep Fajr no earlier than the angle-based limit, as most apps do.
            val sunsetPrev = eventUtcHours(date.minusDays(1), latitude, longitude, riseAngle, morning = false, guessLocalHour = 18.0)
                ?.minus(24.0)
            if (sunsetPrev != null) {
                val night = sunrise - sunsetPrev
                val limit = sunrise - night * (method.fajrAngle / 60.0)
                if (fajrHours < limit && abs(latitude) > 48.0) {
                    fajrHours = limit
                    estimated = true
                }
            }
        }

        val midnightUtc = date.atStartOfDay().toInstant(ZoneOffset.UTC)
        val fajr = midnightUtc.plus(hoursToDuration(fajrHours)).plus(Duration.ofMinutes(fajrOffsetMinutes.toLong()))
        return DawnTimes(
            date = date,
            fajr = roundToMinute(fajr),
            sunrise = roundToMinute(midnightUtc.plus(hoursToDuration(sunrise))),
            fajrEstimated = estimated,
        )
    }

    /**
     * Hours after 00:00 UTC on [date] at which the sun is [angle] degrees below the horizon,
     * rising ([morning]) or setting. Returns null if it never gets there that day.
     */
    private fun eventUtcHours(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        angle: Double,
        morning: Boolean,
        guessLocalHour: Double,
    ): Double? {
        val jd0 = julianDay(date) // 00:00 UTC
        var utc = guessLocalHour - longitude / 15.0
        repeat(4) {
            val sun = solarPosition(jd0 + utc / 24.0)
            val cosH = (-sin(rad(angle)) - sin(rad(sun.declination)) * sin(rad(latitude))) /
                (cos(rad(sun.declination)) * cos(rad(latitude)))
            if (cosH.isNaN() || cosH < -1.0 || cosH > 1.0) return null
            val hourAngle = deg(acos(cosH)) / 15.0
            val noonUtc = 12.0 - sun.equationOfTime - longitude / 15.0
            utc = if (morning) noonUtc - hourAngle else noonUtc + hourAngle
        }
        return utc
    }

    private data class Sun(val declination: Double, val equationOfTime: Double)

    private fun solarPosition(jd: Double): Sun {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(rad(g)) + 0.020 * sin(rad(2 * g)))
        val e = 23.439 - 0.00000036 * d
        val ra = deg(atan2(cos(rad(e)) * sin(rad(l)), cos(rad(l)))) / 15.0
        var eqt = q / 15.0 - fixHour(ra)
        // keep the equation of time in (-12, 12] hours
        eqt -= 24.0 * floor((eqt + 12.0) / 24.0)
        val decl = deg(asin(sin(rad(e)) * sin(rad(l))))
        return Sun(decl, eqt)
    }

    /** Julian day at 00:00 UTC of [date]. */
    internal fun julianDay(date: LocalDate): Double {
        var y = date.year
        var m = date.monthValue
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + date.dayOfMonth + b - 1524.5
    }

    private fun hoursToDuration(hours: Double): Duration = Duration.ofMillis((hours * 3_600_000.0).toLong())

    private fun roundToMinute(i: Instant): Instant {
        val s = i.epochSecond
        val rounded = ((s + 30) / 60) * 60
        return Instant.ofEpochSecond(rounded)
    }

    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)
    private fun fixAngle(a: Double) = a - 360.0 * floor(a / 360.0)
    private fun fixHour(h: Double) = h - 24.0 * floor(h / 24.0)
}
