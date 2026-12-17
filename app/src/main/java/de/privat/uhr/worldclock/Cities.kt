package de.privat.uhr.worldclock

import android.icu.text.Collator
import android.icu.text.TimeZoneNames
import android.icu.util.TimeZone
import android.icu.util.ULocale
import android.os.Build
import java.time.ZoneId
import java.util.Locale

/** A place the world clock can show: one time zone, named after its main city in the user's language. */
data class City(val zoneId: String, val name: String, val country: String, val searchText: String)

/**
 * City and country names come from the time zone data Android already has, translated into every language, so the
 * app needs no list of its own and no internet access. One city per time zone, as in the system's date settings.
 */
object Cities {
    private const val UNKNOWN_REGION = "001"

    fun all(locale: Locale = Locale.getDefault()): List<City> {
        val names = TimeZoneNames.getInstance(ULocale.forLocale(locale))
        val english = TimeZoneNames.getInstance(ULocale.ENGLISH)
        val collator = Collator.getInstance(ULocale.forLocale(locale))
        return zoneIds()
            .filter { isUsable(it) }
            .map { id ->
                val name = cityName(names, id)
                val country = countryName(id, locale)
                val englishName = cityName(english, id)
                val englishCountry = countryName(id, Locale.ENGLISH)
                City(id, name, country, listOf(name, country, englishName, englishCountry).joinToString(" "))
            }
            .sortedWith { a, b -> collator.compare(a.name, b.name).takeIf { it != 0 } ?: collator.compare(a.country, b.country) }
    }

    fun of(zoneId: String, locale: Locale = Locale.getDefault()): City {
        val name = cityName(TimeZoneNames.getInstance(ULocale.forLocale(locale)), zoneId)
        return City(zoneId, name, countryName(zoneId, locale), name)
    }

    /** One canonical time zone per place. Android 8 and 8.1 lack the filtered list, so it is built from all zones there. */
    private fun zoneIds(): List<String> =
        if (Build.VERSION.SDK_INT >= 28) TimeZone.getAvailableIDs(TimeZone.SystemTimeZoneType.CANONICAL_LOCATION, null, null).toList()
        else canonicalLocationsFromAll()

    /**
     * Same result as CANONICAL_LOCATION: canonical IDs only (no aliases such as Europe/Kiev next to Europe/Kyiv) that
     * belong to a country (region 001 is Etc/GMT+1 and the like, without a place).
     */
    internal fun canonicalLocationsFromAll(): List<String> =
        TimeZone.getAvailableIDs().filter { id ->
            TimeZone.getCanonicalID(id) == id &&
                runCatching { TimeZone.getRegion(id) }.getOrNull().let { it != null && it != UNKNOWN_REGION }
        }

    /** java.time has to know the zone too, or its time cannot be shown. */
    fun isUsable(zoneId: String): Boolean = runCatching { ZoneId.of(zoneId) }.isSuccess

    private fun cityName(names: TimeZoneNames, id: String): String =
        names.getExemplarLocationName(id) ?: id.substringAfterLast('/').replace('_', ' ')

    private fun countryName(id: String, locale: Locale): String {
        val region = runCatching { TimeZone.getRegion(id) }.getOrNull()
        if (region == null || region == UNKNOWN_REGION) return ""
        return Locale.Builder().setRegion(region).build().getDisplayCountry(locale)
    }
}
