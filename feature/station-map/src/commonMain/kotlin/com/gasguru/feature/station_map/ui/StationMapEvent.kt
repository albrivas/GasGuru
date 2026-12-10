package com.gasguru.feature.station_map.ui

import com.gasguru.core.model.data.LatLng
import com.gasguru.feature.station_map.ui.model.GeoBounds

sealed class StationMapEvent {
    data object GetStationByCurrentLocation : StationMapEvent()
    data class GetStationByPlace(val placeId: String) : StationMapEvent()
    data class ShowListStations(val show: Boolean) : StationMapEvent()
    data class UpdateBrandFilter(val selected: List<String>) : StationMapEvent()
    data class UpdateNearbyFilter(val number: String) : StationMapEvent()
    data class UpdateScheduleFilter(val schedule: FilterUiState.OpeningHours) : StationMapEvent()
    data object OnMapCentered : StationMapEvent()
    data object OnUserLocationCentered : StationMapEvent()
    data class StartRoute(
        val originId: String?,
        val destinationId: String?,
        val destinationName: String?,
        val avoidTolls: Boolean,
    ) : StationMapEvent()
    data object CancelRoute : StationMapEvent()
    data class ChangeTab(val selected: StationSortTab) : StationMapEvent()
    data class SelectStation(val stationId: Int) : StationMapEvent()
    data class CameraIdle(val bounds: GeoBounds, val movedByUser: Boolean) : StationMapEvent()
    data object SearchThisArea : StationMapEvent()
    data class SelectMapLocation(val location: LatLng) : StationMapEvent()
}
