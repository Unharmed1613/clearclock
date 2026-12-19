package de.privat.uhr.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LicensesTest {
    private fun text(name: String) = File("src/main/res/raw/$name.txt").readText()

    @Test fun `every license text belongs to a library`() =
        assertEquals(LibraryLicense.entries.toSet(), LIBRARIES.map { it.license }.toSet())

    @Test fun `Apache text is complete`() {
        val text = text("license_apache_2_0")
        (1..9).forEach { assertTrue("section $it", Regex("(^|\\n)$it\\. ").containsMatchIn(text)) }
        assertTrue(text.contains("END OF TERMS AND CONDITIONS"))
    }

    @Test fun `Protocol Buffers text keeps copyright, conditions and disclaimer`() {
        val text = text("license_protobuf")
        assertTrue(text.startsWith("Copyright 2008 Google Inc."))
        assertEquals(3, text.lines().count { it.startsWith("* ") })
        assertTrue(text.contains("EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE"))
    }
}
