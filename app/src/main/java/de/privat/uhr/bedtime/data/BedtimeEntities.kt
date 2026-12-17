package de.privat.uhr.bedtime.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import de.privat.uhr.core.bedtime.BedtimeConfig
import de.privat.uhr.core.bedtime.DisplayEffects
import de.privat.uhr.core.bedtime.NightSetting
import de.privat.uhr.core.bedtime.NightTimes
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Single row (id = 1). Times are minutes of the day (0-1439). */
@Entity(tableName = "bedtime_settings")
data class BedtimeSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val enabled: Boolean,
    val bedMinute: Int,
    val wakeMinute: Int,
    val reminder1: Int?,
    val reminder2: Int?,
    val dnd: Boolean,
    val grayscale: Boolean,
    val dimWallpaper: Boolean,
    val darkTheme: Boolean,
    val aodOff: Boolean,
    val pauseUntilEpochDay: Long?,
    val skippedEpochDay: Long?,
    val startedEarlyAtMillis: Long?,
    val endedByHandEpochDay: Long?,
    val zenRuleId: String?,
    val filterSetByUs: Boolean,
    /** Minutes the mode starts before bed time; added in database version 4. */
    @ColumnInfo(defaultValue = "0") val modeLeadMinutes: Int = 0,
)

/** One row per weekday of the evening; [dayOfWeek] = [DayOfWeek.getValue] (1 = Monday). */
@Entity(tableName = "bedtime_nights")
data class BedtimeNightEntity(
    @PrimaryKey val dayOfWeek: Int,
    val bedOn: Boolean,
    val alarmOn: Boolean,
    val ownBedMinute: Int?,
    val ownWakeMinute: Int?,
)

private fun LocalTime.minuteOfDay(): Int = hour * 60 + minute
/** A corrupt stored minute is clamped instead of throwing, so loading the config (and ringing) never fails on it. */
private fun minuteToTime(minute: Int): LocalTime = minute.coerceIn(0, 1439).let { LocalTime.of(it / 60, it % 60) }

fun toConfig(s: BedtimeSettingsEntity?, nights: List<BedtimeNightEntity>, zone: ZoneId): BedtimeConfig {
    if (s == null) return BedtimeConfig()
    val byDay = nights.associateBy { it.dayOfWeek }
    return BedtimeConfig(
        enabled = s.enabled,
        default = NightTimes(minuteToTime(s.bedMinute), minuteToTime(s.wakeMinute)),
        nights = DayOfWeek.entries.associateWith { day ->
            val n = byDay[day.value] ?: return@associateWith NightSetting()
            val bed = n.ownBedMinute
            val wake = n.ownWakeMinute
            NightSetting(
                bedOn = n.bedOn,
                alarmOn = n.alarmOn,
                own = if (bed != null && wake != null) NightTimes(minuteToTime(bed), minuteToTime(wake)) else null,
            )
        },
        reminder1Minutes = s.reminder1,
        reminder2Minutes = s.reminder2,
        dnd = s.dnd,
        effects = DisplayEffects(s.grayscale, s.dimWallpaper, s.darkTheme, s.aodOff),
        pauseUntil = s.pauseUntilEpochDay?.let(LocalDate::ofEpochDay),
        skipped = s.skippedEpochDay?.let(LocalDate::ofEpochDay),
        startedEarlyAt = s.startedEarlyAtMillis?.let { ZonedDateTime.ofInstant(Instant.ofEpochMilli(it), zone) },
        endedByHand = s.endedByHandEpochDay?.let(LocalDate::ofEpochDay),
        modeLeadMinutes = s.modeLeadMinutes,
    )
}

fun BedtimeConfig.toEntities(
    zenRuleId: String?,
    filterSetByUs: Boolean,
): Pair<BedtimeSettingsEntity, List<BedtimeNightEntity>> {
    val settings = BedtimeSettingsEntity(
        enabled = enabled,
        bedMinute = default.bed.minuteOfDay(),
        wakeMinute = default.wake.minuteOfDay(),
        reminder1 = reminder1Minutes,
        reminder2 = reminder2Minutes,
        dnd = dnd,
        grayscale = effects.grayscale,
        dimWallpaper = effects.dimWallpaper,
        darkTheme = effects.darkTheme,
        aodOff = effects.aodOff,
        pauseUntilEpochDay = pauseUntil?.toEpochDay(),
        skippedEpochDay = skipped?.toEpochDay(),
        startedEarlyAtMillis = startedEarlyAt?.toInstant()?.toEpochMilli(),
        endedByHandEpochDay = endedByHand?.toEpochDay(),
        zenRuleId = zenRuleId,
        filterSetByUs = filterSetByUs,
        modeLeadMinutes = modeLeadMinutes,
    )
    val rows = DayOfWeek.entries.map { day ->
        val n = nights[day] ?: NightSetting()
        BedtimeNightEntity(day.value, n.bedOn, n.alarmOn, n.own?.bed?.minuteOfDay(), n.own?.wake?.minuteOfDay())
    }
    return settings to rows
}
