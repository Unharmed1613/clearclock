package de.privat.uhr.common

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.os.Process
import android.provider.Settings

/**
 * Prüft die Xiaomi/HyperOS-Einstellungen, die ein Wecker braucht. Die MIUI-Rechte sind versteckte
 * AppOps (per `adb shell appops get` sichtbar); ist eine Prüfung nicht möglich, gilt sie als „unbekannt“
 * und der Hinweis bleibt, bis der Nutzer ihn wegklickt.
 */
object XiaomiChecks {
    enum class Item { AUTOSTART, BATTERY, LOCK_SCREEN, BACKGROUND_POPUP }

    private const val OP_AUTOSTART = 10008
    private const val OP_SHOW_WHEN_LOCKED = 10020
    private const val OP_BACKGROUND_START_ACTIVITY = 10021

    /** Was noch fehlt (oder nicht prüfbar ist). */
    fun missing(context: Context): List<Item> = buildList {
        if (miuiOp(context, OP_AUTOSTART) != true) add(Item.AUTOSTART)
        if (!batteryUnrestricted(context)) add(Item.BATTERY)
        if (miuiOp(context, OP_SHOW_WHEN_LOCKED) != true) add(Item.LOCK_SCREEN)
        if (miuiOp(context, OP_BACKGROUND_START_ACTIVITY) != true) add(Item.BACKGROUND_POPUP)
    }

    fun batteryUnrestricted(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    /** System-Dialog „Akkuoptimierung ignorieren?“ – ein Tipp auf „Zulassen“ genügt. */
    @Suppress("BatteryLife") // Wecker-App: genau dafür gedacht
    fun batteryRequestIntent(context: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun miuiOp(context: Context, op: Int): Boolean? = runCatching {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val m = AppOpsManager::class.java.getMethod(
            "checkOpNoThrow", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, String::class.java,
        )
        m.invoke(ops, op, Process.myUid(), context.packageName) as Int == AppOpsManager.MODE_ALLOWED
    }.getOrNull()
}
