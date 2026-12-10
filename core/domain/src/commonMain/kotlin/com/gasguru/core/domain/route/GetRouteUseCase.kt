package com.gasguru.core.domain.route

import com.gasguru.core.data.repository.route.RoutesRepository
import com.gasguru.core.model.data.LatLng
import com.gasguru.core.model.data.Route
import kotlinx.coroutines.flow.Flow

class GetRouteUseCase(
    private val routesRepository: RoutesRepository,
) {
    operator fun invoke(origin: LatLng, destination: LatLng, avoidTolls: Boolean): Flow<Route?> =
        routesRepository.getRoute(origin = origin, destination = destination, avoidTolls = avoidTolls)
}
