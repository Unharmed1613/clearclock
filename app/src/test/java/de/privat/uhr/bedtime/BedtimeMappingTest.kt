package de.privat.uhr.bedtime

import de.privat.uhr.bedtime.data.toConfig
import de.privat.uhr.bedtime.data.toEntities
import de.privat.uhr.core.bedtime.BedtimeConfig
import de.privat.uhr.core.bedtime.DisplayEffects
import de.privat.uhr.core.bedtime.NightSetting
import de.privat.uhr.core.bedtime.NightTimes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class BedtimeMappingTest {
    private val zone = ZoneId.of("Europe/Berlin")

    @Test
    fun roundTripKeepsEveryField() {
        val config = BedtimeConfig(
            enabled = true,
            default = NightTimes(LocalTime.of(22, 30), LocalTime.of(6, 45)),
            nights = DayOfWeek.entries.associateWith { NightSetting() } + mapOf(
                DayOfWeek.FRIDAY to NightSetting(bedOn = false, own = NightTimes(LocalTime.of(0, 30), LocalTime.of(9, 0))),
                DayOfWeek.SUNDAY to NightSetting(alarmOn = false),
            ),
            reminder1Minutes = 45,
            reminder2Minutes = null,
            dnd = false,
            effects = DisplayEffects(grayscale = true, dimWallpaper = true, darkTheme = true, aodOff = true),
            pauseUntil = LocalDate.of(2026, 12, 24),
            skipped = LocalDate.of(2026, 12, 18),
            startedEarlyAt = ZonedDateTime.of(2026, 12, 17, 21, 15, 0, 0, zone),
            endedByHand = LocalDate.of(2026, 12, 16),
        )
        val (settings, nights) = config.toEntities(zenRuleId = "rule-1", filterSetByUs = true)
        assertEquals("rule-1", settings.zenRuleId)
        assertEquals(true, settings.filterSetByUs)
        assertEquals(7, nights.size)
        assertEquals(config, toConfig(settings, nights, zone))
    }

    @Test
    fun roundTripKeepsMorningFields() {
        val config = BedtimeConfig(
            enabled = true,
            sunrise = true,
            sunriseMinutes = 20,
            sunriseHandledWake = ZonedDateTime.of(2026, 12, 18, 7, 0, 0, 0, zone),
            askMood = false,
        )
        val (settings, nights) = config.toEntities(zenRuleId = null, filterSetByUs = false)
        assertEquals(config, toConfig(settings, nights, zone))
        val fresh = toConfig(null, emptyList(), zone)
        assertFalse(fresh.sunrise)
        assertEquals(15, fresh.sunriseMinutes)
        assertEquals(true, fresh.askMood)
    }

    @Test
    fun corruptSunriseLengthFallsBackTo15() {
        val (settings, nights) = BedtimeConfig(enabled = true).toEntities(zenRuleId = null, filterSetByUs = false)
        assertEquals(15, toConfig(settings.copy(sunriseMinutes = 7), nights, zone).sunriseMinutes)
    }

    @Test
    fun missingSettingsGivesDisabledDefault() {
        val config = toConfig(null, emptyList(), zone)
        assertEquals(BedtimeConfig(), config)
        assertFalse(config.enabled)
        assertNull(config.startedEarlyAt)
    }

    @Test
    fun corruptMinutesAreClampedInsteadOfThrowing() {
        val (settings, nights) = BedtimeConfig(enabled = true).toEntities(zenRuleId = null, filterSetByUs = false)
        val badNights = nights.map { if (it.dayOfWeek == DayOfWeek.MONDAY.value) it.copy(ownBedMinute = -5, ownWakeMinute = 99_999) else it }
        val config = toConfig(settings.copy(bedMinute = 1440, wakeMinute = -1), badNights, zone)
        assertEquals(NightTimes(LocalTime.of(23, 59), LocalTime.MIDNIGHT), config.default)
        assertEquals(NightTimes(LocalTime.MIDNIGHT, LocalTime.of(23, 59)), config.nights.getValue(DayOfWeek.MONDAY).own)
    }
}
