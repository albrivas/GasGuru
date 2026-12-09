package com.gasguru.feature.detail_station.platform

enum class MapsApp(val analyticsValue: String) {
    APPLE_MAPS(analyticsValue = "apple_maps"),
    GOOGLE_MAPS(analyticsValue = "google_maps"),
    WAZE(analyticsValue = "waze"),
    SYSTEM_CHOOSER(analyticsValue = "system_chooser"),
}
