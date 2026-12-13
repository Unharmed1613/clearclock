package de.privat.uhr.timer

import android.content.Context
import de.privat.uhr.R

/** „30 Min.“, „1 Std. 30 Min.“, „45 Sek.“ – für die Timer-Überschrift. */
fun timerLabel(context: Context, ms: Long): String {
    val s = ms / 1000
    val h = s / 3600
    val m = s / 60 % 60
    val sec = s % 60
    return buildList {
        if (h > 0) add(context.getString(R.string.dur_hours, h))
        if (m > 0) add(context.getString(R.string.dur_minutes, m))
        if (sec > 0) add(context.getString(R.string.dur_seconds, sec))
    }.joinToString(" ").ifEmpty { context.getString(R.string.dur_seconds, 0L) }
}

/** Anzeigename eines Timers: eigener Name oder „Timer: 10 Min.“ */
fun timerTitle(context: Context, t: de.privat.uhr.timer.data.TimerEntity): String =
    t.label.ifBlank { context.getString(R.string.timer_with_label, timerLabel(context, t.durationMillis)) }
