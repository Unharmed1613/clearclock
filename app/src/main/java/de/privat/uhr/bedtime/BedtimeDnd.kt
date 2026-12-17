package de.privat.uhr.bedtime

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Log
import android.service.notification.Condition
import android.service.notification.ZenDeviceEffects
import android.service.notification.ZenPolicy
import androidx.annotation.RequiresApi
import de.privat.uhr.R
import de.privat.uhr.core.bedtime.DisplayEffects
import kotlinx.coroutines.CancellationException

/** The app's own Do Not Disturb mode. Callers serialise the calls (BedtimeEngine holds a lock). */
interface BedtimeDnd {
    /** Do Not Disturb access granted in the system settings. */
    fun hasAccess(): Boolean

    /** The system reports the mode as on right now (Android 15+); false when unknown. */
    suspend fun isOn(): Boolean

    /** Idempotent; only talks to the system when something changes. Without access it does nothing. */
    suspend fun setActive(active: Boolean, effects: DisplayEffects)

    /** Mode off and gone (bedtime or its DND switched off). */
    suspend fun remove()

    companion object {
        fun create(context: Context, repo: BedtimeRepository, effects: WrittenEffectsStore): BedtimeDnd =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ZenRuleDnd(context, repo, effects)
            } else {
                FilterDnd(context, repo)
            }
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
class ZenRuleDnd(
    private val context: Context,
    private val repo: BedtimeRepository,
    /** Effects last written to the rule; persisted so a change survives a process restart (Android 15+). */
    private val writtenEffects: WrittenEffectsStore,
) : BedtimeDnd {
    private val nm = context.getSystemService(NotificationManager::class.java)
    private val conditionId: Uri =
        Uri.Builder().scheme(Condition.SCHEME).authority(context.packageName).appendPath("bedtime").build()

    /** Last state sent in this process; null = unknown (sent again, which the system treats as a no-op). */
    private var lastSent: Boolean? = null

    private val effectsWriter = EffectsWriter(writtenEffects)

    override fun hasAccess(): Boolean = nm.isNotificationPolicyAccessGranted

    override suspend fun isOn(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM || !hasAccess()) return false
        val id = repo.zenRuleId() ?: return false
        return try {
            nm.getAutomaticZenRuleState(id) == Condition.STATE_TRUE
        } catch (e: RuntimeException) {
            Log.w(TAG, "reading the zen rule state failed", e)
            false
        }
    }

    override suspend fun setActive(active: Boolean, effects: DisplayEffects) {
        if (!hasAccess()) return
        if (!active) {
            // No rule yet (mode just switched on, access just granted): create it inactive, so the system lists it
            // and "Mode settings" works before the first night. Creating sends no condition, so nothing to switch off.
            val id = repo.zenRuleId() ?: run {
                ensureRule(effects)
                return
            }
            if (lastSent != false) sendState(id, false)
            return
        }
        val id = ensureRule(effects) ?: return
        if (lastSent != true) sendState(id, true)
    }

    override suspend fun remove() {
        val id = repo.zenRuleId() ?: return
        try {
            if (hasAccess()) nm.removeAutomaticZenRule(id)
        } catch (e: RuntimeException) {
            Log.w(TAG, "removing the zen rule failed", e)
        }
        repo.setZenRuleId(null)
        lastSent = null
        writtenEffects.set(null)
    }

    private fun sendState(id: String, active: Boolean) {
        try {
            nm.setAutomaticZenRuleState(id, condition(active))
            lastSent = active
        } catch (e: RuntimeException) {
            // E.g. access revoked between the check and the call; the system removes our rules then anyway.
            Log.w(TAG, "setting the zen rule state failed", e)
            lastSent = null
        }
    }

    /**
     * Returns the rule id; (re)creates the rule if it is missing, e.g. deleted by the user or after a restore.
     * Null when the rule could not be created. A new rule is created inactive; only [sendState] switches it on.
     */
    private suspend fun ensureRule(effects: DisplayEffects): String? {
        val id = repo.zenRuleId()
        try {
            if (id != null && nm.getAutomaticZenRule(id) != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) updateEffects(id, effects)
                return id
            }
            val newId = nm.addAutomaticZenRule(buildRule(effects))
            repo.setZenRuleId(newId)
            lastSent = null
            // Only Android 15+ rules carry effects; on older versions nothing counts as written.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) writtenEffects.set(effects)
            return newId
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            // E.g. the system's limit of rules per app; the mode then simply does not come on.
            Log.w(TAG, "creating the zen rule failed", e)
            return null
        }
    }

    /** Writes our config's effects when they differ from the last successful write; a failure is retried next time. */
    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private suspend fun updateEffects(id: String, effects: DisplayEffects) {
        effectsWriter.apply(effects) {
            val rule = nm.getAutomaticZenRule(id) ?: throw IllegalStateException("zen rule $id is gone")
            nm.updateAutomaticZenRule(id, rule.apply { deviceEffects = deviceEffects(effects); configurationActivity = configurationActivity() })
            // The system deactivates a rule its app updates (seen on Android 17), so the state must be sent again.
            lastSent = null
        }
    }

    /**
     * The system opens this with the rule id as an extra; ClockActivity turns that into the bedtime tab.
     * It is an always-enabled exported alias without a launcher entry: ClockActivity itself is not exported,
     * and the launcher aliases can be switched off by the app icon choice.
     */
    private fun configurationActivity() = ComponentName(context, "de.privat.uhr.bedtime.BedtimeSettingsEntry")

    private fun buildRule(effects: DisplayEffects): AutomaticZenRule {
        val name = context.getString(R.string.bedtime_rule_name)
        val configuration = configurationActivity()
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

    private companion object {
        const val TAG = "ZenRuleDnd"
    }
}

/**
 * Android 8/9, best effort: switch the global interruption filter. Only from "all" to "priority", and back only
 * if the filter is still the one we set, so a DND the user set (or ended) by hand is never touched.
 */
class FilterDnd(context: Context, private val repo: BedtimeRepository) : BedtimeDnd {
    private val nm = context.getSystemService(NotificationManager::class.java)

    override fun hasAccess(): Boolean = nm.isNotificationPolicyAccessGranted

    /** Only used for the Android 15+ status broadcast, which these versions never send. */
    override suspend fun isOn(): Boolean = false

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
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            Log.w(TAG, "switching the interruption filter failed", e)
        }
    }

    override suspend fun remove() {
        if (!hasAccess()) return
        try {
            switchOff()
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            Log.w(TAG, "switching the interruption filter failed", e)
        }
    }

    private suspend fun switchOff() {
        if (!repo.filterSetByUs()) return
        if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        }
        repo.setFilterSetByUs(false)
    }

    private companion object {
        const val TAG = "FilterDnd"
    }
}
