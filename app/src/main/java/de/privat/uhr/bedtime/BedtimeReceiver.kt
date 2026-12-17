package de.privat.uhr.bedtime

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import de.privat.uhr.bedtime.sunrise.SunriseNotifications
import de.privat.uhr.common.Graph
import de.privat.uhr.common.launchAsync
import de.privat.uhr.core.bedtime.reminderStaleAtStart
import de.privat.uhr.core.bedtime.shouldShowReminder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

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
            ACTION_START -> launchSafely {
                val stage = intent.getIntExtra(EXTRA_REMINDER_STAGE, 0)
                try {
                    if (stage == 1 || stage == 2) {
                        // The reminder due at this very instant comes first, before the mode can hold it back; it replaces
                        // an earlier one. The mode follows a moment later (well inside goAsync's time limit).
                        if (showReminder(context, stage, intent.getLongExtra(EXTRA_PLANNED_AT, 0L))) {
                            delay(REMINDER_BEFORE_MODE_MILLIS)
                        } else {
                            BedtimeNotifications.cancel(context)
                        }
                    } else if (Graph.bedtime.load().reminderStaleAtStart(ZonedDateTime.now())) {
                        // A mode starting at bed time makes an earlier reminder stale; its buttons must not act on
                        // another night. A mode starting earlier leaves it until bed time (its own timeout).
                        BedtimeNotifications.cancel(context)
                    }
                } finally {
                    Graph.bedtimeEngine.sync()
                }
            }
            ACTION_END -> launchSafely {
                // At wake the reminder is stale; its buttons must not act on another night.
                BedtimeNotifications.cancel(context)
                Graph.bedtimeEngine.sync()
            }
            ACTION_SUNRISE -> launchSafely {
                // Marks the morning as handled and ends the display effects, also when the light is skipped below.
                val wake = Graph.bedtimeEngine.beginSunrise() ?: return@launchSafely
                if (SunriseNotifications.phoneInUse(context)) return@launchSafely
                SunriseNotifications.show(context, System.currentTimeMillis(), wake.toInstant().toEpochMilli())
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
     * stage's lead from the config (a config change reschedules the events, so the two agree). True if posted.
     */
    private suspend fun showReminder(context: Context, stage: Int, plannedAt: Long): Boolean {
        if (!shouldShowReminder(plannedAt, System.currentTimeMillis())) return false
        val config = Graph.bedtime.load()
        val lead = (if (stage == 1) config.reminder1Minutes else config.reminder2Minutes) ?: return false
        val bedAt = Instant.ofEpochMilli(plannedAt).plusSeconds(lead * 60L).atZone(ZoneId.systemDefault())
        return BedtimeNotifications.showReminder(context, stage, bedAt)
    }

    companion object {
        const val ACTION_REMINDER_1 = "de.privat.uhr.action.BEDTIME_REMINDER_1"
        const val ACTION_REMINDER_2 = "de.privat.uhr.action.BEDTIME_REMINDER_2"
        const val ACTION_START = "de.privat.uhr.action.BEDTIME_START"
        const val ACTION_END = "de.privat.uhr.action.BEDTIME_END"
        const val ACTION_SUNRISE = "de.privat.uhr.action.BEDTIME_SUNRISE"
        const val ACTION_START_NOW = "de.privat.uhr.action.BEDTIME_START_NOW"
        const val ACTION_SKIP_TONIGHT = "de.privat.uhr.action.BEDTIME_SKIP_TONIGHT"
        /** Epoch millis the event was planned for. */
        const val EXTRA_PLANNED_AT = "planned_at"
        /** On a start: the reminder stage (1 or 2) due at the same instant, shown before the mode comes on. */
        const val EXTRA_REMINDER_STAGE = "reminder_stage"
        private const val REMINDER_BEFORE_MODE_MILLIS = 2_000L
        private const val TAG = "BedtimeReceiver"
    }
}
