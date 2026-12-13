package de.privat.uhr.alarm.schedule

import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.alarm.data.AlarmRepository
import de.privat.uhr.core.alarm.MissedDecision
import de.privat.uhr.core.alarm.decideMissed
import java.time.Instant

/**
 * Nach Neustart oder Uhrzeit-/Zeitzonenwechsel: alle aktiven Wecker neu planen.
 * Wecker, deren geplanter Zeitpunkt verstrichen ist, gelten als verpasst (Spec: ≤ 30 Min. nachklingeln).
 */
class RescheduleAll(
    private val repo: AlarmRepository,
    private val onRingNow: (Long) -> Unit,
    private val onMissed: (AlarmEntity) -> Unit,
) {
    suspend operator fun invoke() {
        val now = repo.now()
        val nowMs = now.toInstant().toEpochMilli()
        for (a in repo.getAll().filter { it.enabled }) {
            val last = a.lastScheduledAt
            if (last != null && last <= nowMs) {
                val scheduled = Instant.ofEpochMilli(last).atZone(now.zone)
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
}
