package com.gasguru.navigation.manager

enum class DetailStationSource(val analyticsValue: String) {
    MAP(analyticsValue = "map"),
    FAVORITES(analyticsValue = "favorites"),
    NOTIFICATION(analyticsValue = "notification"),
    WIDGET(analyticsValue = "widget"),
}
