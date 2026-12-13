package de.privat.uhr.common

import android.content.Context
import de.privat.uhr.R
import java.time.Duration

/** „8 Std. 12 Min.“ – Minuten aufgerundet, damit „in 0 Min.“ nie vorkommt. */
fun formatDurationShort(context: Context, d: Duration): String {
    val totalMin = (d.seconds + 59) / 60
    if (totalMin < 1) return context.getString(R.string.less_than_minute)
    val days = totalMin / (24 * 60)
    val hours = totalMin / 60 % 24
    val minutes = totalMin % 60
    return buildList {
        if (days > 0) add(context.getString(R.string.dur_days, days))
        if (hours > 0) add(context.getString(R.string.dur_hours, hours))
        if (minutes > 0 && days == 0L) add(context.getString(R.string.dur_minutes, minutes))
    }.joinToString(" ")
}
