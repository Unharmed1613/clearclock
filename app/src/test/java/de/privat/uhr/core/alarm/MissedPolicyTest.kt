package de.privat.uhr.core.alarm

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class MissedPolicyTest {
    private val at = ZonedDateTime.of(2026, 12, 7, 7, 0, 0, 0, ZoneId.of("Europe/Berlin"))
    @Test fun within30MinutesRingsNow() = assertEquals(MissedDecision.RingNow, decideMissed(at, at.plusMinutes(29)))
    @Test fun exactly30MinutesRingsNow() = assertEquals(MissedDecision.RingNow, decideMissed(at, at.plusMinutes(30)))
    @Test fun over30MinutesNotifies() = assertEquals(MissedDecision.NotifyMissed, decideMissed(at, at.plusMinutes(31)))
}
