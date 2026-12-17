package de.privat.uhr.bedtime

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.ZonedDateTime

/** The four bedtime events; one pending system alarm per kind, keyed by [requestCode]. */
enum class BedtimeEvent(val requestCode: Int, val action: String) {
    REMINDER_1(3001, BedtimeReceiver.ACTION_REMINDER_1),
    REMINDER_2(3002, BedtimeReceiver.ACTION_REMINDER_2),
    START(3003, BedtimeReceiver.ACTION_START),
    END(3004, BedtimeReceiver.ACTION_END),
}

interface BedtimeEventScheduler {
    /** Sets the pending [event] to [at], replacing the earlier one; null cancels it. */
    fun set(event: BedtimeEvent, at: ZonedDateTime?)
}

/**
 * Exact, Doze-proof events without the alarm icon in the status bar. The wake-up alarm itself is not one of
 * them: it stays with AndroidAlarmScheduler (setAlarmClock).
 */
class AndroidBedtimeEventScheduler(private val context: Context) : BedtimeEventScheduler {
    private val am = context.getSystemService(AlarmManager::class.java)

    override fun set(event: BedtimeEvent, at: ZonedDateTime?) {
        if (at == null) {
            pending(event, null, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it); it.cancel() }
            return
        }
        val millis = at.toInstant().toEpochMilli()
        val pi = pending(event, millis, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        // USE_EXACT_ALARM (API 33+) cannot be revoked; SCHEDULE_EXACT_ALARM on API 31-32 can. Then fall back to an
        // inexact alarm rather than crash: a late reminder is dropped and a late start/end is fixed by the next sync.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        }
    }

    private fun pending(event: BedtimeEvent, plannedAt: Long?, flag: Int): PendingIntent? {
        val intent = Intent(context, BedtimeReceiver::class.java).setAction(event.action)
        if (plannedAt != null) intent.putExtra(BedtimeReceiver.EXTRA_PLANNED_AT, plannedAt)
        return PendingIntent.getBroadcast(context, event.requestCode, intent, PendingIntent.FLAG_IMMUTABLE or flag)
    }
}
