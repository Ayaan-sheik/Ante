package com.ayaan.gamblingmytime.ui.screens

import android.app.Application
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ayaan.gamblingmytime.data.db.entity.MonitoredApp
import com.ayaan.gamblingmytime.data.repository.EconomyRepository
import com.ayaan.gamblingmytime.data.repository.PolicyRepository
import com.ayaan.gamblingmytime.domain.policy.PolicyAppDraft
import com.ayaan.gamblingmytime.domain.policy.PolicyCommitResult
import com.ayaan.gamblingmytime.domain.policy.PolicyDraft
import com.ayaan.gamblingmytime.domain.policy.PolicyEligibility
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LaunchableAppInfo(val packageName: String, val appName: String)

class AppPickerViewModel(
    application: Application,
    private val economyRepository: EconomyRepository,
    private val policyRepository: PolicyRepository
) : AndroidViewModel(application) {
    val monitoredApps: StateFlow<List<MonitoredApp>> = economyRepository.observeMonitoredApps()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _draftApps = MutableStateFlow<List<MonitoredApp>>(emptyList())
    val draftApps = _draftApps.asStateFlow()
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()
    private val _eligibility = MutableStateFlow<PolicyEligibility?>(null)
    val eligibility = _eligibility.asStateFlow()
    private val _commitResult = MutableStateFlow<PolicyCommitResult?>(null)
    val commitResult = _commitResult.asStateFlow()
    private val _reviewImportedSeconds = MutableStateFlow<Map<String, Long>>(emptyMap())
    val reviewImportedSeconds = _reviewImportedSeconds.asStateFlow()
    private var loaded = false

    val launchableApps: List<LaunchableAppInfo> by lazy { queryLaunchableApps() }

    init {
        viewModelScope.launch {
            val active = economyRepository.observeMonitoredApps().first()
            if (!loaded) {
                _draftApps.value = active
                loaded = true
            }
        }
    }

    fun refreshEligibility(protectionReady: Boolean) {
        viewModelScope.launch { _eligibility.value = policyRepository.eligibility(protectionReady) }
    }

    fun setSearchQuery(query: String) { _searchQuery.value = query }

    fun addApp(packageName: String, appName: String, dailyLimitMinutes: Int) {
        _draftApps.value = (_draftApps.value.filterNot { it.packageName == packageName } +
            MonitoredApp(packageName, appName, dailyLimitMinutes)).sortedBy { it.appName.lowercase() }
        _commitResult.value = null
    }

    fun updateLimit(app: MonitoredApp, dailyLimitMinutes: Int) {
        _draftApps.value = _draftApps.value.map {
            if (it.packageName == app.packageName) it.copy(dailyLimitMinutes = dailyLimitMinutes) else it
        }
        _commitResult.value = null
    }

    fun removeApp(packageName: String) {
        _draftApps.value = _draftApps.value.filterNot { it.packageName == packageName }
        _commitResult.value = null
    }

    fun discardChanges() {
        _draftApps.value = monitoredApps.value
        _commitResult.value = null
    }

    fun prepareReview() {
        viewModelScope.launch {
            val policy = policyRepository.currentPolicy()
            val zoneId = policy?.zoneId ?: ZoneId.systemDefault().id
            val existing = monitoredApps.value.map { it.packageName }.toSet()
            _reviewImportedSeconds.value = _draftApps.value
                .filterNot { it.packageName in existing }
                .associate { it.packageName to usageSecondsToday(it.packageName, zoneId) }
        }
    }

    fun commit(protectionReady: Boolean) {
        viewModelScope.launch {
            val policy = policyRepository.currentPolicy()
            val zoneId = policy?.zoneId ?: ZoneId.systemDefault().id
            val existingPackages = monitoredApps.value.map { it.packageName }.toSet()
            val draft = PolicyDraft(
                apps = _draftApps.value.map { app ->
                    PolicyAppDraft(
                        app.packageName,
                        app.appName,
                        app.dailyLimitMinutes,
                        importedUsageSeconds = if (app.packageName !in existingPackages) {
                            usageSecondsToday(app.packageName, zoneId)
                        } else 0L
                    )
                },
                zoneId = zoneId,
                winningsCapMultiplier = policy?.winningsCapMultiplier ?: 3.0
            )
            val result = policyRepository.commit(draft, protectionReady)
            _commitResult.value = result
            if (result is PolicyCommitResult.Applied) {
                _eligibility.value = policyRepository.eligibility(protectionReady)
            }
        }
    }

    private fun usageSecondsToday(packageName: String, zoneId: String): Long {
        val context = getApplication<Application>()
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val start = Instant.ofEpochMilli(now).atZone(ZoneId.of(zoneId)).toLocalDate()
            .atStartOfDay(ZoneId.of(zoneId)).toInstant().toEpochMilli()
        return manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, now)
            .filter { it.packageName == packageName }
            .sumOf { it.totalTimeInForeground }
            .div(1_000)
    }

    private fun queryLaunchableApps(): List<LaunchableAppInfo> {
        val context = getApplication<Application>()
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, PackageManager.MATCH_ALL).asSequence()
            .map { it.activityInfo.packageName }
            .filter { it != context.packageName }
            .distinct()
            .mapNotNull { pkg ->
                runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    LaunchableAppInfo(pkg, pm.getApplicationLabel(info).toString())
                }.getOrNull()
            }
            .sortedBy { it.appName.lowercase() }
            .toList()
    }

    class Factory(
        private val application: Application,
        private val economyRepository: EconomyRepository,
        private val policyRepository: PolicyRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AppPickerViewModel(application, economyRepository, policyRepository) as T
    }
}
