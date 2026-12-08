package com.gasguru.feature.detail_station.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import com.gasguru.core.ui.ConfigureDialogSystemBars
import com.gasguru.core.ui.fullScreenDialogProperties
import com.gasguru.feature.detail_station.ui.DetailStationScreenRoute
import com.gasguru.navigation.manager.DetailStationSource

fun NavController.navigateToDetailStation(
    idServiceStation: Int,
    source: DetailStationSource,
    navOptions: NavOptions? = null,
) {
    navigate(
        route = DetailStationRoute(idServiceStation = idServiceStation, source = source.analyticsValue),
        navOptions = navOptions,
    )
}

fun NavController.navigateToDetailStationAsDialog(
    idServiceStation: Int,
    source: DetailStationSource,
    navOptions: NavOptions? = null,
) {
    navigate(
        route = DetailStationDialogRoute(idServiceStation = idServiceStation, source = source.analyticsValue),
        navOptions = navOptions,
    )
}

fun NavGraphBuilder.detailStationScreen() {
    composable<DetailStationRoute>(
        enterTransition = { null },
        popExitTransition = { null },
    ) {
        DetailStationScreenRoute()
    }
}

fun NavGraphBuilder.detailStationScreenDialog() {
    dialog<DetailStationDialogRoute>(
        dialogProperties = fullScreenDialogProperties(),
    ) {
        ConfigureDialogSystemBars(invertColors = true)
        DetailStationScreenRoute()
    }
}
