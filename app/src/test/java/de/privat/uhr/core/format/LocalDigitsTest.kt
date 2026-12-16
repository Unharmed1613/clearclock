package de.privat.uhr.core.format

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class LocalDigitsTest {
    private val egypt = Locale.forLanguageTag("ar-EG")

    @Test fun latinDigitsStay() = assertEquals("06:30", "06:30".withLocalDigits(Locale.GERMANY))
    @Test fun arabicDigits() = assertEquals("٠٦:٣٠", "06:30".withLocalDigits(egypt))
    @Test fun onlyDigitsChange() = assertEquals("+١:٠٠ a", "+1:00 a".withLocalDigits(egypt))
    @Test fun stopwatch() = assertEquals("٠٠:٠٣.١٧", formatStopwatch(3_170, egypt))
    @Test fun countdown() = assertEquals("٢٩:٥٩", formatCountdown(1_799_000, egypt))
    @Test fun digitsMoveCloserInLatinScript() = assertEquals(true, tightDigits(Locale.GERMANY))
    @Test fun digitsKeepTheirSpacingInArabic() = assertEquals(false, tightDigits(egypt))
    @Test fun latinDigitsNextToArabicLettersToo() = assertEquals(false, tightDigits(Locale.forLanguageTag("ar-AE")))
    @Test fun dayPeriodFirstInChinese() = assertEquals("ah:mm", clock12hPattern(Locale.TRADITIONAL_CHINESE))
    @Test fun dayPeriodLastElsewhere() = assertEquals("h:mm a", clock12hPattern(Locale.US))
}
