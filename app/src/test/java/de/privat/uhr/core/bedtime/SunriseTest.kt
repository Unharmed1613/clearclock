package de.privat.uhr.core.bedtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class SunriseTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val grey = DisplayEffects(grayscale = true)

    // Default night 23:00-07:00; Thursday 17 Dec 2026.
    private val config = BedtimeConfig(enabled = true, sunrise = true, sunriseMinutes = 15, effects = grey)

    private fun at(day: Int, h: Int, m: Int, s: Int = 0) = ZonedDateTime.of(2026, 12, day, h, m, s, 0, zone)

    @Test fun sunriseStartsBeforeWake() =
        assertEquals(at(18, 6, 45), config.sunriseStart(alarmReady = true, now = at(17, 22, 0)))

    @Test fun noSunriseWhenOff() =
        assertNull(config.copy(sunrise = false).sunriseStart(true, at(17, 22, 0)))

    @Test fun noSunriseWhenBedtimeOff() =
        assertNull(config.copy(enabled = false).sunriseStart(true, at(17, 22, 0)))

    @Test fun noSunriseWhenAlarmOff() =
        assertNull(config.sunriseStart(alarmReady = false, now = at(17, 22, 0)))

    @Test fun noSunriseWhileSnoozed() =
        // The caller reports a running snooze as "not ready".
        assertNull(config.sunriseStart(alarmReady = false, now = at(18, 7, 5)))

    @Test fun noSunriseOnNightWithAlarmOff() {
        val c = config.copy(nights = config.nights + (DayOfWeek.THURSDAY to NightSetting(alarmOn = false)))
        assertEquals(at(19, 6, 45), c.sunriseStart(true, at(17, 22, 0)))
    }

    @Test fun lengthIsUsed() =
        assertEquals(at(18, 6, 30), config.copy(sunriseMinutes = 30).sunriseStart(true, at(17, 22, 0)))

    @Test fun catchUpInsideWindow() =
        assertEquals(at(18, 6, 50), config.sunriseStart(true, at(18, 6, 50)))

    @Test fun noCatchUpTooCloseToWakeGoesToNextMorning() =
        assertEquals(at(19, 6, 45), config.sunriseStart(true, at(18, 6, 58, 30)))

    @Test fun sunriseNotRepeatedForHandledWake() {
        val c = config.copy(sunriseHandledWake = at(18, 7, 0))
        assertEquals(at(19, 6, 45), c.sunriseStart(true, at(18, 6, 50)))
        assertEquals(at(19, 6, 45), c.sunriseStart(true, at(18, 8, 0)))
    }

    @Test fun sunriseAcrossDstUsesRealMinutes() {
        // Wake 03:10 CEST on Sun 28 Mar 2027; 02:00-03:00 does not exist that night.
        val c = config.copy(default = NightTimes(LocalTime.of(23, 0), LocalTime.of(3, 10)))
        val now = ZonedDateTime.of(2027, 3, 27, 22, 0, 0, 0, zone)
        assertEquals(ZonedDateTime.of(2027, 3, 28, 1, 55, 0, 0, zone), c.sunriseStart(true, now))
    }

    @Test fun sunriseWakeIsTheComingWake() {
        assertEquals(at(18, 7, 0), config.sunriseWake(true, at(18, 6, 50)))
        assertNull(config.sunriseWake(false, at(18, 6, 50)))
    }

    @Test fun effectsOffDuringSunrise() {
        assertEquals(DisplayEffects(), config.effectsNow(true, at(18, 6, 50)))
        assertEquals(grey, config.effectsNow(true, at(18, 6, 40)))
    }

    @Test fun effectsStayWithoutSunrise() {
        assertEquals(grey, config.copy(sunrise = false).effectsNow(true, at(18, 6, 50)))
        assertEquals(grey, config.effectsNow(false, at(18, 6, 50)))
    }

    @Test fun effectsOffEvenWhenSunriseWasHandled() =
        assertEquals(DisplayEffects(), config.copy(sunriseHandledWake = at(18, 7, 0)).effectsNow(true, at(18, 6, 50)))

    @Test fun progressClamps() {
        assertEquals(0f, sunriseProgress(0, 100, -5), 0f)
        assertEquals(0.5f, sunriseProgress(0, 100, 50), 0f)
        assertEquals(1f, sunriseProgress(0, 100, 200), 0f)
        assertEquals(1f, sunriseProgress(100, 100, 100), 0f)
    }
}
