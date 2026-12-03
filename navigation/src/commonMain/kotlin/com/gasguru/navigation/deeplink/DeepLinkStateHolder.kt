package com.gasguru.navigation.deeplink

import com.gasguru.navigation.manager.DetailStationSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds pending deep link navigation state.
 * Used when a push notification is tapped but the app needs to load first.
 */
class DeepLinkStateHolder {

    private val _pendingStation = MutableStateFlow<PendingStationDeepLink?>(null)
    val pendingStation: StateFlow<PendingStationDeepLink?> = _pendingStation.asStateFlow()

    fun setPendingStation(stationId: Int, source: DetailStationSource) {
        _pendingStation.value = PendingStationDeepLink(stationId = stationId, source = source)
    }

    fun clear() {
        _pendingStation.value = null
    }
}
