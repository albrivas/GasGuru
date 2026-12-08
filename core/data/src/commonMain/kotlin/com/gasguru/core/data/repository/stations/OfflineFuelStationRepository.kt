package com.gasguru.core.data.repository.stations

import com.gasguru.core.analytics.AnalyticsHelper
import com.gasguru.core.common.CommonUtils.isStationOpen
import com.gasguru.core.common.distanceTo
import com.gasguru.core.data.analytics.trackApiStationsFetchFailed
import com.gasguru.core.data.mapper.asEntity
import com.gasguru.core.data.mapper.calculateFuelPrices
import com.gasguru.core.data.mapper.getPriceCategory
import com.gasguru.core.data.repository.user.UserDataRepository
import com.gasguru.core.data.util.NetworkMonitor
import com.gasguru.core.database.dao.FavoriteStationDao
import com.gasguru.core.database.dao.FuelStationDao
import com.gasguru.core.database.dao.PriceAlertDao
import com.gasguru.core.database.model.FuelStationEntity
import com.gasguru.core.database.model.asExternalModel
import com.gasguru.core.database.model.toLatLng
import com.gasguru.core.model.data.AreaSearchResult
import com.gasguru.core.model.data.FuelStation
import com.gasguru.core.model.data.LatLng
import com.gasguru.core.model.data.MapBounds
import com.gasguru.core.model.data.OpeningHours
import com.gasguru.core.model.data.principalVehicle
import com.gasguru.core.supabase.datasource.RemoteDataSource
import com.gasguru.core.supabase.model.NetworkError
import com.gasguru.core.supabase.model.SupabaseFuelStation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlin.math.PI
import kotlin.math.cos

class OfflineFuelStationRepository(
    private val fuelStationDao: FuelStationDao,
    private val remoteDataSource: RemoteDataSource,
    private val defaultDispatcher: CoroutineDispatcher,
    private val ioDispatcher: CoroutineDispatcher,
    private val offlineUserDataRepository: UserDataRepository,
    private val favoriteStationDao: FavoriteStationDao,
    private val priceAlertDao: PriceAlertDao,
    private val networkMonitor: NetworkMonitor,
    private val analyticsHelper: AnalyticsHelper,
    private val applicationScope: CoroutineScope,
) : FuelStationRepository {

    // Runs in the application scope so the download survives the caller (e.g. a cleared ViewModel) being cancelled.
    override suspend fun addAllStations() {
        applicationScope.async(context = ioDispatcher) {
            remoteDataSource.getListFuelStations().fold(
                ifLeft = { networkError -> trackFetchFailureIfOnline(networkError = networkError) },
                ifRight = { stations ->
                    fuelStationDao.insertFuelStation(
                        stations.map(SupabaseFuelStation::asEntity),
                    )
                    offlineUserDataRepository.updateLastUpdate()
                },
            )
        }.await()
    }

    // Failures without connectivity are expected and would hide real backend errors.
    private suspend fun trackFetchFailureIfOnline(networkError: NetworkError) {
        if (networkMonitor.isOnline.first()) {
            analyticsHelper.trackApiStationsFetchFailed(exception = networkError.exception)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getFuelStationByLocation(
        userLocation: LatLng,
        maxStations: Int,
        brands: List<String>,
        schedule: OpeningHours,
    ): Flow<List<FuelStation>> =
        offlineUserDataRepository.userData.flatMapLatest { user ->
            val fuelType = user.principalVehicle().fuelType
            fuelStationDao.getFuelStations(
                fuelType = fuelType.name,
                brands = brands.map { it.uppercase() },
            ).map { items ->
                // Lazy pipeline: schedule filter runs before take() so closed stations don't use up the quota
                val externalModel = items
                    .sortedBy {
                        LatLng(
                            latitude = it.latitude,
                            longitude = it.longitudeWGS84,
                        ).distanceTo(userLocation)
                    }
                    .asSequence()
                    .map(FuelStationEntity::asExternalModel)
                    .filter { it.matchesSchedule(schedule = schedule) }
                    .take(maxStations)
                    .toList()

                val (minPrice, maxPrice) = externalModel.calculateFuelPrices(fuelType = fuelType)

                externalModel.map { fuelStation ->
                    val priceCategory = fuelStation.getPriceCategory(
                        fuelType,
                        minPrice,
                        maxPrice,
                    )
                    fuelStation.copy(
                        priceCategory = priceCategory,
                        distance = fuelStation.location.distanceTo(userLocation),
                    )
                }
            }
        }.flowOn(defaultDispatcher)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getFuelStationsInArea(
        bounds: MapBounds,
        maxStations: Int,
        brands: List<String>,
        schedule: OpeningHours,
    ): Flow<AreaSearchResult> =
        offlineUserDataRepository.userData.flatMapLatest { user ->
            val fuelType = user.principalVehicle().fuelType
            fuelStationDao.getFuelStationsInArea(
                minLat = bounds.southwest.latitude,
                maxLat = bounds.northeast.latitude,
                minLng = bounds.southwest.longitude,
                maxLng = bounds.northeast.longitude,
                fuelType = fuelType.name,
                brands = brands.map { it.uppercase() },
            ).map { items ->
                val boundsCenter = bounds.center
                // Fetch one extra station past the cap to know whether the area holds more than we show
                val candidates = items
                    .sortedBy { LatLng(latitude = it.latitude, longitude = it.longitudeWGS84).distanceTo(boundsCenter) }
                    .asSequence()
                    .map(FuelStationEntity::asExternalModel)
                    .filter { it.matchesSchedule(schedule = schedule) }
                    .take(maxStations + 1)
                    .toList()
                val isTruncated = candidates.size > maxStations
                val externalModel = candidates.take(maxStations)

                val (minPrice, maxPrice) = externalModel.calculateFuelPrices(fuelType = fuelType)

                AreaSearchResult(
                    stations = externalModel.map { fuelStation ->
                        fuelStation.copy(
                            priceCategory = fuelStation.getPriceCategory(fuelType, minPrice, maxPrice),
                            distance = fuelStation.location.distanceTo(boundsCenter),
                        )
                    },
                    isTruncated = isTruncated,
                )
            }
        }.flowOn(defaultDispatcher)

    private fun FuelStation.matchesSchedule(schedule: OpeningHours): Boolean =
        when (schedule) {
            OpeningHours.OPEN_NOW -> isStationOpen()
            OpeningHours.OPEN_24H -> this.schedule.trim().uppercase() == "L-D: 24H"
            OpeningHours.NONE -> true
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getFuelStationById(id: Int, userLocation: LatLng): Flow<FuelStation> =
        combine(
            fuelStationDao.getFuelStationById(id),
            favoriteStationDao.getFavoriteStationIds(),
            priceAlertDao.getAllPriceAlerts(),
        ) { station, favoriteIds, alertEntities ->
            val isFavorite = favoriteIds.contains(station.idServiceStation)
            val hasPriceAlert = alertEntities.any { it.stationId == station.idServiceStation }
            val stationModel = station.asExternalModel()

            stationModel.copy(
                isFavorite = isFavorite,
                hasPriceAlert = hasPriceAlert,
                distance = stationModel.location.distanceTo(userLocation),
            )
        }.flowOn(ioDispatcher)

    override suspend fun getFuelStationInRoute(
        origin: LatLng,
        points: List<LatLng>,
    ): List<FuelStation> {
        if (points.isEmpty()) return emptyList()

        val userData = offlineUserDataRepository.userData.first()
        val fuelType = userData.principalVehicle().fuelType
        val radiusKm = 0.4
        val radiusMeters = radiusKm * 1000
        val allStations = mutableSetOf<FuelStationEntity>()

        val reducedPoints = points.filterIndexed { index, _ -> index % 2 == 0 }
        reducedPoints.forEach { point ->
            val bounds = calculateBoundingBox(point, radiusKm)

            val stationsInBounds = fuelStationDao.getFuelStationsInBounds(
                minLat = bounds.minLat,
                maxLat = bounds.maxLat,
                minLng = bounds.minLng,
                maxLng = bounds.maxLng,
                fuelType = fuelType.name,
            )

            stationsInBounds.forEach { station ->
                val distance = station.toLatLng().distanceTo(point)
                if (distance <= radiusMeters) {
                    allStations.add(station)
                }
            }
        }

        val externalModel = allStations.map(FuelStationEntity::asExternalModel)
        val (minPrice, maxPrice) = externalModel.calculateFuelPrices(fuelType = fuelType)
        return externalModel.map { fuelStation ->
            val priceCategory = fuelStation.getPriceCategory(
                fuelType = fuelType,
                minPrice = minPrice,
                maxPrice = maxPrice,
            )
            fuelStation.copy(
                priceCategory = priceCategory,
                distance = fuelStation.location.distanceTo(origin),
            )
        }
    }

    private fun calculateBoundingBox(center: LatLng, radiusKm: Double): BoundingBox {
        val latDiff = radiusKm / 110.574
        val lngDiff = radiusKm / (111.320 * cos(center.latitude * PI / 180.0))

        return BoundingBox(
            minLat = center.latitude - latDiff,
            maxLat = center.latitude + latDiff,
            minLng = center.longitude - lngDiff,
            maxLng = center.longitude + lngDiff,
        )
    }

    private data class BoundingBox(
        val minLat: Double,
        val maxLat: Double,
        val minLng: Double,
        val maxLng: Double,
    )
}
