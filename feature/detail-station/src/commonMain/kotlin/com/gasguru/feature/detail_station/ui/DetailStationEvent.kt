package com.gasguru.feature.detail_station.ui

import com.gasguru.feature.detail_station.platform.MapsApp

sealed interface DetailStationEvent {
    data class ToggleFavorite(val isFavorite: Boolean) : DetailStationEvent
    data class TogglePriceAlert(val isEnabled: Boolean) : DetailStationEvent
    data class SelectVehicle(val vehicleId: Long) : DetailStationEvent
    data object ShareStation : DetailStationEvent
    data class OpenNavigation(val mapsApp: MapsApp) : DetailStationEvent
}
