package de.privat.uhr.core.worldclock

import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Minutes the clock in [zone] is ahead of the one at [home] at the moment [at]; negative means behind. */
fun offsetMinutes(at: Instant, home: ZoneId, zone: ZoneId): Int =
    (zone.rules.getOffset(at).totalSeconds - home.rules.getOffset(at).totalSeconds) / 60

/** Calendar day in [zone] compared to [home] at [at]: -1 yesterday, 0 today, 1 tomorrow. */
fun dayShift(at: Instant, home: ZoneId, zone: ZoneId): Int =
    ChronoUnit.DAYS.between(at.atZone(home).toLocalDate(), at.atZone(zone).toLocalDate()).toInt()

/** The chosen cities are kept as one preference: zone ids in the user's order, separated by commas. */
fun encodeZones(zones: List<String>): String = zones.joinToString(",")

fun decodeZones(stored: String?): List<String> =
    stored.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

/** Every word of [query] has to occur in one of the [fields]. Case and accents do not count, so "sao" finds São Paulo. */
fun matchesSearch(query: String, vararg fields: String): Boolean {
    val words = fold(query).split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return true
    val haystack = fields.joinToString(" ") { fold(it) }
    return words.all { it in haystack }
}

/** For sorting hits: 0 the city name starts with [query], 1 contains it, 2 only the country or English name matched. */
fun searchRank(query: String, name: String): Int {
    val q = fold(query)
    val n = fold(name)
    return when {
        n.startsWith(q) -> 0
        q in n -> 1
        else -> 2
    }
}

private val marks =Regex("\\p{Mn}+")

private fun fold(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(marks, "").lowercase(Locale.ROOT).trim()
