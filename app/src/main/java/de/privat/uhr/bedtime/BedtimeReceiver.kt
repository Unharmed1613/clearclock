package de.privat.uhr.bedtime

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import de.privat.uhr.common.Graph
import de.privat.uhr.common.launchAsync
import kotlinx.coroutines.CancellationException

/** Bedtime events from the AlarmManager, reminder actions, and the system's report on our zen rule. */
class BedtimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REMINDER_1, ACTION_REMINDER_2 -> launchSafely {
                val stage = if (intent.action == ACTION_REMINDER_1) 1 else 2
                showReminder(context, stage, intent.getLongExtra(EXTRA_PLANNED_AT, 0L))
                Graph.bedtimeEngine.sync()
            }
            ACTION_START, ACTION_END -> launchSafely { Graph.bedtimeEngine.sync() }
            ACTION_START_NOW -> launchSafely { Graph.bedtimeEngine.startNow() }
            ACTION_SKIP_TONIGHT -> launchSafely { Graph.bedtimeEngine.skipTonight() }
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

    /** Placeholder: the reminder notification comes with Task 5 (drop it when [plannedAt] is more than 5 min ago). */
    @Suppress("UNUSED_PARAMETER")
    private fun showReminder(context: Context, stage: Int, plannedAt: Long) {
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
