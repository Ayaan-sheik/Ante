package com.ayaan.gamblingmytime.tracking

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import androidx.core.content.ContextCompat
import com.ayaan.gamblingmytime.enforcement.EnforcementAccessibilityService
import com.ayaan.gamblingmytime.domain.protection.PermissionSnapshot

/**
 * Helper around every OS permission/setting the enforcement pipeline needs: Usage Access and
 * Accessibility-service enablement (both special app ops/settings, not runtime permissions),
 * "display over other apps" (fallback overlay path), POST_NOTIFICATIONS (API 33+), and the
 * battery-optimization exemption (so the tracking service isn't doze-throttled). [OnboardingScreen]
 * in ui/screens drives the user through granting all of these; [UsageTrackingService] also nags
 * via notification if enforcement permissions get revoked after being granted.
 */
object PermissionChecker {

    /** Whether the user has granted this app Usage Access (Settings > Apps > Special access). */
    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName
        )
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

    /** True once both permissions the tracking service (on its own) needs are in place. */
    fun hasAllRequiredPermissions(context: Context): Boolean =
        hasUsageAccess(context) && hasNotificationPermission(context)

    /** Whether [EnforcementAccessibilityService] is enabled in system Accessibility settings. */
    fun hasAccessibilityServiceEnabled(context: Context): Boolean {
        val expected = ComponentName(context, EnforcementAccessibilityService::class.java).flattenToString()
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            if (splitter.next().equals(expected, ignoreCase = true)) return true
        }
        return false
    }

    /** "Display over other apps" — the fallback overlay path; the accessibility overlay is primary. */
    fun hasOverlayPermission(context: Context): Boolean = Settings.canDrawOverlays(context)

    /** Whether this app is exempt from Doze/App Standby battery optimization. */
    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    /** True once every permission the full enforcement pipeline (tracking + blocking) needs is granted. */
    fun hasAllEnforcementPermissions(context: Context): Boolean =
        hasUsageAccess(context) &&
            hasAccessibilityServiceEnabled(context) &&
            hasOverlayPermission(context) &&
            hasNotificationPermission(context)

    fun snapshot(context: Context): PermissionSnapshot = PermissionSnapshot(
        usageAccess = hasUsageAccess(context),
        accessibility = hasAccessibilityServiceEnabled(context),
        overlay = hasOverlayPermission(context),
        notifications = hasNotificationPermission(context),
        trackerRunning = TrackingServiceState.running.value,
        batteryExempt = isIgnoringBatteryOptimizations(context)
    )

    fun missingMandatoryPermissions(context: Context): List<String> = buildList {
        if (!hasUsageAccess(context)) add("Usage Access")
        if (!hasAccessibilityServiceEnabled(context)) add("Accessibility service")
        if (!hasOverlayPermission(context)) add("Display over other apps")
        if (!hasNotificationPermission(context)) add("Notifications")
    }

    /**
     * Intent that opens the system Usage Access settings list. OEM behavior around deep-linking
     * straight to this app's row is inconsistent, so this intentionally opens the general list —
     * safe on every device — rather than risking an ActivityNotFoundException on a scoped intent.
     */
    fun usageAccessSettingsIntent(): Intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    /** Intent that opens the system Accessibility settings list (same "general list" reasoning as above). */
    fun accessibilitySettingsIntent(): Intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    /** Intent that opens this app's "display over other apps" settings screen. */
    fun overlayPermissionIntent(context: Context): Intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}")
    )

    /** Opens Android's battery-optimization list; Ante never bypasses the Settings consent UI. */
    fun batteryOptimizationIntent(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
}
