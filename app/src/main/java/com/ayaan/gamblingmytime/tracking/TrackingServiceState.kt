package com.ayaan.gamblingmytime.tracking

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object TrackingServiceState {
    private val mutableRunning = MutableStateFlow(false)
    val running = mutableRunning.asStateFlow()
    fun setRunning(running: Boolean) { mutableRunning.value = running }
}
