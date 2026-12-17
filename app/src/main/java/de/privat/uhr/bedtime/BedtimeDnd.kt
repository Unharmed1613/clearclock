package de.privat.uhr.bedtime

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Build
import android.service.notification.Condition
import android.service.notification.ZenDeviceEffects
import android.service.notification.ZenPolicy
import androidx.annotation.RequiresApi
import de.privat.uhr.MainActivity
import de.privat.uhr.R
import de.privat.uhr.core.bedtime.DisplayEffects

/** The app's own Do Not Disturb mode. Callers serialise the calls (BedtimeEngine holds a lock). */
interface BedtimeDnd {
    /** Do Not Disturb access granted in the system settings. */
    fun hasAccess(): Boolean

    /** Idempotent; only talks to the system when something changes. Without access it does nothing. */
    suspend fun setActive(active: Boolean, effects: DisplayEffects)

    /** Mode off and gone (bedtime or its DND switched off). */
    suspend fun remove()

    companion object {
        fun create(context: Context, repo: BedtimeRepository): BedtimeDnd =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ZenRuleDnd(context, repo) else FilterDnd(context, repo)
    }
}

/**
 * Android 10+: an automatic zen rule owned by the app ("Bedtime (clearclock)"). Its policy only allows alarms
 * and leaves everything else unset, so the user's own DND exceptions apply and every alarm still rings.
 *
 * Ended by hand: Android 10-14 snooze the rule until the app sends FALSE, Android 15+ keep a user override until
 * the app agrees. Either way a repeated TRUE is ignored, so we must never send FALSE and then TRUE within one
 * night; BedtimeEngine guarantees that through skipped/endedByHand.
 */
@RequiresApi(Build.VERSION_CODES.Q)
class ZenRuleDnd(private val context: Context, private val repo: BedtimeRepository) : BedtimeDnd {
    private val nm = context.getSystemService(NotificationManager::class.java)
    private val conditionId: Uri =
        Uri.Builder().scheme(Condition.SCHEME).authority(context.packageName).appendPath("bedtime").build()

    /** Last state sent in this process; null = unknown (sent again, which the system treats as a no-op). */
    private var lastSent: Boolean? = null

    override fun hasAccess(): Boolean = nm.isNotificationPolicyAccessGranted

    override suspend fun setActive(active: Boolean, effects: DisplayEffects) {
        if (!hasAccess()) return
        try {
            val id = ensureRule(effects)
            if (lastSent == active) return
            nm.setAutomaticZenRuleState(id, condition(active))
            lastSent = active
        } catch (e: SecurityException) {
            // Access revoked between the check and the call; the system removes our rules then anyway.
            lastSent = null
        }
    }

    override suspend fun remove() {
        val id = repo.zenRuleId() ?: return
        try {
            if (hasAccess()) nm.removeAutomaticZenRule(id)
        } catch (_: SecurityException) {
        }
        repo.setZenRuleId(null)
        lastSent = null
    }

    /** Returns the rule id; (re)creates the rule if it is missing, e.g. deleted by the user or after a restore. */
    private suspend fun ensureRule(effects: DisplayEffects): String {
        val id = repo.zenRuleId()
        val rule = id?.let { nm.getAutomaticZenRule(it) }
        if (id != null && rule != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                val wanted = deviceEffects(effects)
                // Fields the user changed in the Modes screen are kept by the system, whatever we send.
                if (rule.deviceEffects != wanted) nm.updateAutomaticZenRule(id, rule.apply { deviceEffects = wanted })
            }
            return id
        }
        val newId = nm.addAutomaticZenRule(buildRule(effects))
        repo.setZenRuleId(newId)
        lastSent = null
        return newId
    }

    private fun buildRule(effects: DisplayEffects): AutomaticZenRule {
        val name = context.getString(R.string.bedtime_rule_name)
        // The system opens this with the rule id as an extra; MainActivity turns that into the bedtime tab.
        val configuration = ComponentName(context, MainActivity::class.java)
        val policy = ZenPolicy.Builder().allowAlarms(true).build()
        val filter = NotificationManager.INTERRUPTION_FILTER_PRIORITY
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            AutomaticZenRule.Builder(name, conditionId)
                .setType(AutomaticZenRule.TYPE_SCHEDULE_TIME)
                .setConfigurationActivity(configuration)
                .setZenPolicy(policy)
                .setInterruptionFilter(filter)
                .setDeviceEffects(deviceEffects(effects))
                .build()
        } else {
            AutomaticZenRule(name, null, configuration, conditionId, policy, filter, true)
        }
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun deviceEffects(e: DisplayEffects): ZenDeviceEffects = ZenDeviceEffects.Builder()
        .setShouldDisplayGrayscale(e.grayscale)
        .setShouldDimWallpaper(e.dimWallpaper)
        .setShouldUseNightMode(e.darkTheme)
        .setShouldSuppressAmbientDisplay(e.aodOff)
        .build()

    private fun condition(active: Boolean): Condition {
        val summary = context.getString(R.string.bedtime_condition_summary)
        val state = if (active) Condition.STATE_TRUE else Condition.STATE_FALSE
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            Condition(conditionId, summary, state, Condition.SOURCE_SCHEDULE)
        } else {
            Condition(conditionId, summary, state)
        }
    }
}

/**
 * Android 8/9, best effort: switch the global interruption filter. Only from "all" to "priority", and back only
 * if the filter is still the one we set, so a DND the user set (or ended) by hand is never touched.
 */
class FilterDnd(context: Context, private val repo: BedtimeRepository) : BedtimeDnd {
    private val nm = context.getSystemService(NotificationManager::class.java)

    override fun hasAccess(): Boolean = nm.isNotificationPolicyAccessGranted

    override suspend fun setActive(active: Boolean, effects: DisplayEffects) {
        if (!hasAccess()) return
        try {
            if (!active) return switchOff()
            // Already set by us this night: if the user has switched it off since, it stays off until wake.
            if (repo.filterSetByUs()) return
            if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                repo.setFilterSetByUs(true)
            }
        } catch (_: SecurityException) {
        }
    }

    override suspend fun remove() {
        if (!hasAccess()) return
        try {
            switchOff()
        } catch (_: SecurityException) {
        }
    }

    private suspend fun switchOff() {
        if (!repo.filterSetByUs()) return
        if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        }
        repo.setFilterSetByUs(false)
    }
}
