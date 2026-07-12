package com.ayaan.gamblingmytime.ui.screens

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ayaan.gamblingmytime.data.db.entity.MonitoredApp
import com.ayaan.gamblingmytime.data.repository.EconomyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A launchable app discovered via [PackageManager], independent of whether it's monitored yet. */
data class LaunchableAppInfo(val packageName: String, val appName: String)

class AppPickerViewModel(
    application: Application,
    private val repository: EconomyRepository
) : AndroidViewModel(application) {

    val monitoredApps: StateFlow<List<MonitoredApp>> = repository.observeMonitoredApps()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val launchableApps: List<LaunchableAppInfo> by lazy { queryLaunchableApps() }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun addApp(packageName: String, appName: String, dailyLimitMinutes: Int) {
        viewModelScope.launch {
            repository.addOrUpdateApp(MonitoredApp(packageName, appName, dailyLimitMinutes))
        }
    }

    fun updateLimit(app: MonitoredApp, dailyLimitMinutes: Int) {
        viewModelScope.launch {
            repository.addOrUpdateApp(app.copy(dailyLimitMinutes = dailyLimitMinutes))
        }
    }

    fun removeApp(packageName: String) {
        viewModelScope.launch { repository.removeApp(packageName) }
    }

    private fun queryLaunchableApps(): List<LaunchableAppInfo> {
        val context = getApplication<Application>()
        val packageManager = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = packageManager.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
        return resolveInfos
            .asSequence()
            .map { it.activityInfo.packageName }
            .filter { it != context.packageName }
            .distinct()
            .mapNotNull { pkg ->
                runCatching {
                    val appInfo = packageManager.getApplicationInfo(pkg, 0)
                    LaunchableAppInfo(pkg, packageManager.getApplicationLabel(appInfo).toString())
                }.getOrNull()
            }
            .sortedBy { it.appName.lowercase() }
            .toList()
    }

    class Factory(
        private val application: Application,
        private val repository: EconomyRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AppPickerViewModel(application, repository) as T
    }
}
