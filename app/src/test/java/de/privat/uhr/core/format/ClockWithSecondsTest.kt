package de.privat.uhr.core.format

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime
import java.util.Locale

class ClockWithSecondsTest {
    private val afternoon = LocalTime.of(14, 6, 5)

    @Test fun secondsFollowTheMinutes() =
        assertEquals(ClockWithSeconds("14:06", ":05", ""), clockWithSeconds(afternoon, "HH:mm", Locale.GERMANY))

    @Test fun secondsComeBeforeATrailingDayPeriod() =
        assertEquals(ClockWithSeconds("2:06", ":05", " PM"), clockWithSeconds(afternoon, "h:mm a", Locale.US))

    @Test fun secondsComeLastAfterALeadingDayPeriod() =
        assertEquals(ClockWithSeconds("下午2:06", ":05", ""), clockWithSeconds(afternoon, "ah:mm", Locale.SIMPLIFIED_CHINESE))

    @Test fun secondsUseLocalDigits() =
        assertEquals(ClockWithSeconds("١٤:٠٦", ":٠٥", ""), clockWithSeconds(afternoon, "HH:mm", Locale.forLanguageTag("ar-EG")))
}
