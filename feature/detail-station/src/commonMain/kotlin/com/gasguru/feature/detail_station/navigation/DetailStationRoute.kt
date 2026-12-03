package com.gasguru.feature.detail_station.navigation

import kotlinx.serialization.Serializable

@Serializable
data class DetailStationRoute(val idServiceStation: Int, val source: String)

@Serializable
data class DetailStationDialogRoute(val idServiceStation: Int, val source: String)
