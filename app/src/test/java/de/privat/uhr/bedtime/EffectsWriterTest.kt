package de.privat.uhr.bedtime

import de.privat.uhr.core.bedtime.DisplayEffects
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectsWriterTest {
    private class FakeStore(var value: DisplayEffects? = null) : WrittenEffectsStore {
        override suspend fun get() = value
        override suspend fun set(effects: DisplayEffects?) { value = effects }
    }

    private val gray = DisplayEffects(grayscale = true)
    private val store = FakeStore()
    private val writer = EffectsWriter(store)
    private var writes = 0

    @Test fun nothingPersistedWrites() = runTest {
        assertTrue(writer.apply(gray) { writes++ })
        assertEquals(1, writes)
        assertEquals(gray, store.value)
    }

    @Test fun persistedEqualDoesNotWrite() = runTest {
        store.value = gray
        assertTrue(writer.apply(gray) { writes++ })
        assertEquals(0, writes)
    }

    @Test fun persistedDifferentWrites() = runTest {
        store.value = DisplayEffects()
        writer.apply(gray) { writes++ }
        assertEquals(1, writes)
        assertEquals(gray, store.value)
    }

    @Test fun failedWriteKeepsPersistedValueSoTheNextActivationRetries() = runTest {
        assertFalse(writer.apply(gray) { throw IllegalStateException("system said no") })
        assertNull(store.value)
        writer.apply(gray) { writes++ }
        assertEquals(1, writes)
        assertEquals(gray, store.value)
    }

    @Test fun encodingRoundTrips() {
        for (bits in 0 until 16) {
            val e = DisplayEffects(bits and 1 != 0, bits and 2 != 0, bits and 4 != 0, bits and 8 != 0)
            assertEquals(e, decodeEffects(encodeEffects(e)))
        }
        assertNull(decodeEffects("garbage"))
    }
}
