package de.privat.uhr.common

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import de.privat.uhr.R

/**
 * App icons the user can pick under Info. Each one is a launcher activity-alias in the manifest; exactly one is
 * enabled. The Original is .MainActivity, the launcher name of earlier versions, so home screen shortcuts survive
 * updates. The Original is enabled in the manifest, the others are disabled there.
 */
enum class AppIcon(
    val alias: String,
    @StringRes val label: Int,
    @DrawableRes val foreground: Int,
    val dark: Boolean,
) {
    ORIGINAL(".MainActivity", R.string.app_icon_original, R.drawable.ic_launcher_foreground, false),
    ORIGINAL_DARK(".IconOriginalDark", R.string.app_icon_original_dark, R.drawable.ic_launcher_foreground, true),
    MINIMAL(".IconMinimal", R.string.app_icon_minimal, R.drawable.ic_launcher_minimal_foreground, false),
    MINIMAL_DARK(".IconMinimalDark", R.string.app_icon_minimal_dark, R.drawable.ic_launcher_minimal_dark_foreground, true),
}

object AppIcons {
    // The Kotlin package (namespace) differs from the application id, so the alias names are built from the class package.
    private fun component(context: Context, icon: AppIcon) =
        ComponentName(context.packageName, "de.privat.uhr" + icon.alias)

    /**
     * Android closes the app's task when the launcher entry it was opened with gets disabled. This opens the app again
     * through the new entry, on the Info screen, so the change looks like a short reload.
     */
    fun reopenIntent(context: Context, icon: AppIcon): Intent =
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(component(context, icon))
            .putExtra(EXTRA_OPEN_INFO, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

    const val EXTRA_OPEN_INFO = "open_info"

    fun current(context: Context): AppIcon {
        val pm = context.packageManager
        return AppIcon.entries.drop(1).firstOrNull {
            pm.getComponentEnabledSetting(component(context, it)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: AppIcon.ORIGINAL
    }

    /**
     * Enables the new icon before disabling the others, so the app never has no launcher entry. The Original and the
     * disabled ones go back to their manifest default. DONT_KILL_APP keeps the open app running.
     * Returns false if the system refused.
     */
    fun set(context: Context, next: AppIcon): Boolean = runCatching {
        if (next == current(context)) return true
        val pm = context.packageManager
        val state = { icon: AppIcon ->
            when {
                icon == next -> if (icon == AppIcon.ORIGINAL) PackageManager.COMPONENT_ENABLED_STATE_DEFAULT else PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                icon == AppIcon.ORIGINAL -> PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                else -> PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            }
        }
        val order = listOf(next) + AppIcon.entries.filter { it != next }
        if (Build.VERSION.SDK_INT >= 33) {
            pm.setComponentEnabledSettings(order.map {
                PackageManager.ComponentEnabledSetting(component(context, it), state(it), PackageManager.DONT_KILL_APP)
            })
        } else {
            order.forEach { pm.setComponentEnabledSetting(component(context, it), state(it), PackageManager.DONT_KILL_APP) }
        }
        true
    }.getOrDefault(false)
}
