package com.ayaan.gamblingmytime.enforcement

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.ayaan.gamblingmytime.MainActivity
import com.ayaan.gamblingmytime.R
import com.ayaan.gamblingmytime.data.repository.EconomyRepository
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.domain.economy.EconomyState
import java.time.Duration
import java.time.ZonedDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import com.ayaan.gamblingmytime.tracking.PermissionChecker
import kotlinx.coroutines.launch

/**
 * The instant-block enforcement path. Listens for [AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED]
 * to notice when a monitored app comes to the foreground, then drapes a
 * [WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY] window over it — the reliable way to get
 * something on screen *immediately*, no SYSTEM_ALERT_WINDOW permission race, no "draw over other
 * apps" prompt required. Two overlay flavors:
 *  - Full-screen block: busted or 0 minutes remaining. No dismiss path other than "Go Home".
 *  - Low-time banner: <=[LOW_TIME_THRESHOLD_MINUTES] min remaining but not blocked yet — a nag
 *    strip pointing at the casino, since wagering to survive only makes sense before hitting zero.
 *
 * Deliberately minimal footprint: `canRetrieveWindowContent="false"` in the service's XML config
 * (res/xml/accessibility_service_config.xml) means this service only ever learns *which package*
 * is in the foreground, never anything about on-screen content.
 */
class EnforcementAccessibilityService : AccessibilityService() {

    // Main-dispatcher scope: overlay add/remove/update must happen on a Looper thread; the Room
    // flows collected here do their own IO off-thread regardless of the collector's dispatcher.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var repository: EconomyRepository
    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private val mainHandler = Handler(Looper.getMainLooper())

    private var monitoredPackages: Set<String> = emptySet()
    private var monitoredJob: Job? = null
    private var stateJob: Job? = null

    /** The non-self package the service is currently attributing events/overlays to. Debounces
     * repeated events (dialogs, focus churn) from the *same* app so we don't restart the watch. */
    private var trackedPackage: String? = null
    private var lastEventPackage: String? = null

    private var blockOverlay: BlockOverlayViews? = null
    private var lowTimeOverlay: LowTimeOverlayViews? = null
    private var resetZone: ZoneId = ZoneId.systemDefault()
    private val countdownTicker = object : Runnable {
        override fun run() {
            blockOverlay?.let { updateCountdown(it) }
            mainHandler.postDelayed(this, COUNTDOWN_TICK_MS)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        AppContainer.init(applicationContext)
        repository = AppContainer.economyRepository()
        monitoredJob = scope.launch {
            repository.observeMonitoredApps().collectLatest { apps ->
                monitoredPackages = apps.map { it.packageName }.toSet()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return

        // Never react to our own app/overlay windows: this is what stops the service from tearing
        // down an overlay it just drew (or the low-time banner's "Casino" button, which opens
        // MainActivity — that shouldn't dismiss the banner sitting on top of it).
        if (packageName == this.packageName) return

        // Debounce: a monitored app opening an internal dialog re-fires this event with the same
        // package. Only act when the foreground package actually changes.
        if (packageName == lastEventPackage) return
        lastEventPackage = packageName

        if (packageName != trackedPackage) {
            stopWatching()
            trackedPackage = packageName
            if (packageName in monitoredPackages) {
                startWatching(packageName)
            }
        }
    }

    override fun onInterrupt() {
        clearOverlays()
    }

    override fun onDestroy() {
        stopWatching()
        monitoredJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    private fun startWatching(packageName: String) {
        stateJob = scope.launch {
            while (isActive) {
                val state = repository.observeEconomyState(packageName).first()
                if (state == null) {
                    clearOverlays()
                } else {
                    val missing = PermissionChecker.missingMandatoryPermissions(applicationContext)
                    val policy = AppContainer.policyRepository().currentPolicy()
                    resetZone = ZoneId.of(policy?.zoneId ?: ZoneId.systemDefault().id)
                    when {
                    missing.isNotEmpty() -> showRepairOverlay(state, missing)
                    policy?.clockTrusted == false -> showRepairOverlay(
                        state,
                        listOf("Device time needs verification")
                    )
                    // The busted flag is only set by gambling losses; remaining <= 0 without it
                    // means the daily budget just ran out. Same hard block, different headline.
                    state.busted -> showBlockOverlay(state, busted = true)
                    state.remainingMinutes <= 0 -> showBlockOverlay(state, busted = false)
                    state.remainingMinutes <= LOW_TIME_THRESHOLD_MINUTES -> showLowTimeOverlay(state)
                    else -> clearOverlays()
                    }
                }
                delay(PROTECTION_CHECK_INTERVAL_MS)
            }
        }
    }

    private fun showRepairOverlay(state: EconomyState, missing: List<String>) {
        removeLowTimeOverlay()
        val views = blockOverlay ?: buildBlockOverlay().also { created ->
            runCatching { windowManager.addView(created.root, blockOverlayLayoutParams()) }
                .onFailure { return }
            blockOverlay = created
        }
        views.headline.setText(R.string.protection_repair_title)
        views.subtitle.text = state.appName
        views.message.text = getString(R.string.protection_repair_missing, missing.joinToString())
        views.countdown.setText(R.string.boundary_still_effective)
        views.action.setText(R.string.open_ante)
        views.action.setOnClickListener {
            clearOverlays()
            startActivity(
                Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private fun stopWatching() {
        stateJob?.cancel()
        stateJob = null
        clearOverlays()
    }

    // ---- Full-screen block overlay ----------------------------------------------------------

    private fun showBlockOverlay(state: EconomyState, busted: Boolean) {
        removeLowTimeOverlay()
        val existing = blockOverlay
        if (existing != null) {
            bindBlockOverlay(existing, state, busted)
            return
        }
        val views = buildBlockOverlay()
        bindBlockOverlay(views, state, busted)
        runCatching { windowManager.addView(views.root, blockOverlayLayoutParams()) }
            .onFailure { blockOverlay = null; return }
        blockOverlay = views
        mainHandler.post(countdownTicker)
    }

    private fun buildBlockOverlay(): BlockOverlayViews {
        val context = this
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(64, 64, 64, 64)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.parseColor("#1A0000"))
            }
            isFocusable = true
            isFocusableInTouchMode = true
        }
        val headline = TextView(context).apply {
            textSize = 30f
            setTextColor(Color.parseColor("#F2EFE6"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }
        val subtitle = TextView(context).apply {
            textSize = 18f
            setTextColor(Color.parseColor("#F2EFE6"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 12)
        }
        val message = TextView(context).apply {
            setText(R.string.allowance_period_unavailable)
            textSize = 16f
            setTextColor(Color.parseColor("#A9B4AD"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }
        val countdown = TextView(context).apply {
            textSize = 15f
            setTextColor(Color.parseColor("#D4AF37"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 32)
        }
        val goHomeButton = Button(context).apply {
            setText(R.string.go_home)
            setOnClickListener {
                clearOverlays()
                lastEventPackage = null
                trackedPackage = null
                stopWatching()
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
        }
        root.addView(headline)
        root.addView(subtitle)
        root.addView(message)
        root.addView(countdown)
        root.addView(goHomeButton)
        return BlockOverlayViews(root, headline, subtitle, message, countdown, goHomeButton)
    }

    private fun bindBlockOverlay(views: BlockOverlayViews, state: EconomyState, busted: Boolean) {
        views.headline.setText(R.string.limit_reached)
        views.subtitle.text = state.appName
        views.message.text = if (busted) {
            getString(R.string.wager_limit_message)
        } else {
            getString(R.string.usage_limit_message)
        }
        views.action.setText(R.string.go_home)
        views.action.setOnClickListener {
            clearOverlays()
            lastEventPackage = null
            trackedPackage = null
            stopWatching()
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
        updateCountdown(views)
    }

    private fun updateCountdown(views: BlockOverlayViews) {
        views.countdown.text = getString(R.string.resets_in, formatCountdownToMidnight())
    }

    private fun removeBlockOverlay() {
        mainHandler.removeCallbacks(countdownTicker)
        val views = blockOverlay ?: return
        removeViewSafely(views.root)
        blockOverlay = null
    }

    // ---- Low-time nag banner ------------------------------------------------------------------

    private fun showLowTimeOverlay(state: EconomyState) {
        removeBlockOverlay()
        val existing = lowTimeOverlay
        if (existing != null) {
            bindLowTimeOverlay(existing, state)
            return
        }
        val views = buildLowTimeOverlay()
        bindLowTimeOverlay(views, state)
        runCatching { windowManager.addView(views.root, lowTimeOverlayLayoutParams()) }
            .onFailure { lowTimeOverlay = null; return }
        lowTimeOverlay = views
    }

    private fun buildLowTimeOverlay(): LowTimeOverlayViews {
        val context = this
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(32, 32, 32, 32)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.parseColor("#E6C0392B"))
            }
        }
        val label = TextView(context).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val actionButton = Button(context).apply {
            setText(R.string.open_ante)
            setOnClickListener {
                val intent = Intent(this@EnforcementAccessibilityService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            }
        }
        root.addView(label)
        root.addView(actionButton)
        return LowTimeOverlayViews(root, label)
    }

    private fun bindLowTimeOverlay(views: LowTimeOverlayViews, state: EconomyState) {
        views.label.text = getString(R.string.low_time_remaining, state.remainingMinutes, state.appName)
    }

    private fun removeLowTimeOverlay() {
        val views = lowTimeOverlay ?: return
        removeViewSafely(views.root)
        lowTimeOverlay = null
    }

    private fun clearOverlays() {
        removeBlockOverlay()
        removeLowTimeOverlay()
    }

    private fun removeViewSafely(view: View) {
        if (view.isAttachedToWindow) {
            runCatching { windowManager.removeView(view) }
        }
    }

    private fun blockOverlayLayoutParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    private fun lowTimeOverlayLayoutParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    private fun formatCountdownToMidnight(): String {
        val now = ZonedDateTime.now(resetZone)
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(resetZone)
        val remaining = Duration.between(now, midnight).coerceAtLeast(Duration.ZERO)
        val hours = remaining.toHours()
        val minutes = remaining.toMinutes() % 60
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }

    private data class BlockOverlayViews(
        val root: View,
        val headline: TextView,
        val subtitle: TextView,
        val message: TextView,
        val countdown: TextView,
        val action: Button
    )

    private data class LowTimeOverlayViews(val root: View, val label: TextView)

    companion object {
        private const val LOW_TIME_THRESHOLD_MINUTES = 5
        private const val COUNTDOWN_TICK_MS = 30_000L
        private const val PROTECTION_CHECK_INTERVAL_MS = 1_000L
    }
}
