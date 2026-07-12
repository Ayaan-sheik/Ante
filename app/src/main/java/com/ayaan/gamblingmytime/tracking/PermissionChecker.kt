package com.ayaan.gamblingmytime.tracking

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Small helper around the two OS permissions [UsageTrackingService] needs: Usage Access
 * (a special app op, not a runtime permission) and, on API 33+, POST_NOTIFICATIONS for the
 * persistent tracking notification. Full onboarding UX for requesting these lands in Phase 3 —
 * this is just the check + "open the right settings screen" plumbing.
 */
object PermissionChecker {

    /** Whether the user has granted this app Usage Access (Settings > Apps > Special access). */
    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Whether the POST_NOTIFICATIONS runtime permission is granted (always true below API 33). */
    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /** True once both permissions the tracking service needs are in place. */
    fun hasAllRequiredPermissions(context: Context): Boolean =
        hasUsageAccess(context) && hasNotificationPermission(context)

    /**
     * Intent that opens the system Usage Access settings list. OEM behavior around deep-linking
     * straight to this app's row is inconsistent, so this intentionally opens the general list —
     * safe on every device — rather than risking an ActivityNotFoundException on a scoped intent.
     */
    fun usageAccessSettingsIntent(): Intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
}
