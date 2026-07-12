package com.ayaan.gamblingmytime.tracking

import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ayaan.gamblingmytime.data.repository.EconomyRepository
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.domain.economy.EconomyState
import com.ayaan.gamblingmytime.notifications.TauntTracker
import com.ayaan.gamblingmytime.notifications.Taunts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service that polls [UsageStatsManager] every ~[POLL_INTERVAL_MS] to determine the
 * current foreground app, and — if it's a monitored app — accrues elapsed foreground time into
 * today's ledger via [EconomyRepository]. Shows a low-priority persistent notification with the
 * remaining wagerable minutes for whichever monitored app is currently in the foreground.
 *
 * This service only *tracks*; blocking/enforcement lives in
 * [com.ayaan.gamblingmytime.enforcement.EnforcementAccessibilityService]. It degrades gracefully —
 * and tells the user via notification — when Usage Access hasn't been granted, and posts a
 * high-priority nag if any enforcement permission gets revoked after onboarding.
 */
class UsageTrackingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var pollJob: Job? = null

    private lateinit var repository: EconomyRepository
    private lateinit var usageStatsManager: UsageStatsManager

    private var lastForegroundPackage: String? = null
    private var lastPollAtMillis: Long = 0L
    private var enforcementNagPosted = false

    override fun onCreate() {
        super.onCreate()
        AppContainer.init(applicationContext)
        repository = AppContainer.economyRepository()
        usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        TrackingNotifications.ensureChannel(applicationContext)
        Taunts.ensureChannel(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = if (PermissionChecker.hasUsageAccess(applicationContext)) {
            TrackingNotifications.tracking(applicationContext, "Waiting for usage data…")
        } else {
            TrackingNotifications.permissionMissing(applicationContext)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                TrackingNotifications.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            ServiceCompat.startForeground(this, TrackingNotifications.NOTIFICATION_ID, notification, 0)
        }

        if (pollJob?.isActive != true) {
            lastPollAtMillis = System.currentTimeMillis()
            pollJob = scope.launch { pollLoop() }
        }
        return START_STICKY
    }

    private suspend fun pollLoop() {
        while (scope.isActive) {
            runCatching { poll() }.onFailure { Log.w(TAG, "poll failed", it) }
            delay(POLL_INTERVAL_MS)
        }
    }

    private suspend fun poll() {
        checkEnforcementPermissions()
        if (!PermissionChecker.hasUsageAccess(applicationContext)) {
            updateNotification(TrackingNotifications.permissionMissing(applicationContext))
            lastPollAtMillis = System.currentTimeMillis()
            return
        }

        val now = System.currentTimeMillis()
        val elapsedMillis = (now - lastPollAtMillis).coerceAtLeast(0)
        val foregroundPackage = currentForegroundPackage(lastPollAtMillis, now)

        val monitoredApps = repository.observeMonitoredApps().first()
        val monitoredPackages = monitoredApps.map { it.packageName }.toSet()

        // Attribute the elapsed slice to whichever app was in the foreground *before* this poll,
        // since that's the app the user was actually looking at during the interval.
        val previous = lastForegroundPackage
        if (previous != null && previous in monitoredPackages && elapsedMillis > 0) {
            repository.accrueUsage(previous, elapsedMillis / 1000)
        }

        lastForegroundPackage = foregroundPackage ?: previous
        lastPollAtMillis = now

        val notification = if (foregroundPackage != null && foregroundPackage in monitoredPackages) {
            val state = repository.observeEconomyState(foregroundPackage).first()
            maybeTauntLowTime(foregroundPackage, state)
            updateForegroundNotification(state)
        } else {
            TrackingNotifications.tracking(
                applicationContext,
                "Tracking ${monitoredApps.size} app${if (monitoredApps.size == 1) "" else "s"}"
            )
        }
        updateNotification(notification)
    }

    /** Posts a taunting notification the first time an app crosses into the low-time window on a
     * given day (see [TauntTracker]); the accessibility overlay banner already nags visually, this
     * is the "even when you're not in the app" companion. */
    private fun maybeTauntLowTime(packageName: String, state: EconomyState?) {
        if (state == null || state.isBusted || state.remainingMinutes <= 0) return
        if (state.remainingMinutes > LOW_TIME_TAUNT_THRESHOLD_MINUTES) return
        if (!TauntTracker.markLowTimeTauntedIfNeeded(applicationContext, packageName)) return
        Taunts.postLowTime(applicationContext, packageName, state.appName, state.remainingMinutes)
    }

    private fun updateForegroundNotification(state: EconomyState?) =
        if (state == null) {
            TrackingNotifications.tracking(applicationContext, "Tracking…")
        } else if (state.isBusted) {
            TrackingNotifications.tracking(applicationContext, "${state.appName}: BUSTED — back tomorrow")
        } else {
            TrackingNotifications.tracking(
                applicationContext,
                "${state.appName}: ${state.remainingMinutes} min left"
            )
        }

    /**
     * Nags (once, high priority) if any enforcement permission has been revoked after the fact —
     * e.g. the user quietly disabling the Accessibility service to sneak past a block. Clears the
     * nag automatically when everything is granted again.
     */
    private fun checkEnforcementPermissions() {
        val context = applicationContext
        val missing = buildList {
            if (!PermissionChecker.hasUsageAccess(context)) add("Usage Access")
            if (!PermissionChecker.hasAccessibilityServiceEnabled(context)) add("Accessibility service")
            if (!PermissionChecker.hasOverlayPermission(context)) add("Display over other apps")
            if (!PermissionChecker.hasNotificationPermission(context)) add("Notifications")
            if (!PermissionChecker.isIgnoringBatteryOptimizations(context)) add("Battery exemption")
        }
        val manager = ContextCompat.getSystemService(context, android.app.NotificationManager::class.java) ?: return
        if (missing.isEmpty()) {
            if (enforcementNagPosted) {
                manager.cancel(TrackingNotifications.ENFORCEMENT_NAG_NOTIFICATION_ID)
                enforcementNagPosted = false
            }
        } else if (!enforcementNagPosted) {
            manager.notify(
                TrackingNotifications.ENFORCEMENT_NAG_NOTIFICATION_ID,
                TrackingNotifications.enforcementDisabled(context, missing)
            )
            enforcementNagPosted = true
        }
    }

    private fun updateNotification(notification: android.app.Notification) {
        val manager = ContextCompat.getSystemService(applicationContext, android.app.NotificationManager::class.java)
        manager?.notify(TrackingNotifications.NOTIFICATION_ID, notification)
    }

    /** Finds the most recent MOVE_TO_FOREGROUND event's package in the given event window. */
    private fun currentForegroundPackage(sinceMillis: Long, untilMillis: Long): String? {
        // Usage events can lag briefly right after boot; widen the initial query a bit on the
        // very first poll so we don't miss the app that was already in the foreground.
        val queryStart = if (sinceMillis <= 0) untilMillis - POLL_INTERVAL_MS else sinceMillis
        val events = usageStatsManager.queryEvents(queryStart, untilMillis)
        var latestForegroundPackage: String? = null
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                latestForegroundPackage = event.packageName
            } else if (event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND && event.packageName == latestForegroundPackage) {
                latestForegroundPackage = null
            }
        }
        return latestForegroundPackage
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "UsageTrackingService"
        private const val POLL_INTERVAL_MS = 5_000L
        private const val LOW_TIME_TAUNT_THRESHOLD_MINUTES = 5

        fun start(context: Context) {
            val intent = Intent(context, UsageTrackingService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, UsageTrackingService::class.java))
        }
    }
}
