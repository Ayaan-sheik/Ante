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
import com.ayaan.gamblingmytime.enforcement.ApplicationOverlayFallback
import com.ayaan.gamblingmytime.domain.time.TimeEvidenceProvider
import com.ayaan.gamblingmytime.data.db.entity.ProtectionEvent
import java.time.Instant
import java.time.ZoneId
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

    private var enforcementNagPosted = false
    private var lastUsageReconcileElapsedMillis = 0L
    private var lastProtectionSignature: String? = null
    private lateinit var fallbackOverlay: ApplicationOverlayFallback
    private lateinit var timeEvidence: TimeEvidenceProvider

    override fun onCreate() {
        super.onCreate()
        AppContainer.init(applicationContext)
        repository = AppContainer.economyRepository()
        usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        timeEvidence = TimeEvidenceProvider.system(applicationContext)
        fallbackOverlay = ApplicationOverlayFallback(applicationContext)
        TrackingServiceState.setRunning(true)
        TrackingNotifications.ensureChannel(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = if (PermissionChecker.hasUsageAccess(applicationContext)) {
            TrackingNotifications.tracking(applicationContext, "Waiting for usage data…")
        } else {
            TrackingNotifications.permissionMissing(applicationContext)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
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
        val evidence = timeEvidence.now()
        val clockState = AppContainer.clockIntegrityRepository().reconcile()
        val missing = checkEnforcementPermissions()
        val persistedSession = AppContainer.database().policyDao().getTrackingSession()
        val foreground = if (PermissionChecker.hasUsageAccess(applicationContext)) {
            currentForegroundPackage(
                sinceMillis = persistedSession?.lastWallMillis ?: evidence.wallMillis - INITIAL_QUERY_WINDOW_MILLIS,
                untilMillis = evidence.wallMillis,
                startingPackage = persistedSession?.foregroundPackage
            )
        } else null

        // Persist every observation even while another mandatory permission is missing. This keeps
        // Usage Access accounting intact while the remaining enforcement paths fail closed.
        AppContainer.economyRepository().recordTrackingSample(foreground, evidence)

        val repairReasons = buildList {
            addAll(missing)
            if (!clockState.trusted) add("Device time needs verification")
        }
        recordProtectionTransition(repairReasons, evidence.wallMillis)
        if (repairReasons.isNotEmpty()) {
            val monitored = repository.observeMonitoredApps().first().map { it.packageName }.toSet()
            if (foreground in monitored && PermissionChecker.hasOverlayPermission(applicationContext)) {
                fallbackOverlay.showRepair(repairReasons, AppContainer.settingsStore().themeMode.first())
            }
            updateNotification(TrackingNotifications.enforcementDisabled(applicationContext, repairReasons))
            return
        }
        fallbackOverlay.hide()

        val monitoredApps = repository.observeMonitoredApps().first()
        val monitoredPackages = monitoredApps.map { it.packageName }.toSet()

        if (evidence.elapsedRealtimeMillis - lastUsageReconcileElapsedMillis >= USAGE_RECONCILE_INTERVAL_MILLIS) {
            reconcileUsageStats(monitoredApps.map { it.packageName }, evidence.wallMillis)
            lastUsageReconcileElapsedMillis = evidence.elapsedRealtimeMillis
        }

        val notification = if (foreground != null && foreground in monitoredPackages) {
            val state = repository.observeEconomyState(foreground).first()
            updateForegroundNotification(state)
        } else {
            TrackingNotifications.tracking(
                applicationContext,
                "Tracking ${monitoredApps.size} app${if (monitoredApps.size == 1) "" else "s"}"
            )
        }
        updateNotification(notification)
    }

    private suspend fun recordProtectionTransition(repairReasons: List<String>, wallMillis: Long) {
        val signature = if (repairReasons.isEmpty()) "active" else repairReasons.sorted().joinToString("|")
        if (signature == lastProtectionSignature) return
        AppContainer.database().policyDao().insertProtectionEvent(
            ProtectionEvent(
                timestampMillis = wallMillis,
                type = if (repairReasons.isEmpty()) "ACTIVE" else "REPAIR_REQUIRED",
                detail = if (repairReasons.isEmpty()) "All mandatory protection paths available"
                else repairReasons.joinToString()
            )
        )
        lastProtectionSignature = signature
    }

    private fun updateForegroundNotification(state: EconomyState?) =
        if (state == null) {
            TrackingNotifications.tracking(applicationContext, "Tracking…")
        } else if (state.isBusted) {
            TrackingNotifications.tracking(applicationContext, "${state.appName}: limit reached")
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
    private fun checkEnforcementPermissions(): List<String> {
        val context = applicationContext
        val missing = PermissionChecker.missingMandatoryPermissions(context)
        val manager = ContextCompat.getSystemService(context, android.app.NotificationManager::class.java)
            ?: return missing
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
        return missing
    }

    private fun updateNotification(notification: android.app.Notification) {
        val manager = ContextCompat.getSystemService(applicationContext, android.app.NotificationManager::class.java)
        manager?.notify(TrackingNotifications.NOTIFICATION_ID, notification)
    }

    /** Replays foreground/background events over the previously persisted foreground package. */
    private fun currentForegroundPackage(
        sinceMillis: Long,
        untilMillis: Long,
        startingPackage: String?
    ): String? {
        val queryStart = sinceMillis.coerceIn(
            untilMillis - MAX_EVENT_QUERY_WINDOW_MILLIS,
            untilMillis
        )
        val events = usageStatsManager.queryEvents(queryStart, untilMillis)
        var latestForegroundPackage: String? = startingPackage
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                latestForegroundPackage = event.packageName
            } else if (
                event.eventType == UsageEvents.Event.ACTIVITY_PAUSED &&
                event.packageName == latestForegroundPackage
            ) {
                latestForegroundPackage = null
            }
        }
        return latestForegroundPackage
    }

    /** Restores missed process/service intervals from Android's per-day aggregate. */
    private suspend fun reconcileUsageStats(packages: List<String>, nowWallMillis: Long) {
        val policy = AppContainer.policyRepository().currentPolicy()
        val zone = ZoneId.of(policy?.zoneId ?: ZoneId.systemDefault().id)
        val dayStart = Instant.ofEpochMilli(nowWallMillis)
            .atZone(zone)
            .toLocalDate()
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        val stats = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            dayStart,
            nowWallMillis
        ).associateBy { it.packageName }
        packages.forEach { packageName ->
            val observedSeconds = stats[packageName]?.totalTimeInForeground?.div(1_000L) ?: 0L
            repository.reconcileObservedUsage(packageName, observedSeconds)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        fallbackOverlay.hide()
        TrackingServiceState.setRunning(false)
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "UsageTrackingService"
        private const val POLL_INTERVAL_MS = 5_000L
        private const val INITIAL_QUERY_WINDOW_MILLIS = 30_000L
        private const val MAX_EVENT_QUERY_WINDOW_MILLIS = 5 * 60_000L
        private const val USAGE_RECONCILE_INTERVAL_MILLIS = 30_000L

        fun start(context: Context) {
            val intent = Intent(context, UsageTrackingService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, UsageTrackingService::class.java))
        }
    }
}
