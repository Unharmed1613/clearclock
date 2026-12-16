package de.privat.uhr.core.format

import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Replaces 0-9 with the digits of the [locale] (e.g. ٠-٩ for Arabic in Egypt). Numbers inside string resources
 * already come out that way, so times built in code have to follow or one screen mixes two kinds of digits.
 */
fun String.withLocalDigits(locale: Locale = Locale.getDefault()): String {
    val zero = DecimalFormatSymbols.getInstance(locale).zeroDigit
    if (zero == '0') return this
    return map { if (it in '0'..'9') zero + (it - '0') else it }.joinToString("")
}

/**
 * Whether large digits may move closer together. In Arabic a negative letter spacing makes a time wrap although it
 * fits: in the middle of ٠٦:٣٠, and before the day period in 6:30 ص, where the digits are 0-9 but the letter is Arabic.
 */
fun tightDigits(locale: Locale = Locale.getDefault()): Boolean =
    locale.language != "ar" && DecimalFormatSymbols.getInstance(locale).zeroDigit == '0'

/** Pattern for 12-hour times. Chinese puts the time of day first: 上午6:30. */
fun clock12hPattern(locale: Locale): String = if (locale.language == "zh") "ah:mm" else "h:mm a"
