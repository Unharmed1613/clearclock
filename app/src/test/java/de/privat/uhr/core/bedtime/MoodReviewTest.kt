package de.privat.uhr.core.bedtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class MoodReviewTest {
    private val today = LocalDate.of(2026, 12, 17)
    private fun d(day: Int) = LocalDate.of(2026, 12, day)

    @Test fun sevenDaysOldestFirst() {
        val r = weekReview(emptyMap(), today)
        assertEquals(7, r.days.size)
        assertEquals(d(11), r.days.first())
        assertEquals(d(17), r.days.last())
        assertEquals(List(7) { null }, r.values)
    }

    @Test fun valuesSitOnTheirDays() {
        val r = weekReview(mapOf(d(17) to 5, d(11) to 1), today)
        assertEquals(listOf(1, null, null, null, null, null, 5), r.values)
    }

    @Test fun averageNeedsThree() {
        assertNull(weekReview(mapOf(d(16) to 4, d(17) to 5), today).average)
        assertEquals(3, weekReview(mapOf(d(15) to 2, d(16) to 3, d(17) to 5), today).average)
    }

    @Test fun averageRoundsHalfUp() {
        assertEquals(3, weekReview(mapOf(d(14) to 4, d(15) to 2, d(16) to 3, d(17) to 3), today).average)
        assertEquals(3, weekReview(mapOf(d(14) to 3, d(15) to 2, d(16) to 2, d(17) to 3), today).average)
    }

    @Test fun entriesOutsideWeekIgnored() {
        val r = weekReview(mapOf(d(10) to 1, d(15) to 5, d(16) to 5, d(17) to 5), today)
        assertEquals(5, r.average)
        assertEquals(3, r.values.count { it != null })
    }
}
