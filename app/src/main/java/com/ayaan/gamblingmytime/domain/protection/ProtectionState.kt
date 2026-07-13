package com.ayaan.gamblingmytime.domain.protection

data class PermissionSnapshot(
    val usageAccess: Boolean,
    val accessibility: Boolean,
    val overlay: Boolean,
    val notifications: Boolean,
    val trackerRunning: Boolean,
    val batteryExempt: Boolean
) {
    val missingMandatory: List<String>
        get() = buildList {
            if (!usageAccess) add("Usage Access")
            if (!accessibility) add("Accessibility")
            if (!overlay) add("Display over other apps")
            if (!notifications) add("Notifications")
            if (!trackerRunning) add("Tracking service")
        }
    val mandatoryReady: Boolean get() = missingMandatory.isEmpty()
}

sealed interface ProtectionState {
    data object SetupIncomplete : ProtectionState
    data object Active : ProtectionState
    data class RepairRequired(val missing: List<String>) : ProtectionState
    data class ClockAnomaly(val reason: String) : ProtectionState
}
