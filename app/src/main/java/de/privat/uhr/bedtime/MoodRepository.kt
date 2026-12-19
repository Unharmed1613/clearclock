package de.privat.uhr.bedtime

import de.privat.uhr.bedtime.data.MoodDao
import de.privat.uhr.bedtime.data.MoodEntity
import de.privat.uhr.core.bedtime.WeekReview
import de.privat.uhr.core.bedtime.weekReview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import java.time.ZonedDateTime

/** The answers to "How do you feel right now?": one per morning, kept for seven days, never leaving the phone. */
class MoodRepository(private val dao: MoodDao, private val clock: () -> ZonedDateTime) {

    /** Stores [value] (1-5) for [day], the morning of the question; a second answer for it replaces the first. */
    suspend fun answer(value: Int, day: LocalDate = clock().toLocalDate()) {
        val now = clock()
        dao.upsert(MoodEntity(day.toEpochDay(), value.coerceIn(1, 5), now.toInstant().toEpochMilli()))
        prune()
    }

    /** The last seven mornings, ending today; moves on by itself after midnight while collected. */
    fun week(): Flow<WeekReview> {
        val today = flow {
            while (true) {
                emit(clock().toLocalDate())
                delay(DAY_CHECK_MILLIS)
            }
        }.distinctUntilChanged()
        return combine(dao.observeFrom(firstDay(clock().toLocalDate())), today) { rows, day ->
            weekReview(rows.associate { LocalDate.ofEpochDay(it.epochDay) to it.value }, day)
        }
    }

    /** Deletes everything older than the seven mornings the review shows. */
    suspend fun prune() = dao.deleteBefore(firstDay(clock().toLocalDate()))

    suspend fun deleteAll() = dao.deleteAll()

    private fun firstDay(today: LocalDate) = today.minusDays(6).toEpochDay()

    private companion object {
        /** How often the review looks whether the day has changed. */
        const val DAY_CHECK_MILLIS = 60_000L
    }
}
