package de.privat.uhr.bedtime

import de.privat.uhr.bedtime.data.MoodDao
import de.privat.uhr.bedtime.data.MoodEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class FakeMoodDao : MoodDao {
    val rows = MutableStateFlow<Map<Long, MoodEntity>>(emptyMap())
    override suspend fun upsert(e: MoodEntity) { rows.value = rows.value + (e.epochDay to e) }
    override fun observeFrom(fromDay: Long): Flow<List<MoodEntity>> =
        rows.map { m -> m.values.filter { it.epochDay >= fromDay }.sortedBy { it.epochDay } }
    override suspend fun deleteBefore(beforeDay: Long) { rows.value = rows.value.filterKeys { it >= beforeDay } }
    override suspend fun deleteAll() { rows.value = emptyMap() }
}

class MoodRepositoryTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private var now = ZonedDateTime.of(2026, 12, 17, 7, 5, 0, 0, zone)
    private val dao = FakeMoodDao()
    private val repo = MoodRepository(dao) { now }
    private fun day(d: Int) = LocalDate.of(2026, 12, d).toEpochDay()

    @Test fun secondAnswerSameDayReplaces() = runTest {
        repo.answer(2)
        now = now.plusMinutes(3)
        repo.answer(5)
        assertEquals(1, dao.rows.value.size)
        assertEquals(5, dao.rows.value[day(17)]!!.value)
    }

    @Test fun pruneDropsOlderThanSevenDays() = runTest {
        dao.upsert(MoodEntity(day(10), 3, 0))
        dao.upsert(MoodEntity(day(11), 3, 0))
        repo.prune()
        assertEquals(setOf(day(11)), dao.rows.value.keys)
    }

    @Test fun answerPrunes() = runTest {
        dao.upsert(MoodEntity(day(1), 3, 0))
        repo.answer(4)
        assertEquals(setOf(day(17)), dao.rows.value.keys)
    }

    @Test fun lateAnswerCountsForTheMorningAsked() = runTest {
        now = ZonedDateTime.of(2026, 12, 18, 0, 30, 0, 0, zone)
        repo.answer(4, LocalDate.of(2026, 12, 17))
        assertEquals(setOf(day(17)), dao.rows.value.keys)
    }

    @Test fun valueIsClamped() = runTest {
        repo.answer(9)
        assertEquals(5, dao.rows.value[day(17)]!!.value)
        repo.answer(-1)
        assertEquals(1, dao.rows.value[day(17)]!!.value)
    }

    @Test fun weekShowsAnswers() = runTest {
        repo.answer(4)
        val w = repo.week().first()
        assertEquals(4, w.values.last())
    }

    @Test fun weekMovesOnAfterMidnight() = runTest {
        val week = repo.week()
        repo.answer(2)
        now = ZonedDateTime.of(2026, 12, 18, 7, 0, 0, 0, zone)
        repo.answer(5)
        val w = week.first()
        assertEquals(LocalDate.of(2026, 12, 18), w.days.last())
        assertEquals(listOf(2, 5), w.values.takeLast(2))
    }

    @Test fun deleteAllEmpties() = runTest {
        repo.answer(4)
        repo.deleteAll()
        assertEquals(0, dao.rows.value.size)
    }
}
