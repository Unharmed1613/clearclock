package de.privat.uhr.core.bedtime

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class BedtimeTileStateTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val base = BedtimeConfig(enabled = true)

    private fun at(text: String): ZonedDateTime = LocalDateTime.parse(text).atZone(zone)

    @Test fun activeNightIsActive() {
        assertEquals(TileState.ACTIVE, base.tileState(at("2026-12-14T23:30")))
    }

    @Test fun eveningBeforeBedTimeIsInactive() {
        assertEquals(TileState.INACTIVE, base.tileState(at("2026-12-14T20:00")))
    }

    @Test fun disabledIsUnavailable() {
        assertEquals(TileState.UNAVAILABLE, base.copy(enabled = false).tileState(at("2026-12-14T23:30")))
    }

    @Test fun dndOffIsUnavailable() {
        assertEquals(TileState.UNAVAILABLE, base.copy(dnd = false).tileState(at("2026-12-14T23:30")))
        assertEquals(TileState.UNAVAILABLE, base.copy(dnd = false).tileState(at("2026-12-14T20:00")))
    }

    @Test fun pausedNightIsUnavailable() {
        val paused = base.copy(pauseUntil = LocalDate.of(2026, 12, 20))
        assertEquals(TileState.UNAVAILABLE, paused.tileState(at("2026-12-14T20:00")))
    }
}
