package com.gasguru.data

import com.gasguru.core.analytics.SuperPropertyKeys
import com.gasguru.core.data.analytics.SuperPropertiesSyncManager
import com.gasguru.core.database.model.ModificationType
import com.gasguru.core.database.model.PriceAlertEntity
import com.gasguru.core.model.data.FuelType
import com.gasguru.core.model.data.UserData
import com.gasguru.core.model.data.Vehicle
import com.gasguru.core.model.data.VehicleType
import com.gasguru.core.testing.fakes.analytics.FakeAnalyticsHelper
import com.gasguru.core.testing.fakes.data.database.FakeFavoriteStationDao
import com.gasguru.core.testing.fakes.data.database.FakePriceAlertDao
import com.gasguru.core.testing.fakes.data.user.FakeUserDataRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class SuperPropertiesSyncManagerTest {

    private val fakeAnalyticsHelper = FakeAnalyticsHelper()

    @Test
    fun execute_registersAllSuperPropertiesFromCurrentState() = runTest(UnconfinedTestDispatcher()) {
        SuperPropertiesSyncManager(
            userDataRepository = FakeUserDataRepository(
                initialUserData = UserData(
                    vehicles = listOf(
                        vehicle(id = 1, fuelType = FuelType.DIESEL, isPrincipal = false),
                        vehicle(id = 2, fuelType = FuelType.GASOLINE_95, isPrincipal = true),
                    ),
                ),
            ),
            favoriteStationDao = FakeFavoriteStationDao(initialFavoriteIds = listOf(10, 20, 30)),
            priceAlertDao = FakePriceAlertDao(initialAlerts = listOf(priceAlert(stationId = 10))),
            analyticsHelper = fakeAnalyticsHelper,
            scope = backgroundScope,
        ).execute()

        assertEquals(
            expected = listOf(
                mapOf<String, Any>(
                    SuperPropertyKeys.PRIMARY_FUEL_TYPE to "GASOLINE_95",
                    SuperPropertyKeys.VEHICLE_COUNT to 2,
                    SuperPropertyKeys.FAVORITE_COUNT to 3,
                    SuperPropertyKeys.PRICE_ALERT_COUNT to 1,
                ),
            ),
            actual = fakeAnalyticsHelper.registeredSuperProperties,
        )
    }

    @Test
    fun execute_withoutVehicles_registersEmptyPrimaryFuelType() = runTest(UnconfinedTestDispatcher()) {
        buildSyncManager(scope = backgroundScope).execute()

        assertEquals(
            expected = "",
            actual = fakeAnalyticsHelper.registeredSuperProperties.single()[SuperPropertyKeys.PRIMARY_FUEL_TYPE],
        )
    }

    @Test
    fun execute_whenFavoritesAndAlertsChange_updatesCounts() = runTest(UnconfinedTestDispatcher()) {
        val favoriteStationDao = FakeFavoriteStationDao()
        val priceAlertDao = FakePriceAlertDao()
        buildSyncManager(
            favoriteStationDao = favoriteStationDao,
            priceAlertDao = priceAlertDao,
            scope = backgroundScope,
        ).execute()

        favoriteStationDao.addFavoriteStation(stationId = 10)
        priceAlertDao.insert(priceAlert = priceAlert(stationId = 10))

        val latestSuperProperties = fakeAnalyticsHelper.registeredSuperProperties.last()
        assertEquals(expected = 1, actual = latestSuperProperties[SuperPropertyKeys.FAVORITE_COUNT])
        assertEquals(expected = 1, actual = latestSuperProperties[SuperPropertyKeys.PRICE_ALERT_COUNT])
        assertEquals(expected = 3, actual = fakeAnalyticsHelper.registeredSuperProperties.size)
    }

    @Test
    fun execute_whenUnrelatedUserDataChanges_doesNotRegisterAgain() = runTest(UnconfinedTestDispatcher()) {
        val userDataRepository = FakeUserDataRepository()
        buildSyncManager(userDataRepository = userDataRepository, scope = backgroundScope).execute()

        userDataRepository.updateLastUpdate()

        assertEquals(expected = 1, actual = fakeAnalyticsHelper.registeredSuperProperties.size)
    }

    private fun buildSyncManager(
        scope: CoroutineScope,
        userDataRepository: FakeUserDataRepository = FakeUserDataRepository(),
        favoriteStationDao: FakeFavoriteStationDao = FakeFavoriteStationDao(),
        priceAlertDao: FakePriceAlertDao = FakePriceAlertDao(),
    ): SuperPropertiesSyncManager = SuperPropertiesSyncManager(
        userDataRepository = userDataRepository,
        favoriteStationDao = favoriteStationDao,
        priceAlertDao = priceAlertDao,
        analyticsHelper = fakeAnalyticsHelper,
        scope = scope,
    )

    private fun vehicle(id: Long, fuelType: FuelType, isPrincipal: Boolean): Vehicle = Vehicle(
        id = id,
        name = null,
        fuelType = fuelType,
        tankCapacity = 50,
        vehicleType = VehicleType.CAR,
        isPrincipal = isPrincipal,
    )

    private fun priceAlert(stationId: Int): PriceAlertEntity = PriceAlertEntity(
        stationId = stationId,
        lastNotifiedPrice = 1.5,
        typeModification = ModificationType.INSERT,
    )
}
