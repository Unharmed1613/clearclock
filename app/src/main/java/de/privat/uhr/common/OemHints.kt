package de.privat.uhr.common

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

object OemHints {
    val isXiaomi: Boolean
        get() = Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco")

    /** Xiaomi-Autostart-Einstellungen; Fallback: App-Details. */
    fun autostartIntent(context: Context): Intent {
        val miui = Intent().setComponent(
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (miui.resolveActivity(context.packageManager) != null) miui else appDetails(context)
    }

    /** MIUI/HyperOS „Andere Berechtigungen“ (Sperrbildschirm, Pop-ups im Hintergrund). */
    fun miuiPermissionsIntent(context: Context): Intent = resolveOr(
        context,
        Intent("miui.intent.action.APP_PERM_EDITOR")
            .setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity"))
            .putExtra("extra_pkgname", context.packageName),
    )

    /**
     * MIUI/HyperOS App-Info; dort „Ein/Aus“ → „Keine Beschränkungen“.
     * (Die alte powerkeeper-Seite meldet sich als vorhanden, lässt sich auf HyperOS aber nicht starten.)
     */
    fun miuiBatteryIntent(context: Context): Intent = resolveOr(
        context,
        Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.appmanager.ApplicationsDetailsActivity"))
            .putExtra("package_name", context.packageName),
    )

    /** Startet [intent]; schlägt das fehl (OEM-Seiten ändern sich je Version), die normale App-Info. */
    fun open(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (e: RuntimeException) { // ActivityNotFoundException, SecurityException
            runCatching { context.startActivity(appDetails(context)) }
        }
    }

    private fun resolveOr(context: Context, intent: Intent): Intent {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (intent.resolveActivity(context.packageManager) != null) intent else appDetails(context)
    }

    fun appDetails(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun notificationSettings(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun fullScreenSettings(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= 34) Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        else appDetails(context)
}
