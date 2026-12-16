package de.privat.uhr.core.format

import java.util.Locale

/** Stoppuhr: "MM:SS.hh", ab 1 h "H:MM:SS.hh". */
fun formatStopwatch(ms: Long, locale: Locale = Locale.getDefault()): String {
    val v = ms.coerceAtLeast(0)
    val h = v / 3_600_000
    val m = v / 60_000 % 60
    val s = v / 1000 % 60
    val cs = v / 10 % 100
    val text = if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d.%02d", h, m, s, cs)
    else String.format(Locale.ROOT, "%02d:%02d.%02d", m, s, cs)
    return text.withLocalDigits(locale)
}

/** Countdown: "M:SS", ab 1 h "H:MM:SS"; Restsekunden aufgerundet, Überlauf mit "−". */
fun formatCountdown(ms: Long, locale: Locale = Locale.getDefault()): String {
    val negative = ms < 0
    val totalSec = if (negative) -ms / 1000 else (ms + 999) / 1000
    val h = totalSec / 3600
    val m = totalSec / 60 % 60
    val s = totalSec % 60
    val body = if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.ROOT, "%d:%02d", m, s)
    return (if (negative) "−$body" else body).withLocalDigits(locale)
}
