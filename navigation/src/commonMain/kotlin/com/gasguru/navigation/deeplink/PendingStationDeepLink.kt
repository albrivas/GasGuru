package com.gasguru.navigation.deeplink

import com.gasguru.navigation.manager.DetailStationSource

data class PendingStationDeepLink(
    val stationId: Int,
    val source: DetailStationSource,
)
