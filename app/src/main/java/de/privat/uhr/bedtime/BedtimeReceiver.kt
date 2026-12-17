package de.privat.uhr.bedtime

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import de.privat.uhr.common.Graph
import de.privat.uhr.common.launchAsync
import de.privat.uhr.core.bedtime.shouldShowReminder
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.ZoneId

/** Bedtime events from the AlarmManager, reminder actions, and the system's report on our zen rule. */
class BedtimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REMINDER_1, ACTION_REMINDER_2 -> launchSafely {
                val stage = if (intent.action == ACTION_REMINDER_1) 1 else 2
                try {
                    showReminder(context, stage, intent.getLongExtra(EXTRA_PLANNED_AT, 0L))
                } finally {
                    // The next events must be planned even when the reminder could not be shown.
                    Graph.bedtimeEngine.sync()
                }
            }
            ACTION_START, ACTION_END -> launchSafely {
                // At bed time and at wake the reminder is stale; its buttons must not act on another night.
                BedtimeNotifications.cancel(context)
                Graph.bedtimeEngine.sync()
            }
            ACTION_START_NOW -> launchSafely {
                BedtimeNotifications.cancel(context)
                Graph.bedtimeEngine.startNow()
            }
            ACTION_SKIP_TONIGHT -> launchSafely {
                BedtimeNotifications.cancel(context)
                Graph.bedtimeEngine.skipTonight()
            }
            NotificationManager.ACTION_AUTOMATIC_ZEN_RULE_STATUS_CHANGED -> onRuleStatus(intent)
        }
    }

    /** Android 15+ tells the owner when the user switched its mode off by hand. */
    private fun onRuleStatus(intent: Intent) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        val status = intent.getIntExtra(
            NotificationManager.EXTRA_AUTOMATIC_ZEN_RULE_STATUS,
            NotificationManager.AUTOMATIC_RULE_STATUS_UNKNOWN,
        )
        if (status != NotificationManager.AUTOMATIC_RULE_STATUS_DEACTIVATED) return
        val ruleId = intent.getStringExtra(NotificationManager.EXTRA_AUTOMATIC_ZEN_RULE_ID)
        launchSafely {
            // onEndedByUser ignores a deactivation outside a running night (e.g. our own switch-off at wake).
            if (ruleId != null && ruleId == Graph.bedtime.zenRuleId()) Graph.bedtimeEngine.onEndedByUser()
        }
    }

    /** Like launchAsync, but an error is logged instead of crashing the process (sync itself never throws). */
    private fun launchSafely(block: suspend () -> Unit) = launchAsync {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "bedtime action failed", e)
        }
    }

    /**
     * Shows the reminder unless it fired more than 5 min late. The bed time is the planned reminder time plus the
     * stage's lead from the config (a config change reschedules the events, so the two agree).
     */
    private suspend fun showReminder(context: Context, stage: Int, plannedAt: Long) {
        if (!shouldShowReminder(plannedAt, System.currentTimeMillis())) return
        val config = Graph.bedtime.load()
        val lead = (if (stage == 1) config.reminder1Minutes else config.reminder2Minutes) ?: return
        val bedAt = Instant.ofEpochMilli(plannedAt).plusSeconds(lead * 60L).atZone(ZoneId.systemDefault())
        BedtimeNotifications.showReminder(context, stage, bedAt)
    }

    companion object {
        const val ACTION_REMINDER_1 = "de.privat.uhr.action.BEDTIME_REMINDER_1"
        const val ACTION_REMINDER_2 = "de.privat.uhr.action.BEDTIME_REMINDER_2"
        const val ACTION_START = "de.privat.uhr.action.BEDTIME_START"
        const val ACTION_END = "de.privat.uhr.action.BEDTIME_END"
        const val ACTION_START_NOW = "de.privat.uhr.action.BEDTIME_START_NOW"
        const val ACTION_SKIP_TONIGHT = "de.privat.uhr.action.BEDTIME_SKIP_TONIGHT"
        /** Epoch millis the event was planned for. */
        const val EXTRA_PLANNED_AT = "planned_at"
        private const val TAG = "BedtimeReceiver"
    }
}
