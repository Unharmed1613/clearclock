package de.privat.uhr.alarm.schedule

import android.content.Context
import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.alarm.data.AlarmRepository
import de.privat.uhr.alarm.ring.AlarmNotifications
import de.privat.uhr.common.Graph
import de.privat.uhr.core.alarm.MissedDecision
import de.privat.uhr.core.alarm.decideMissed
import java.time.Instant

/**
 * Nach Neustart oder Uhrzeit-/Zeitzonenwechsel: alle aktiven Wecker neu planen.
 * Wecker, deren geplanter Zeitpunkt verstrichen ist, gelten als verpasst (Spec: ≤ 30 Min. nachklingeln).
 *
 * [whileAppOpens]: an alarm that goes off at this very moment is left alone. Its ringing has started or is about to,
 * and scheduling it again would stop it or ring twice.
 */
class RescheduleAll(
    private val repo: AlarmRepository,
    private val onRingNow: suspend (Long) -> Unit,
    private val onMissed: (AlarmEntity) -> Unit,
    private val whileAppOpens: Boolean = false,
) {
    suspend operator fun invoke() {
        val now = repo.now()
        val nowMs = now.toInstant().toEpochMilli()
        for (a in repo.getAll().filter { it.enabled }) {
            val last = a.lastScheduledAt
            if (whileAppOpens && last != null && last - nowMs in -GOING_OFF_MS..AlarmRepository.ABOUT_TO_GO_OFF_MS) continue
            // Also a late ring that an earlier run has just asked for: looking for the next time would drop it.
            if (last != null && last - nowMs in 1..AlarmRepository.ABOUT_TO_GO_OFF_MS) {
                repo.keepDue(a)
                continue
            }
            val due = repo.dueAt(a, now)
            if (due != null && due <= nowMs) {
                val scheduled = Instant.ofEpochMilli(due).atZone(now.zone)
                when (decideMissed(scheduled, now)) {
                    MissedDecision.RingNow -> onRingNow(a.id)
                    MissedDecision.NotifyMissed -> {
                        onMissed(a)
                        repo.onRang(a.id)
                    }
                }
            } else {
                repo.apply(a)
            }
        }
    }

    private companion object {
        const val GOING_OFF_MS = 60_000L
    }
}

/** Runs [RescheduleAll] with the real alarms and notifications, then syncs bedtime. */
suspend fun rescheduleAlarms(context: Context, whileAppOpens: Boolean = false) {
    // The bedtime wake-up time comes from the bedtime config, so load it before anything is scheduled.
    Graph.bedtime.load()
    RescheduleAll(
        Graph.alarms,
        // Kein Foreground-Service direkt aus BOOT_COMPLETED (Android 15) → in 2 s über AlarmManager klingeln.
        onRingNow = { id -> Graph.alarms.ringLate(id) },
        onMissed = { a -> AlarmNotifications.showMissed(context, a) },
        whileAppOpens = whileAppOpens,
    )()
    // Mode state, bedtime events and the bedtime alarm row; after RescheduleAll so a missed ring is handled first.
    Graph.bedtimeEngine.sync()
    Graph.daysOff.prune()
}
