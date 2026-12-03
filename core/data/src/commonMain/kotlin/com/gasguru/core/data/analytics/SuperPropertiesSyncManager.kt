package com.gasguru.core.data.analytics

import com.gasguru.core.analytics.AnalyticsHelper
import com.gasguru.core.analytics.SuperPropertyKeys
import com.gasguru.core.data.repository.user.UserDataRepository
import com.gasguru.core.database.dao.FavoriteStationDao
import com.gasguru.core.database.dao.PriceAlertDao
import com.gasguru.core.model.data.UserData
import com.gasguru.core.model.data.principalVehicle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

class SuperPropertiesSyncManager(
    private val userDataRepository: UserDataRepository,
    private val favoriteStationDao: FavoriteStationDao,
    private val priceAlertDao: PriceAlertDao,
    private val analyticsHelper: AnalyticsHelper,
    private val scope: CoroutineScope,
) {

    fun execute() {
        combine(
            userDataRepository.userData,
            favoriteStationDao.getFavoriteStationIds(),
            priceAlertDao.getAllPriceAlerts(),
        ) { userData, favoriteStationIds, activePriceAlerts ->
            mapOf(
                SuperPropertyKeys.PRIMARY_FUEL_TYPE to userData.primaryFuelTypeName(),
                SuperPropertyKeys.VEHICLE_COUNT to userData.vehicles.size,
                SuperPropertyKeys.FAVORITE_COUNT to favoriteStationIds.size,
                SuperPropertyKeys.PRICE_ALERT_COUNT to activePriceAlerts.size,
            )
        }
            .distinctUntilChanged()
            .onEach { superProperties -> analyticsHelper.updateSuperProperties(properties = superProperties) }
            .launchIn(scope = scope)
    }

    private fun UserData.primaryFuelTypeName(): String =
        if (vehicles.isEmpty()) "" else principalVehicle().fuelType.name
}
