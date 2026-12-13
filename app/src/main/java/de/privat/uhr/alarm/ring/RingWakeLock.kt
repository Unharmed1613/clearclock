package de.privat.uhr.alarm.ring

import android.content.Context
import android.os.PowerManager

/** Hält die CPU vom AlarmManager-Auslöser bis zum Start des Klingelns wach (Muster aus AOSP DeskClock). */
object RingWakeLock {
    private const val TIMEOUT_MS = 30_000L
    private var lock: PowerManager.WakeLock? = null

    @Synchronized
    fun acquire(context: Context) {
        val l = lock ?: context.applicationContext.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "uhr:ring")
            .apply { setReferenceCounted(false) }
            .also { lock = it }
        l.acquire(TIMEOUT_MS)
    }

    @Synchronized
    fun release() {
        lock?.takeIf { it.isHeld }?.release()
    }
}
