package com.fajr.app.prayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class DawnCalculatorTest {

    private fun local(i: Instant, zone: String): LocalTime = i.atZone(ZoneId.of(zone)).toLocalTime()

    private fun assertNear(expected: String, actual: LocalTime, toleranceMin: Long = 2) {
        val diff = Duration.between(LocalTime.parse(expected), actual).toMinutes()
        assertTrue("expected ~$expected but was $actual", kotlin.math.abs(diff) <= toleranceMin)
    }

    // Absolute checks use well-known published solstice sunrise times (USNO / timeanddate.com).

    @Test fun londonSummerSolsticeSunrise() {
        val t = DawnCalculator.compute(LocalDate.of(2024, 6, 21), 51.5074, -0.1278, CalculationMethod.MUSLIM_WORLD_LEAGUE)!!
        assertNear("04:43", local(t.sunrise, "Europe/London"))
        assertTrue("London in June needs the high-latitude rule", t.fajrEstimated)
        assertTrue(t.fajr < t.sunrise)
    }

    @Test fun newYorkWinterSolsticeSunrise() {
        val t = DawnCalculator.compute(LocalDate.of(2024, 12, 21), 40.7128, -74.0060, CalculationMethod.ISNA)!!
        assertNear("07:17", local(t.sunrise, "America/New_York"))
        assertFalse(t.fajrEstimated)
    }

    @Test fun makkahFajrToSunriseGap() {
        // At 18.5° near the tropics the Fajr window is roughly 75-85 minutes year round.
        val t = DawnCalculator.compute(LocalDate.of(2024, 3, 15), 21.4225, 39.8262, CalculationMethod.UMM_AL_QURA)!!
        val gap = Duration.between(t.fajr, t.sunrise).toMinutes()
        assertTrue("gap was $gap", gap in 72..88)
        assertFalse(t.fajrEstimated)
    }

    @Test fun damascusFajrBeforeSunriseByReasonableGap() {
        val t = DawnCalculator.compute(LocalDate.of(2024, 9, 1), 33.5138, 36.2765, CalculationMethod.MUSLIM_WORLD_LEAGUE)!!
        val sunrise = local(t.sunrise, "Asia/Damascus")
        assertTrue("sunrise was $sunrise", sunrise.hour == 6)
        val gap = Duration.between(t.fajr, t.sunrise).toMinutes()
        assertTrue("gap was $gap", gap in 75..100)
    }

    @Test fun sydneySouthernHemisphere() {
        val t = DawnCalculator.compute(LocalDate.of(2024, 12, 21), -33.8688, 151.2093, CalculationMethod.MUSLIM_WORLD_LEAGUE)!!
        assertNear("05:41", local(t.sunrise, "Australia/Sydney"))
    }

    @Test fun fajrOffsetIsApplied() {
        val d = LocalDate.of(2024, 9, 1)
        val base = DawnCalculator.compute(d, 33.5, 36.3, CalculationMethod.MUSLIM_WORLD_LEAGUE)!!
        val shifted = DawnCalculator.compute(d, 33.5, 36.3, CalculationMethod.MUSLIM_WORLD_LEAGUE, fajrOffsetMinutes = 5)!!
        assertEquals(Duration.ofMinutes(5), Duration.between(base.fajr, shifted.fajr))
        assertEquals(base.sunrise, shifted.sunrise)
    }

    @Test fun steeperAngleMeansEarlierFajr() {
        val d = LocalDate.of(2024, 9, 1)
        val isna = DawnCalculator.compute(d, 33.5, 36.3, CalculationMethod.ISNA)!!
        val egypt = DawnCalculator.compute(d, 33.5, 36.3, CalculationMethod.EGYPTIAN)!!
        assertTrue(egypt.fajr < isna.fajr)
    }

    @Test fun polarNightHasNoSunrise() {
        assertNull(DawnCalculator.compute(LocalDate.of(2024, 12, 21), 78.22, 15.65, CalculationMethod.MUSLIM_WORLD_LEAGUE))
    }

    @Test fun phaseResolverWalksThroughTheDay() {
        val zone = ZoneId.of("Asia/Damascus")
        val d = LocalDate.of(2024, 9, 1)
        val calc = { day: LocalDate -> DawnCalculator.compute(day, 33.5138, 36.2765, CalculationMethod.MUSLIM_WORLD_LEAGUE) }
        val t = calc(d)!!

        val night = DawnPhaseResolver.resolve(t.fajr.minusSeconds(600), zone, calc)!!
        assertEquals(Phase.BEFORE_FAJR, night.phase)
        assertEquals(Duration.ofMinutes(10), night.remaining)

        val window = DawnPhaseResolver.resolve(t.fajr.plusSeconds(60), zone, calc)!!
        assertEquals(Phase.FAJR_WINDOW, window.phase)
        assertEquals(t.sunrise, window.target)

        val day = DawnPhaseResolver.resolve(t.sunrise.plusSeconds(60), zone, calc)!!
        assertEquals(Phase.DAY, day.phase)
        assertNotNull(day.times)
        assertEquals(d.plusDays(1), day.times.date)
    }
}
