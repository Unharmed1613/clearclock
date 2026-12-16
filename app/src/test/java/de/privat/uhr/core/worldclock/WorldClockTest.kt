package de.privat.uhr.core.worldclock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class WorldClockTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val tokyo = ZoneId.of("Asia/Tokyo")
    private val newYork = ZoneId.of("America/New_York")
    private val kolkata = ZoneId.of("Asia/Kolkata")

    @Test fun offsetInWinter() {
        val at = Instant.parse("2026-12-16T12:00:00Z")
        assertEquals(8 * 60, offsetMinutes(at, berlin, tokyo))
        assertEquals(-6 * 60, offsetMinutes(at, berlin, newYork))
        assertEquals(4 * 60 + 30, offsetMinutes(at, berlin, kolkata))
        assertEquals(0, offsetMinutes(at, berlin, berlin))
    }

    @Test fun offsetFollowsDaylightSaving() {
        // Berlin is on summer time, Tokyo has none.
        assertEquals(7 * 60, offsetMinutes(Instant.parse("2026-07-01T12:00:00Z"), berlin, tokyo))
    }

    @Test fun dayShiftAroundMidnight() {
        // 23:30 in Berlin: already the next day in Tokyo, still the same day in New York.
        val late = Instant.parse("2026-12-16T22:30:00Z")
        assertEquals(1, dayShift(late, berlin, tokyo))
        assertEquals(0, dayShift(late, berlin, newYork))
        // 01:00 in Berlin: still the previous day in New York.
        val early = Instant.parse("2026-12-17T00:00:00Z")
        assertEquals(-1, dayShift(early, berlin, newYork))
        assertEquals(0, dayShift(early, berlin, tokyo))
    }

    @Test fun zonesRoundTrip() {
        val list = listOf("Asia/Tokyo", "America/New_York")
        assertEquals(list, decodeZones(encodeZones(list)))
    }

    @Test fun decodeIgnoresBlanksAndDuplicates() {
        assertEquals(emptyList<String>(), decodeZones(null))
        assertEquals(emptyList<String>(), decodeZones(""))
        assertEquals(listOf("Asia/Tokyo", "Europe/Paris"), decodeZones("Asia/Tokyo,,Europe/Paris,Asia/Tokyo"))
    }

    @Test fun searchIgnoresCaseAndAccents() {
        assertTrue(matchesSearch("sao", "São Paulo", "Brasilien"))
        assertTrue(matchesSearch("  ZÜRICH ", "Zurich"))
        assertTrue(matchesSearch("brasil", "São Paulo", "Brasilien"))
        assertTrue(matchesSearch("", "Tokyo"))
        assertFalse(matchesSearch("paris", "Tokyo", "Japan"))
    }

    @Test fun namesStartingWithTheQueryComeFirst() {
        assertEquals(0, searchRank("tok", "Tokio"))
        assertEquals(1, searchRank("tok", "Wladiwostok"))
        assertEquals(2, searchRank("tok", "Fakaofo"))
        assertEquals(0, searchRank("sao", "São Paulo"))
    }

    @Test fun searchNeedsEveryWord() {
        assertTrue(matchesSearch("new york", "New York", "USA"))
        assertTrue(matchesSearch("york usa", "New York", "USA"))
        assertFalse(matchesSearch("new delhi", "New York", "USA"))
    }
}
